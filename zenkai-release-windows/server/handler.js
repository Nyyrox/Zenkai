// One Web-standard handler shared by Cloudflare Pages Functions and the Vite dev server.
// handle(request) -> Response | null (null = not an API route)
let fsNode = null;
let pathNode = null;
let streamNode = null;
let osNode = null;

async function loadLocalMediaModules() {
  if (fsNode && pathNode && streamNode && osNode) return true;
  if (typeof globalThis.process !== "undefined" && globalThis.process?.versions?.node) {
    try {
      const modFs = "node:fs";
      const modPath = "node:path";
      const modStream = "node:stream";
      const modOs = "node:os";
      fsNode = await import(/* @vite-ignore */ modFs);
      pathNode = await import(/* @vite-ignore */ modPath);
      streamNode = await import(/* @vite-ignore */ modStream);
      osNode = await import(/* @vite-ignore */ modOs);
      return true;
    } catch {}
  }
  return false;
}

import { resolveDirectStreamWorker, checkEpisodeAudioAvailability } from "./direct-stream.js";
import { resolveFlixCloud, resolveReanimeEmbed } from "./flixcloud.js";
import { extractAnimeSaltPlayer } from "./animesalt.js";
import { resolveAcdn } from "./acdn.js";
import { resolveMovieBoxStream } from "./moviebox.js";
import { validateProxyUrl, assertSafeUrl, BlockedUrlError } from "./ssrf.js";
import novelEngine from "./novel.js";
import * as manga from "./manga.js";
import { shield } from "./shield.js";

const UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36";
import { tmdbFetch, TMDB_FALLBACK } from "./tmdb.js";
const TMDB = TMDB_FALLBACK;
const ANIBRIDGE = "https://anibridge.eliasbenb.dev/api/mappings?source.descriptor=anilist:";
const ARM = "https://arm.haglund.dev/api/v2/ids?source=anilist&id=";
const OPENSUBS = "https://opensubtitles-v3.strem.io/subtitles";

const CORS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "*",
  "Access-Control-Allow-Methods": "GET, HEAD, POST, OPTIONS",
  "Access-Control-Expose-Headers": "Content-Length, Content-Range, Accept-Ranges, Content-Disposition",
  "Access-Control-Allow-Private-Network": "true",
};

const json = (data, status = 200, ttl = 0) =>
  new Response(JSON.stringify(data), {
    status,
    headers: {
      ...CORS,
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": ttl ? `public, max-age=${ttl}` : "no-store",
    },
  });

/* ---------- tiny TTL memo (per isolate / dev process) ---------- */
const memo = new Map();
async function cached(key, ttlMs, fn) {
  const hit = memo.get(key);
  if (hit && Date.now() - hit.at < ttlMs) return hit.v;
  const v = await fn();
  if (v) memo.set(key, { at: Date.now(), v });
  return v;
}

const getJson = async (url, init = {}) => {
  const r = await fetch(url, { ...init, headers: { Accept: "application/json", "User-Agent": UA, ...(init.headers || {}) } });
  if (!r.ok) throw new Error(`${r.status} ${url}`);
  return r.json();
};

/* ====================================================================
 * AniBridge mapping (AniList -> MAL / TMDB / TVDB / IMDb / AniDB), ARM fallback
 * ==================================================================== */
function parseMapping(data, anilistId) {
  const out = { anilist: anilistId, mal: null, tmdb: null, tvdb: null, imdb: null, anidb: null };
  const seen = [];
  const walk = (v) => {
    if (!v) return;
    if (typeof v === "string") {
      if (/^[a-z_]+:[^\s]+$/i.test(v)) seen.push(v);
    } else if (Array.isArray(v)) v.forEach(walk);
    else if (typeof v === "object") Object.values(v).forEach(walk);
  };
  walk(data);
  for (const d of seen) {
    const [provider, id, scope] = d.split(":");
    const p = provider.toLowerCase();
    const season = scope && /^s\d+$/i.test(scope) ? parseInt(scope.slice(1), 10) : null;
    if ((p === "mal" || p === "myanimelist") && !out.mal) out.mal = Number(id) || null;
    else if (p.startsWith("tmdb") && !out.tmdb) out.tmdb = { id: Number(id), type: p.includes("movie") ? "movie" : "tv", season };
    else if (p.startsWith("tvdb") && !out.tvdb) out.tvdb = Number(id) || null;
    else if (p.startsWith("imdb") && !out.imdb) out.imdb = id;
    else if (p === "anidb" && !out.anidb) out.anidb = Number(id) || null;
  }
  return out;
}

export const mapOf = (anilistId) =>
  cached(`map:${anilistId}`, 24 * 3600e3, async () => {
    if (Number(anilistId) === 900001) {
      return { anilist: 900001, mal: null, tmdb: { id: 2777, type: 'tv', season: 1 }, tvdb: null, imdb: null, anidb: null, source: 'anibridge' };
    }
    if (Number(anilistId) === 900002) {
      return { anilist: 900002, mal: null, tmdb: { id: 205048, type: 'movie', season: null }, tvdb: null, imdb: null, anidb: null, source: 'anibridge' };
    }
    try {
      const m = parseMapping(await getJson(ANIBRIDGE + anilistId), anilistId);
      if (m.mal || m.tmdb || m.imdb) return { ...m, source: "anibridge" };
    } catch {}
    try {
      const a = await getJson(ARM + anilistId);
      return {
        anilist: anilistId,
        mal: a.myanimelist ?? null,
        tmdb: a.themoviedb ? { id: a.themoviedb, type: a.type === "MOVIE" ? "movie" : "tv", season: a["themoviedb-season"] ?? null } : null,
        tvdb: a.thetvdb ?? null,
        imdb: a.imdb ?? null,
        anidb: a.anidb ?? null,
        source: "arm",
      };
    } catch {}
    return null;
  });

/* ====================================================================
 * TMDB details + artwork (via TMDB v3 API configured in .env)
 * ==================================================================== */
const cleanTitle = (t = "") =>
  t
    .replace(/\s*\(\d{4}\)\s*$/g, "")
    .replace(/\s*(Final Season|Season\s+\d+|\d+(st|nd|rd|th)\s+Season|Cour\s+\d+|Part\s+\d+)\s*$/gi, "")
    .replace(/\s*:\s*$/, "")
    .trim();

export async function tmdbFor(anilistId, title, format, env = null) {
  const map = anilistId ? await mapOf(anilistId) : null;
  let ref = map?.tmdb ? { id: map.tmdb.id, type: map.tmdb.type, season: map.tmdb.season } : null;

  if (!ref && title) {
    try {
      const want = format === "MOVIE" ? "movie" : "tv";
      const res = await tmdbFetch(`search/multi?query=${encodeURIComponent(cleanTitle(title) || title)}`, env);
      const hit = res.results?.find((r) => r.media_type === want) || res.results?.find((r) => r.media_type === "tv" || r.media_type === "movie");
      if (hit) ref = { id: hit.id, type: hit.media_type, season: null };
    } catch {}
  }
  if (!ref) return { map, tmdb: null };

  const d = await tmdbFetch(
    `${ref.type}/${ref.id}?language=en-US&append_to_response=images,videos,credits,external_ids,content_ratings,release_dates&include_image_language=en,null`, env
  );

  const pngs = (d.images?.logos || []).filter((l) => l.file_path && !l.file_path.toLowerCase().endsWith(".svg"));
  const logo = pngs.sort((a, b) => (b.iso_639_1 === "en") - (a.iso_639_1 === "en") || b.vote_average - a.vote_average)[0]?.file_path ?? null;
  const textless = (d.images?.backdrops || []).filter((b) => !b.iso_639_1).sort((a, b) => b.vote_average - a.vote_average);
  const backdrops = (textless.length ? textless : d.images?.backdrops || []).slice(0, 6).map((b) => b.file_path);

  const certification =
    d.content_ratings?.results?.find((r) => r.iso_3166_1 === "US")?.rating ||
    d.release_dates?.results?.find((r) => r.iso_3166_1 === "US")?.release_dates?.find((x) => x.certification)?.certification ||
    null;
  const yt = (d.videos?.results || []).find((v) => v.site === "YouTube" && /trailer|teaser/i.test(v.type));

  return {
    map,
    tmdb: {
      id: ref.id,
      name: d.name || d.title || null,
      type: ref.type,
      season: ref.season,
      imdbId: d.external_ids?.imdb_id || map?.imdb || null,
      logo,
      backdrop: d.backdrop_path || backdrops[0] || null,
      poster: d.poster_path || null,
      backdrops,
      overview: d.overview || null,
      tagline: d.tagline || null,
      rating: d.vote_average ? Math.round(d.vote_average * 10) / 10 : null,
      votes: d.vote_count || null,
      certification,
      networks: (d.networks || d.production_companies || []).slice(0, 4).map((n) => n.name),
      status: d.status || null,
      language: d.original_language || null,
      seasons: d.number_of_seasons ?? null,
      episodes: d.number_of_episodes ?? null,
      firstAir: d.first_air_date || d.release_date || null,
      lastAir: d.last_air_date || null,
      runtime: d.episode_run_time?.[0] || d.runtime || null,
      cast: (d.credits?.cast || []).slice(0, 10).map((c) => ({ name: c.name, character: c.character, photo: c.profile_path })),
      trailer: yt ? yt.key : null,
    },
  };
}

