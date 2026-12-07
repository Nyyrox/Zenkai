/**
 * Lightweight zero-dependency HTML DOM & Jsoup-compatible selector helper
 * for CloudStream provider scrapers in the Electron main process.
 */

const VOID_TAGS = new Set([
  "area",
  "base",
  "br",
  "col",
  "embed",
  "hr",
  "img",
  "input",
  "link",
  "meta",
  "param",
  "source",
  "track",
  "wbr",
]);

const NAMED_ENTITIES: Record<string, string> = {
  amp: "&",
  lt: "<",
  gt: ">",
  quot: '"',
  apos: "'",
  nbsp: " ",
  ndash: "–",
  mdash: "—",
};

export function decodeHtmlEntities(input: string): string {
  if (!input || !input.includes("&")) return input;
  return input.replace(/&(#x?[0-9a-f]+|[a-z]+);/gi, (m, code: string) => {
    const low = code.toLowerCase();
    if (low in NAMED_ENTITIES) return NAMED_ENTITIES[low];
    if (low.startsWith("#x")) {
      const cp = Number.parseInt(low.slice(2), 16);
      return Number.isFinite(cp) ? String.fromCodePoint(cp) : m;
    }
    if (low.startsWith("#")) {
      const cp = Number.parseInt(low.slice(1), 10);
      return Number.isFinite(cp) ? String.fromCodePoint(cp) : m;
    }
    return m;
  });
}

