import {
  extractAny,
  filterPlayable,
  getDynamicBaseUrl,
  httpGet,
  b64Decode,
} from "./cloudstream-extractor";
import { parseHtml } from "./html-dom";
import { logBuffer } from "./log-buffer";
import { fetchOpenSubtitlesByTmdb, resolveImdbId } from "./tmdb-subs";
import type {
  ExtractedVideoLink,
  HelperStream,
  HelperStreamResult,
} from "./types";

function withTimeout<T>(promise: Promise<T>, ms: number, fallback: T): Promise<T> {
  return Promise.race([
    promise,
    new Promise<T>((resolve) => setTimeout(() => resolve(fallback), ms)),
  ]);
}

function normalizeTitleForMatch(raw: string): string {
  return raw
    .replace(/^\s*download\s+/i, "")
    .replace(/\[[^\]]*\]|\([^)]*\)/g, " ")
    .toLowerCase()
    .replace(/&/g, " and ")
    .replace(/[^a-z0-9]+/g, " ")
    .trim();
}

function cleanSearchTitle(raw?: string | null): string {
  const t = (raw ?? "").trim();
  if (!t) return "";
  return t
    .replace(/\s*\(\d{4}\)\s*$/i, "")
    .replace(/\s*(?:final\s+season|season\s+\d+|part\s+\d+|cour\s+\d+)\s*$/i, "")
    .replace(/\s*[-–:]\s*arise\s+from\s+the\s+shadow\s*-?$/i, "")
    .trim();
}

const MATCH_STOP_WORDS = new Set(["the", "a", "an", "of", "and", "in", "on", "to", "for"]);

function titlesLooselyMatch(
  candidateTitle: string,
  queryTitle?: string | null,
): boolean {
  const qNorm = normalizeTitleForMatch(queryTitle ?? "");
  if (qNorm.length < 2) return false;
  const cNorm = normalizeTitleForMatch(candidateTitle);
  if (!cNorm) return false;
  if (
    cNorm === qNorm ||
    cNorm.startsWith(`${qNorm} `) ||
    qNorm.startsWith(`${cNorm} `)
  ) {
    return true;
  }
  const tokenize = (s: string): string[] => {
    const raw = s.split(" ").filter((x) => x.length > 1);
    const core = raw.filter((x) => !MATCH_STOP_WORDS.has(x));
    return core.length > 0 ? core : raw;
  };
  const qTokens = new Set(tokenize(qNorm));
  const cTokensList = tokenize(cNorm);
  const cTokens = new Set(cTokensList);
  if (qTokens.size === 0 || cTokens.size === 0) return cNorm.includes(qNorm);
  let hits = 0;
  for (const tok of qTokens) {
    if (
      cTokens.has(tok) ||
      (tok.length >= 4 && (cTokens.has(`${tok}s`) || cTokens.has(`${tok}es`))) ||
      (tok.length >= 5 && tok.endsWith("s") && cTokens.has(tok.slice(0, -1)))
    ) {
      hits++;
    }
  }
  return hits / qTokens.size >= (qTokens.size <= 1 ? 1 : 0.75);
}

function isSupportedHost(url: string): boolean {
  const l = url.toLowerCase();
  return (
    l.includes("hubcloud.") ||
    l.includes("vcloud.") ||
    l.includes("hubdrive.") ||
    l.includes("hblinks.") ||
    l.includes("gdflix.") ||
    l.includes("gdlink.") ||
    l.includes("fastdlserver.") ||
    l.includes("nexdrive.") ||
    l.includes("fastdl.") ||
    l.includes("hdstream4u.") ||
    l.includes("vidhide") ||
    l.includes("streamtape.") ||
    l.includes("greenmount") ||
    l.includes("greenmotors") ||
    l.includes("gadgetweb") ||
    l.includes("hubcdn.") ||
    l.includes("techyboy") ||
    l.includes("cryptoinsights")
  );
}

function formatPriority(format: string): number {
  switch (format.toLowerCase()) {
    case "hls":
      return 0;
    case "mp4":
      return 1;
    case "mkv":
      return 2;
    default:
      return 3;
  }
}

function mirrorShortTag(link: ExtractedVideoLink): string {
  const u = link.url.toLowerCase();
  const l = link.label.toLowerCase();
  if (link.format === "hls") return "HLS";
  if (u.includes("r2.dev") || u.includes("r2.cloudflarestorage.com")) return "R2";
  if (u.includes("pixeldrain") || l.includes("pixeldrain")) return "Pixeldrain";
  if (l.includes("fsl")) return "FSL";
  if (l.includes("10gbps")) return "10Gbps";
  if (l.includes("instant")) return "Instant";
  if (u.includes("googleusercontent") || l.includes("google cdn")) return "Google";
  if (u.includes("workers.dev")) return "CF";
  return "Direct";
}

function hostPriority(link: ExtractedVideoLink): number {
  const u = link.url.toLowerCase();
  const l = link.label.toLowerCase();
  if (link.format === "hls") return 0;
  if (u.includes("r2.dev") || u.includes("r2.cloudflarestorage.com")) return 1;
  if (u.includes("pixeldrain") || l.includes("pixeldrain")) return 2;
  if (l.includes("fsl") || l.includes("direct")) return 3;
  if (u.includes("googleusercontent") || l.includes("google cdn")) return 4;
  if (l.includes("10gbps")) return 4;
  return 5;
}