/* ====================================================================
 * Subtitles (OpenSubtitles Stremio addon, keyed by IMDb id from TMDB/AniBridge)
 * ==================================================================== */
const LANGS = { eng: "English", spa: "Spanish", fre: "French", fra: "French", ger: "German", deu: "German", ita: "Italian", por: "Portuguese", pob: "Portuguese (BR)", ara: "Arabic", rus: "Russian", hin: "Hindi", jpn: "Japanese", chi: "Chinese", zho: "Chinese", ind: "Indonesian", tha: "Thai", vie: "Vietnamese", kor: "Korean", tur: "Turkish", pol: "Polish", dut: "Dutch", nld: "Dutch" };

async function subtitlesFor(anilistId, title, ep, format) {
  const { tmdb, map } = await cached(`tmdb:${anilistId}:${title}`, 24 * 3600e3, () => tmdbFor(anilistId, title, format)).then((v) => v || {});
  const imdb = tmdb?.imdbId || map?.imdb;
  if (!imdb) return [];
  const season = tmdb?.season || map?.tmdb?.season || 1;
  const url = tmdb?.type === "movie" ? `${OPENSUBS}/movie/${imdb}.json` : `${OPENSUBS}/series/${imdb}:${season}:${ep}.json`;
  const data = await getJson(url).catch(() => null);
  const count = {};
  return (data?.subtitles || []).slice(0, 60).map((s, i) => {
    const language = LANGS[s.lang] || (s.lang ? s.lang[0].toUpperCase() + s.lang.slice(1) : "English");
    count[language] = (count[language] || 0) + 1;
    return { id: s.id || `os_${i}`, label: count[language] > 1 ? `${language} #${count[language]}` : language, language, lang: s.lang, url: s.url, source: "OpenSubtitles" };
  });
}

/* ====================================================================
 * Proxy (HLS playlists are rewritten so segments also pass through here)
 * ==================================================================== */
function refererFor(host, requested) {
  if (requested && !/flixcloud\.cc|megaplay/.test(requested)) return requested;
  if (/krussdomi|advancedairesearchlab/.test(host)) return "https://krussdomi.com/";
  if (/animeapps|nukitashi|playeng/.test(host)) return "https://playeng.animeapps.top/";
  if (/nexabloom|stellarfrontier|phantomharbor|shadowharbor|hiddenvertex|emeralddrift|eclipseharbor|megaplay|megap|shiora|akirax|imgnex/.test(host)) return "https://megaplay.buzz/";
  if (/animesalt|as-cdn|acdn\.top|ravok/.test(host)) return "https://animesalt.cx/";
  if (/bcdnxw/.test(host)) return "https://123moviesfree.club/";
  if (/aoneroom|bcdn\.hakunaymatata\.com/.test(host)) return null;
  if (/flixcloud|atomic4cdn|rundowncdn|vividcdn|fallencdn|enc-dec/.test(host)) return "https://flixcloud.cc/";
  if (/moviebox/.test(host)) return "https://moviebox.ph/";
  return requested || null;
}

async function fetchWithSafeRedirects(initialUrl, fetchHeaders, { maxHops = 5, validateFirstHop = false } = {}) {
  let currentHopUrl = initialUrl;
  let finalUrl = new URL(initialUrl);
  for (let hop = 0; hop <= maxHops; hop++) {
    if (validateFirstHop || hop > 0) {
      const hopCheck = await assertSafeUrl(currentHopUrl);
      finalUrl = hopCheck.url;
      currentHopUrl = finalUrl.href;
    }

    const hopRes = await fetch(currentHopUrl, { headers: fetchHeaders, redirect: "manual" });
    if (hopRes.status >= 300 && hopRes.status < 400) {
      const location = hopRes.headers.get("location");
      if (!location) throw new Error("Redirect response missing location header");
      currentHopUrl = new URL(location, currentHopUrl).toString();
      continue;
    }
    return { response: hopRes, finalUrl };
  }
  throw new Error("Too many redirects");
}

