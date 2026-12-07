// @ts-expect-error JS module resolved cleanly by Vite bundler
// @ts-expect-error JS module resolved cleanly by Vite bundler
import { assertSafeUrl, isPrivateAddress } from "../../../server/ssrf.js";
import { resolveViaDoh } from "./doh-dns";
import { parseHtml } from "./html-dom";
import { logBuffer } from "./log-buffer";
import { CHROME_UA, type ExtractedVideoLink } from "./types";

const URLS_CONFIG_ENDPOINT =
  "https://raw.githubusercontent.com/SaurabhKaperwan/Utils/refs/heads/main/urls.json";
const URL_CACHE_TTL_MS = 60 * 60 * 1000;

let cachedDynamicUrls: Record<string, unknown> | null = null;
let dynamicUrlsExpiresAt = 0;

function encodeSpaces(url: string): string {
  return url.replace(/ /g, "%20");
}

export function baseOrigin(url: string): string {
  try {
    const u = new URL(url);
    return `${u.protocol}//${u.host}`;
  } catch {
    return "";
  }
}

export function b64Decode(s: string): string {
  try {
    return Buffer.from(s.trim(), "base64").toString("utf8");
  } catch {
    return "";
  }
}

export function b64Encode(s: string): string {
  try {
    return Buffer.from(s, "utf8").toString("base64");
  } catch {
    return "";
  }
}

function rot13(value: string): string {
  return value.replace(/[A-Za-z]/g, (ch) => {
    const base = ch <= "Z" ? 65 : 97;
    return String.fromCharCode(base + ((ch.charCodeAt(0) - base + 13) % 26));
  });
}

function isArchiveOrJunk(url: string): boolean {
  const clean = url.split("?")[0].toLowerCase();
  return (
    clean.endsWith(".zip") ||
    clean.endsWith(".rar") ||
    clean.endsWith(".7z") ||
    clean.endsWith(".apk") ||
    clean.includes("/cflare/") ||
    clean.includes("t.me/")
  );
}

function isDirectVideoUrl(lower: string): boolean {
  const clean = lower.split("?")[0];
  return (
    clean.endsWith(".mp4") ||
    clean.endsWith(".mkv") ||
    clean.endsWith(".m3u8") ||
    lower.includes("video-downloads.googleusercontent.com")
  );
}

function inferFormat(textOrUrl: string): string {
  const l = textOrUrl.split("?")[0].toLowerCase();
  if (l.includes(".m3u8")) return "hls";
  if (l.includes(".mkv") || l.includes("matroska")) return "mkv";
  return "mp4";
}

export function parseResolution(text: string): number {
  const l = text.toLowerCase();
  if (l.includes("2160") || l.includes("4k") || l.includes("uhd")) return 2160;
  if (l.includes("1440") || l.includes("2k")) return 1440;
  if (l.includes("1080") || l.includes("fhd")) return 1080;
  if (l.includes("720") || l.includes("hd")) return 720;
  if (l.includes("480")) return 480;
  if (l.includes("360")) return 360;
  return 1080;
}

export function formatQualityLabel(res: number): string {
  if (res >= 2160) return "2160p 4K";
  if (res >= 1440) return "1440p";
  if (res >= 1080) return "1080p";
  if (res >= 720) return "720p";
  if (res >= 480) return "480p";
  return `${res}p`;
}