async function resolveHdHub4u(
  imdbId: string,
  type: string,
  season: number,
  episode: number,
  title?: string | null,
): Promise<ExtractedVideoLink[]> {
  const base = await getDynamicBaseUrl("hdhub4u", "https://new17.hdhub4u.cl");
  const targetSeasonRegex = new RegExp(
    `(?:Season\\s*0*|S0*|-season-0*)${season}\\b`,
    "i",
  );
  const cleanTitle = cleanSearchTitle(title);
  const cleanTitleToken = cleanTitle.length >= 3 ? cleanTitle : null;

  const searchPingora = async (
    query: string,
    requireTitleMatch: boolean,
  ): Promise<string[]> => {
    const queryBy = requireTitleMatch
      ? "post_title"
      : "post_title%2Ccategory%2Cstars%2Cdirector%2Cimdb_id";
    const searchUrl = `https://search.pingora.fyi/collections/post/documents/search?q=${encodeURIComponent(
      query,
    )}&query_by=${queryBy}&query_by_weights=4%2C2%2C2%2C2%2C4&sort_by=sort_by_date%3Adesc&limit=30&highlight_fields=none&use_cache=true&page=1`;
    const jsonStr = await httpGet(
      searchUrl,
      `${base}/`,
      { Accept: "application/json" },
      base,
      7000,
      1,
    );
    if (!jsonStr) return [];
    let hits: Array<{ document?: Record<string, unknown> }> = [];
    try {
      hits = (JSON.parse(jsonStr) as { hits?: typeof hits }).hits ?? [];
    } catch {
      return [];
    }

    const seasonMatched: Array<[number, string]> = [];
    const others: Array<[number, string]> = [];

    for (const hit of hits) {
      const docObj = hit?.document;
      if (!docObj) continue;
      const postTitle = String(docObj.post_title || "");
      const hitImdb = String(docObj.imdb_id || "").trim();
      if (!requireTitleMatch) {
        if (hitImdb && hitImdb.toLowerCase() !== imdbId.toLowerCase()) continue;
      } else {
        if (
          hitImdb &&
          hitImdb.toLowerCase() !== imdbId.toLowerCase() &&
          !titlesLooselyMatch(postTitle, cleanTitle)
        ) {
          continue;
        }
        if (!titlesLooselyMatch(postTitle, cleanTitle)) continue;
      }

      const rawPerm = String(docObj.permalink || "");
      if (!rawPerm) continue;
      let path = rawPerm.replace(/^\/+/, "");
      try {
        path = new URL(rawPerm, base).pathname.replace(/^\/+/, "");
      } catch {}
      const rewritten = `${base}/${path}`;
      const titleScore =
        cleanTitleToken &&
        postTitle.toLowerCase().includes(cleanTitleToken.toLowerCase())
          ? 1
          : 0;
      if (
        type === "tv" &&
        (targetSeasonRegex.test(postTitle) || targetSeasonRegex.test(rawPerm))
      ) {
        if (!seasonMatched.some((x) => x[1] === rewritten)) {
          seasonMatched.push([titleScore, rewritten]);
        }
      } else if (!others.some((x) => x[1] === rewritten)) {
        others.push([titleScore, rewritten]);
      }
    }

    const pool =
      type === "tv" && seasonMatched.length > 0
        ? seasonMatched
        : [...seasonMatched, ...others];
    return pool.sort((a, b) => b[0] - a[0]).map((x) => x[1]);
  };

  const epRegex = new RegExp(`\\b(?:EPiSODE|EP|E)[-_\\s.:]*0*${episode}\\b`, "i");
  const anyEpRegex = /\b(?:EPiSODE|EP|E)[-_ \s.:]*\d+\b/i;

  const collectLinks = async (
    permalinks: string[],
    requireTitleCheck: boolean,
  ): Promise<string[]> => {
    const pages = await Promise.all(
      permalinks.slice(0, 4).map(async (postUrl) => ({
        postUrl,
        html: await httpGet(postUrl, `${base}/`, {}, null, 7000, 1),
      })),
    );
    const hrefs: string[] = [];
    for (const { postUrl, html } of pages) {
      if (!html) continue;
      const doc = parseHtml(html, postUrl);
      const pageTitle =
        `${doc.selectFirst("h1.page-title, h2.kno-ecr-pt")?.text() ?? ""} ${doc.title()}`;
      if (requireTitleCheck && !titlesLooselyMatch(pageTitle, cleanTitle)) {
        continue;
      }

      if (type === "movie") {
        for (const a of doc.select(
          "main.page-body a[href], .kp-header a[href], .kp-hc a[href], section.left-wrapper a[href], div.mod a[data-wpel-link=external][href], .entry-content a[href]",
        )) {
          const href = a.attr("abs:href");
          if (isSupportedHost(href) && !hrefs.includes(href)) hrefs.push(href);
        }
      } else {
        const hasSeason =
          targetSeasonRegex.test(pageTitle) ||
          /S0*1\s*[-–to]+\s*S0*(\d+)/i.test(pageTitle) ||
          !/\b(?:Season\s*\d+|S\d{1,2})\b/i.test(pageTitle);
        if (!hasSeason) continue;
        const nodes = doc
          .select("h3, h4, h5, p")
          .filter((el) => epRegex.test(el.text()));
        for (const node of nodes.slice(0, 6)) {
          for (const a of node.select("a[href]")) {
            const href = a.attr("abs:href");
            if (isSupportedHost(href) && !hrefs.includes(href)) hrefs.push(href);
          }
          let sib = node.nextElementSibling();
          let steps = 0;
          while (sib && steps < 8) {
            const txt = sib.text();
            if (
              sib.tagName === "hr" ||
              (anyEpRegex.test(txt) && !epRegex.test(txt))
            ) {
              break;
            }
            for (const a of sib.select("a[href]")) {
              const href = a.attr("abs:href");
              if (isSupportedHost(href) && !hrefs.includes(href)) {
                hrefs.push(href);
              }
            }
            sib = sib.nextElementSibling();
            steps++;
          }
        }
      }
      if (hrefs.length >= 10) break;
    }
    return hrefs;
  };

  const imdbPerms = await searchPingora(imdbId, false);
  let candidateHrefs =
    imdbPerms.length > 0 ? await collectLinks(imdbPerms, false) : [];
  if (candidateHrefs.length === 0 && cleanTitle.length >= 2) {
    const titlePerms = await searchPingora(cleanTitle, true);
    if (titlePerms.length > 0) {
      candidateHrefs = await collectLinks(titlePerms, true);
    }
  }

  const priorityOf = (href: string): number => {
    const l = href.toLowerCase();
    if (l.includes("hdstream4u.") || l.includes("vidhide")) return 0;
    if (l.includes("hubcdn.")) return 1;
    if (l.includes("hubdrive.") || l.includes("hubcloud.")) return 2;
    if (l.includes("hblinks.")) return 3;
    return 4;
  };

  const prioritized = Array.from(new Set(candidateHrefs))
    .sort((a, b) => priorityOf(a) - priorityOf(b))
    .slice(0, 10);

  const chunks = await Promise.all(
    prioritized.map((link) =>
      withTimeout(extractAny("HDHub4u", link, base), 20000, []),
    ),
  );
  return chunks.flat();
}