async function proxy(request, url, proxyBase = "/proxy", env = null) {
  const target = url.searchParams.get("url");
  const check = validateProxyUrl(target);
  if (!check.valid) return json({ error: check.error }, 403);
  let t = check.url;

  // Asynchronous DNS & SSRF address resolution gate
  try {
    const safeTarget = await assertSafeUrl(t.href);
    t = safeTarget.url;
  } catch (err) {
    return json({ error: err.message || "SSRF target address blocked" }, 403);
  }

  const host = t.hostname.toLowerCase();
  const isWebMirrorCdn = host.includes("bcdnxw") || host.includes("123moviesfree") || host.includes("sflix");
  const isDirectAppCdn = !isWebMirrorCdn && (/aoneroom/.test(host) || host === "bcdn.hakunaymatata.com");

  let referer = null;
  if (isDirectAppCdn) {
    referer = null;
  } else if (isWebMirrorCdn) {
    referer = url.searchParams.get("referer") || "https://123moviesfree.club/";
  } else {
    referer = refererFor(host, url.searchParams.get("referer")) || `${t.origin}/`;
  }

  const headers = new Headers({ Accept: "*/*" });
  if (referer) {
    headers.set("Referer", referer);
    if (!isWebMirrorCdn) {
      headers.set("Origin", referer.replace(/\/$/, ""));
    }
  }
  if (!isDirectAppCdn) {
    headers.set("User-Agent", UA);
  }

  const range = request.headers.get("Range");
  if (range) headers.set("Range", range);

  const midmanUrl = (
    env?.VITE_MOVIEBOX_PROXY_URL || 
    env?.MOVIEBOX_PROXY_URL || 
    env?.VITE_RAILWAY_URL ||
    env?.RAILWAY_URL ||
    env?.VITE_BACKEND_URL ||
    env?.BACKEND_URL ||
    (typeof process !== "undefined" ? (process.env?.VITE_MOVIEBOX_PROXY_URL || process.env?.MOVIEBOX_PROXY_URL || process.env?.VITE_RAILWAY_URL || process.env?.VITE_BACKEND_URL) : "")
  )?.replace(/\/+$/, "");

  let up;
  try {
    if ((isDirectAppCdn || isWebMirrorCdn) && midmanUrl) {
      try {
        const midmanProxyUrl = `${midmanUrl}/proxy?url=${encodeURIComponent(t.href)}${referer ? '&referer=' + encodeURIComponent(referer) : ''}`;
        const midmanHeaders = new Headers({ Accept: "*/*" });
        if (range) midmanHeaders.set("Range", range);
        const midmanUp = await fetch(midmanProxyUrl, { headers: midmanHeaders });
        if (midmanUp.ok || midmanUp.status === 206) {
          up = midmanUp;
        }
      } catch {}
    }
    if (!up) {
      // Manual redirect loop with hop-by-hop SSRF validation
      const res = await fetchWithSafeRedirects(t.href, headers, { maxHops: 5, validateFirstHop: false });
      up = res.response;
      t = res.finalUrl;
    }
    if (up && (up.status === 429 || up.status === 428 || up.status === 403) && /hakunaymatata|aoneroom/.test(host)) {
      const retryHeaders = new Headers({ Accept: "*/*" });
      if (range) retryHeaders.set("Range", range);
      if (!headers.has("Referer")) {
        retryHeaders.set("Referer", "https://123moviesfree.club/");
      }
      const retryRes = await fetchWithSafeRedirects(t.href, retryHeaders, { maxHops: 5, validateFirstHop: true });
      if (retryRes.response.ok || retryRes.response.status === 206) {
        up = retryRes.response;
        t = retryRes.finalUrl;
      }
    }
  } catch (e) {
    if (e instanceof BlockedUrlError || e?.name === "BlockedUrlError") {
      return json({ error: e.message || "SSRF redirect target blocked" }, 403);
    }
    const cause = e.cause?.message || e.cause?.code || "";
    return json({ error: "Proxy fetch failed: " + e.message + " " + cause }, 502);
  }

  const out = new Headers(CORS);
  const type = up.headers.get("Content-Type") || "";
  const isPlaylist =
    /mpegurl/i.test(type) ||
    /\.m3u8?$/i.test(t.pathname) ||
    t.pathname.includes("parse-flixcloud") ||
    (t.searchParams.get("url") || "").includes(".m3u8");

  if (up.ok && isPlaylist) {
    const text = await up.text();
    if (/^\s*</.test(text)) return new Response(text, { status: up.status, headers: out });
    const direct = url.searchParams.get("seg") === "1"; // segments straight from the CDN, only playlists/keys use the Worker
    const audio = (url.searchParams.get("audio") || "").toLowerCase();
    const base = t.hostname.includes("enc-dec.app") && t.searchParams.get("url")
      ? new URL(t.searchParams.get("url"))
      : t;
    const wrap = (u, keep) => {
      try {
        const abs = new URL(u, base);
        if (!abs.search && base.search && !u.includes("?")) abs.search = base.search;
        if (direct && keep && !/rundowncdn|flixcloud|vividcdn|fallencdn/.test(abs.hostname)) return abs.href;
        return `${proxyBase}?url=${encodeURIComponent(abs.href)}&referer=${encodeURIComponent(referer)}${direct ? "&seg=1" : ""}${audio ? `&audio=${encodeURIComponent(audio)}` : ""}`;
      } catch {
        return u;
      }
    };
    let variant = false;
    let lines = text.split(/\r?\n/);

    // Filter audio tracks for downloads and playback when sub or dub is explicitly chosen
    if (audio === "dub" || audio === "sub") {
      const audioLines = lines.filter((l) => l.trim().startsWith("#EXT-X-MEDIA") && l.includes("TYPE=AUDIO"));
      const hasEng = audioLines.some((l) => /language=["']?eng/i.test(l) || /name=["']?english/i.test(l) || /name=["']?dub/i.test(l));
      const hasJpn = audioLines.some((l) => /language=["']?(jpn|ja)/i.test(l) || /name=["']?(native|japanese)/i.test(l));

      if (audio === "dub" && hasEng) {
        // User requested DUB: strip Japanese/Native audio renditions so downloaders and players only get the English track
        lines = lines
          .filter((l) => {
            const s = l.trim();
            if (s.startsWith("#EXT-X-MEDIA") && s.includes("TYPE=AUDIO")) {
              return !(/language=["']?(jpn|ja)/i.test(s) || /name=["']?(native|japanese)/i.test(s));
            }
            return true;
          })
          .map((l) => {
            const s = l.trim();
            if (s.startsWith("#EXT-X-MEDIA") && s.includes("TYPE=AUDIO")) {
              return l.replace(/DEFAULT=NO/i, "DEFAULT=YES");
            }
            return l;
          });
      } else if (audio === "sub" && hasJpn) {
        // User requested SUB: strip English/dub audio renditions so downloaders and players only get the Native track
        lines = lines
          .filter((l) => {
            const s = l.trim();
            if (s.startsWith("#EXT-X-MEDIA") && s.includes("TYPE=AUDIO")) {
              return !(/language=["']?eng/i.test(s) || /name=["']?english/i.test(s) || /name=["']?dub/i.test(s));
            }
            return true;
          })
          .map((l) => {
            const s = l.trim();
            if (s.startsWith("#EXT-X-MEDIA") && s.includes("TYPE=AUDIO")) {
              return l.replace(/DEFAULT=NO/i, "DEFAULT=YES");
            }
            return l;
          });
      }
    }

    const body = lines
      .map((l) => {
        const s = l.trim();
        if (!s) return l;
        if (s.startsWith("#")) {
          variant = s.startsWith("#EXT-X-STREAM-INF");
          return s.replace(/URI=["']([^"']+)["']/g, (_, u) => `URI="${wrap(u, s.startsWith("#EXT-X-MAP"))}"`);
        }
        const plist = variant || /\.m3u8?(\?|$)/i.test(s) || s.includes("parse-flixcloud");
        variant = false;
        return wrap(s, !plist);
      })
      .join("\n");
    out.set("Content-Type", "application/vnd.apple.mpegurl");
    out.set("Cache-Control", "no-store");
    return new Response(body, { status: up.status, headers: out });
  }

  const isDownload = url.searchParams.get("dl") === "1" || url.searchParams.get("download") === "1";
  if (isDownload) {
    const fn = url.searchParams.get("fn") || t.pathname.split("/").pop() || "video.mp4";
    const cleanFn = fn.replace(/[^\w\s\-\.\(\)\[\]]/gi, "").trim() || "video.mp4";
    out.set("Content-Disposition", `attachment; filename="${cleanFn}"; filename*=UTF-8''${encodeURIComponent(cleanFn)}`);
    out.set("Content-Type", "application/octet-stream");
  } else if (type) {
    out.set("Content-Type", type);
  }
  if (/\.(bin|key)$/i.test(t.pathname)) out.set("Content-Type", "application/octet-stream");
  for (const h of ["Content-Length", "Content-Range", "Accept-Ranges"]) {
    const v = up.headers.get(h);
    if (v) out.set(h, v);
  }
  if (up.ok && /\.(ts|m4s|mp4|aac|key|bin|png|webp)$/i.test(t.pathname)) out.set("Cache-Control", "public, max-age=3600");
  return new Response(up.body, { status: up.status, headers: out });
}

/* ====================================================================
 * Router
 * ==================================================================== */

/* ====================================================================
 * Zenkai Android & Windows releases: live GitHub release data
 * One cached request for the repo + latest releases (APK + win-v* Windows binaries), so visitors never hit GitHub's 60/h anonymous limit.
 * ==================================================================== */
const APP_REPO = "Nyyrox/Zenkai";
const RELEASE_TTL = 5 * 60e3;
let releaseSnap = null; // { at, v } kept per isolate / dev process; served stale if GitHub is down

const pickRelease = (r) => ({
  tag_name: r.tag_name,
  name: r.name,
  body: r.body || "",
  html_url: r.html_url,
  published_at: r.published_at,
  prerelease: !!r.prerelease,
  draft: !!r.draft,
  assets: (r.assets || []).map((a) => ({
    name: a.name,
    size: a.size,
    download_count: a.download_count,
    browser_download_url: a.browser_download_url,
    content_type: a.content_type,
    updated_at: a.updated_at,
  })),
});

async function loadAppRelease(env) {
  const token = env?.GITHUB_TOKEN || globalThis.process?.env?.GITHUB_TOKEN;
  const headers = { Accept: "application/vnd.github+json", "X-GitHub-Api-Version": "2022-11-28", ...(token ? { Authorization: `Bearer ${token}` } : {}) };
  const [repo, releases] = await Promise.all([
    getJson(`https://api.github.com/repos/${APP_REPO}`, { headers }),
    getJson(`https://api.github.com/repos/${APP_REPO}/releases?per_page=30`, { headers }),
  ]);
  return {
    repo: {
      full_name: repo.full_name,
      description: repo.description,
      html_url: repo.html_url,
      stargazers_count: repo.stargazers_count,
      forks_count: repo.forks_count,
      open_issues_count: repo.open_issues_count,
      pushed_at: repo.pushed_at,
    },
    releases: releases.filter((r) => !r.draft).map(pickRelease),
    fetchedAt: new Date().toISOString(),
  };
}

/* ---------- Filler lists (animefillerlist.com: canon / mixed canon+filler / filler per episode) ---------- */
const slugOf = (t) => t.toLowerCase().replace(/['’]/g, "").replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "");

// Misses are cached too ({ max: 0 }), so an unknown title costs one request a day.
const fillerOf = (slug) =>
  cached(`filler:${slug}`, 24 * 3600e3, async () => {
    const out = { max: 0, filler: [], mixed: [] };
    try {
      const r = await fetch(`https://www.animefillerlist.com/shows/${slug}`, {
        headers: { "User-Agent": UA, Accept: "text/html,application/xhtml+xml", "Accept-Language": "en-US,en;q=0.9" },
        redirect: "follow",
      });
      if (!r.ok) return out;
      const html = await r.text();
      // rows look like <tr class="odd mixed_canon/filler"><td class="Number">12</td>…<td class="Type">Mixed Canon/Filler</td>
      for (const row of html.matchAll(/<tr\b[^>]*>([\s\S]*?)<\/tr>/gi)) {
        const num = row[1].match(/class=["']?Number["']?[^>]*>\s*(\d+)/i);
        const type = row[1].match(/class=["']?Type["']?[^>]*>\s*(?:<[^>]+>\s*)*([^<]*)/i);
        if (!num || !type) continue;
        const n = Number(num[1]);
        out.max = Math.max(out.max, n);
        if (/mixed/i.test(type[1])) out.mixed.push(n);
        else if (/filler/i.test(type[1])) out.filler.push(n);
      }
    } catch {
      /* unreachable: treated as a miss */
    }
    return out;
  });

// The show page slug is a guess from the title: also try it without "Season 2" / "Part 2" / ": subtitle" / "The".
const slugVariants = (t) => {
  const base = t.replace(/\s*[:\-–]\s*(season|part|cour)\s*\d+.*$/i, "").replace(/\s+(season|part|cour)\s*\d+.*$/i, "");
  return [t, base, base.replace(/\s*:.*$/, ""), base.replace(/^the\s+/i, ""), base.replace(/uu/gi, "u")].map(slugOf);
};

function getProxyBase(request, env) {
  try {
    const host = new URL(request.url).hostname.toLowerCase();
    if (host === "localhost" || host === "127.0.0.1" || host === "0.0.0.0" || host === "::1" || host.endsWith(".local")) {
      return "/proxy";
    }
  } catch {}

  let p =
    env?.STREAM_PROXY_URL ||
    env?.VITE_STREAM_PROXY_URL ||
    globalThis.process?.env?.STREAM_PROXY_URL ||
    globalThis.process?.env?.VITE_STREAM_PROXY_URL ||
    "";
  p = p.trim().replace(/\/+$/, "");
  if (!p) return "/proxy";
  try {
    const parsed = new URL(p);
    if (!parsed.pathname || parsed.pathname === "/" || parsed.pathname === "") {
      parsed.pathname = "/api/public/proxy";
      p = parsed.href.replace(/\/+$/, "");
    }
  } catch {}
  return p;
}

const LOCAL_MEDIA_PATHS = new Set(["/api/local-media", "/api/offline-video", "/api/offline-stream"]);
const ALLOWED_LOCAL_MEDIA_EXTS = new Set([".mp4", ".mkv", ".webm", ".ts", ".m3u8", ".srt", ".vtt", ".ass"]);
const LOCAL_MEDIA_MIMES = {
  ".mp4": "video/mp4",
  ".mkv": "video/x-matroska",
  ".webm": "video/webm",
  ".ts": "video/mp2t",
  ".m3u8": "application/vnd.apple.mpegurl",
  ".srt": "application/x-subrip; charset=utf-8",
  ".vtt": "text/vtt; charset=utf-8",
  ".ass": "text/x-ssa; charset=utf-8",
};

function localMediaHeaders(request, extra = {}) {
  const headers = { ...extra };
  const origin = request.headers.get("Origin");
  if (origin) {
    try {
      const o = new URL(origin);
      const h = o.hostname.toLowerCase();
      if (
        o.protocol === "http:" && (h === "localhost" || h === "127.0.0.1" || h === "::1" || h === "[::1]")
      ) {
        headers["Access-Control-Allow-Origin"] = origin;
        headers["Vary"] = "Origin";
      }
    } catch {}
  }
  return headers;
}

function localMediaJson(request, data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: localMediaHeaders(request, {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
    }),
  });
}

function isContainedInRoot(targetPath, rootPath) {
  const rel = pathNode.relative(rootPath, targetPath);
  return rel !== "" && !rel.startsWith("..") && !pathNode.isAbsolute(rel);
}

export async function handle(request, env) {
  const proxyBase = getProxyBase(request, env);
  const url = new URL(request.url);
  const path = url.pathname;
  const q = (k, d = "") => url.searchParams.get(k) ?? d;

  if (request.method === "OPTIONS" && (path.startsWith("/api/") || path === "/proxy")) {
    if (LOCAL_MEDIA_PATHS.has(path)) {
      return new Response(null, {
        status: 204,
        headers: localMediaHeaders(request, {
          "Access-Control-Allow-Methods": "GET, HEAD, OPTIONS",
          "Access-Control-Allow-Headers": "Range, Content-Type",
        }),
      });
    }
    return new Response(null, { status: 204, headers: CORS });
  }

  const blocked = await shield(request, env, path, json);
  if (blocked) return blocked;

  if (LOCAL_MEDIA_PATHS.has(path)) {
    const loaded = await loadLocalMediaModules();
    if (!loaded || !fsNode || !pathNode || !streamNode || !osNode) {
      return localMediaJson(request, { error: "Local media streaming not supported in this runtime" }, 501);
    }

    const filePath = q("path");
    const isHls = q("hls") === "1";

    if (!filePath || filePath.includes("\0")) {
      return localMediaJson(request, { error: filePath ? "Invalid file path" : "File not found" }, filePath ? 403 : 404);
    }

    const configuredRoot =
      env?.ZENKAI_DOWNLOAD_DIR ||
      globalThis.process?.env?.ZENKAI_DOWNLOAD_DIR ||
      pathNode.join(osNode.homedir(), "Videos", "Zenkai");
    const configuredResolved = pathNode.resolve(configuredRoot);

    let rootReal;
    try {
      rootReal = fsNode.realpathSync(configuredResolved);
    } catch {
      rootReal = configuredResolved;
    }

    const candidate = pathNode.resolve(rootReal, filePath);
    if (!isContainedInRoot(candidate, rootReal) && !isContainedInRoot(candidate, configuredResolved)) {
      return localMediaJson(request, { error: "Access denied: path outside download root" }, 403);
    }

    let realFile;
    try {
      realFile = fsNode.realpathSync(candidate);
    } catch {
      try {
        const linkTarget = fsNode.readlinkSync(candidate);
        const resolvedLink = pathNode.resolve(pathNode.dirname(candidate), linkTarget);
        if (!isContainedInRoot(resolvedLink, rootReal) && !isContainedInRoot(resolvedLink, configuredResolved)) {
          return localMediaJson(request, { error: "Access denied: symlink escapes download root" }, 403);
        }
      } catch {}
      return localMediaJson(request, { error: "File not found" }, 404);
    }

    if (!isContainedInRoot(realFile, rootReal)) {
      return localMediaJson(request, { error: "Access denied: path escapes download root" }, 403);
    }

    const ext = pathNode.extname(realFile).toLowerCase();
    const candidateExt = pathNode.extname(candidate).toLowerCase();
    if (!ALLOWED_LOCAL_MEDIA_EXTS.has(ext) || !ALLOWED_LOCAL_MEDIA_EXTS.has(candidateExt)) {
      return localMediaJson(request, { error: "Access denied: unsupported media extension" }, 403);
    }

    const stat = fsNode.statSync(realFile);
    if (!stat.isFile()) {
      return localMediaJson(request, { error: "Access denied: target is not a file" }, 403);
    }

    // If TS file and HLS playlist requested:
    if (isHls && ext === ".ts") {
      const segmentUrl = `/api/local-media?path=${encodeURIComponent(realFile)}`;
      const playlist = [
        "#EXTM3U",
        "#EXT-X-VERSION:3",
        "#EXT-X-TARGETDURATION:7200",
        "#EXT-X-MEDIA-SEQUENCE:0",
        "#EXTINF:1440.0,",
        segmentUrl,
        "#EXT-X-ENDLIST",
      ].join("\n");

      return new Response(playlist, {
        status: 200,
        headers: localMediaHeaders(request, {
          "Content-Type": "application/vnd.apple.mpegurl",
          "Cache-Control": "no-cache",
        }),
      });
    }

    const fileSize = stat.size;
    const range = request.headers.get("range");
    const mime = LOCAL_MEDIA_MIMES[ext] || "application/octet-stream";

    if (range) {
      const match = /^bytes=(\d*)-(\d*)$/i.exec(range.trim());
      if (!match || fileSize === 0) {
        return new Response(null, {
          status: 416,
          headers: localMediaHeaders(request, {
            "Content-Range": `bytes */${fileSize}`,
          }),
        });
      }
      let start = match[1] ? parseInt(match[1], 10) : 0;
      let end = match[2] ? parseInt(match[2], 10) : fileSize - 1;
      if (!match[1] && match[2]) {
        const suffixLen = parseInt(match[2], 10);
        start = Math.max(0, fileSize - suffixLen);
        end = fileSize - 1;
      }
      end = Math.min(end, fileSize - 1);
      if (Number.isNaN(start) || Number.isNaN(end) || start < 0 || start > end || start >= fileSize) {
        return new Response(null, {
          status: 416,
          headers: localMediaHeaders(request, {
            "Content-Range": `bytes */${fileSize}`,
          }),
        });
      }
      const chunkSize = end - start + 1;
      const nodeStream = fsNode.createReadStream(realFile, { start, end });
      const webStream = streamNode.Readable.toWeb(nodeStream);

      return new Response(webStream, {
        status: 206,
        headers: localMediaHeaders(request, {
          "Content-Range": `bytes ${start}-${end}/${fileSize}`,
          "Accept-Ranges": "bytes",
          "Content-Length": String(chunkSize),
          "Content-Type": mime,
        }),
      });
    }

    const nodeStream = fsNode.createReadStream(realFile);
    const webStream = streamNode.Readable.toWeb(nodeStream);
    return new Response(webStream, {
      status: 200,
      headers: localMediaHeaders(request, {
        "Content-Length": String(fileSize),
        "Content-Type": mime,
        "Accept-Ranges": "bytes",
      }),
    });
  }

  if (path === "/proxy" || path === "/api/proxy") return proxy(request, url, proxyBase, env);

  if (path === "/api" || path === "/api/" || path === "/api/docs") {
    const accept = request.headers.get("accept") || "";
    if (accept.includes("text/html")) {
      return new Response(null, { status: 302, headers: { Location: "/api", ...CORS } });
    }
    return json({
      name: "Zenkai Streaming API",
      version: "1.0.5",
      description: "Direct streaming endpoints and CinePlayer embed infrastructure",
      documentation: "/api",
      routes: {
        embed: "/embed?id={anilistId}&ep={episode}&server={server}&audio={sub|dub}",
        servers: "/api/servers?id={anilistId}&ep={episode}",
        stream: "/api/stream?id={anilistId}&ep={episode}&server={server}&audio={sub|dub}",
        subtitles: "/api/subtitles?id={anilistId}&ep={episode}",
      },
    });
  }

  
  if (path === "/api/servers-available" || path === "/api/stream/servers" || path === "/api/servers") {
    const anilistId = parseInt(q("id", "0"), 10);
    const episode = parseInt(q("ep", "1"), 10) || 1;
    const title = q("title");
    if (!anilistId && !title) return json({ error: "Missing id or title" }, 400);

    const key = `avail:${anilistId}:${episode}:${title}`;
    const result = await cached(key, 10 * 60e3, () =>
      checkEpisodeAudioAvailability(anilistId, episode, title)
    );
    return json({ success: true, servers: result }, 200, 600);
  }
  if (path === "/api/stream") {
    // Direct stream extraction is private. Only Zenkai Player embed is provided.
    const referer = request.headers.get("Referer") || "";
    let isLocal = false;
    try {
      const reqUrl = new URL(request.url);
      isLocal = reqUrl.hostname === "localhost" || reqUrl.hostname === "127.0.0.1";
    } catch {}
    const isEmbedPlayer = isLocal || referer.includes("/embed") || referer.includes("/watch") || referer.includes("localhost") || referer.includes("127.0.0.1") || request.headers.has("X-Zenkai-Embed");
    const secSite = request.headers.get("Sec-Fetch-Site");
    const originHdr = request.headers.get("Origin");
    if (!isEmbedPlayer) {
      if (originHdr) {
        try {
          const originHost = new URL(originHdr).host;
          const reqHost = new URL(request.url).host;
          if (originHost !== reqHost && !originHost.includes("localhost") && !originHost.includes("127.0.0.1")) {
            return json({ error: "Direct stream extraction is private. Please use the Zenkai Player embed at /embed." }, 403);
          }
        } catch {}
      }
      if (secSite === "cross-site") {
        return json({ error: "Direct stream extraction is private. Please use the Zenkai Player embed at /embed." }, 403);
      }
    }
    const anilistId = parseInt(q("id", "0"), 10);
    const episode = parseInt(q("ep", "1"), 10) || 1;
    const server = q("server", "megaplay").toLowerCase();
    const audio = q("audio", "sub").toLowerCase();
    const title = q("title");
    if (!anilistId && !title) return json({ error: "Missing id or title" }, 400);

    // ACDN: multi-audio direct stream (anime-mapping.json + AnimeDekho / AnimeSalt), audio is picked inside the player
    if (server === "acdn") {
      const isMovie = q("format").toUpperCase() === "MOVIE" || q("isMovie") === "true";
      const lang = q("lang") || (audio === "dub" ? "English" : audio === "sub" ? "Japanese" : "");
      try {
        const r = await cached(`acdn:v3:${anilistId}:${episode}:${isMovie}:${lang}:${title}`, 10 * 60e3, () =>
          resolveAcdn({ anilistId, episode, title, isMovie, lang }),
        );
        if (!r?.streamUrl) return json({ error: "No multi-audio stream found on ACDN for this episode" }, 404);
        // resolveAcdn() returns `kind` ("hls" | "file"), not `format`.
        const isFile = r.kind === "file" || r.streamUrl.includes(".mp4") || r.streamUrl.includes("/sora/");
        // ravok.buzz / as-cdn use nginx secure_link (IP-bound md5 tokens): the token is minted here, so the
        // manifest and ALL segments must be fetched from the same egress IP. That is Zenkai's own /proxy
        // (same Pages Function that resolved the stream), never seg=1 and not a second Worker on another account.
        const viaProxy = (base) =>
          `${base}?url=${encodeURIComponent(r.streamUrl)}&referer=${encodeURIComponent(r.referer || "https://animesalt.cx/")}${audio ? "&audio=" + encodeURIComponent(audio) : ""}`;
        return json({
          success: true,
          server: "ACDN",
          audio: "multi",
          multiAudio: true,
          format: isFile ? "file" : "hls",
          streamUrl: viaProxy("/proxy"),
          fallbackStreamUrl: viaProxy(proxyBase),
          rawStreamUrl: r.streamUrl,
          referer: r.referer || "https://animesalt.cx/",
          subtitles: (r.subtitles || []).map((s) => ({
            ...s,
            file: s.file && !s.file.startsWith("/proxy") && !s.file.startsWith("http://localhost")
              ? `/proxy?url=${encodeURIComponent(s.file)}&referer=${encodeURIComponent(r.referer || "https://ravok.buzz/")}`
              : s.file,
          })),
          intro: null,
          outro: null,
        });
      } catch (e) {
        return json({ error: e.message || "ACDN resolution failed" }, 502);
      }
    }

    // FlixCloud: direct HLS from Re:Anime / FlixCloud (enc-dec / Web Crypto decrypted)
    if (server.startsWith("flixcloud")) {
      try {
        const r = await cached(`flixcloud:${anilistId}:${episode}:${audio}:1:${title}`, 10 * 60e3, () =>
          resolveFlixCloud({ anilistId, episode, audio, title, preferredServer: "1" })
        );
        if (!r?.streamUrl) return json({ error: `No ${audio.toUpperCase()} stream found on FlixCloud` }, 404);
        return json({
          success: true,
          server: "FlixCloud",
          audio: r.audio,
          streamUrl: `${proxyBase}?url=${encodeURIComponent(r.streamUrl)}&referer=${encodeURIComponent(r.referer || "https://flixcloud.cc/")}&audio=${encodeURIComponent(audio)}`,
          rawStreamUrl: r.streamUrl,
          referer: r.referer || "https://flixcloud.cc/",
          subtitles: (r.subtitles || []).map((s) => ({
          ...s,
          file: s.file && !s.file.startsWith("/proxy") && !s.file.startsWith("http://localhost")
            ? `${proxyBase}?url=${encodeURIComponent(s.file)}&referer=${encodeURIComponent(r.referer || "https://flixcloud.cc/")}`
            : s.file,
        })),
          intro: r.intro,
          outro: r.outro,
        });
      } catch (e) {
        return json({ error: e.message || "FlixCloud resolution failed" }, 502);
      }
    }

    try {
      const r = await resolveDirectStreamWorker({ anilistId, episode, audio, server, title });
      if (!r?.streamUrl) return json({ error: `No ${audio.toUpperCase()} stream found on ${server}` }, 404);
      return json({
        success: true,
        server: r.server,
        audio: r.audio,
        streamUrl: `${proxyBase}?url=${encodeURIComponent(r.streamUrl)}&referer=${encodeURIComponent(r.referer || "https://megaplay.buzz/")}&seg=1&audio=${encodeURIComponent(audio)}`,
        rawStreamUrl: r.streamUrl,
        referer: r.referer || "https://megaplay.buzz/",
        subtitles: (r.subtitles || []).map((s) => ({
        ...s,
        file: s.file && !s.file.startsWith("/proxy") && !s.file.startsWith("http://localhost")
          ? `${proxyBase}?url=${encodeURIComponent(s.file)}&referer=${encodeURIComponent(r.referer || "https://megaplay.buzz/")}`
          : s.file,
      })),
        intro: r.intro,
        outro: r.outro,
      });
    } catch (e) {
      return json({ error: e.message || "Stream resolution failed" }, 502);
    }
  }

  if (path === "/api/subtitles") {
    try {
      const subs = await subtitlesFor(parseInt(q("id", "0"), 10), q("title"), parseInt(q("ep", "1"), 10) || 1, q("format").toUpperCase());
      return json({ success: true, subtitles: subs }, 200, 3600);
    } catch {
      return json({ success: false, subtitles: [] }, 200);
    }
  }

  const mapMatch = path.match(/^\/api\/mapping\/(\d+)\/?$/);
  if (mapMatch) {
    const m = await mapOf(parseInt(mapMatch[1], 10));
    return m ? json({ success: true, data: m }, 200, 86400) : json({ success: false, data: null }, 200, 600);
  }

  if (path === "/api/tmdb") {
    const id = parseInt(q("id", "0"), 10);
    const title = q("title");
    if (!id && !title) return json({ error: "Missing id or title" }, 400);
    try {
      const r = await cached(`tmdb:${id}:${title}`, 24 * 3600e3, () => tmdbFor(id, title, q("format").toUpperCase(), env));
      return json({ success: !!r?.tmdb, mapping: r?.map ?? null, tmdb: r?.tmdb ?? null }, 200, 86400);
    } catch {
      return json({ success: false, mapping: null, tmdb: null }, 200, 300);
    }
  }

  // Search endpoint: /api/movies/search?q=dune&type=multi|movie|tv  ->  { results: [normalised titles] }
  if (path === "/api/movies/search") {
    const term = q("q").trim();
    const kind = ["movie", "tv"].includes(q("type")) ? q("type") : "multi";
    if (term.length < 2) return json({ results: [] }, 200, 60);
    try {
      const d = await cached(`msearch:${kind}:${term.toLowerCase()}`, 10 * 60e3, () => tmdbFetch(`search/${kind}?query=${encodeURIComponent(term)}&include_adult=false&language=en-US`, env));
      const results = (d.results || [])
        .filter((r) => (r.media_type ? r.media_type === "movie" || r.media_type === "tv" : true) && r.poster_path)
        .slice(0, 20)
        .map((r) => ({
          id: r.id,
          type: r.media_type === "tv" || kind === "tv" ? "tv" : "movie",
          title: r.title || r.name,
          poster: r.poster_path,
          backdrop: r.backdrop_path || null,
          year: (r.release_date || r.first_air_date || "").slice(0, 4) || null,
          rating: r.vote_average ? Math.round(r.vote_average * 10) / 10 : null,
          overview: r.overview || "",
          genreIds: r.genre_ids || [],
        }));
      return json({ results }, 200, 600);
    } catch {
      return json({ results: [], error: "Search is unavailable right now" }, 200);
    }
  }

  // Direct stream endpoint for Movies & TV shows via MovieBox:
  // /api/movies/stream?id=27205&type=movie&s=1&e=1&title=Inception&year=2010&dub=...
  if (path === "/api/movies/stream") {
    const tmdbId = parseInt(q("id", "0"), 10);
    const type = q("type", "movie").toLowerCase() === "tv" ? "tv" : "movie";
    const season = parseInt(q("s", q("season", "1")), 10) || 1;
    const episode = parseInt(q("e", q("episode", "1")), 10) || 1;
    const title = q("title");
    const year = q("year");
    const dubId = q("dub") || null;
    const imdbId = q("imdb");
    const isRegional = q("regional") === "true";

    if (!tmdbId && !title) return json({ error: "Missing id or title" }, 400);

    const midmanUrl = (
      env?.VITE_MOVIEBOX_PROXY_URL || 
      env?.MOVIEBOX_PROXY_URL || 
      env?.VITE_RAILWAY_URL ||
      env?.RAILWAY_URL ||
      env?.VITE_BACKEND_URL ||
      env?.BACKEND_URL ||
      (typeof process !== "undefined" ? (process.env?.VITE_MOVIEBOX_PROXY_URL || process.env?.MOVIEBOX_PROXY_URL || process.env?.VITE_RAILWAY_URL || process.env?.VITE_BACKEND_URL) : "")
    )?.replace(/\/+$/, "");

    try {
      const cacheKey = `mb:${tmdbId}:${type}:${season}:${episode}:${dubId || (isRegional ? "regional" : "default")}`;
      const hit = memo.get(cacheKey);
      let res = null;
      let localErrMsg = "";

      if (hit && Date.now() - hit.at < 10 * 60e3 && hit.v?.success === true && hit.v?.streams?.length > 0) {
        res = hit.v;
      } else {
        // Tier 1: Local edge MovieBox resolver (fast, direct, robust on Cloudflare Pages)
        try {
          res = await resolveMovieBoxStream({ tmdbId, type, season, episode, title, year, dubId, proxyBase, midmanUrl, env, preferRegional: isRegional });
        } catch (localErr) {
          localErrMsg = localErr.message || String(localErr);
          console.warn("[MovieBox] Local resolver error, falling back to midman:", localErr.message);
        }

        // Tier 2: Railway Midman fallback if local returned no streams
        if ((!res || !res.success || !res.streams?.length) && midmanUrl && !q("no_midman")) {
          try {
            const extQs = new URLSearchParams({
              id: String(tmdbId || 0),
              type,
              s: String(season),
              e: String(episode),
              ...(title ? { title } : {}),
              ...(year ? { year } : {}),
              ...(dubId ? { dub: dubId } : {}),
              ...(imdbId ? { imdb: imdbId } : {}),
              ...(isRegional ? { regional: "true" } : {})
            });
            const railwayStream = `${midmanUrl}/api/movies/stream?${extQs.toString()}`;
            const proxyStream = `${proxyBase}?url=${encodeURIComponent(railwayStream)}`;
            const extResp = await fetch(proxyStream, {
              headers: { "Accept": "application/json" },
              signal: AbortSignal.timeout(10000)
            }).catch(() => fetch(railwayStream, { headers: { "Accept": "application/json" }, signal: AbortSignal.timeout(10000) }));
            if (extResp.ok) {
              const extData = await extResp.json().catch(() => null);
              if (extData && extData.success === true && extData.streams?.length > 0) {
                const validStreams = extData.streams.filter((s) => !/ailok\.pe/.test(s.url || s.streamUrl || ''));
                if (validStreams.length > 0) {
                  res = { ...extData, streams: validStreams };
                }
              }
            }
          } catch (extErr) {
            console.warn("[MovieBox] Midman service fetch error:", extErr.message);
          }
        }

        // Only cache in memory when valid streams were successfully found
        if (res && res.success === true && res.streams?.length > 0) {
          memo.set(cacheKey, { at: Date.now(), v: res });
        }
      }

      if (!res || !res.success) {
        res = {
          success: false,
          error: res?.error || localErrMsg || `No streams found for ${title || tmdbId}`,
          server: "MovieBox",
          streams: []
        };
      }

      // Subtitles lookup
      let subtitles = [];
      let effectiveImdb = imdbId;
      if (!effectiveImdb && tmdbId) {
        try {
          const d = await cached(`tmdb_ext:${type}:${tmdbId}`, 24 * 3600e3, () =>
            tmdbFetch(`${type}/${tmdbId}?append_to_response=external_ids`, env)
          );
          effectiveImdb = d.external_ids?.imdb_id || d.imdb_id;
        } catch {}
      }
      if (effectiveImdb) {
        try {
          const osUrl = type === "movie" ? `${OPENSUBS}/movie/${effectiveImdb}.json` : `${OPENSUBS}/series/${effectiveImdb}:${season}:${episode}.json`;
          const osData = await cached(`os_${effectiveImdb}_${season}_${episode}`, 24 * 3600e3, () => getJson(osUrl).catch(() => null));
          const count = {};
          subtitles = (osData?.subtitles || []).slice(0, 50).map((s, i) => {
            const language = LANGS[s.lang] || (s.lang ? s.lang[0].toUpperCase() + s.lang.slice(1) : "English");
            count[language] = (count[language] || 0) + 1;
            return {
              id: s.id || `os_${i}`,
              label: count[language] > 1 ? `${language} #${count[language]}` : language,
              language,
              lang: s.lang,
              url: `${proxyBase}?url=${encodeURIComponent(s.url)}&referer=${encodeURIComponent("https://opensubtitles.org/")}`,
              source: "OpenSubtitles",
            };
          });
        } catch {}
      }

      return json({
        ...res,
        subtitles,
      }, 200, 300);
    } catch (e) {
      return json({ success: false, error: e.message || "MovieBox stream resolution failed" }, 200);
    }
  }

  // Movies / TV catalogue: whitelisted read-only passthrough to the TMDB proxy, e.g. /api/movies/trending/movie/week
  if (path.startsWith("/api/movies/") || (path.startsWith("/api/tmdb/") && path !== "/api/tmdb/episodes")) {
    let sub = path.startsWith("/api/movies/") ? path.slice("/api/movies/".length).replace(/\/+$/, "") : path.slice("/api/tmdb/".length).replace(/\/+$/, "");
    if (sub.startsWith("proxy/")) sub = sub.slice("proxy/".length);
    const ok = /^(trending\/(all|movie|tv)\/(day|week)|(movie|tv)\/(popular|top_rated|now_playing|upcoming|airing_today|on_the_air)|discover\/(movie|tv)|search\/(movie|tv|multi)|(movie|tv)\/\d+(\/(credits|images|videos|similar|recommendations|external_ids|alternative_titles|release_dates|content_ratings|season\/\d+(\/episode\/\d+)?))?|tv\/\d+\/(episode_groups|season\/\d+(\/episode\/\d+)?)|tv\/episode_group\/[a-zA-Z0-9_-]+|genre\/(movie|tv)\/list|person\/\d+)$/.test(sub);
    if (!ok) return json({ error: "Unsupported path" }, 400);
    const qs = new URLSearchParams(url.searchParams);
    if (!qs.has("language")) qs.set("language", "en-US");
    qs.set("include_adult", "false");
    qs.sort();
    try {
      const d = await cached(`movies:${sub}?${qs}`, 10 * 60e3, () => tmdbFetch(`${sub}?${qs}`, env));
      return json(d, 200, 600);
    } catch {
      return json({ error: "TMDB is unavailable right now" }, 502);
    }
  }

  if (path === "/api/tmdb/episodes") {
    const id = parseInt(q("id", "0"), 10);
    const season = parseInt(q("season", "1"), 10) || 1;
    if (!id) return json({ error: "Missing id" }, 400);

    if (season === 1) {
      try {
        const eg = await cached(`tmdb-eg:${id}`, 24 * 3600e3, () => tmdbFetch(`tv/${id}/episode_groups`, env));
        const groups = eg?.results || [];
        const best =
          groups.find((g) => g.type === 2 && /no specials/i.test(g.name)) ||
          groups.find((g) => g.type === 2 && /absolute/i.test(g.name)) ||
          groups.find((g) => g.type === 2) ||
          groups.find((g) => /absolute|correct order/i.test(g.name));

        if (best) {
          const d = await cached(`tmdb-eps-grp:${best.id}`, 24 * 3600e3, () => tmdbFetch(`tv/episode_group/${best.id}?language=en-US`, env));
          const pool = (d.groups || []).filter((g) => !/special/i.test(g.name || "") && g.order !== 0);
          const list = pool.length ? pool : d.groups || [];
          let chosen = [];
          if (list.length === 1) {
            chosen = list[0].episodes || [];
          } else if (list.length > 1) {
            const sorted = [...list].sort((a, b) => (b.episodes?.length || 0) - (a.episodes?.length || 0));
            const largest = sorted[0];
            const second = sorted[1];
            if (largest && (!second || (largest.episodes?.length || 0) > (second.episodes?.length || 0) * 2)) {
              chosen = largest.episodes || [];
            } else {
              const inOrder = [...list].sort((a, b) => (a.order ?? 0) - (b.order ?? 0));
              chosen = inOrder.flatMap((g) => g.episodes || []);
            }
          }
          if (chosen.length > 0) {
            const episodes = chosen.map((e) => {
              const n = typeof e.order === "number" && e.order >= 0 ? e.order + 1 : Number(e.episode_number);
              return { n, name: e.name || null, overview: e.overview || null, still: e.still_path || null, runtime: e.runtime || null, air: e.air_date || null };
            });
            return json({ success: true, episodes }, 200, 86400);
          }
        }
      } catch {
        /* fallback to season 1 */
      }
    }

    try {
      const d = await cached(`tmdb-eps:${id}:${season}`, 24 * 3600e3, () => tmdbFetch(`tv/${id}/season/${season}?language=en-US`, env));
      const episodes = (d.episodes || []).map((e) => ({ n: e.episode_number, name: e.name || null, overview: e.overview || null, still: e.still_path || null, runtime: e.runtime || null, air: e.air_date || null }));
      return json({ success: true, episodes }, 200, 86400);
    } catch {
      return json({ success: false, episodes: [] }, 200, 300); // client falls back to AniList
    }
  }

  if (path === "/api/filler") {
    // ponytail: AnimeFillerList has no API, so read its public show page (cached a day; it asks for a 10s crawl delay)
    // and guess the slug from the titles. Upgrade path: a build-time JSON bundle of all shows.
    const slugs = [...new Set(url.searchParams.getAll("t").flatMap(slugVariants).filter(Boolean))].slice(0, 6);
    for (const s of slugs) {
      const d = await fillerOf(s);
      if (d.max) return json({ success: true, ...d }, 200, 86400);
    }
    return json({ success: false }, 200, 3600);
  }

  if (path === "/api/embed/animesalt") {
    const anilistId = parseInt(q("id", "0"), 10);
    const format = q("format").toUpperCase();
    try {
      const r = await extractAnimeSaltPlayer({
        anilistId,
        episode: parseInt(q("ep", "1"), 10) || 1,
        title: q("title"),
        isMovie: q("isMovie") === "true" || format === "MOVIE",
        audio: q("audio", "multi"),
        server: q("server", "1"),
      });
      const two = ["2", "abyss"].includes(q("server", "1").toLowerCase());
      const embedUrl = r.success ? (two ? r.abyssUrl || r.myStreamUrl || r.embedUrl : r.myStreamUrl || r.abyssUrl || r.embedUrl) : null;
      return embedUrl ? json({ success: true, embedUrl }, 200, 1800) : json({ success: false, error: r.error || "Not found on AnimeSalt" }, 404);
    } catch (e) {
      return json({ success: false, error: e.message }, 500);
    }
  }

  if (path === "/api/embed/reanime") {
    const anilistId = parseInt(q("id", "0"), 10);
    const episode = parseInt(q("ep", "1"), 10) || 1;
    const audio = q("audio", "sub").toLowerCase();
    try {
      const embedUrl = await cached(`embed:reanime:${anilistId}:${episode}:${audio}`, 30 * 60e3, () =>
        resolveReanimeEmbed({ anilistId, episode, audio })
      );
      if (embedUrl) {
        if (q("format") === "json" || request.headers.get("accept")?.includes("application/json")) {
          return json({ success: true, embedUrl }, 200, 1800);
        }
        return new Response(
          `<!DOCTYPE html><html><head><meta charset="utf-8"><meta http-equiv="refresh" content="0;url=${embedUrl}"><script>location.replace(${JSON.stringify(embedUrl)})</script></head><body>Redirecting to <a href="${embedUrl}">ReAnime player</a>...</body></html>`,
          {
            status: 302,
            headers: {
              ...CORS,
              Location: embedUrl,
              "Content-Type": "text/html; charset=utf-8",
              "Cache-Control": "public, max-age=1800",
            },
          }
        );
      }
      return json({ success: false, error: "No ReAnime embed found for this episode" }, 404);
    } catch (e) {
      return json({ success: false, error: e.message }, 500);
    }
  }

  if (path === "/api/app/release") {
    try {
      if (!releaseSnap || Date.now() - releaseSnap.at > RELEASE_TTL) releaseSnap = { at: Date.now(), v: await loadAppRelease(env) };
      return json({ success: true, ...releaseSnap.v }, 200, 60);
    } catch (e) {
      if (releaseSnap) return json({ success: true, stale: true, ...releaseSnap.v }, 200, 30);
      return json({ success: false, error: String(e.message || e) }, 502);
    }
  }

  /* ---------- Novels (NovelFire / NovelFull / WebNovel) ---------- */
  if (path.startsWith("/api/novel/")) {
    const source = q("source", "novelfire");
    const engine = novelEngine.getSource(source);
    const page = parseInt(q("page", "1"), 10) || 1;
    const slug = q("slug");
    try {
      switch (path) {
        case "/api/novel/home":
          return json(await cached(`nhome:${source}:${page}`, 15 * 60e3, () => engine.getHome(page)), 200, 900);
        case "/api/novel/search": {
          const term = q("q").trim();
          if (!term) return json({ results: [] });
          return json({ results: await cached(`nsearch:${source}:${term}:${page}`, 10 * 60e3, () => engine.search(term, page)) }, 200, 600);
        }
        case "/api/novel/detail":
          if (!slug) return json({ error: "Missing novel slug" }, 400);
          return json({ detail: await cached(`ndetail:${source}:${slug}`, 3600e3, () => engine.getDetail(slug)) }, 200, 3600);
        case "/api/novel/chapters":
          if (!slug) return json({ error: "Missing novel slug" }, 400);
          return json(await cached(`nch:${source}:${slug}`, 3600e3, () => engine.getChapters(slug, page)), 200, 3600);
        case "/api/novel/read": {
          const novelSlug = q("novelSlug") || slug;
          const chapterSlug = q("chapterSlug") || q("ch") || "chapter-1";
          if (!novelSlug) return json({ error: "Missing novel slug" }, 400);
          const c = await cached(`nread:${source}:${novelSlug}:${chapterSlug}`, 2 * 3600e3, async () => {
            const r = await engine.getChapterContent(novelSlug, chapterSlug);
            return r.paragraphs?.length ? r : null; // never memoise failures
          });
          return c ? json(c, 200, 7200) : json({ ...(await engine.getChapterContent(novelSlug, chapterSlug)) }, 200);
        }
      }
    } catch (e) {
      return json({ error: "Novel source unavailable: " + e.message }, 502);
    }
    return json({ error: "Unknown novel route" }, 404);
  }

  /* ---------- Manga (five servers; see manga.js) ---------- */
  if (path.startsWith("/api/manga/")) {
    const source = manga.parseSource(q("source"));
    try {
      if (path === "/api/manga/sources") return json({ sources: manga.SOURCES, default: manga.DEFAULT_SOURCE }, 200, 3600);
      if (path === "/api/manga/home") return json(await cached(`mhome:${source}`, 15 * 60e3, () => manga.getHome(source)), 200, 900);
      if (path === "/api/manga/search") {
        const term = q("q").trim();
        return term ? json(await cached(`msearch:${source}:${term}`, 10 * 60e3, () => manga.search(term, source)), 200, 600) : json({ results: [] });
      }
      if (path === "/api/manga/chapters") {
        const id = q("id");
        if (!id) return json({ error: "Missing manga id" }, 400);
        return json(await cached(`mch:${source}:${id}`, 30 * 60e3, () => manga.getChapters(id, source)), 200, 1800);
      }
      if (path === "/api/manga/pages") {
        const chapterId = q("chapterId") || q("id");
        if (!chapterId) return json({ error: "Missing chapterId" }, 400);
        const ttl = source === "mangadex" ? 600 : 3600; // MangaDex image hosts rotate, keep those short
        const r = await cached(`mpg:${source}:${chapterId}`, ttl * 1e3, async () => {
          const x = await manga.getPages(chapterId, source);
          return x.pages.length ? x : null;
        });
        return json(r ?? { chapterId, pages: [] }, 200, r ? ttl : 0);
      }
    } catch (e) {
      return json({ error: `Manga source unavailable (${source}): ` + e.message }, 502);
    }
    return json({ error: "Unknown manga route" }, 404);
  }

  return null;
}