function parseAttributes(rawAttrs: string): Record<string, string> {
  const attrs: Record<string, string> = {};
  if (!rawAttrs) return attrs;
  const re =
    /([a-zA-Z_:][a-zA-Z0-9_.:-]*)(?:\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'=<>`]+)))?/g;
  let match: RegExpExecArray | null;
  while ((match = re.exec(rawAttrs)) !== null) {
    const name = match[1].toLowerCase();
    const val = match[2] ?? match[3] ?? match[4] ?? "";
    attrs[name] = decodeHtmlEntities(val);
  }
  return attrs;
}

interface ParsedSelectorPart {
  tag?: string;
  id?: string;
  classes: string[];
  attrs: Array<{ name: string; op?: "*=" | "="; value?: string }>;
  contains?: string;
}

function splitTopLevelCommas(selector: string): string[] {
  const out: string[] = [];
  let cur = "";
  let quote: string | null = null;
  let paren = 0;
  let bracket = 0;
  for (let i = 0; i < selector.length; i++) {
    const ch = selector[i];
    if (quote) {
      cur += ch;
      if (ch === quote) quote = null;
      continue;
    }
    if (ch === "'" || ch === '"') {
      quote = ch;
      cur += ch;
    } else if (ch === "(") {
      paren++;
      cur += ch;
    } else if (ch === ")") {
      paren = Math.max(0, paren - 1);
      cur += ch;
    } else if (ch === "[") {
      bracket++;
      cur += ch;
    } else if (ch === "]") {
      bracket = Math.max(0, bracket - 1);
      cur += ch;
    } else if (ch === "," && paren === 0 && bracket === 0) {
      if (cur.trim()) out.push(cur.trim());
      cur = "";
    } else {
      cur += ch;
    }
  }
  if (cur.trim()) out.push(cur.trim());
  return out;
}

function parseCompoundSelector(raw: string): ParsedSelectorPart {
  let rest = raw.trim();
  const part: ParsedSelectorPart = { classes: [], attrs: [] };

  const containsMatch = rest.match(/:contains\(([^)]*)\)/i);
  if (containsMatch) {
    part.contains = containsMatch[1].replace(/^['"]|['"]$/g, "").toLowerCase();
    rest = rest.replace(containsMatch[0], "");
  }

  rest = rest.replace(/\[([^\]]+)\]/g, (_m, inner: string) => {
    const opMatch = inner.match(/^([^\s*=]+)\s*(\*=|=)\s*(?:"([^"]*)"|'([^']*)'|(.*))$/);
    if (opMatch) {
      part.attrs.push({
        name: opMatch[1].toLowerCase(),
        op: opMatch[2] as "*=" | "=",
        value: (opMatch[3] ?? opMatch[4] ?? opMatch[5] ?? "").trim(),
      });
    } else {
      part.attrs.push({ name: inner.trim().toLowerCase() });
    }
    return "";
  });

  const tagMatch = rest.match(/^([a-zA-Z0-9*_-]+)/);
  if (tagMatch) {
    const t = tagMatch[1].toLowerCase();
    if (t !== "*") part.tag = t;
    rest = rest.slice(tagMatch[0].length);
  }

  const idMatch = rest.match(/#([a-zA-Z0-9_-]+)/);
  if (idMatch) part.id = idMatch[1];

  const classRe = /\.([a-zA-Z0-9_-]+)/g;
  let cm: RegExpExecArray | null;
  while ((cm = classRe.exec(rest)) !== null) {
    part.classes.push(cm[1]);
  }
  return part;
}

function tokenizeComplexSelector(
  chain: string,
): Array<{ combinator: " " | ">"; part: ParsedSelectorPart }> {
  const normalized = chain.replace(/\s*>\s*/g, " > ").trim();
  const tokens: Array<{ combinator: " " | ">"; part: ParsedSelectorPart }> = [];
  let buf = "";
  let bracket = 0;
  let paren = 0;
  let quote: string | null = null;
  const rawTokens: string[] = [];

  for (let i = 0; i < normalized.length; i++) {
    const ch = normalized[i];
    if (quote) {
      buf += ch;
      if (ch === quote) quote = null;
      continue;
    }
    if (ch === "'" || ch === '"') {
      quote = ch;
      buf += ch;
    } else if (ch === "[") {
      bracket++;
      buf += ch;
    } else if (ch === "]") {
      bracket = Math.max(0, bracket - 1);
      buf += ch;
    } else if (ch === "(") {
      paren++;
      buf += ch;
    } else if (ch === ")") {
      paren = Math.max(0, paren - 1);
      buf += ch;
    } else if (ch === " " && bracket === 0 && paren === 0) {
      if (buf.trim()) rawTokens.push(buf.trim());
      buf = "";
    } else {
      buf += ch;
    }
  }
  if (buf.trim()) rawTokens.push(buf.trim());

  let nextComb: " " | ">" = " ";
  for (const tok of rawTokens) {
    if (tok === ">") {
      nextComb = ">";
      continue;
    }
    tokens.push({ combinator: nextComb, part: parseCompoundSelector(tok) });
    nextComb = " ";
  }
  return tokens;
}

export class HtmlElement {
  readonly tagName: string;
  readonly attrs: Record<string, string>;
  readonly children: HtmlElement[] = [];
  readonly textNodes: string[] = [];
  rawData = "";
  parent: HtmlElement | null = null;
  private baseUrl: string;

  constructor(tagName: string, attrs: Record<string, string>, baseUrl: string) {
    this.tagName = tagName.toLowerCase();
    this.attrs = attrs;
    this.baseUrl = baseUrl;
  }

  attr(name: string): string {
    const low = name.toLowerCase();
    if (low.startsWith("abs:")) {
      const targetAttr = low.slice(4);
      const raw = (this.attrs[targetAttr] ?? "").trim();
      if (!raw) return "";
      try {
        return new URL(raw, this.baseUrl).href;
      } catch {
        return raw;
      }
    }
    return this.attrs[low] ?? "";
  }

  text(): string {
    const parts: string[] = [];
    const walk = (node: HtmlElement): void => {
      for (const seg of node.textNodes) {
        if (seg) parts.push(seg);
      }
      for (const ch of node.children) {
        walk(ch);
      }
    };
    walk(this);
    return parts.join(" ").replace(/\s+/g, " ").trim();
  }

  data(): string {
    return this.rawData;
  }

  nextElementSibling(): HtmlElement | null {
    if (!this.parent) return null;
    const idx = this.parent.children.indexOf(this);
    if (idx === -1 || idx + 1 >= this.parent.children.length) return null;
    return this.parent.children[idx + 1];
  }

  closest(selector: string): HtmlElement | null {
    const part = parseCompoundSelector(selector);
    let cur: HtmlElement | null = this;
    while (cur && cur.tagName !== "#root") {
      if (cur.matchesCompound(part)) return cur;
      cur = cur.parent;
    }
    return null;
  }

  private matchesCompound(part: ParsedSelectorPart): boolean {
    if (part.tag && this.tagName !== part.tag) return false;
    if (part.id && this.attrs.id !== part.id) return false;
    if (part.classes.length > 0) {
      const cls = new Set((this.attrs.class ?? "").split(/\s+/).filter(Boolean));
      for (const c of part.classes) {
        if (!cls.has(c)) return false;
      }
    }
    for (const a of part.attrs) {
      if (!(a.name in this.attrs)) return false;
      const val = this.attrs[a.name] ?? "";
      if (a.op === "=" && val.toLowerCase() !== (a.value ?? "").toLowerCase()) {
        return false;
      }
      if (
        a.op === "*=" &&
        !val.toLowerCase().includes((a.value ?? "").toLowerCase())
      ) {
        return false;
      }
    }
    if (part.contains && !this.text().toLowerCase().includes(part.contains)) {
      return false;
    }
    return true;
  }

  private matchesChain(
    tokens: Array<{ combinator: " " | ">"; part: ParsedSelectorPart }>,
  ): boolean {
    if (tokens.length === 0) return false;
    const last = tokens[tokens.length - 1];
    if (!this.matchesCompound(last.part)) return false;
    if (tokens.length === 1) return true;

    const checkPrefix = (node: HtmlElement, idx: number): boolean => {
      if (idx < 0) return true;
      const needComb = tokens[idx + 1].combinator;
      const part = tokens[idx].part;
      if (needComb === ">") {
        const p = node.parent;
        if (!p || p.tagName === "#root" || !p.matchesCompound(part)) return false;
        return checkPrefix(p, idx - 1);
      }
      let anc = node.parent;
      while (anc && anc.tagName !== "#root") {
        if (anc.matchesCompound(part) && checkPrefix(anc, idx - 1)) {
          return true;
        }
        anc = anc.parent;
      }
      return false;
    };

    return checkPrefix(this, tokens.length - 2);
  }

  select(selector: string): HtmlElement[] {
    const chains = splitTopLevelCommas(selector).map(tokenizeComplexSelector);
    const out: HtmlElement[] = [];
    const seen = new Set<HtmlElement>();

    const walk = (node: HtmlElement): void => {
      for (const ch of node.children) {
        if (chains.some((c) => ch.matchesChain(c))) {
          if (!seen.has(ch)) {
            seen.add(ch);
            out.push(ch);
          }
        }
        walk(ch);
      }
    };
    walk(this);
    return out;
  }

  selectFirst(selector: string): HtmlElement | null {
    const list = this.select(selector);
    return list[0] ?? null;
  }

  title(): string {
    return this.selectFirst("title")?.text() ?? "";
  }
}

export function parseHtml(html: string, baseUrl = "https://localhost"): HtmlElement {
  const root = new HtmlElement("#root", {}, baseUrl);
  const stack: HtmlElement[] = [root];
  const src = html || "";
  let pos = 0;

  while (pos < src.length) {
    const lt = src.indexOf("<", pos);
    if (lt === -1) {
      const tail = decodeHtmlEntities(src.slice(pos));
      if (tail.trim()) stack[stack.length - 1].textNodes.push(tail);
      break;
    }

    if (lt > pos) {
      const txt = decodeHtmlEntities(src.slice(pos, lt));
      if (txt.trim()) stack[stack.length - 1].textNodes.push(txt);
    }

    if (src.startsWith("<!--", lt)) {
      const endComment = src.indexOf("-->", lt + 4);
      pos = endComment === -1 ? src.length : endComment + 3;
      continue;
    }
    if (src.startsWith("<!", lt) || src.startsWith("<?", lt)) {
      const gt = src.indexOf(">", lt + 2);
      pos = gt === -1 ? src.length : gt + 1;
      continue;
    }

    const gt = src.indexOf(">", lt + 1);
    if (gt === -1) break;
    const rawInside = src.slice(lt + 1, gt).trim();
    pos = gt + 1;

    if (!rawInside) continue;
    if (rawInside.startsWith("/")) {
      const closeTag = rawInside.slice(1).trim().toLowerCase();
      for (let i = stack.length - 1; i > 0; i--) {
        if (stack[i].tagName === closeTag) {
          stack.length = i;
          break;
        }
      }
      continue;
    }

    const selfClosing = rawInside.endsWith("/");
    const cleanInside = selfClosing ? rawInside.slice(0, -1).trim() : rawInside;
    const spaceIdx = cleanInside.search(/\s/);
    const tagName = (spaceIdx === -1 ? cleanInside : cleanInside.slice(0, spaceIdx)).toLowerCase();
    const rawAttrs = spaceIdx === -1 ? "" : cleanInside.slice(spaceIdx + 1);
    if (!/^[a-zA-Z0-9_-]+$/.test(tagName)) continue;

    const el = new HtmlElement(tagName, parseAttributes(rawAttrs), baseUrl);
    const parent = stack[stack.length - 1];
    el.parent = parent;
    parent.children.push(el);

    if (tagName === "script" || tagName === "style") {
      if (!selfClosing) {
        const closeMarker = `</${tagName}`;
        const lowerSrc = src.toLowerCase();
        const closeStart = lowerSrc.indexOf(closeMarker, pos);
        if (closeStart !== -1) {
          el.rawData = src.slice(pos, closeStart);
          const closeGt = src.indexOf(">", closeStart);
          pos = closeGt === -1 ? src.length : closeGt + 1;
        } else {
          el.rawData = src.slice(pos);
          pos = src.length;
        }
      }
      continue;
    }

    if (!selfClosing && !VOID_TAGS.has(tagName)) {
      stack.push(el);
    }
  }

  return root;
}