async function resolveMoviesDrive(
  imdbId: string,
  type: string,
  season: number,
  episode: number,
  title?: string | null,
): Promise<ExtractedVideoLink[]> {
  const base = await getDynamicBaseUrl(
    "moviesdrive",
    "https://new5.moviesdrive.cyou",
  );
  const cleanTitle = cleanSearchTitle(title);
  const titleClean = (title ?? "").trim();

  const search = async (
    query: string,
    requireTitleMatch: boolean,
  ): Promise<string[]> => {
    const raw = await httpGet(
      `${base}/search.php?q=${encodeURIComponent(query)}`,
      `${base}/`,
      {},
      null,
      6500,
      1,
    );
    if (!raw) return [];
    let hits: Array<{ document?: Record<string, unknown> }> = [];
    try {
      hits = (JSON.parse(raw) as { hits?: typeof hits }).hits ?? [];
    } catch {
      return [];
    }

    const scored: Array<[number, string]> = [];
    for (const hit of hits) {
      const docObj = hit?.document;
      if (!docObj) continue;
      const docImdb = String(docObj.imdb_id || "").trim();
      const postTitle = String(docObj.post_title || "");
      if (!requireTitleMatch) {
        if (docImdb.toLowerCase() !== imdbId.toLowerCase()) continue;
      } else {
        if (
          docImdb &&
          docImdb.toLowerCase() !== imdbId.toLowerCase() &&
          !titlesLooselyMatch(postTitle, cleanTitle)
        ) {
          continue;
        }
        if (!titlesLooselyMatch(postTitle, cleanTitle)) continue;
      }

      const perm = String(docObj.permalink || "");
      if (!perm) continue;
      const full = perm.startsWith("http")
        ? perm
        : `${base}/${perm.replace(/^\/+/, "")}`;
      let score = 0;
      if (
        titleClean &&
        postTitle.toLowerCase().includes(titleClean.toLowerCase())
      ) {
        score += 10;
      }
      if (
        cleanTitle &&
        postTitle.toLowerCase().includes(cleanTitle.toLowerCase())
      ) {
        score += 8;
      }
      if (
        type === "tv" &&
        new RegExp(`(?:Season\\s*0*${season}|S0*${season})\\b`, "i").test(
          postTitle,
        )
      ) {
        score += 6;
      }
      if (!scored.some((x) => x[1] === full)) scored.push([score, full]);
    }
    return scored.sort((a, b) => b[0] - a[0]).map((x) => x[1]);
  };

  const extractMdriveHostLinks = async (
    pageUrl: string,
    referer: string,
  ): Promise<string[]> => {
    const html = await httpGet(pageUrl, referer, {}, null, 6500, 1);
    if (!html) return [];
    return Array.from(
      new Set(
        parseHtml(html, pageUrl)
          .select("a[href]")
          .map((a) => a.attr("abs:href"))
          .filter((href) => {
            const l = href.toLowerCase();
            return (
              l.includes("hubcloud.") ||
              l.includes("gdflix.") ||
              l.includes("gdlink.")
            );
          }),
      ),
    );
  };

  const collect = async (
    posts: string[],
    requireTitleCheck: boolean,
  ): Promise<string[]> => {
    const postPages = await Promise.all(
      posts.slice(0, 3).map(async (postUrl) => ({
        postUrl,
        html: await httpGet(postUrl, `${base}/`, {}, null, 6500, 1),
      })),
    );
    const links: string[] = [];
    for (const { postUrl, html } of postPages) {
      if (!html) continue;
      const doc = parseHtml(html, postUrl);
      const pageTitle =
        `${doc.selectFirst("h1, h2")?.text() ?? ""} ${doc.title()}`;
      if (requireTitleCheck && !titlesLooselyMatch(pageTitle, cleanTitle)) {
        continue;
      }
      if (type === "movie") {
        const pages = Array.from(
          new Set(
            doc
              .select("h5 > a[href]")
              .map((a) => a.attr("abs:href"))
              .filter(Boolean),
          ),
        ).slice(0, 4);
        const found = await Promise.all(
          pages.map((p) => extractMdriveHostLinks(p, postUrl)),
        );
        links.push(...found.flat());
      } else {
        const sPad = String(season).padStart(2, "0");
        const ePad = String(episode).padStart(2, "0");
        const sRegex = new RegExp(`(?:Season\\s*0*${season}|S${sPad})\\b`, "i");
        const eRegex = new RegExp(
          `\\bEp(?:isode)?\\s*(?:0*${episode}|${ePad})\\b`,
          "i",
        );
        const anyEpRegex = /\bEp(?:isode)?\s*\d+\b/i;

        const collectEpisodeFromDoc = (targetDoc: ReturnType<typeof parseHtml>) => {
          const epHeaders = targetDoc
            .select("h5, h4, h3")
            .filter((el) => eRegex.test(el.text()));
          for (const epHeader of epHeaders.slice(0, 4)) {
            for (const a of epHeader.select("a[href]")) {
              const href = a.attr("abs:href");
              if (isSupportedHost(href) && !links.includes(href)) {
                links.push(href);
              }
            }
            let sib = epHeader.nextElementSibling();
            let count = 0;
            while (sib && count < 6) {
              const sibText = sib.text();
              if (
                anyEpRegex.test(sibText) ||
                /\bSeason\s*\d+\b/i.test(sibText)
              ) {
                break;
              }
              for (const a of sib.select("a[href]")) {
                const href = a.attr("abs:href");
                if (isSupportedHost(href) && !links.includes(href)) {
                  links.push(href);
                }
              }
              sib = sib.nextElementSibling();
              count++;
            }
          }
        };

        const allSeasonEntries = doc
          .select("h5, h4")
          .filter((el) => sRegex.test(el.text()));
        const nonZipEntries = allSeasonEntries.filter(
          (el) =>
            !/\bzip\b|\.zip\b|pack\b/i.test(el.text()) &&
            !/\bzip\b|\.zip\b|pack\b/i.test(el.nextElementSibling()?.text() ?? ""),
        );
        const seasonEntries = (nonZipEntries.length > 0 ? nonZipEntries : allSeasonEntries).slice(0, 4);

        const seasonPages = await Promise.all(
          seasonEntries.map(async (entry) => {
            let seasonPageUrl =
              entry.selectFirst("a[href]")?.attr("abs:href") ||
              entry.nextElementSibling()?.selectFirst("a[href]")?.attr("abs:href") ||
              "";
            if (!seasonPageUrl || /\.(zip|rar|7z)(?:\?|$)/i.test(seasonPageUrl)) {
              return { seasonPageUrl: "", sHtml: null as string | null };
            }
            if (isSupportedHost(seasonPageUrl)) {
              return { seasonPageUrl, sHtml: "__DIRECT_HOST__" };
            }
            if (seasonPageUrl.toLowerCase().includes("hubcloud.ist")) {
              const latestHc = await getDynamicBaseUrl(
                "hubcloud",
                "https://hubcloud.mov",
              );
              seasonPageUrl = seasonPageUrl.replace(
                /^https?:\/\/[^/]+/i,
                latestHc,
              );
            }
            const sHtml = await httpGet(seasonPageUrl, postUrl, {}, null, 6500, 1);
            return { seasonPageUrl, sHtml };
          }),
        );

        for (const { seasonPageUrl, sHtml } of seasonPages) {
          if (!sHtml || !seasonPageUrl) continue;
          if (sHtml === "__DIRECT_HOST__") {
            if (!links.includes(seasonPageUrl)) links.push(seasonPageUrl);
            continue;
          }
          collectEpisodeFromDoc(parseHtml(sHtml, seasonPageUrl));
        }

        if (links.length === 0) {
          collectEpisodeFromDoc(doc);
        }
      }
      if (links.length >= 8) break;
    }
    return links;
  };

  const posts = await search(imdbId, false);
  let hosts = posts.length > 0 ? await collect(posts, false) : [];
  if (hosts.length === 0 && cleanTitle.length >= 2) {
    const titlePosts = await search(cleanTitle, true);
    if (titlePosts.length > 0) hosts = await collect(titlePosts, true);
  }

  const chunks = await Promise.all(
    Array.from(new Set(hosts))
      .slice(0, 8)
      .map((link) =>
        withTimeout(extractAny("MoviesDrive", link, base), 20000, []),
      ),
  );
  return chunks.flat();
}