export function unpackDeanEdwards(html: string): string | null {
  const m = html.match(
    /eval\(function\(p,a,c,k,e,[dr]\)\{[\s\S]*?\}\('([\s\S]*?)',(\d+),(\d+),'(.*?)'\.split\('\|'\)/,
  );
  if (!m) return null;
  const payload = m[1].replace(/\\'/g, "'").replace(/\\\\/g, "\\");
  const radix = Number.parseInt(m[2], 10);
  const count = Number.parseInt(m[3], 10);
  const symtab = m[4].split("|");
  if (!Number.isFinite(radix) || !Number.isFinite(count) || symtab.length === 0) {
    return null;
  }

  const dict =
    "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
  const unbase = (tok: string): number => {
    if (radix >= 2 && radix <= 36) {
      const n = Number.parseInt(tok, radix);
      return Number.isNaN(n) ? -1 : n;
    }
    let acc = 0;
    for (const ch of tok) {
      const digit = dict.indexOf(ch);
      if (digit < 0 || digit >= radix) return -1;
      acc = acc * radix + digit;
    }
    return acc;
  };

  return payload.replace(/\b[0-9a-zA-Z]+\b/g, (tok) => {
    const idx = unbase(tok);
    return idx >= 0 && idx < count && idx < symtab.length && symtab[idx]
      ? symtab[idx]
      : tok;
  });
}

async function ensurePublicHttpUrl(url: string): Promise<string | null> {
  try {
    const encoded = encodeSpaces(url);
    const parsed = new URL(encoded);
    if (parsed.protocol !== "http:" && parsed.protocol !== "https:") return null;
    if (parsed.username || parsed.password) return null;
    try {
      await assertSafeUrl(encoded);
      return encoded;
    } catch {
      const host = parsed.hostname.replace(/^\[|\]$/g, "").toLowerCase();
      if (!host || host === "localhost" || host.endsWith(".local") || host.endsWith(".internal")) {
        return null;
      }
      const dohIps = await resolveViaDoh(host);
      if (dohIps.length > 0 && dohIps.every((ip) => !isPrivateAddress(ip))) {
        return encoded;
      }
      return null;
    }
  } catch {
    return null;
  }
}

export async function httpGet(
  url: string,
  referer?: string | null,
  extraHeaders: Record<string, string> = {},
  origin?: string | null,
  timeoutMs = 12000,
  retries = 2,
): Promise<string | null> {
  const target = await ensurePublicHttpUrl(url);
  if (!target) return null;

  const attempts = Math.max(1, retries);
  for (let attempt = 0; attempt < attempts; attempt++) {
    try {
      const headers: Record<string, string> = {
        "User-Agent": CHROME_UA,
        ...extraHeaders,
      };
      if (referer) headers.Referer = referer;
      if (origin) headers.Origin = origin;

      const resp = await fetch(target, {
        headers,
        signal: AbortSignal.timeout(timeoutMs),
      });
      if (resp.ok) {
        return await resp.text();
      }
    } catch {}
    if (attempt + 1 < attempts) await new Promise((r) => setTimeout(r, 200));
  }
  return null;
}

export async function resolveRedirectLocation(
  url: string,
  referer?: string | null,
): Promise<string | null> {
  const target = await ensurePublicHttpUrl(url);
  if (!target) return null;
  try {
    const headers: Record<string, string> = { "User-Agent": CHROME_UA };
    if (referer) headers.Referer = referer;
    const resp = await fetch(target, {
      headers,
      redirect: "manual",
      signal: AbortSignal.timeout(8000),
    });
    const loc = resp.headers.get("location")?.trim();
    if (!loc) return null;
    const resolved = new URL(loc, target).href;
    return resolved.startsWith("http") ? resolved : null;
  } catch {
    return null;
  }
}

export async function resolveFinalUrl(
  url: string,
  referer?: string | null,
): Promise<string | null> {
  const target = await ensurePublicHttpUrl(url);
  if (!target) return null;
  try {
    const headers: Record<string, string> = { "User-Agent": CHROME_UA };
    if (referer) headers.Referer = referer;
    const resp = await fetch(target, {
      headers,
      redirect: "follow",
      signal: AbortSignal.timeout(9000),
    });
    try {
      await resp.body?.cancel();
    } catch {}
    return resp.url && resp.url.startsWith("http") ? resp.url : null;
  } catch {
    return null;
  }
}

export async function getDynamicBaseUrl(
  key: string,
  fallback: string,
): Promise<string> {
  const now = Date.now();
  if (!cachedDynamicUrls || now > dynamicUrlsExpiresAt) {
    try {
      const raw = await httpGet(URLS_CONFIG_ENDPOINT);
      if (raw) {
        cachedDynamicUrls = JSON.parse(raw) as Record<string, unknown>;
        dynamicUrlsExpiresAt = now + URL_CACHE_TTL_MS;
      }
    } catch {}
  }
  const resolved = String(cachedDynamicUrls?.[key] || "")
    .trim()
    .replace(/\/+$/, "");
  return resolved.startsWith("http")
    ? resolved
    : fallback.replace(/\/+$/, "");
}

export async function decodeRedirectLinks(url: string): Promise<string> {
  try {
    const html = await httpGet(url);
    if (!html) return "";
    const re = /s\('o','([A-Za-z0-9+/=]+)'\)|ck\('_wp_http_\d+','([^']+)'/g;
    let combined = "";
    let m: RegExpExecArray | null;
    while ((m = re.exec(html)) !== null) {
      combined += m[1] || m[2] || "";
    }
    if (!combined) return "";

    const obj = JSON.parse(
      b64Decode(rot13(b64Decode(b64Decode(combined)))),
    ) as { o?: string; data?: string; blog_url?: string };
    const oUrl = b64Decode(obj.o || "").trim();
    if (oUrl.startsWith("http")) return oUrl;
    const data = b64Encode(obj.data || "");
    const blogUrl = (obj.blog_url || "").trim();
    if (blogUrl && data) {
      const reHtml = (await httpGet(`${blogUrl}?re=${data}`)) ?? "";
      const text = parseHtml(reHtml, blogUrl).selectFirst("body")?.text() ?? reHtml.trim();
      if (text.startsWith("http")) return text;
    }
    return "";
  } catch {
    return "";
  }
}

export async function extractAny(
  sourceName: string,
  rawUrl: string,
  referer = "",
  depth = 0,
): Promise<ExtractedVideoLink[]> {
  const url = rawUrl.trim();
  if (!url.startsWith("http") || depth > 3 || isArchiveOrJunk(url)) return [];
  const lower = url.toLowerCase();

  if (isDirectVideoUrl(lower)) {
    const q = parseResolution(url);
    return [
      {
        source: sourceName,
        label: `${sourceName} (${formatQualityLabel(q)})`,
        url: encodeSpaces(url),
        qualityLabel: formatQualityLabel(q),
        resolutionNum: q,
        format: inferFormat(url),
        headers: referer
          ? { Referer: referer, "User-Agent": CHROME_UA }
          : { "User-Agent": CHROME_UA },
        isSeekable: false,
        responseMs: Number.MAX_SAFE_INTEGER,
      },
    ];
  }

  if (lower.includes("hubcloud.") || lower.includes("vcloud.")) {
    return extractHubCloud(sourceName, url);
  }
  if (lower.includes("gdflix.") || lower.includes("gdlink.")) {
    return extractGdFlix(sourceName, url);
  }
  if (lower.includes("fastdlserver.")) {
    const loc = await resolveRedirectLocation(url, referer);
    return loc ? extractAny(sourceName, loc, url, depth + 1) : [];
  }
  if (lower.includes("hubdrive.")) {
    const html = await httpGet(url, referer);
    if (!html) return [];
    const doc = parseHtml(html, url);
    const next = doc
      .selectFirst(
        "a[href*='hubcloud.'], a[href*='gdflix.'], a.btn-success1[href], a:contains(HubCloud)[href], a:contains(Direct)[href]",
      )
      ?.attr("abs:href");
    return next ? extractAny(sourceName, next, url, depth + 1) : [];
  }
  if (lower.includes("hblinks.")) {
    const html = await httpGet(url, referer);
    if (!html) return [];
    const anchors = Array.from(
      new Set(
        parseHtml(html, url)
          .select("div#primary p a[href], div.entry-content a[href]")
          .map((el) => el.attr("abs:href"))
          .filter(Boolean),
      ),
    ).slice(0, 6);
    const chunks = await Promise.all(
      anchors.map((a) => extractAny(sourceName, a, url, depth + 1)),
    );
    return chunks.flat();
  }
  if (lower.includes("nexdrive.") || lower.includes("fastdl.")) {
    return extractFastDlOrNexDrive(sourceName, url, depth);
  }
  if (lower.includes("hdstream4u.") || lower.includes("vidhide")) {
    return extractVidHidePacked(sourceName, url);
  }
  if (lower.includes("streamtape.")) {
    return extractStreamTape(sourceName, url);
  }
  if (lower.includes("gofile.")) {
    return extractGoFile(sourceName, url);
  }
  if (lower.includes("hubcdn.")) {
    return extractHubCdn(sourceName, url);
  }
  if (lower.includes("instadl.")) {
    return extractInstantDlRedirect(sourceName, url, referer);
  }
  if (
    lower.includes("greenmount") ||
    lower.includes("greenmotors") ||
    lower.includes("techyboy") ||
    lower.includes("cryptoinsights") ||
    lower.includes("gadgetweb")
  ) {
    const unmasked = await decodeRedirectLinks(url);
    if (unmasked.startsWith("http") && unmasked !== url) {
      return extractAny(sourceName, unmasked, url, depth + 1);
    }
    return [];
  }

  return [];
}

async function extractHubCdn(
  sourceName: string,
  url: string,
): Promise<ExtractedVideoLink[]> {
  const html = await httpGet(url);
  if (!html) return [];
  const reurl = html.match(/var\s+reurl\s*=\s*["']([^"']+)["']/)?.[1];
  if (reurl && reurl.includes("?r=")) {
    const rPart = reurl.split("?r=")[1]?.split("&")[0] ?? "";
    const decoded = b64Decode(rPart).trim();
    const direct = decoded.includes("link=")
      ? (() => {
          const raw = decoded.split("link=")[1]?.split("&")[0] ?? "";
          try {
            return decodeURIComponent(raw);
          } catch {
            return raw;
          }
        })()
      : decoded;
    if (direct.startsWith("http") && !isArchiveOrJunk(direct)) {
      const q = parseResolution(url);
      return [
        {
          source: sourceName,
          label: `${sourceName} · ${formatQualityLabel(q)} (R2 Direct)`,
          url: encodeSpaces(direct),
          qualityLabel: formatQualityLabel(q),
          resolutionNum: q,
          format: inferFormat(direct),
          headers: { "User-Agent": CHROME_UA },
          isSeekable: false,
          responseMs: Number.MAX_SAFE_INTEGER,
        },
      ];
    }
  }
  const unmasked = await decodeRedirectLinks(url);
  return unmasked.startsWith("http") && unmasked !== url
    ? extractAny(sourceName, unmasked, url, 1)
    : [];
}

async function extractInstantDlRedirect(
  sourceName: string,
  url: string,
  referer = "",
  fileNameHint = "",
): Promise<ExtractedVideoLink[]> {
  const directLoc = await resolveRedirectLocation(url, referer || null);
  const finalUrl =
    directLoc &&
    (directLoc.includes("url=") ||
      isDirectVideoUrl(directLoc.toLowerCase()) ||
      directLoc.includes("googleusercontent.com") ||
      directLoc.includes("r2."))
      ? directLoc
      : (await resolveFinalUrl(url, referer || null)) || directLoc || url;

  let queryUrl = "";
  try {
    queryUrl = new URL(finalUrl).searchParams.get("url") ?? "";
  } catch {}

  let direct = "";
  if (queryUrl.startsWith("http")) direct = queryUrl;
  else if (
    finalUrl !== url &&
    (isDirectVideoUrl(finalUrl.toLowerCase()) ||
      finalUrl.includes("googleusercontent.com") ||
      finalUrl.includes("r2."))
  ) {
    direct = finalUrl;
  } else {
    return [];
  }

  if (isArchiveOrJunk(direct)) return [];
  const q = parseResolution(fileNameHint || direct);
  const fmt = fileNameHint.toLowerCase().includes(".mkv")
    ? "mkv"
    : inferFormat(fileNameHint || direct);
  return [
    {
      source: sourceName,
      label: `${sourceName} · ${formatQualityLabel(q)} (Instant)`,
      url: encodeSpaces(direct),
      qualityLabel: formatQualityLabel(q),
      resolutionNum: q,
      format: fmt,
      headers: { "User-Agent": CHROME_UA },
      isSeekable: true,
      responseMs: Number.MAX_SAFE_INTEGER,
    },
  ];
}

export async function extractHubCloud(
  sourceName: string,
  url: string,
): Promise<ExtractedVideoLink[]> {
  try {
    const origBase = baseOrigin(url);
    const key = url.toLowerCase().includes("vcloud") ? "vcloud" : "hubcloud";
    const latestBase = await getDynamicBaseUrl(key, origBase);
    const altUrl =
      origBase && origBase.toLowerCase() !== latestBase.toLowerCase()
        ? url.replace(origBase, latestBase)
        : url;

    let effectiveTarget = url;
    let step1Html = await httpGet(url);
    if (!step1Html && altUrl !== url) {
      step1Html = await httpGet(altUrl);
      if (step1Html) effectiveTarget = altUrl;
    }
    if (!step1Html) return [];

    const effectiveBase = baseOrigin(effectiveTarget) || latestBase;
    const step1Doc = parseHtml(step1Html, effectiveTarget);

    let step2Url = "";
    if (effectiveTarget.toLowerCase().includes("/video/")) {
      step2Url =
        step1Doc
          .selectFirst("div.vd > center > a, div.vd a[href]")
          ?.attr("href") ?? "";
    } else {
      const scripts = step1Doc
        .select("script")
        .map((s) => s.data() || s.text())
        .join("\n");
      if (effectiveTarget.toLowerCase().includes("vcloud")) {
        const dbl = scripts.match(
          /var\s+url\s*=\s*atob\s*\(\s*atob\s*\(\s*['"]([^'"]+)['"]\s*\)\s*\)/,
        )?.[1];
        const sgl = scripts.match(
          /var\s+url\s*=\s*atob\s*\(\s*['"]([^'"]+)['"]\s*\)/,
        )?.[1];
        const raw = scripts.match(/var\s+url\s*=\s*['"]([^'"]+)['"]/)?.[1];
        step2Url = dbl
          ? b64Decode(b64Decode(dbl))
          : sgl
            ? b64Decode(sgl)
            : (raw ?? "");
      } else {
        step2Url =
          scripts.match(/var\s+url\s*=\s*['"]([^'"]+)['"]/)?.[1] ?? "";
      }
    }

    if (!step2Url) {
      step2Url =
        step1Doc
          .selectFirst("a#download[href], a.btn-primary[href], a[href*='?token=']")
          ?.attr("abs:href") ?? "";
    }
    if (!step2Url) return [];
    if (!step2Url.startsWith("http")) {
      step2Url = `${effectiveBase.replace(/\/+$/, "")}/${step2Url.replace(/^\/+/, "")}`;
    }

    const step2Html = await httpGet(step2Url, effectiveTarget);
    if (!step2Html) return [];
    const step2Doc = parseHtml(step2Html, step2Url);
    const headerTitle = step2Doc
      .select("div.card-header")
      .map((el) => el.text())
      .join(" ")
      .trim();
    const qualityNum = parseResolution(headerTitle || step2Url);
    const qualityLabel = formatQualityLabel(qualityNum);
    const results: ExtractedVideoLink[] = [];

    for (const a of step2Doc.select(
      "h2 a.btn[href], a.btn[href], a#download[href]",
    )) {
      const text = a.text().trim();
      const href = (a.attr("abs:href") || a.attr("href")).trim();
      if (!href.startsWith("http")) continue;
      const tLow = text.toLowerCase();
      const hLow = href.toLowerCase();

      if (
        tLow.includes("fsl") ||
        tLow.includes("mega server") ||
        tLow.includes("download file") ||
        tLow.includes("direct")
      ) {
        if (!isArchiveOrJunk(href)) {
          const refHdr: Record<string, string> =
            hLow.includes("r2.cloudflarestorage.com") || hLow.includes("r2.dev")
              ? { "User-Agent": CHROME_UA }
              : { Referer: step2Url, "User-Agent": CHROME_UA };
          results.push({
            source: sourceName,
            label: `${sourceName} · ${qualityLabel} (${text})`,
            url: encodeSpaces(href),
            qualityLabel,
            resolutionNum: qualityNum,
            format: inferFormat(href || headerTitle),
            headers: refHdr,
            isSeekable: true,
            responseMs: Number.MAX_SAFE_INTEGER,
          });
        }
      } else if (
        hLow.includes("pixeldra") ||
        tLow.includes("pixeldrain") ||
        tLow.includes("pixelserver")
      ) {
        const pxl =
          step2Html.match(/var\s+pxl\s*=\s*["']([^"']+)["']/)?.[1] || href;
        const pBase = baseOrigin(pxl) || "https://pixeldrain.dev";
        const finalPxl =
          pxl.toLowerCase().includes("/api/file/") ||
          pxl.toLowerCase().includes("download")
            ? pxl
            : `${pBase}/api/file/${pxl.split("/").pop()}`;
        results.push({
          source: sourceName,
          label: `${sourceName} · ${qualityLabel} (Pixeldrain)`,
          url: encodeSpaces(finalPxl),
          qualityLabel,
          resolutionNum: qualityNum,
          format: inferFormat(headerTitle),
          headers: { "User-Agent": CHROME_UA },
          isSeekable: true,
          responseMs: Number.MAX_SAFE_INTEGER,
        });
      } else if (
        tLow.includes("10gbps") ||
        hLow.includes("pixel.hubcloud") ||
        hLow.includes("gpdl")
      ) {
        let current = href;
        let ref = step2Url;
        for (let hop = 0; hop < 4; hop++) {
          const nextLoc = await resolveRedirectLocation(current, ref);
          if (!nextLoc) break;
          ref = current;
          current = nextLoc;
          if (
            current.includes("link=") ||
            current.includes("googleusercontent") ||
            current.toLowerCase().includes("r2.")
          ) {
            break;
          }
        }
        const cleanLink = (
          current.includes("link=")
            ? (() => {
                const raw = current.split("link=")[1]?.split("&")[0] ?? "";
                try {
                  return decodeURIComponent(raw);
                } catch {
                  return raw;
                }
              })()
            : current
        ).trim();
        if (
          cleanLink.startsWith("http") &&
          cleanLink !== href &&
          !isArchiveOrJunk(cleanLink)
        ) {
          results.push({
            source: sourceName,
            label: `${sourceName} · ${qualityLabel} (10Gbps Direct)`,
            url: encodeSpaces(cleanLink),
            qualityLabel,
            resolutionNum: qualityNum,
            format: inferFormat(headerTitle || cleanLink),
            headers: { "User-Agent": CHROME_UA },
            isSeekable: true,
            responseMs: Number.MAX_SAFE_INTEGER,
          });
        }
      }
    }

    const dedup = new Map<string, ExtractedVideoLink>();
    for (const r of results) {
      if (!dedup.has(r.url)) dedup.set(r.url, r);
    }
    return [...dedup.values()];
  } catch (err) {
    logBuffer.warn(
      "CSExtractor",
      `HubCloud extract failed: ${err instanceof Error ? err.message : String(err)}`,
    );
    return [];
  }
}

export async function extractGdFlix(
  sourceName: string,
  url: string,
): Promise<ExtractedVideoLink[]> {
  try {
    const origBase = baseOrigin(url);
    const latestBase = await getDynamicBaseUrl("gdflix", origBase);
    const altUrl =
      origBase && origBase.toLowerCase() !== latestBase.toLowerCase()
        ? url.replace(origBase, latestBase)
        : url;

    let targetUrl = url;
    let html = await httpGet(url);
    if (!html && altUrl !== url) {
      html = await httpGet(altUrl);
      if (html) targetUrl = altUrl;
    }
    if (!html) return [];

    const effectiveBase = baseOrigin(targetUrl) || latestBase;
    const doc = parseHtml(html, targetUrl);
    const nameText = doc
      .select("ul > li.list-group-item:contains(Name)")
      .map((el) => el.text())
      .join(" ");
    const fileName = nameText.includes("Name :")
      ? nameText.split("Name :")[1].trim()
      : "";
    const qualityNum = parseResolution(fileName || targetUrl);
    const qualityLabel = formatQualityLabel(qualityNum);
    const results: ExtractedVideoLink[] = [];

    for (const a of doc.select("div.text-center a[href], a.btn[href]")) {
      const text = a.text().trim();
      const href = a.attr("href").trim();
      if (!href) continue;
      const absHref = href.startsWith("http")
        ? href
        : `${effectiveBase.replace(/\/+$/, "")}/${href.replace(/^\/+/, "")}`;
      const tLow = text.toLowerCase();
      const aLow = absHref.toLowerCase();

      if (tLow.includes("cloud download") || tLow.includes("[r2]")) {
        if (absHref.startsWith("http") && !isArchiveOrJunk(absHref)) {
          results.push({
            source: sourceName,
            label: `${sourceName} · ${qualityLabel} (R2 Cloud)`,
            url: encodeSpaces(absHref),
            qualityLabel,
            resolutionNum: qualityNum,
            format: inferFormat(fileName || absHref),
            headers: { "User-Agent": CHROME_UA },
            isSeekable: true,
            responseMs: Number.MAX_SAFE_INTEGER,
          });
        }
      } else if (
        tLow.includes("fsl") ||
        tLow.includes("direct dl") ||
        tLow.includes("direct server")
      ) {
        if (absHref.startsWith("http") && !isArchiveOrJunk(absHref)) {
          results.push({
            source: sourceName,
            label: `${sourceName} · ${qualityLabel} (${text})`,
            url: encodeSpaces(absHref),
            qualityLabel,
            resolutionNum: qualityNum,
            format: inferFormat(fileName || absHref),
            headers: { Referer: targetUrl, "User-Agent": CHROME_UA },
            isSeekable: true,
            responseMs: Number.MAX_SAFE_INTEGER,
          });
        }
      } else if (tLow.includes("instant dl") || aLow.includes("instadl.")) {
        if (absHref.includes("url=")) {
          const raw = absHref.split("url=")[1]?.split("&")[0] ?? "";
          let direct = raw;
          try {
            direct = decodeURIComponent(raw);
          } catch {}
          if (direct.startsWith("http") && !isArchiveOrJunk(direct)) {
            results.push({
              source: sourceName,
              label: `${sourceName} · ${qualityLabel} (Instant)`,
              url: encodeSpaces(direct),
              qualityLabel,
              resolutionNum: qualityNum,
              format: inferFormat(fileName || direct),
              headers: { "User-Agent": CHROME_UA },
              isSeekable: true,
              responseMs: Number.MAX_SAFE_INTEGER,
            });
          }
        } else {
          results.push(
            ...(await extractInstantDlRedirect(
              sourceName,
              absHref,
              targetUrl,
              fileName,
            )),
          );
        }
      } else if (aLow.includes("pixeldra") || tLow.includes("pixeldrain")) {
        const pBase = baseOrigin(absHref) || "https://pixeldrain.dev";
        const finalPxl = absHref.includes("/api/file/")
          ? absHref
          : `${pBase}/api/file/${absHref.split("/").pop()}`;
        results.push({
          source: sourceName,
          label: `${sourceName} · ${qualityLabel} (Pixeldrain)`,
          url: encodeSpaces(finalPxl),
          qualityLabel,
          resolutionNum: qualityNum,
          format: inferFormat(fileName),
          headers: { "User-Agent": CHROME_UA },
          isSeekable: true,
          responseMs: Number.MAX_SAFE_INTEGER,
        });
      } else if (tLow.includes("gofile") || aLow.includes("gofile.")) {
        if (aLow.includes("gofile.")) {
          results.push(
            ...(await extractGoFile(sourceName, absHref, qualityNum, fileName)),
          );
        } else {
          const gHtml = await httpGet(absHref, targetUrl);
          const goLink = gHtml
            ? parseHtml(gHtml, absHref)
                .selectFirst("div.row div.row a[href], a[href*='gofile.']")
                ?.attr("abs:href")
            : null;
          if (goLink) {
            results.push(
              ...(await extractGoFile(sourceName, goLink, qualityNum, fileName)),
            );
          }
        }
      } else if (tLow.includes("gd index") || tLow.includes("fast cloud")) {
        const collectFastBtns = (pageHtml: string, tagLabel: string) => {
          for (const btn of parseHtml(pageHtml, absHref).select(
            "div.card-body a[href], a.btn[href], a[href*='workers.dev'], a[href*='cloudpaglu']",
          )) {
            const link = btn.attr("abs:href") || btn.attr("href");
            const lLow = link.toLowerCase();
            const isRawMkv =
              lLow.includes("cloudpaglu") &&
              (lLow.includes(".mkv") || lLow.includes(".mp4"));
            if (
              link.startsWith("http") &&
              (isRawMkv || !isArchiveOrJunk(link)) &&
              !lLow.includes("about-us") &&
              !lLow.includes("/login")
            ) {
              results.push({
                source: sourceName,
                label: `${sourceName} · ${qualityLabel} (${tagLabel})`,
                url: encodeSpaces(link),
                qualityLabel,
                resolutionNum: qualityNum,
                format: lLow.includes(".mkv")
                  ? "mkv"
                  : inferFormat(fileName || link),
                headers: { "User-Agent": CHROME_UA },
                isSeekable: true,
                responseMs: Number.MAX_SAFE_INTEGER,
              });
            }
          }
        };

        const fcHtml = await httpGet(absHref, targetUrl);
        if (fcHtml) collectFastBtns(fcHtml, "FastCloud");
        for (const t of [1, 2]) {
          const sep = absHref.includes("?") ? "&" : "?";
          const cfHtml = await httpGet(`${absHref}${sep}type=${t}`, targetUrl);
          if (cfHtml) collectFastBtns(cfHtml, `Cloud ${t}`);
        }
      }
    }

    const dedup = new Map<string, ExtractedVideoLink>();
    for (const r of results) if (!dedup.has(r.url)) dedup.set(r.url, r);
    return [...dedup.values()];
  } catch (err) {
    logBuffer.warn(
      "CSExtractor",
      `GDFlix extract failed: ${err instanceof Error ? err.message : String(err)}`,
    );
    return [];
  }
}

export async function extractFastDlOrNexDrive(
  sourceName: string,
  url: string,
  depth = 0,
): Promise<ExtractedVideoLink[]> {
  if (depth < 3 && url.toLowerCase().includes("fastdlserver.")) {
    const loc = await resolveRedirectLocation(url);
    if (loc && loc !== url) {
      return extractAny(sourceName, loc, url, depth + 1);
    }
  }
  const html = await httpGet(url);
  if (!html) return [];
  const out: ExtractedVideoLink[] = [];
  const googleDirect = html.match(
    /(https:\/\/video-downloads\.googleusercontent\.com\/[^\s"'<>]+)/,
  )?.[1];
  if (googleDirect) {
    const q = parseResolution(url);
    out.push({
      source: sourceName,
      label: `${sourceName} · Google CDN`,
      url: encodeSpaces(googleDirect),
      qualityLabel: formatQualityLabel(q),
      resolutionNum: q,
      format: "mkv",
      headers: { "User-Agent": CHROME_UA },
      isSeekable: false,
      responseMs: Number.MAX_SAFE_INTEGER,
    });
  }

  const subLinks = Array.from(
    new Set(
      parseHtml(html, url)
        .select("a[href]")
        .map((a) => a.attr("abs:href"))
        .filter((href) => {
          const l = href.toLowerCase();
          return (
            href !== url &&
            (l.includes("fastdl.") ||
              l.includes("vcloud.") ||
              l.includes("hubcloud.") ||
              l.includes("gdflix."))
          );
        }),
    ),
  ).slice(0, 5);

  if (subLinks.length > 0 && depth < 3) {
    const chunks = await Promise.all(
      subLinks.map((l) => extractAny(sourceName, l, url, depth + 1)),
    );
    out.push(...chunks.flat());
  }

  const dedup = new Map<string, ExtractedVideoLink>();
  for (const r of out) if (!dedup.has(r.url)) dedup.set(r.url, r);
  return [...dedup.values()];
}

export async function extractVidHidePacked(
  sourceName: string,
  url: string,
): Promise<ExtractedVideoLink[]> {
  try {
    const html = await httpGet(url);
    if (!html) return [];
    const unpacked = unpackDeanEdwards(html) ?? html;
    const origin = baseOrigin(url) || url;
    const candidates = new Set<string>();
    const re = /["']((?:https?:\/\/|\/)[^"']+\.m3u8[^"']*)["']/g;
    let m: RegExpExecArray | null;
    while ((m = re.exec(unpacked)) !== null) {
      const raw = m[1].trim();
      const abs = raw.startsWith("http")
        ? raw
        : raw.startsWith("/")
          ? `${origin}${raw}`
          : "";
      if (abs.startsWith("http")) candidates.add(abs);
    }
    return [...candidates].slice(0, 3).map((m3u8Url) => {
      const qNum = parseResolution(m3u8Url) || 1080;
      const qLabel = formatQualityLabel(qNum);
      return {
        source: sourceName,
        label: `${sourceName} · HLS (${qLabel})`,
        url: encodeSpaces(m3u8Url),
        qualityLabel: qLabel,
        resolutionNum: qNum,
        format: "hls",
        headers: { Referer: `${origin}/`, "User-Agent": CHROME_UA },
        isSeekable: true,
        responseMs: Number.MAX_SAFE_INTEGER,
      };
    });
  } catch {
    return [];
  }
}

export async function extractGoFile(
  sourceName: string,
  url: string,
  fallbackQuality = 1080,
  fileNameHint = "",
): Promise<ExtractedVideoLink[]> {
  try {
    const contentId = url.match(/\/d\/([a-zA-Z0-9_-]+)/)?.[1];
    if (!contentId) return [];
    const acctResp = await fetch("https://api.gofile.io/accounts", {
      method: "POST",
      headers: { "User-Agent": CHROME_UA },
      signal: AbortSignal.timeout(8000),
    });
    if (!acctResp.ok) return [];
    const acctJson = (await acctResp.json()) as {
      data?: { token?: string };
    };
    const token = acctJson.data?.token;
    if (!token) return [];

    const contentResp = await fetch(
      `https://api.gofile.io/contents/${encodeURIComponent(contentId)}?wt=4fd6sg89d7s6`,
      {
        headers: {
          Authorization: `Bearer ${token}`,
          "User-Agent": CHROME_UA,
        },
        signal: AbortSignal.timeout(8000),
      },
    );
    if (!contentResp.ok) return [];
    const contentJson = (await contentResp.json()) as {
      data?: { children?: Record<string, { link?: string; name?: string }> };
    };
    const children = contentJson.data?.children;
    if (!children) return [];

    const out: ExtractedVideoLink[] = [];
    for (const obj of Object.values(children)) {
      const directLink = (obj?.link || "").trim();
      const name = obj?.name || fileNameHint;
      if (directLink.startsWith("http") && !isArchiveOrJunk(directLink)) {
        const q = parseResolution(name) || fallbackQuality;
        const qLabel = formatQualityLabel(q);
        out.push({
          source: sourceName,
          label: `${sourceName} · ${qLabel} (GoFile)`,
          url: encodeSpaces(directLink),
          qualityLabel: qLabel,
          resolutionNum: q,
          format: inferFormat(name || directLink),
          headers: {
            "User-Agent": CHROME_UA,
            Cookie: `accountToken=${token}`,
          },
          isSeekable: true,
          responseMs: Number.MAX_SAFE_INTEGER,
        });
      }
    }
    return out;
  } catch {
    return [];
  }
}

export async function extractStreamTape(
  sourceName: string,
  url: string,
): Promise<ExtractedVideoLink[]> {
  try {
    const html = await httpGet(url);
    if (!html) return [];
    const m = html.match(
      /getElementById\(['"](?:robotlink|norobotlink)['"]\)\.innerHTML\s*=\s*['"]([^'"]+)['"]\s*\+\s*\(['"]([^'"]+)['"]\)(?:\.substring\((\d+)\))?/,
    );
    let rawLink = "";
    if (m) {
      const p1 = m[1];
      const p2 = m[2];
      const sub = m[3] ? Number.parseInt(m[3], 10) : 0;
      const tail = sub >= 0 && sub < p2.length ? p2.slice(sub) : p2;
      const combined = `${p1}${tail}`;
      rawLink = combined.startsWith("//")
        ? `https:${combined}`
        : combined.startsWith("http")
          ? combined
          : `https://${combined}`;
    } else {
      const fallbackMatch = html.match(
        /['"](\/\/streamtape\.[^'"]+\/get_video\?[^'"]+)['"]/,
      )?.[1];
      if (fallbackMatch) rawLink = `https:${fallbackMatch}`;
    }
    if (!rawLink) return [];

    const finalDirect =
      (await resolveRedirectLocation(rawLink, url)) || rawLink;
    if (isArchiveOrJunk(finalDirect)) return [];
    const q = parseResolution(url);
    const qLabel = formatQualityLabel(q);
    return [
      {
        source: sourceName,
        label: `${sourceName} · ${qLabel} (StreamTape)`,
        url: encodeSpaces(finalDirect),
        qualityLabel: qLabel,
        resolutionNum: q,
        format: "mp4",
        headers: { Referer: url, "User-Agent": CHROME_UA },
        isSeekable: true,
        responseMs: Number.MAX_SAFE_INTEGER,
      },
    ];
  } catch {
    return [];
  }
}

export async function filterPlayable(
  links: ExtractedVideoLink[],
): Promise<ExtractedVideoLink[]> {
  if (links.length === 0) return [];

  const probeOnce = async (
    link: ExtractedVideoLink,
    useCustomHeaders: boolean,
  ): Promise<ExtractedVideoLink | null> => {
    const t0 = Date.now();
    const safeTarget = await ensurePublicHttpUrl(link.url);
    if (!safeTarget) return null;
    try {
      const headers: Record<string, string> = {
        "User-Agent": CHROME_UA,
        Range: "bytes=0-63",
      };
      if (useCustomHeaders) {
        for (const [k, v] of Object.entries(link.headers)) {
          if (k.toLowerCase() !== "user-agent") headers[k] = v;
        }
      }

      const resp = await fetch(safeTarget, {
        headers,
        signal: AbortSignal.timeout(3000),
      });
      if (resp.status !== 200 && resp.status !== 206) {
        try {
          await resp.body?.cancel();
        } catch {}
        return null;
      }

      const ct = (resp.headers.get("content-type") ?? "").toLowerCase();
      const isM3u =
        link.format === "hls" || link.url.toLowerCase().includes(".m3u8");
      if (
        ct.includes("text/html") ||
        ct.includes("application/json") ||
        ct.includes("javascript") ||
        ct.includes("application/zip") ||
        ct.includes("x-zip") ||
        (!isM3u && ct.startsWith("text/"))
      ) {
        try {
          await resp.body?.cancel();
        } catch {}
        return null;
      }

      const reader = resp.body?.getReader();
      if (reader) {
        const chunk = await reader.read();
        try {
          await reader.cancel();
        } catch {}
        const bytes = chunk.value;
        if (bytes && bytes.length >= 2 && bytes[0] === 0x50 && bytes[1] === 0x4b) {
          return null;
        }
        if (bytes && bytes.length >= 1) {
          const head = Buffer.from(bytes.subarray(0, 16))
            .toString("utf8")
            .trimStart();
          if (head.startsWith("<") || head.startsWith("{")) return null;
          if (isM3u && !head.startsWith("#EXT")) return null;
        }
      }

      const seekable =
        isM3u ||
        resp.status === 206 ||
        (resp.headers.get("accept-ranges") ?? "").toLowerCase() === "bytes";
      const elapsed = Math.max(1, Date.now() - t0);
      const finalHeaders = useCustomHeaders
        ? link.headers
        : { "User-Agent": CHROME_UA };
      return {
        ...link,
        headers: finalHeaders,
        isSeekable: seekable,
        responseMs: elapsed,
      };
    } catch {
      return null;
    }
  };

  const results = await Promise.all(
    links.slice(0, 8).map(async (link) => {
      const hasCustom = Object.keys(link.headers).some(
        (k) => k.toLowerCase() !== "user-agent",
      );
      const first = await probeOnce(link, true);
      if (first) return first;
      if (hasCustom) return probeOnce(link, false);
      return null;
    }),
  );

  return results.filter((x): x is ExtractedVideoLink => x !== null);
}

const KNOWN_EMBED_HOST_PATTERNS = [
  "hubcloud.",
  "vcloud.",
  "gdflix.",
  "gdlink.",
  "fastdlserver.",
  "hubdrive.",
  "hblinks.",
  "nexdrive.",
  "fastdl.",
  "hdstream4u.",
  "vidhide",
  "streamtape.",
  "gofile.",
  "hubcdn.",
  "instadl.",
  "greenmount",
  "greenmotors",
  "techyboy",
  "cryptoinsights",
  "gadgetweb",
  "filepress.",
  "filelions.",
  "streamwish.",
  "dood",
  "mixdrop.",
  "voe.",
  "fembed.",
  "uqload.",
  "mp4upload.",
];

export function isKnownEmbedHost(url: string): boolean {
  try {
    const host = new URL(url).hostname.toLowerCase();
    return KNOWN_EMBED_HOST_PATTERNS.some((pattern) => host.includes(pattern));
  } catch {
    const lower = url.toLowerCase();
    return KNOWN_EMBED_HOST_PATTERNS.some((pattern) => lower.includes(pattern));
  }
}

export function extractDirectStreamsFromHtmlText(
  html: string,
  pageUrl: string,
  sourceName = "CS3",
  referer?: string | null,
): ExtractedVideoLink[] {
  if (!html) return [];

  const normalized = html
    .replace(/\\\//g, "/")
    .replace(/\\u0026/gi, "&")
    .replace(/\\u002f/gi, "/")
    .replace(/\\u003d/gi, "=")
    .replace(/&amp;/gi, "&");

  let refHeader = referer || pageUrl;
  try {
    refHeader = `${new URL(referer || pageUrl).origin}/`;
  } catch {}

  const candidates = new Map<string, { url: string; format: string; isAv1: boolean; resNum: number }>();

  const considerCandidate = (rawUrl: string, hintFormat?: string) => {
    const clean = rawUrl.trim().replace(/[),.;'"]+$/, "");
    if (!clean.startsWith("http://") && !clean.startsWith("https://")) return;
    if (clean.includes("{") || clean.includes("}")) return;
    const lower = clean.toLowerCase();
    const noQuery = lower.split("?")[0];
    if (
      /^https?:\/\/thumb[^/]*\./i.test(lower) ||
      /\.t\.(?:mp4|webm|m4v)$/i.test(noQuery) ||
      /\/(?:previews?|thumbs?|thumbnails?|sprites?|trailers?)\//i.test(lower) ||
      /_(?:preview|thumb|teaser|sprite)\.(?:mp4|webm|m4v)/i.test(lower)
    ) {
      return;
    }

    const fmt =
      hintFormat ??
      (noQuery.endsWith(".m3u8")
        ? "hls"
        : noQuery.endsWith(".webm")
          ? "webm"
          : "mp4");
    if (fmt !== "hls" && (lower.includes("_tpl_") || lower.includes("tpl_"))) {
      return;
    }

    const resNum = parseResolution(clean);
    const isAv1 = /\.av1\.|[._-]av1[._-]/i.test(noQuery);
    if (!candidates.has(clean)) {
      candidates.set(clean, { url: clean, format: fmt, isAv1, resNum });
    }
  };

  for (const m of normalized.matchAll(/https?:\/\/[^\s"'<>\\`]+\.(?:mp4|webm|m4v)(?:\?[^\s"'<>\\`]*)?/gi)) {
    considerCandidate(m[0]);
  }
  for (const m of normalized.matchAll(/https?:\/\/[^\s"'<>\\`]+\.m3u8(?:\?[^\s"'<>\\`]*)?/gi)) {
    considerCandidate(m[0], "hls");
  }
  for (const m of normalized.matchAll(/<(?:video|source)[^>]+src=["'](https?:\/\/[^"']+)["']/gi)) {
    const u = m[1];
    const fmt = u.toLowerCase().includes(".m3u8") ? "hls" : u.toLowerCase().includes(".webm") ? "webm" : "mp4";
    considerCandidate(u, fmt);
  }

  const ordered = [...candidates.values()].sort((a, b) => {
    // Prefer progressive H.264 MP4 before AV1 HLS so Electron Chromium plays reliably everywhere.
    const score = (x: typeof a) =>
      (x.isAv1 ? 0 : 10_000) +
      (x.format === "mp4" ? 2_000 : x.format === "hls" ? 1_000 : 500) +
      (x.resNum || 480);
    return score(b) - score(a);
  });

  return ordered.map((item) => {
    const qualityLabel =
      item.resNum > 0
        ? formatQualityLabel(item.resNum)
        : item.format === "hls"
          ? "Auto (HLS)"
          : "Auto";
    return {
      source: sourceName,
      label: `${sourceName} (${qualityLabel})`,
      url: item.url,
      qualityLabel,
      resolutionNum: item.resNum || (item.format === "hls" ? 720 : 480),
      format: item.format,
      headers: { Referer: refHeader },
      isSeekable: true,
      responseMs: 0,
    };
  });
}

export async function extractDirectStreamsFromPageHtml(
  pageUrl: string,
  sourceName = "CS3",
  referer?: string | null,
): Promise<ExtractedVideoLink[]> {
  const html = await httpGet(pageUrl, referer ?? pageUrl, {}, null, 10_000, 1);
  if (!html) return [];
  const candidates = extractDirectStreamsFromHtmlText(html, pageUrl, sourceName, referer);
  if (candidates.length === 0) return [];
  return filterPlayable(candidates);
}