async function resolveBollyflix(
  imdbId: string,
  type: string,
  season: number,
  episode: number,
  title?: string | null,
): Promise<ExtractedVideoLink[]> {
  const base = await getDynamicBaseUrl(
    "bollyflix",
    "https://new1.bollyflix.tours",
  );
  const cleanTitle = cleanSearchTitle(title);
  const resRegex =
    type === "movie"
      ? /.*(480p|720p|1080p|2160p).*/i
      : new RegExp(
          `(?:.*(?:Season\\s*0*${season}|S0*${season})\\b.*(?:480p|720p|1080p|2160p).*|.*(?:480p|720p|1080p|2160p).*(?:Season\\s*0*${season}|S0*${season})\\b.*)`,
          "i",
        );
  const epRegex = new RegExp(`\\b(?:Episode|Ep|E)\\s*:?-?\\s*0*${episode}\\b`, "i");

  const search = async (
    query: string,
    requireTitleMatch: boolean,
  ): Promise<string[]> => {
    const enc = encodeURIComponent(query);
    const parseSearchHtml = async (url: string): Promise<string[]> => {
      const html = await withTimeout(httpGet(url, `${base}/`), 12000, null);
      if (!html) return [];
      const doc = parseHtml(html, base);
      return Array.from(
        new Set(
          doc
            .select(
              "div > article > a[href], article h2 a[href], article h3 a[href], article a.post-image[href]",
            )
            .filter((el) => {
              if (!requireTitleMatch) return true;
              const combined =
                [el.text(), el.attr("title"), el.closest("article")?.text() ?? ""]
                  .find((s) => s.trim().length > 0) ?? "";
              return titlesLooselyMatch(combined, cleanTitle);
            })
            .map((el) => el.attr("abs:href"))
            .filter(
              (href) =>
                href.startsWith("http") &&
                !href.includes("/page/") &&
                !href.includes("/category/"),
            ),
        ),
      );
    };

    let candidates = await parseSearchHtml(`${base}/?s=${enc}`);
    if (candidates.length === 0) {
      candidates = await parseSearchHtml(`${base}/search/${enc}/`);
    }
    if (candidates.length === 0) {
      const wpRaw = await withTimeout(
        httpGet(
          `${base}/wp-json/wp/v2/posts?search=${enc}&per_page=8&_fields=link,title`,
          `${base}/`,
        ),
        9000,
        null,
      );
      if (wpRaw && wpRaw.trimStart().startsWith("[")) {
        try {
          const arr = JSON.parse(wpRaw) as Array<{
            link?: string;
            title?: { rendered?: string };
          }>;
          const list = arr
            .filter((obj) => {
              const link = obj.link || "";
              const rendered = obj.title?.rendered || "";
              return (
                link.startsWith("http") &&
                (!requireTitleMatch || titlesLooselyMatch(rendered, cleanTitle))
              );
            })
            .map((obj) => obj.link!);
          candidates = Array.from(new Set(list));
        } catch {}
      }
    }

    const sorted = candidates
      .sort((a, b) => {
        const score = (u: string) => {
          const l = u.toLowerCase();
          let s = 0;
          if (l.includes("dual") || l.includes("hindi")) s += 2;
          if (
            type === "tv" &&
            new RegExp(`(?:season[-_\\s]*0*${season}|s0*${season})`, "i").test(l)
          ) {
            s += 3;
          }
          return s;
        };
        return score(b) - score(a);
      })
      .slice(0, 3);
    logBuffer.info("Bollyflix", `Search '${query}' -> ${sorted.length} post(s)`);
    return sorted;
  };

  const collect = async (
    posts: string[],
    requireTitleCheck: boolean,
  ): Promise<string[]> => {
    const links: string[] = [];
    for (const postUrl of posts) {
      const postHtml = await withTimeout(
        httpGet(postUrl, `${base}/`),
        14000,
        null,
      );
      if (!postHtml) continue;
      const postDoc = parseHtml(postHtml, postUrl);
      const pageTitle =
        `${postDoc.selectFirst("h1")?.text() ?? ""} ${postDoc.title()}`;
      if (requireTitleCheck && !titlesLooselyMatch(pageTitle, cleanTitle)) {
        continue;
      }

      const tags =
        "div.thecontent h5, div.thecontent h4, div.post-single-content h5, div.post-single-content h4, div.entry-content h5, div.entry-content h4, article h5, article h4";
      const entries = postDoc
        .select(tags)
        .filter((el) => {
          const t = el.text();
          return (
            resRegex.test(t) &&
            !t.toLowerCase().includes("zip") &&
            !t.toLowerCase().includes("trailer")
          );
        })
        .slice(0, 4);

      const resolved = await Promise.all(
        entries.map((entry) =>
          withTimeout(
            (async () => {
              let href = entry.selectFirst("a[href]")?.attr("abs:href") ?? "";
              if (!href) {
                let sib = entry.nextElementSibling();
                let steps = 0;
                while (sib && steps < 3) {
                  if (/^h[2-5]$/i.test(sib.tagName)) break;
                  const cand = sib.selectFirst("a[href]")?.attr("abs:href") ?? "";
                  if (cand.startsWith("http")) {
                    href = cand;
                    break;
                  }
                  sib = sib.nextElementSibling();
                  steps++;
                }
              }
              if (!href) return null;
              let targetHref = href;
              if (
                !targetHref.toLowerCase().includes("fastdlserver") &&
                targetHref.includes("?id=")
              ) {
                const token = targetHref.split("id=")[1] ?? "";
                const sidex = await httpGet(
                  `https://web.sidexfee.com/?id=${encodeURIComponent(token)}`,
                );
                const encMatch = sidex?.match(/"link"\s*:\s*"([^"]+)"/)?.[1];
                if (encMatch) {
                  const decoded = b64Decode(encMatch);
                  if (decoded.startsWith("http")) targetHref = decoded;
                }
              }
              if (type === "movie") return targetHref;

              const epHtml = await httpGet(targetHref, postUrl);
              if (!epHtml) return null;
              const epDoc = parseHtml(epHtml, targetHref);
              const directEp = epDoc
                .select(
                  "article h3 a[href], div.entry-content a[href], h3 a[href], h4 a[href], p a[href], a[href]",
                )
                .find((el) => epRegex.test(el.text()))
                ?.attr("abs:href");
              if (directEp) return directEp;
              if (episode >= 1) {
                return (
                  epDoc
                    .select("h3 > a[href], article h3 a[href]")
                    .filter((el) => !el.text().toLowerCase().includes("zip"))[
                    episode - 1
                  ]?.attr("abs:href") ?? null
                );
              }
              return null;
            })(),
            14000,
            null,
          ),
        ),
      );

      for (const r of resolved) {
        if (r && !links.includes(r)) links.push(r);
      }
      if (links.length > 0) break;
    }
    return links;
  };

  let streamLinks = await collect(await search(imdbId, false), false);
  if (streamLinks.length === 0 && cleanTitle.length >= 2) {
    streamLinks = await collect(await search(cleanTitle, true), true);
  }
  logBuffer.info(
    "Bollyflix",
    `Extracting ${streamLinks.length} host link(s)`,
  );
  const chunks = await Promise.all(
    Array.from(new Set(streamLinks))
      .slice(0, 4)
      .map((link) =>
        withTimeout(extractAny("Bollyflix", link, base), 20000, []),
      ),
  );
  return chunks.flat();
}

async function resolveRogOrVega(
  imdbId: string,
  type: string,
  season: number,
  episode: number,
  title?: string | null,
): Promise<ExtractedVideoLink[]> {
  const rogBase = await getDynamicBaseUrl(
    "rogmovies",
    "https://rogmovies.beauty",
  );
  const vegaFallback = "https://1vegamovies.shop";
  const vegaBase = await getDynamicBaseUrl("vegamovies", vegaFallback);
  const titleClean = (title ?? "").trim();
  const cleanTitle = cleanSearchTitle(title);

  const searchDomain = async (
    api: string,
    query: string,
    requireTitleMatch: boolean,
  ): Promise<string[]> => {
    const enc = encodeURIComponent(query);
    const raw = await withTimeout(
      httpGet(`${api}/search.php?q=${enc}&page=1`, `${api}/`, {}, null, 5500, 1),
      6500,
      null,
    );
    if (raw) {
      try {
        const hits =
          (JSON.parse(raw) as { hits?: Array<{ document?: Record<string, unknown> }> })
            .hits ?? [];
        const scored: Array<[number, string]> = [];
        for (const hit of hits) {
          const docObj = hit?.document;
          if (!docObj) continue;
          const docImdb = String(docObj.imdb_id || "").trim();
          const postTitle = String(docObj.post_title || "");
          if (!requireTitleMatch) {
            if (docImdb && docImdb.toLowerCase() !== imdbId.toLowerCase()) {
              continue;
            }
          } else {
            if (
              docImdb &&
              docImdb.toLowerCase() !== imdbId.toLowerCase() &&
              !titlesLooselyMatch(postTitle, cleanTitle)
            ) {
              continue;
            }
            if (!titlesLooselyMatch(postTitle, cleanTitle)) continue;
          }
          const perm = String(docObj.permalink || "");
          if (!perm) continue;
          const full = perm.startsWith("http")
            ? perm
            : `${api}/${perm.replace(/^\/+/, "")}`;
          let score = 0;
          if (
            titleClean &&
            postTitle.toLowerCase().includes(titleClean.toLowerCase())
          ) {
            score += 10;
          }
          if (
            cleanTitle &&
            postTitle.toLowerCase().includes(cleanTitle.toLowerCase())
          ) {
            score += 8;
          }
          if (
            type === "tv" &&
            new RegExp(`(?:Season\\s*0*${season}|S0*${season})\\b`, "i").test(
              postTitle,
            )
          ) {
            score += 6;
          }
          if (!scored.some((x) => x[1] === full)) scored.push([score, full]);
        }
        if (scored.length > 0) {
          return scored
            .sort((a, b) => b[0] - a[0])
            .map((x) => x[1])
            .slice(0, 3);
        }
      } catch {}
    }

    const html = await withTimeout(
      httpGet(`${api}/?s=${enc}`, `${api}/`, {}, null, 5500, 1),
      6500,
      null,
    );
    if (!html) return [];
    return Array.from(
      new Set(
        parseHtml(html, api)
          .select("article h2 a[href], article h3 a[href], article > a[href]")
          .filter((el) => {
            const t = `${el.text()} ${el.attr("title")}`.trim();
            return !requireTitleMatch || titlesLooselyMatch(t, cleanTitle);
          })
          .map((el) => el.attr("abs:href"))
          .filter((href) => href.startsWith("http")),
      ),
    ).slice(0, 3);
  };

  const domains = Array.from(new Set([rogBase, vegaBase, vegaFallback]));

  const resolveAcrossDomains = async (
    query: string,
    requireTitleMatch: boolean,
  ): Promise<[string, string[]]> => {
    const domainResults = (
      await Promise.all(
        domains.map(async (d) => ({
          d,
          posts: await searchDomain(d, query, requireTitleMatch),
        })),
      )
    ).filter((x) => x.posts.length > 0);
    if (domainResults.length === 0) return [rogBase, []];

    let activeBase = rogBase;
    const resolvedTargets: string[] = [];

    const domainPageResults = await Promise.all(
      domainResults.flatMap(({ d: domainBase, posts: postUrls }) =>
        postUrls.map(async (postUrl) => ({
          domainBase,
          postUrl,
          html: await httpGet(postUrl, `${domainBase}/`, {}, null, 6000, 1),
        })),
      ),
    );

    for (const { domainBase, postUrl, html } of domainPageResults) {
      if (!html) continue;
        const doc = parseHtml(html, postUrl);
        const imdbHref =
          doc.selectFirst('a[href*="imdb"]')?.attr("href") ?? "";
        const postImdb = imdbHref.includes("title/")
          ? imdbHref.split("title/")[1].split("/")[0]
          : "";
        const pageTitle =
          `${doc.selectFirst("h1, h3")?.text() ?? ""} ${doc.title()}`;

        if (!requireTitleMatch) {
          if (postImdb && postImdb.toLowerCase() !== imdbId.toLowerCase()) {
            continue;
          }
          if (!postImdb && cleanTitle && !titlesLooselyMatch(pageTitle, cleanTitle)) {
            continue;
          }
        } else {
          if (
            postImdb &&
            postImdb.toLowerCase() !== imdbId.toLowerCase() &&
            !titlesLooselyMatch(pageTitle, cleanTitle)
          ) {
            continue;
          }
          if (!postImdb && !titlesLooselyMatch(pageTitle, cleanTitle)) continue;
        }

        activeBase = domainBase;
        if (type === "movie") {
          for (const btn of doc.select("button.dwd-button").slice(0, 4)) {
            const link = btn.parent?.attr("abs:href") ?? "";
            if (link.startsWith("http") && !resolvedTargets.includes(link)) {
              resolvedTargets.push(link);
            }
          }
          if (resolvedTargets.length === 0) {
            for (const a of doc
              .select(
                "a[href*='nexdrive.'], a[href*='vcloud.'], a[href*='hubcloud.'], a[href*='gdflix.']",
              )
              .slice(0, 4)) {
              const link = a.attr("abs:href");
              if (link.startsWith("http") && !resolvedTargets.includes(link)) {
                resolvedTargets.push(link);
              }
            }
          }
        } else {
          const sRegex = new RegExp(`(?:Season\\s*0*${season}|S0*${season})\\b`, "i");
          const epRegex = new RegExp(
            `\\b(?:Episodes?|Ep|E)\\s*:?-?\\s*0*${episode}\\b`,
            "i",
          );
          for (const h of doc
            .select("h5, h4, h3")
            .filter((el) => sRegex.test(el.text()))
            .slice(0, 3)) {
            const epPageUrl =
              h.selectFirst("a[href]")?.attr("abs:href") ||
              h.nextElementSibling()?.selectFirst("a[href]")?.attr("abs:href") ||
              h
                .nextElementSibling()
                ?.nextElementSibling()
                ?.selectFirst("a[href]")
                ?.attr("abs:href") ||
              "";
            if (!epPageUrl) continue;
            const epHtml = await httpGet(epPageUrl, postUrl, {}, null, 6000, 1);
            if (!epHtml) continue;
            const epDoc = parseHtml(epHtml, epPageUrl);
            const epHeaders = epDoc
              .select("h5, h4, h3, p")
              .filter((el) => epRegex.test(el.text()));
            if (epHeaders.length > 0) {
              for (const epHeader of epHeaders.slice(0, 4)) {
                for (const a of epHeader.select("a[href]")) {
                  const link = a.attr("abs:href");
                  if (link.startsWith("http") && !resolvedTargets.includes(link)) {
                    resolvedTargets.push(link);
                  }
                }
                let sib = epHeader.nextElementSibling();
                let steps = 0;
                while (sib && steps < 3) {
                  if (/^h[2-5]$/i.test(sib.tagName)) break;
                  for (const a of sib.select("a[href]")) {
                    const link = a.attr("abs:href");
                    if (
                      link.startsWith("http") &&
                      !resolvedTargets.includes(link)
                    ) {
                      resolvedTargets.push(link);
                    }
                  }
                  sib = sib.nextElementSibling();
                  steps++;
                }
              }
            } else if (episode >= 1) {
              const idxLink =
                epDoc
                  .select(
                    "p > a[href*='vcloud'], p > a[href*='hubcloud'], h3 > a[href], h4 > a[href]",
                  )
                  .filter((el) => !el.text().toLowerCase().includes("zip"))[
                  episode - 1
                ]?.attr("abs:href") ?? "";
              if (
                idxLink.startsWith("http") &&
                !resolvedTargets.includes(idxLink)
              ) {
                resolvedTargets.push(idxLink);
              }
            }
          }
        }
        if (resolvedTargets.length > 0) break;
      }

    logBuffer.info(
      "RogMovies",
      `Resolved ${resolvedTargets.length} download target(s) for '${query}'`,
    );
    return [activeBase, resolvedTargets];
  };

  let [activeBase, resolvedTargets] = await resolveAcrossDomains(imdbId, false);
  if (resolvedTargets.length === 0 && cleanTitle.length >= 2) {
    [activeBase, resolvedTargets] = await resolveAcrossDomains(
      cleanTitle,
      true,
    );
  }

  const chunks = await Promise.all(
    Array.from(new Set(resolvedTargets))
      .slice(0, 4)
      .map((link) =>
        withTimeout(extractAny("RogMovies", link, activeBase), 20000, []),
      ),
  );
  return chunks.flat();
}

async function buildResult(
  serverId: string,
  tmdbId: number,
  targetType: string,
  season: number,
  episode: number,
  title: string,
  imdbId: string,
  links: ExtractedVideoLink[],
): Promise<HelperStreamResult | null> {
  const dedup = new Map<string, ExtractedVideoLink>();
  for (const link of links) {
    if (link.url.startsWith("http") && !dedup.has(link.url)) {
      dedup.set(link.url, link);
    }
  }
  const valid = [...dedup.values()];
  if (valid.length === 0) return null;

  const preSorted = valid.sort(
    (a, b) =>
      b.resolutionNum - a.resolutionNum || hostPriority(a) - hostPriority(b),
  );
  const playable = await filterPlayable(preSorted);
  if (playable.length === 0) return null;

  const sorted = playable.sort(
    (a, b) =>
      formatPriority(a.format) - formatPriority(b.format) ||
      b.resolutionNum - a.resolutionNum ||
      (a.isSeekable ? 0 : 1) - (b.isSeekable ? 0 : 1) ||
      hostPriority(a) - hostPriority(b) ||
      a.responseMs - b.responseMs,
  );

  const subsPromise = withTimeout(
    fetchOpenSubtitlesByTmdb(tmdbId, targetType, season, episode, imdbId).catch(
      () => [],
    ),
    2500,
    [],
  );

  const qualityCounts = new Map<string, number>();
  for (const l of sorted) {
    qualityCounts.set(
      l.qualityLabel,
      (qualityCounts.get(l.qualityLabel) ?? 0) + 1,
    );
  }
  const usedLabels = new Map<string, number>();
  const streams: HelperStream[] = sorted.map((link) => {
    const mirrorTag = mirrorShortTag(link);
    const hasDuplicates = (qualityCounts.get(link.qualityLabel) ?? 0) > 1;
    const baseQual =
      hasDuplicates && mirrorTag
        ? `${link.qualityLabel} · ${mirrorTag}`
        : link.qualityLabel;
    const count = (usedLabels.get(baseQual) ?? 0) + 1;
    usedLabels.set(baseQual, count);
    const qualTag = count > 1 ? `${baseQual} #${count}` : baseQual;
    const safeName = title.replace(/[^a-zA-Z0-9._-]/g, "_");
    const dlFileName = `${safeName}_${link.resolutionNum}p.${
      link.format === "hls" ? "ts" : link.format
    }`;

    return {
      quality: qualTag,
      resolutionNum: link.resolutionNum,
      format: link.format,
      size: null,
      sizeLabel: null,
      duration: null,
      streamUrl: link.url,
      downloadUrl: link.url,
      downloadFileName: dlFileName,
      headers: link.headers,
    };
  });

  const primary = streams[0];
  const subs = await subsPromise;

  return {
    success: true,
    server: serverId,
    title,
    subjectId: "",
    streamUrl: primary.streamUrl,
    downloadUrl: primary.downloadUrl,
    downloadFileName: primary.downloadFileName,
    quality: primary.quality,
    format: primary.format,
    duration: null,
    dubs: [],
    streams,
    subtitles: subs,
    headers: primary.headers,
    referer: primary.headers.Referer ?? "",
  };
}

export const cloudStreamProviders = {
  async resolveByServer(params: {
    serverId: string;
    tmdbId: number;
    type: string;
    season?: number;
    episode?: number;
    title?: string | null;
    imdbId?: string | null;
  }): Promise<HelperStreamResult | null> {
    const serverId = params.serverId.toLowerCase();
    const targetType = params.type.toLowerCase() === "tv" ? "tv" : "movie";
    const season = Math.max(1, params.season ?? 1);
    const episode = Math.max(1, params.episode ?? 1);
    const resolvedImdb =
      (params.imdbId && params.imdbId.startsWith("tt")
        ? params.imdbId
        : await resolveImdbId(params.tmdbId, targetType)) ?? "";

    let links: ExtractedVideoLink[] = [];
    if (serverId === "hdhub4u") {
      links = await withTimeout(
        resolveHdHub4u(resolvedImdb, targetType, season, episode, params.title),
        45000,
        [],
      );
    } else if (serverId === "moviesdrive") {
      links = await withTimeout(
        resolveMoviesDrive(
          resolvedImdb,
          targetType,
          season,
          episode,
          params.title,
        ),
        45000,
        [],
      );
    } else if (serverId === "bollyflix") {
      links = await withTimeout(
        resolveBollyflix(
          resolvedImdb,
          targetType,
          season,
          episode,
          params.title,
        ),
        45000,
        [],
      );
    } else if (serverId === "rogmovies") {
      links = await withTimeout(
        resolveRogOrVega(
          resolvedImdb,
          targetType,
          season,
          episode,
          params.title,
        ),
        45000,
        [],
      );
    }

    return buildResult(
      serverId,
      params.tmdbId,
      targetType,
      season,
      episode,
      params.title || "Playing",
      resolvedImdb,
      links,
    );
  },
};
