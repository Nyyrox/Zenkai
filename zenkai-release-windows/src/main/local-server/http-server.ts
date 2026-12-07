import http, { type IncomingMessage, type ServerResponse } from "node:http";
import { isIP } from "node:net";
import { Readable } from "node:stream";
// @ts-expect-error JS module resolved cleanly by Vite bundler
import { handle as handleWebApi } from "../../../server/handler.js";
// @ts-expect-error JS module resolved cleanly by Vite bundler
import { assertSafeUrl, BlockedUrlError, isPrivateAddress } from "../../../server/ssrf.js";
import { EXTENSION_VERSION, resolveExtensionHeadersForUrl } from "../extension-rules";
import { log } from "../logger";
import { cloudStreamProviders } from "./cloudstream-providers";
import { cs3Runtime } from "./cs3-runtime";
import { installGlobalDohDns, resolveViaDoh } from "./doh-dns";
import {
  browseExtension,
  getActiveExtensionSources,
  getExtensionFilters,
  loadExtensionDetail,
  loadExtensionLinks,
  resolveExtensionStreamsForTitle,
  searchExtension,
  searchOrBrowseAllExtensions,
  syncLiveDomainManifests,
} from "./extension-browse";
import {
  CURATED_REPOS_CATALOG,
  extensionRegistry,
  type ExternalRepoPluginEntry,
} from "./extension-registry";
import { logBuffer } from "./log-buffer";
import { movieBoxResolver } from "./moviebox-resolver";
import {
  CHROME_UA,
  type HelperStreamResult,
  type LocalServerStats,
} from "./types";

export const PRIMARY_PORT = 48912;
const MAX_PORT = 48920;
const STREAM_CACHE_TTL_MS = 2 * 60 * 1000;

interface CachedResolve {
  timestampMs: number;
  payload: string;
}

function buildCorsHeaders(origin?: string | null): Record<string, string> {
  return {
    "Access-Control-Allow-Origin": origin?.trim() ? origin : "*",
    "Access-Control-Allow-Methods": "GET, POST, PUT, DELETE, HEAD, OPTIONS",
    "Access-Control-Allow-Headers": "*",
    "Access-Control-Allow-Private-Network": "true",
    "Access-Control-Expose-Headers":
      "Content-Range, Content-Length, Accept-Ranges, Content-Type, Content-Disposition",
    Vary: "Origin, Access-Control-Request-Private-Network",
  };
}

function readJsonBody<T = Record<string, unknown>>(req: IncomingMessage): Promise<T> {
  return new Promise((resolve, reject) => {
    const chunks: Buffer[] = [];
    let total = 0;
    req.on("data", (chunk: Buffer) => {
      total += chunk.length;
      if (total > 2 * 1024 * 1024) {
        reject(new Error("Request body too large"));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on("end", () => {
      try {
        const text = Buffer.concat(chunks).toString("utf8").trim();
        resolve((text ? JSON.parse(text) : {}) as T);
      } catch (err) {
        reject(err instanceof Error ? err : new Error("Invalid JSON body"));
      }
    });
    req.on("error", (err) => reject(err));
  });
}

function sendJson(
  res: ServerResponse,
  status: number,
  body: unknown,
  origin?: string | null,
): void {
  if (res.headersSent || res.writableEnded) return;
  const payload = typeof body === "string" ? body : JSON.stringify(body);
  res.writeHead(status, {
    ...buildCorsHeaders(origin),
    "Content-Type": "application/json; charset=utf-8",
    "Cache-Control": "no-store",
  });
  res.end(payload);
}

function mergeUpstreamHeaders(
  targetUrl: string,
  headersParam?: string | null,
  refererParam?: string | null,
  originParam?: string | null,
  uaParam?: string | null,
): Record<string, string> {
  const { headers: extHeaders } = resolveExtensionHeadersForUrl(targetUrl);
  const map: Record<string, string> = { ...extHeaders };

  if (headersParam) {
    try {
      const parsed = JSON.parse(headersParam) as Record<string, string>;
      for (const [k, v] of Object.entries(parsed)) {
        if (typeof v === "string" && v) map[k] = v;
      }
    } catch {}
  }

  const hasHeader = (name: string) =>
    Object.keys(map).some((k) => k.toLowerCase() === name.toLowerCase());

  if (refererParam && !hasHeader("referer")) map.Referer = refererParam;
  if (originParam && !hasHeader("origin")) map.Origin = originParam;
  if (map.Referer && !hasHeader("origin")) {
    try {
      map.Origin = new URL(map.Referer).origin;
    } catch {}
  }
  if (uaParam && !hasHeader("user-agent")) map["User-Agent"] = uaParam;

  let host = "";
  try {
    host = new URL(targetUrl).hostname.toLowerCase();
  } catch {}
  const isWebMb =
    host.includes("bcdnxw") ||
    host.includes("123moviesfree") ||
    host.includes("sflix");
  const isNativeMb =
    !isWebMb &&
    (host.includes("hakunaymatata") || host.includes("aoneroom"));
  const isAnimeSalt =
    host.includes("animesalt") ||
    host.includes("ravok") ||
    host.includes("as-cdn") ||
    host.includes("acdn");

  if (isNativeMb) {
    for (const k of Object.keys(map)) {
      const lk = k.toLowerCase();
      if (lk === "referer" || lk === "origin") delete map[k];
    }
    map["User-Agent"] = "ExoPlayerLib/2.19.1";
  } else if (isWebMb) {
    if (!hasHeader("referer")) map.Referer = "https://123moviesfree.club/";
    if (!hasHeader("user-agent")) map["User-Agent"] = CHROME_UA;
  } else if (isAnimeSalt) {
    if (!hasHeader("referer")) map.Referer = "https://animesalt.cx/";
    if (!hasHeader("user-agent")) map["User-Agent"] = CHROME_UA;
  } else if (!hasHeader("user-agent")) {
    map["User-Agent"] = CHROME_UA;
  }

  return map;
}

export function buildProxyUrl(
  targetUrl: string,
  headers?: Record<string, string> | null,
  opts?: {
    dl?: boolean;
    fileName?: string | null;
    format?: string | null;
    baseOrigin: string;
  },
): string {
  const baseOrigin = (opts?.baseOrigin ?? `http://127.0.0.1:${PRIMARY_PORT}`).replace(
    /\/+$/,
    "",
  );
  const cleanTargetUrl = targetUrl.split("#")[0];
  const params = new URLSearchParams();
  params.set("url", cleanTargetUrl);
  if (headers && Object.keys(headers).length > 0) {
    params.set("headers", JSON.stringify(headers));
  }
  if (opts?.format) {
    params.set("fmt", opts.format.toLowerCase());
  }
  if (opts?.dl) {
    params.set("dl", "1");
    if (opts.fileName) params.set("fn", opts.fileName);
  }
  return `${baseOrigin}/proxy?${params.toString()}`;
}

export function rewriteM3u8(
  content: string,
  baseUrl: string,
  headers: Record<string, string>,
  proxyBaseOrigin: string,
): string {
  // Wrapper manifests (e.g. enc-dec.app/api/parse-flixcloud?url=<encoded>&w_payload=<...>)
  // embed relative references such as URI="key.bin" that belong to the inner upstream URL.
  let effectiveBaseUrl = baseUrl;
  let flixPayload: string | null = null;
  let isFlixWrapper = false;
  try {
    const outer = new URL(baseUrl);
    if (outer.pathname.includes("parse-flixcloud")) {
      const inner = outer.searchParams.get("url");
      if (inner && /^https?:\/\//i.test(inner)) {
        effectiveBaseUrl = inner;
        flixPayload = outer.searchParams.get("w_payload");
        isFlixWrapper = true;
      }
    }
  } catch {
    // keep original baseUrl
  }

  const resolveRef = (ref: string): string => {
    if (/^https?:\/\//i.test(ref)) return ref;
    try {
      const resolved = new URL(ref, effectiveBaseUrl).href;
      if (
        isFlixWrapper &&
        flixPayload &&
        /\.m3u8?(?:[?#]|$)/i.test(resolved) &&
        !resolved.includes("parse-flixcloud")
      ) {
        return `https://enc-dec.app/api/parse-flixcloud?url=${encodeURIComponent(resolved)}&w_payload=${encodeURIComponent(flixPayload)}`;
      }
      return resolved;
    } catch {
      return ref;
    }
  };

  return content
    .split(/\r?\n/)
    .map((rawLine) => {
      const trimmed = rawLine.trim();
      if (!trimmed) return rawLine;
      if (trimmed.startsWith("#")) {
        return rawLine.replace(/URI="([^"]+)"/g, (_m, uri: string) => {
          const abs = resolveRef(uri);
          return `URI="${buildProxyUrl(abs, headers, { baseOrigin: proxyBaseOrigin })}"`;
        });
      }
      const abs = resolveRef(trimmed);
      return buildProxyUrl(abs, headers, { baseOrigin: proxyBaseOrigin });
    })
    .join("\n");
}

function serializeStreamResult(
  result: HelperStreamResult,
  proxyBaseOrigin: string,
): string {
  const base: Record<string, unknown> = {
    success: result.success,
    server: result.server,
    title: result.title,
    subjectId: result.subjectId ?? "",
    quality: result.quality,
    format: result.format,
    ...(result.duration !== undefined && result.duration !== null
      ? { duration: result.duration }
      : {}),
    ...(result.matchedItem ? { matchedItem: result.matchedItem } : {}),
    ...(result.matches?.length ? { matches: result.matches } : {}),
    referer: result.referer,
    viaHelper: true,
    ...(result.error ? { error: result.error } : {}),
  };

  if (!result.success || result.streams.length === 0) {
    return JSON.stringify({
      ...base,
      streamUrl: "",
      rawStreamUrl: "",
      streams: [],
      dubs: result.dubs ?? [],
      subtitles: [],
    });
  }

  const primaryProxied = buildProxyUrl(result.streamUrl, result.headers, {
    format: result.format,
    baseOrigin: proxyBaseOrigin,
  });
  const primaryDl = result.downloadUrl
    ? buildProxyUrl(result.downloadUrl, result.headers, {
        dl: true,
        fileName: result.downloadFileName,
        format: result.format,
        baseOrigin: proxyBaseOrigin,
      })
    : undefined;

  const streams = result.streams.map((s) => {
    const pUrl = buildProxyUrl(s.streamUrl, s.headers, {
      format: s.format,
      baseOrigin: proxyBaseOrigin,
    });
    const dlUrl = buildProxyUrl(s.downloadUrl || s.streamUrl, s.headers, {
      dl: true,
      fileName: s.downloadFileName,
      format: s.format,
      baseOrigin: proxyBaseOrigin,
    });
    return {
      quality: s.quality,
      ...(s.label ? { label: s.label } : {}),
      ...(s.audioLang ? { audioLang: s.audioLang } : {}),
      ...(s.resolutionNum !== undefined ? { resolutionNum: s.resolutionNum } : {}),
      format: s.format,
      ...(s.size !== undefined && s.size !== null ? { size: s.size } : {}),
      ...(s.sizeLabel ? { sizeLabel: s.sizeLabel } : {}),
      ...(s.duration !== undefined && s.duration !== null
        ? { duration: s.duration }
        : {}),
      url: s.streamUrl,
      rawStreamUrl: s.streamUrl,
      streamUrl: pUrl,
      proxyStreamUrl: pUrl,
      downloadUrl: dlUrl,
      ...(s.downloadFileName ? { downloadFileName: s.downloadFileName } : {}),
    };
  });

  const subtitles = result.subtitles.map((sub) => {
    const subHeaders =
      sub.source.toLowerCase() === "moviebox"
        ? {
            Referer: result.referer || "https://123moviesfree.club/",
            "User-Agent": CHROME_UA,
          }
        : { Referer: "https://opensubtitles.org/", "User-Agent": CHROME_UA };
    return {
      id: sub.id,
      label: sub.label,
      language: sub.language,
      lang: sub.language.toLowerCase(),
      url: buildProxyUrl(sub.url, subHeaders, { baseOrigin: proxyBaseOrigin }),
      rawUrl: sub.url,
      source: sub.source,
    };
  });

  return JSON.stringify({
    ...base,
    streamUrl: primaryProxied,
    proxyStreamUrl: primaryProxied,
    rawStreamUrl: result.streamUrl,
    ...(primaryDl ? { downloadUrl: primaryDl } : {}),
    ...(result.downloadFileName
      ? { downloadFileName: result.downloadFileName }
      : {}),
    dubs: result.dubs,
    streams,
    subtitles,
  });
}

async function assertPublicTarget(
  targetUrl: string | null,
  res: ServerResponse,
  reqOrigin: string | null,
): Promise<string | null> {
  if (!targetUrl) {
    sendJson(res, 400, { error: "Missing url" }, reqOrigin);
    return null;
  }
  try {
    const parsed = new URL(targetUrl);
    if (
      (parsed.protocol !== "http:" && parsed.protocol !== "https:") ||
      parsed.username ||
      parsed.password
    ) {
      sendJson(
        res,
        403,
        { error: "Disallowed target URL scheme or credentials" },
        reqOrigin,
      );
      return null;
    }
    try {
      await assertSafeUrl(targetUrl);
      return targetUrl;
    } catch (ssrfErr) {
      const lowerHost = parsed.hostname.toLowerCase();
      const isForbiddenLiteral =
        lowerHost === "localhost" ||
        lowerHost === "metadata.google.internal" ||
        lowerHost === "instance-data" ||
        lowerHost.endsWith(".internal") ||
        lowerHost.endsWith(".local") ||
        lowerHost.endsWith(".lan") ||
        (isIP(lowerHost) !== 0 && isPrivateAddress(lowerHost));
      if (!isForbiddenLiteral) {
        const dohIps = await resolveViaDoh(lowerHost).catch(() => []);
        if (dohIps.length > 0 && dohIps.every((ip) => !isPrivateAddress(ip))) {
          return targetUrl;
        }
      }
      throw ssrfErr;
    }
  } catch (err) {
    const code = err instanceof BlockedUrlError ? 403 : 400;
    sendJson(res, code, { error: "Invalid or disallowed target URL" }, reqOrigin);
    return null;
  }
}

async function readBodyBuffer(
  req: IncomingMessage,
  maxBytes = 1024 * 1024,
): Promise<Buffer> {
  const chunks: Buffer[] = [];
  let total = 0;
  for await (const chunk of req) {
    const buf = Buffer.isBuffer(chunk) ? chunk : Buffer.from(chunk);
    total += buf.length;
    if (total > maxBytes) throw new Error("Request body too large");
    chunks.push(buf);
  }
  return Buffer.concat(chunks);
}

class LocalHttpServer {
  private server: http.Server | null = null;
  private port = PRIMARY_PORT;
  private running = false;
  private requestsServed = 0;
  private activeStreams = 0;
  private lastActivity = "Idle";
  private resolveCache = new Map<string, CachedResolve>();
  private listeners = new Set<(stats: LocalServerStats) => void>();
  private loggedFirstHealth = false;

  getBaseUrl(): string {
    return `http://127.0.0.1:${this.port}`;
  }

  isRunning(): boolean {
    return this.running;
  }

  getStats(): LocalServerStats {
    return {
      running: this.running,
      port: this.port,
      url: this.getBaseUrl(),
      lanIp: null,
      lanUrl: null,
      requestsServed: this.requestsServed,
      activeStreams: this.activeStreams,
      lastActivity: this.lastActivity,
      tokenCached: movieBoxResolver.hasValidCachedToken(),
      tokenExpiresAt: movieBoxResolver.cachedExpiry(),
    };
  }

  subscribe(cb: (stats: LocalServerStats) => void): () => void {
    this.listeners.add(cb);
    return () => {
      this.listeners.delete(cb);
    };
  }

  private notify(): void {
    const snap = this.getStats();
    for (const cb of this.listeners) {
      try {
        cb(snap);
      } catch {}
    }
  }

  async start(): Promise<boolean> {
    installGlobalDohDns();
    if (this.running && this.server) {
      this.notify();
      return true;
    }

    for (let port = PRIMARY_PORT; port <= MAX_PORT; port++) {
      const bound = await new Promise<http.Server | null>((resolve) => {
        const srv = http.createServer((req, res) => {
          void this.handleRequest(req, res);
        });
        srv.once("error", () => resolve(null));
        srv.listen(port, "127.0.0.1", () => resolve(srv));
      });
      if (bound) {
        this.server = bound;
        this.port = port;
        this.running = true;
        this.loggedFirstHealth = false;
        this.lastActivity = `Listening on 127.0.0.1:${port}`;
        process.env.ZENKAI_LOCAL_SERVER_URL = this.getBaseUrl();
        extensionRegistry.init();
        void extensionRegistry.preloadEnabledCs3Plugins();
        void (async () => {
          for (const repo of extensionRegistry.getRepos()) {
            if (repo.isBuiltin && repo.discoveredCount === 0) {
              await extensionRegistry.syncRepo(repo.id).catch(() => undefined);
            }
          }
        })();
        logBuffer.ok("Server", `Desktop Engine ready: ${this.getBaseUrl()}`);
        log.main.info(`Local bridge server started at ${this.getBaseUrl()}`);
        this.notify();
        return true;
      }
    }

    this.lastActivity = "Failed to bind loopback port";
    logBuffer.err("Server", "Failed to bind any port in 48912..48920");
    log.main.error("Local bridge server failed to bind port");
    this.notify();
    return false;
  }

  async stop(): Promise<void> {
    this.running = false;
    cs3Runtime.dispose();
    const srv = this.server;
    this.server = null;
    if (srv) {
      await new Promise<void>((resolve) => srv.close(() => resolve()));
    }
    this.lastActivity = "Stopped";
    logBuffer.warn("Server", "Local engine stopped");
    this.notify();
  }

  async restart(): Promise<LocalServerStats> {
    await this.stop();
    await this.start();
    return this.getStats();
  }

  private buildHealthPayload() {
    const stats = this.getStats();
    return {
      ok: true,
      active: true,
      service: "zenkai-helper",
      name: "Zenkai Desktop Engine",
      version: EXTENSION_VERSION,
      port: stats.port,
      url: stats.url,
      lanIp: null,
      lanUrl: null,
      capabilities: [
        "direct-cdn",
        "header-rewrite",
        "moviebox-direct",
        "moviebox-token",
        "cloudstream-movies",
        "hdhub4u",
        "moviesdrive",
        "bollyflix",
        "rogmovies",
        "bcdnxw-direct",
        "hakunaymatata-direct",
        "acdn-client",
        "direct-download",
        "cors-bypass",
        "hls-rewrite",
        "proxy-fetch",
        "anime-servers",
        "manga",
        "novel",
      ],
      stats: {
        requests: stats.requestsServed,
        activeStreams: stats.activeStreams,
        lastActivity: stats.lastActivity,
        tokenCached: stats.tokenCached,
        tokenExpiresAt: stats.tokenExpiresAt,
      },
    };
  }

  private buildDashboardHtml(origin: string): string {
    const stats = this.getStats();
    return `<!doctype html>
<html lang="en"><head><meta charset="utf-8"/><meta name="viewport" content="width=device-width,initial-scale=1"/>
<title>Zenkai Desktop Engine · Local Bridge</title>
<style>
  :root{--bg:#08080a;--card:#121319;--border:rgba(255,255,255,.09);--text:#f5f5f7;--muted:#9aa0ad;--ok:#10b981;--accent:#e50914}
  *{box-sizing:border-box}
  body{margin:0;min-height:100vh;background:var(--bg);color:var(--text);font-family:system-ui,-apple-system,Segoe UI,Roboto,sans-serif;padding:28px 18px}
  .wrap{max-width:760px;margin:0 auto}
  .card{background:var(--card);border:1px solid var(--border);border-radius:16px;padding:18px;margin-bottom:16px}
  .pill{display:inline-flex;align-items:center;gap:8px;padding:5px 12px;border-radius:999px;background:rgba(16,185,129,.12);color:#6ee7b7;font-size:12px;font-weight:700}
  code{background:#06070a;padding:2px 6px;border-radius:6px;color:#6ee7b7}
  pre{background:#06070a;border:1px solid var(--border);border-radius:12px;padding:12px;max-height:280px;overflow:auto;font-size:12px;white-space:pre-wrap}
</style></head><body><div class="wrap">
  <div class="card">
    <span class="pill">Online · Port ${stats.port}</span>
    <h1>Zenkai Desktop Local Engine</h1>
    <p style="color:var(--muted)">Built-in Companion v${EXTENSION_VERSION} + Direct Movie/Anime/Manga/Novel Bridge running at <code>${origin}</code></p>
    <p style="color:var(--muted);font-size:13px">Requests served: <b>${stats.requestsServed}</b> · Active streams: <b>${stats.activeStreams}</b> · Token cached: <b>${stats.tokenCached}</b></p>
  </div>
  <div class="card">
    <h2 style="font-size:13px;color:var(--muted);text-transform:uppercase;margin-top:0">Recent Activity Logs</h2>
    <pre>${logBuffer
      .snapshot()
      .slice(-30)
      .map((l) => `[${l.time}] [${l.level}] ${l.tag}: ${l.message}`)
      .join("\n") || "Ready."}</pre>
  </div>
</div></body></html>`;
  }

  async handleRequest(req: IncomingMessage, res: ServerResponse): Promise<void> {
    const reqOrigin =
      typeof req.headers.origin === "string" ? req.headers.origin : null;
    const method = (req.method ?? "GET").toUpperCase();
    const hostHeader =
      typeof req.headers.host === "string" &&
      req.headers.host &&
      !req.headers.host.startsWith("0.0.0.0")
        ? req.headers.host
        : `127.0.0.1:${this.port}`;
    const proxyBaseOrigin = `http://${hostHeader}`;

    if (method === "OPTIONS") {
      res.writeHead(204, {
        ...buildCorsHeaders(reqOrigin),
        "Access-Control-Max-Age": "86400",
        "Content-Length": "0",
      });
      res.end();
      return;
    }

    const rawUrl = req.url ?? "/";
    let parsedUrl: URL;
    try {
      parsedUrl = new URL(rawUrl, proxyBaseOrigin);
    } catch {
      sendJson(res, 400, { error: "Invalid URL" }, reqOrigin);
      return;
    }

    const pathname = parsedUrl.pathname;
    this.requestsServed++;

    try {
      if (pathname === "/") {
        if (!this.loggedFirstHealth) {
          this.loggedFirstHealth = true;
          logBuffer.info("Bridge", `Client connected (${reqOrigin || hostHeader})`);
        }
        const accept = String(req.headers.accept ?? "").toLowerCase();
        if (
          parsedUrl.searchParams.get("format")?.toLowerCase() === "json" ||
          accept.includes("application/json")
        ) {
          sendJson(res, 200, this.buildHealthPayload(), reqOrigin);
        } else {
          res.writeHead(200, {
            ...buildCorsHeaders(reqOrigin),
            "Content-Type": "text/html; charset=utf-8",
            "Cache-Control": "no-store",
          });
          res.end(this.buildDashboardHtml(proxyBaseOrigin));
        }
        return;
      }

      if (
        pathname === "/health" ||
        pathname === "/api/health" ||
        pathname === "/status"
      ) {
        if (!this.loggedFirstHealth) {
          this.loggedFirstHealth = true;
          logBuffer.info("Bridge", `Desktop client connected (${reqOrigin || "app"})`);
        }
        sendJson(res, 200, this.buildHealthPayload(), reqOrigin);
        return;
      }

      if (pathname === "/api/logs") {
        sendJson(res, 200, { ok: true, logs: logBuffer.snapshot() }, reqOrigin);
        return;
      }

      if (pathname === "/api/logs/clear" && method === "POST") {
        logBuffer.clear();
        sendJson(res, 200, { ok: true }, reqOrigin);
        return;
      }

      if (pathname === "/api/moviebox/token") {
        const force =
          parsedUrl.searchParams.get("force") === "1" ||
          parsedUrl.searchParams.get("refresh") === "1";
        this.lastActivity = force
          ? "Refreshing MovieBox auth token"
          : "Serving MovieBox auth token";
        this.notify();
        try {
          const snap = await movieBoxResolver.getTokenSnapshot(force);
          this.notify();
          sendJson(res, 200, snap, reqOrigin);
        } catch (err) {
          this.notify();
          sendJson(
            res,
            200,
            {
              success: false,
              error:
                err instanceof Error ? err.message : "Token bootstrap failed",
            },
            reqOrigin,
          );
        }
        return;
      }

      if (pathname === "/api/moviebox/sign") {
        const targetUrl = parsedUrl.searchParams.get("url") ?? "";
        if (!targetUrl.trim()) {
          sendJson(res, 400, { success: false, error: "Missing url" }, reqOrigin);
          return;
        }
        const reqMethod = parsedUrl.searchParams.get("method") ?? "GET";
        const reqBody = parsedUrl.searchParams.get("body");
        const signed = await movieBoxResolver.signRequest(
          reqMethod,
          targetUrl,
          reqBody,
        );
        sendJson(res, 200, signed, reqOrigin);
        return;
      }

      if (pathname === "/api/movies/servers" || pathname === "/api/providers") {
        sendJson(
          res,
          200,
          {
            success: true,
            servers: [
              { id: "moviebox", label: "MovieBox", tags: ["Direct", "Multi audio"] },
              { id: "hdhub4u", label: "HDHub4u", tags: ["Direct", "IMDb", "4K"] },
              {
                id: "moviesdrive",
                label: "MoviesDrive",
                tags: ["Direct", "IMDb", "4K"],
              },
              {
                id: "bollyflix",
                label: "Bollyflix",
                tags: ["Direct", "Hindi", "Dual Audio"],
              },
              {
                id: "rogmovies",
                label: "RogMovies",
                tags: ["Direct", "Bollywood", "CDN"],
              },
            ],
          },
          reqOrigin,
        );
        return;
      }

      if (pathname === "/api/movies/stream") {
        await this.handleMoviesStream(parsedUrl, res, reqOrigin, proxyBaseOrigin);
        return;
      }

      if (pathname === "/api/fetch") {
        await this.handleFetch(req, parsedUrl, res, reqOrigin);
        return;
      }

      if (pathname === "/proxy") {
        await this.handleProxy(req, parsedUrl, res, reqOrigin, proxyBaseOrigin);
        return;
      }

      if (pathname.startsWith("/api/extensions")) {
        await this.handleExtensionsApi(
          req,
          method,
          parsedUrl,
          res,
          reqOrigin,
          proxyBaseOrigin,
        );
        return;
      }

      // Delegate anime/manga/novel/tmdb/mapping/subtitles routes to shared Zenkai handler.js
      await this.delegateToWebHandler(req, parsedUrl, res, reqOrigin);
    } catch (err) {
      logBuffer.err(
        "Server",
        `Unhandled error on ${pathname}: ${err instanceof Error ? err.message : String(err)}`,
      );
      sendJson(res, 500, { error: "Internal local server error" }, reqOrigin);
    }
  }

  private async handleExtensionsApi(
    req: IncomingMessage,
    method: string,
    url: URL,
    res: ServerResponse,
    reqOrigin: string | null,
    proxyBaseOrigin: string,
  ): Promise<void> {
    const pathname = url.pathname;
    extensionRegistry.init();

    if (pathname === "/api/extensions/runtime") {
      const checkPing = url.searchParams.get("ping") === "1";
      const status = checkPing ? await cs3Runtime.ping() : cs3Runtime.getStatus();
      sendJson(res, 200, { ok: true, runtime: status }, reqOrigin);
      return;
    }

    if (pathname === "/api/extensions/curated") {
      sendJson(res, 200, { ok: true, items: CURATED_REPOS_CATALOG }, reqOrigin);
      return;
    }

    if (pathname === "/api/extensions/repos") {
      if (method === "GET") {
        sendJson(res, 200, { ok: true, repos: extensionRegistry.getRepos() }, reqOrigin);
        return;
      }
      if (method === "POST") {
        const body = await readJsonBody<{ url?: string; name?: string }>(req);
        try {
          const repo = await extensionRegistry.addRepo(body.url ?? "", body.name);
          sendJson(
            res,
            200,
            {
              ok: true,
              repo,
              repos: extensionRegistry.getRepos(),
              catalog: extensionRegistry.getCatalogEntries(),
              installed: extensionRegistry.getInstalled(),
            },
            reqOrigin,
          );
        } catch (err) {
          sendJson(
            res,
            400,
            { ok: false, error: err instanceof Error ? err.message : String(err) },
            reqOrigin,
          );
        }
        return;
      }
      if (method === "DELETE") {
        const id = url.searchParams.get("id") ?? "";
        await extensionRegistry.removeRepo(id);
        sendJson(
          res,
          200,
          {
            ok: true,
            repos: extensionRegistry.getRepos(),
            catalog: extensionRegistry.getCatalogEntries(),
          },
          reqOrigin,
        );
        return;
      }
    }

    if (pathname === "/api/extensions/repos/sync" && method === "POST") {
      const body = await readJsonBody<{ repoId?: string }>(req);
      const result = await extensionRegistry.syncRepo(body.repoId);
      sendJson(
        res,
        200,
        {
          ok: true,
          ...result,
          repos: extensionRegistry.getRepos(),
          catalog: extensionRegistry.getCatalogEntries(),
        },
        reqOrigin,
      );
      return;
    }

    if (pathname === "/api/extensions/sync-domains" && method === "POST") {
      const domains = await syncLiveDomainManifests();
      sendJson(res, 200, { ok: true, count: Object.keys(domains).length, domains }, reqOrigin);
      return;
    }

    if (pathname === "/api/extensions/catalog") {
      sendJson(
        res,
        200,
        { ok: true, items: extensionRegistry.getCatalogEntries() },
        reqOrigin,
      );
      return;
    }

    if (pathname === "/api/extensions/installed") {
      sendJson(
        res,
        200,
        { ok: true, items: extensionRegistry.getInstalled() },
        reqOrigin,
      );
      return;
    }

    if (pathname === "/api/extensions/install" && method === "POST") {
      const body = await readJsonBody<{
        url?: string;
        localPath?: string;
        entry?: ExternalRepoPluginEntry;
      }>(req);
      try {
        const plugin = await extensionRegistry.installFromUrlOrFile(body);
        sendJson(
          res,
          200,
          { ok: true, plugin, installed: extensionRegistry.getInstalled() },
          reqOrigin,
        );
      } catch (err) {
        sendJson(
          res,
          400,
          { ok: false, error: err instanceof Error ? err.message : String(err) },
          reqOrigin,
        );
      }
      return;
    }

    if (pathname === "/api/extensions/toggle" && method === "POST") {
      const body = await readJsonBody<{ serverId?: string; enabled?: boolean }>(req);
      const plugin = await extensionRegistry.setEnabled(
        body.serverId ?? "",
        Boolean(body.enabled),
      );
      sendJson(
        res,
        200,
        { ok: Boolean(plugin), plugin, installed: extensionRegistry.getInstalled() },
        reqOrigin,
      );
      return;
    }

    if (pathname === "/api/extensions/uninstall" && method === "POST") {
      const body = await readJsonBody<{ serverId?: string }>(req);
      await extensionRegistry.uninstall(body.serverId ?? "");
      sendJson(
        res,
        200,
        { ok: true, installed: extensionRegistry.getInstalled() },
        reqOrigin,
      );
      return;
    }

    if (pathname === "/api/extensions/sources") {
      const includeBuiltins = url.searchParams.get("includeBuiltins") !== "0";
      const sources = getActiveExtensionSources(includeBuiltins);
      sendJson(res, 200, { ok: true, sources }, reqOrigin);
      return;
    }

    if (pathname === "/api/extensions/filters") {
      const source = url.searchParams.get("source") ?? "";
      try {
        const filters = await getExtensionFilters(source);
        sendJson(res, 200, { ok: true, filters }, reqOrigin);
      } catch (err) {
        sendJson(
          res,
          200,
          { ok: false, filters: [], error: err instanceof Error ? err.message : String(err) },
          reqOrigin,
        );
      }
      return;
    }

    if (pathname === "/api/extensions/browse") {
      const source = url.searchParams.get("source") ?? "";
      const filterData = url.searchParams.get("filter") ?? "";
      const filterName = url.searchParams.get("name") ?? "";
      const apiName = url.searchParams.get("apiName") ?? "";
      const cat = url.searchParams.get("cat") ?? "";
      const page = Math.max(1, Number.parseInt(url.searchParams.get("page") ?? "1", 10) || 1);
      try {
        const categories = cat
          .split(",")
          .map((c) => c.trim())
          .filter(Boolean);
        const result = await browseExtension(source, filterData, filterName, page, apiName, categories);
        sendJson(res, 200, { ok: true, ...result }, reqOrigin);
      } catch (err) {
        sendJson(
          res,
          200,
          { ok: false, items: [], hasMore: false, error: err instanceof Error ? err.message : String(err) },
          reqOrigin,
        );
      }
      return;
    }

    if (pathname === "/api/extensions/search") {
      const q = url.searchParams.get("q") ?? "";
      const source = url.searchParams.get("source") ?? "";
      const category = url.searchParams.get("category") ?? url.searchParams.get("cat") ?? "All";
      const includeBuiltins = url.searchParams.get("includeBuiltins") !== "0";
      const categories = category
        .split(",")
        .map((c) => c.trim())
        .filter(Boolean);
      try {
        if (source) {
          const items = q.trim()
            ? await searchExtension(source, q, categories)
            : (await browseExtension(source, "", "", 1, "", categories)).items;
          sendJson(res, 200, { ok: true, items }, reqOrigin);
        } else {
          const sections = await searchOrBrowseAllExtensions({
            query: q,
            category,
            categories,
            includeBuiltins,
          });
          sendJson(res, 200, { ok: true, sections }, reqOrigin);
        }
      } catch (err) {
        sendJson(
          res,
          200,
          { ok: false, items: [], sections: [], error: err instanceof Error ? err.message : String(err) },
          reqOrigin,
        );
      }
      return;
    }

    if (pathname === "/api/extensions/resolve-stream") {
      const server = (url.searchParams.get("server") ?? "").trim();
      const title = (url.searchParams.get("title") ?? "").trim();
      const rawType = (url.searchParams.get("type") ?? "movie").toLowerCase();
      const type: "movie" | "tv" | "anime" =
        rawType === "anime" ? "anime" : rawType === "tv" ? "tv" : "movie";
      const season = Math.max(1, Number.parseInt(url.searchParams.get("s") ?? "1", 10) || 1);
      const episode = Math.max(
        1,
        Number.parseInt(url.searchParams.get("e") ?? url.searchParams.get("ep") ?? "1", 10) || 1,
      );
      const tmdbId = Number.parseInt(url.searchParams.get("tmdbId") ?? url.searchParams.get("id") ?? "0", 10) || 0;
      const imdbId = url.searchParams.get("imdb")?.trim() || null;
      const year = url.searchParams.get("year")?.trim() || null;
      const audio: "sub" | "dub" =
        url.searchParams.get("audio")?.toLowerCase() === "dub" ? "dub" : "sub";
      const itemUrl = (url.searchParams.get("itemUrl") ?? url.searchParams.get("url") ?? "").trim() || undefined;
      const apiName = url.searchParams.get("apiName")?.trim() || undefined;
      const dub = url.searchParams.get("dub")?.trim() || undefined;
      const searchQuery = url.searchParams.get("searchQuery")?.trim() || undefined;
      const fresh = url.searchParams.get("fresh") === "1";

      const cacheKey = `extstream|${proxyBaseOrigin}|${server}:${type}:${tmdbId}:${title}:${season}:${episode}:${audio}:${itemUrl ?? ""}:${apiName ?? ""}:${dub ?? ""}:${searchQuery ?? ""}`;
      if (!fresh) {
        const hit = this.resolveCache.get(cacheKey);
        if (hit && Date.now() - hit.timestampMs < STREAM_CACHE_TTL_MS) {
          sendJson(res, 200, hit.payload, reqOrigin);
          return;
        }
      }
      const result = await resolveExtensionStreamsForTitle({
        serverId: server,
        title,
        type,
        season,
        episode,
        year,
        tmdbId,
        imdbId,
        audio,
        itemUrl,
        apiName,
        dub,
        searchQuery,
      });
      const payload = serializeStreamResult(result, proxyBaseOrigin);
      if (result.success && result.streams.length > 0) {
        this.resolveCache.set(cacheKey, { timestampMs: Date.now(), payload });
      }
      sendJson(res, 200, payload, reqOrigin);
      return;
    }

    if (pathname === "/api/extensions/load") {
      const body: Record<string, unknown> =
        method === "POST"
          ? await readJsonBody<Record<string, unknown>>(req).catch(() => ({}))
          : {};
      const source = String(body.source ?? url.searchParams.get("source") ?? "");
      const itemUrl = String(body.url ?? url.searchParams.get("url") ?? "");
      const title = String(body.title ?? url.searchParams.get("title") ?? "");
      const type = String(body.type ?? url.searchParams.get("type") ?? "movie");
      const apiName = String(body.apiName ?? url.searchParams.get("apiName") ?? "");
      try {
        const detail = await loadExtensionDetail(source, itemUrl, title, type, apiName);
        sendJson(res, 200, { ok: true, detail }, reqOrigin);
      } catch (err) {
        sendJson(
          res,
          200,
          { ok: false, error: err instanceof Error ? err.message : String(err) },
          reqOrigin,
        );
      }
      return;
    }

    if (pathname === "/api/extensions/links") {
      const body: Record<string, unknown> =
        method === "POST"
          ? await readJsonBody<Record<string, unknown>>(req).catch(() => ({}))
          : {};
      const source = String(body.source ?? url.searchParams.get("source") ?? "");
      const data = String(body.data ?? url.searchParams.get("data") ?? "");
      const apiName = String(body.apiName ?? url.searchParams.get("apiName") ?? "");
      const tmdbId =
        Number.parseInt(String(body.tmdbId ?? url.searchParams.get("tmdbId") ?? "0"), 10) || 0;
      const typeRaw = String(body.type ?? url.searchParams.get("type") ?? "movie");
      const type = typeRaw.toLowerCase() === "tv" ? "tv" : "movie";
      const season = Math.max(
        1,
        Number.parseInt(String(body.s ?? body.season ?? url.searchParams.get("s") ?? "1"), 10) ||
          1,
      );
      const episode = Math.max(
        1,
        Number.parseInt(String(body.e ?? body.episode ?? url.searchParams.get("e") ?? "1"), 10) ||
          1,
      );
      const title = String(body.title ?? url.searchParams.get("title") ?? "");
      try {
        const result = await loadExtensionLinks(
          source,
          data,
          proxyBaseOrigin,
          apiName,
          tmdbId,
          type,
          season,
          episode,
          title,
        );
        sendJson(res, 200, result, reqOrigin);
      } catch (err) {
        sendJson(
          res,
          200,
          {
            success: false,
            streams: [],
            subtitles: [],
            error: err instanceof Error ? err.message : String(err),
          },
          reqOrigin,
        );
      }
      return;
    }

    sendJson(res, 404, { ok: false, error: `Unknown extension route: ${pathname}` }, reqOrigin);
  }

  private async handleMoviesStream(
    url: URL,
    res: ServerResponse,
    reqOrigin: string | null,
    proxyBaseOrigin: string,
  ): Promise<void> {
    const tmdbId = Number.parseInt(url.searchParams.get("id") ?? "0", 10) || 0;
    const type =
      url.searchParams.get("type")?.toLowerCase() === "tv" ? "tv" : "movie";
    const season = Math.max(
      1,
      Number.parseInt(
        url.searchParams.get("s") ?? url.searchParams.get("season") ?? "1",
        10,
      ) || 1,
    );
    const episode = Math.max(
      1,
      Number.parseInt(
        url.searchParams.get("e") ?? url.searchParams.get("episode") ?? "1",
        10,
      ) || 1,
    );
    const title = url.searchParams.get("title")?.trim() || null;
    const year = url.searchParams.get("year")?.trim() || null;
    const dubId = url.searchParams.get("dub")?.trim() || null;
    const imdbId = url.searchParams.get("imdb")?.trim() || null;
    const extItemUrl = (url.searchParams.get("itemUrl") ?? "").trim() || undefined;
    const extApiName = url.searchParams.get("apiName")?.trim() || undefined;
    const extSearchQuery = url.searchParams.get("searchQuery")?.trim() || undefined;
    const rawServer = (url.searchParams.get("server") ?? "moviebox")
      .trim()
      .toLowerCase();
    const fresh = url.searchParams.get("fresh") === "1";
    const regionalParam = url.searchParams.get("regional")?.toLowerCase();
    const regional =
      regionalParam === "true" ||
      regionalParam === "1" ||
      rawServer === "moviebox-regional";
    const server =
      rawServer === "moviebox-regional" ? "moviebox" : rawServer;

    if (tmdbId <= 0 && !title && !extItemUrl && !extSearchQuery) {
      sendJson(
        res,
        400,
        { success: false, error: "Missing id or title" },
        reqOrigin,
      );
      return;
    }

    const cacheKey = `${proxyBaseOrigin}|${server}:${tmdbId}:${type}:${season}:${episode}:${dubId ?? ""}:${regional}:${extItemUrl ?? ""}:${extSearchQuery ?? ""}`;
    if (!fresh) {
      const hit = this.resolveCache.get(cacheKey);
      if (hit && Date.now() - hit.timestampMs < STREAM_CACHE_TTL_MS) {
        this.lastActivity = `Served cached ${server} stream (${title ?? tmdbId})`;
        logBuffer.info("Resolve", `Cache hit ${server}: ${title ?? `TMDB #${tmdbId}`}`);
        this.notify();
        sendJson(res, 200, hit.payload, reqOrigin);
        return;
      }
    } else {
      this.resolveCache.delete(cacheKey);
      if (server === "moviebox") movieBoxResolver.invalidateToken();
    }

    this.lastActivity = `Resolving ${server}: ${title ?? `TMDB #${tmdbId}`}`;
    logBuffer.info(
      "Resolve",
      `Fetching ${server} for '${title ?? `TMDB #${tmdbId}`}' (${type} S${season}E${episode})`,
    );
    this.notify();

    const runResolveOnce = async (): Promise<HelperStreamResult> => {
      try {
        const installedExt = extensionRegistry.findInstalledByServerId(rawServer);
        if (installedExt) {
          return await resolveExtensionStreamsForTitle({
            serverId: installedExt.serverId,
            title: title ?? "",
            type,
            season,
            episode,
            year,
            tmdbId,
            imdbId,
            itemUrl: extItemUrl,
            apiName: extApiName,
            dub: dubId ?? undefined,
            searchQuery: extSearchQuery,
          });
        }
        if (/^(cs3_|stremio_|js_)/i.test(rawServer)) {
          return {
            success: false,
            server: rawServer,
            title: title ?? "",
            streamUrl: "",
            quality: "Auto",
            format: "mp4",
            dubs: [],
            streams: [],
            subtitles: [],
            headers: {},
            referer: "",
            error: `Extension '${rawServer}' is not installed or is disabled.`,
          };
        }
        if (
          server === "hdhub4u" ||
          server === "moviesdrive" ||
          server === "bollyflix" ||
          server === "rogmovies"
        ) {
          return (
            (await cloudStreamProviders.resolveByServer({
              serverId: server,
              tmdbId,
              type,
              season,
              episode,
              title,
              imdbId,
            })) ?? {
              success: false,
              server,
              title: title ?? "",
              streamUrl: "",
              quality: "Auto",
              format: "mp4",
              dubs: [],
              streams: [],
              subtitles: [],
              headers: {},
              referer: "",
              error: `${server} found no playable streams for this title.`,
            }
          );
        }
        return await movieBoxResolver.resolveStream({
          tmdbId,
          type,
          season,
          episode,
          title,
          year,
          dubId,
          imdbId,
          regional,
        });
      } catch (err) {
        return {
          success: false,
          server,
          title: title ?? "",
          streamUrl: "",
          quality: "Auto",
          format: "mp4",
          dubs: [],
          streams: [],
          subtitles: [],
          headers: {},
          referer: "",
          error: err instanceof Error ? err.message : "Stream extraction failed",
        };
      }
    };

    let result = await runResolveOnce();
    if (!result.success || result.streams.length === 0) {
      logBuffer.warn(
        "Resolve",
        `${server} 1st attempt failed (${result.error ?? "empty"}), auto-retrying...`,
      );
      if (server === "moviebox") movieBoxResolver.invalidateToken();
      result = await runResolveOnce();
    }

    const payload = serializeStreamResult(result, proxyBaseOrigin);
    if (result.success && result.streams.length > 0) {
      this.resolveCache.set(cacheKey, {
        timestampMs: Date.now(),
        payload,
      });
      this.lastActivity = `Ready (${server}): ${result.title}`;
      logBuffer.ok(
        "Resolve",
        `${server} ready: ${result.streams.length} stream(s), top=${result.quality}`,
      );
    } else {
      this.lastActivity = `Failed (${server}): ${result.error ?? "No stream"}`;
      logBuffer.err(
        "Resolve",
        `${server} failed: ${result.error ?? "No playable stream"}`,
      );
    }

    this.notify();
    sendJson(res, 200, payload, reqOrigin);
  }

  private async handleFetch(
    req: IncomingMessage,
    url: URL,
    res: ServerResponse,
    reqOrigin: string | null,
  ): Promise<void> {
    const targetUrl = await assertPublicTarget(
      url.searchParams.get("url"),
      res,
      reqOrigin,
    );
    if (!targetUrl) return;

    const headers = mergeUpstreamHeaders(
      targetUrl,
      url.searchParams.get("headers"),
      url.searchParams.get("referer"),
      url.searchParams.get("origin"),
      url.searchParams.get("ua"),
    );
    const hasAccept = Object.keys(headers).some(
      (k) => k.toLowerCase() === "accept",
    );
    if (!hasAccept && typeof req.headers.accept === "string") {
      headers.Accept = req.headers.accept;
    }

    const method = (req.method ?? "GET").toUpperCase();
    const bodyBuf =
      method === "POST" || method === "PUT"
        ? await readBodyBuffer(req)
        : undefined;
    if (bodyBuf && typeof req.headers["content-type"] === "string") {
      headers["Content-Type"] = req.headers["content-type"];
    }

    try {
      const upstream = await fetch(targetUrl, {
        method: method === "POST" ? "POST" : "GET",
        headers,
        body: bodyBuf ? new Uint8Array(bodyBuf) : undefined,
        signal: AbortSignal.timeout(20000),
      });
      const bytes = Buffer.from(await upstream.arrayBuffer());
      const contentType =
        upstream.headers.get("content-type") ?? "application/octet-stream";
      res.writeHead(upstream.status, {
        ...buildCorsHeaders(reqOrigin),
        "Content-Type": contentType,
        "Content-Length": String(bytes.length),
        "Cache-Control": "no-store",
      });
      res.end(bytes);
    } catch (err) {
      sendJson(
        res,
        502,
        { error: `Fetch failed: ${err instanceof Error ? err.message : String(err)}` },
        reqOrigin,
      );
    }
  }

  private async handleProxy(
    req: IncomingMessage,
    url: URL,
    res: ServerResponse,
    reqOrigin: string | null,
    proxyBaseOrigin: string,
  ): Promise<void> {
    const rawTargetUrl = await assertPublicTarget(
      url.searchParams.get("url"),
      res,
      reqOrigin,
    );
    if (!rawTargetUrl) return;
    const targetUrl = rawTargetUrl.split("#")[0];

    const dl = url.searchParams.get("dl") === "1";
    const fileName = url.searchParams.get("fn")?.trim() || null;
    const headers = mergeUpstreamHeaders(
      targetUrl,
      url.searchParams.get("headers"),
      url.searchParams.get("referer"),
      url.searchParams.get("origin"),
      url.searchParams.get("ua"),
    );
    headers.Accept = "*/*";
    headers["Accept-Encoding"] = "identity";
    if (typeof req.headers.range === "string" && req.headers.range) {
      headers.Range = req.headers.range;
    }

    const method = (req.method ?? "GET").toUpperCase();
    this.activeStreams++;
    let headersSent = false;
    const ac = new AbortController();
    req.on("close", () => ac.abort());

    try {
      let upstream = await fetch(targetUrl, {
        method: method === "HEAD" ? "HEAD" : "GET",
        headers,
        signal: ac.signal,
      });

      if (
        !upstream.ok &&
        (upstream.status === 401 ||
          upstream.status === 403 ||
          upstream.status === 428 ||
          upstream.status === 429) &&
        !ac.signal.aborted
      ) {
        const retryAttempts: Array<Record<string, string>> = [];
        if (Object.keys(headers).some((k) => k.toLowerCase() === "origin")) {
          const noOrigin: Record<string, string> = {};
          for (const [k, v] of Object.entries(headers)) {
            if (k.toLowerCase() !== "origin") noOrigin[k] = v;
          }
          retryAttempts.push(noOrigin);
        }
        try {
          const refFallback = new URL(targetUrl).origin + "/";
          const sameOriginHdrs: Record<string, string> = {};
          for (const [k, v] of Object.entries(headers)) {
            if (k.toLowerCase() !== "origin" && k.toLowerCase() !== "referer") {
              sameOriginHdrs[k] = v;
            }
          }
          retryAttempts.push({ ...sameOriginHdrs, Referer: refFallback });
          retryAttempts.push(sameOriginHdrs);
        } catch {}

        for (const rHdrs of retryAttempts) {
          if (ac.signal.aborted) break;
          try {
            const candidate = await fetch(targetUrl, {
              method: method === "HEAD" ? "HEAD" : "GET",
              headers: rHdrs,
              signal: ac.signal,
            });
            if (candidate.ok || candidate.status === 206) {
              try {
                await upstream.body?.cancel();
              } catch {}
              upstream = candidate;
              for (const k of Object.keys(headers)) delete headers[k];
              Object.assign(headers, rHdrs);
              break;
            }
            try {
              await candidate.body?.cancel();
            } catch {}
          } catch {}
        }
      }

      const rawCt =
        upstream.headers.get("content-type") ?? "application/octet-stream";
      const lowerCt = rawCt.toLowerCase();
      const lowerPath = targetUrl.split("?")[0].toLowerCase();
      const fmtHint = (url.searchParams.get("fmt") ?? "").toLowerCase();
      const isDefinitePlaylist =
        lowerCt.includes("mpegurl") ||
        lowerPath.endsWith(".m3u8") ||
        lowerPath.endsWith(".m3u");
      const isPlaylistCandidate =
        isDefinitePlaylist ||
        fmtHint === "hls" ||
        lowerPath.includes("/m3u8/") ||
        lowerCt.startsWith("text/plain");

      let prefetchedChunks: Buffer[] | null = null;
      let shouldRewritePlaylist = isDefinitePlaylist;

      if (isPlaylistCandidate && !isDefinitePlaylist && !dl && upstream.ok && method !== "HEAD" && upstream.body) {
        const reader = upstream.body.getReader();
        const firstBufs: Buffer[] = [];
        let firstLen = 0;
        while (firstLen < 64) {
          const { done, value } = await reader.read();
          if (done) break;
          if (value && value.byteLength > 0) {
            const b = Buffer.from(value);
            firstBufs.push(b);
            firstLen += b.length;
            const probeStr = Buffer.concat(firstBufs).toString("utf8").trimStart();
            if (probeStr.length >= 7) {
              if (probeStr.startsWith("#EXTM3U")) {
                shouldRewritePlaylist = true;
              }
              break;
            }
          }
        }
        if (shouldRewritePlaylist) {
          while (true) {
            const { done, value } = await reader.read();
            if (done) break;
            if (value && value.byteLength > 0) firstBufs.push(Buffer.from(value));
          }
          const m3u8Text = Buffer.concat(firstBufs).toString("utf8");
          const rewritten = rewriteM3u8(m3u8Text, targetUrl, headers, proxyBaseOrigin);
          const bytes = Buffer.from(rewritten, "utf8");
          headersSent = true;
          res.writeHead(200, {
            ...buildCorsHeaders(reqOrigin),
            "Content-Type": "application/vnd.apple.mpegurl",
            "Content-Length": String(bytes.length),
            "Cache-Control": "no-cache",
          });
          res.end(bytes);
          return;
        }
        // Not actually an M3U8 playlist — forward buffered prefix then remaining reader chunks
        prefetchedChunks = firstBufs;
        headersSent = true;
        const passthroughHeaders: Record<string, string> = {
          ...buildCorsHeaders(reqOrigin),
          "Content-Type": lowerCt.includes("octet-stream") && fmtHint === "mkv"
            ? "video/x-matroska"
            : lowerCt.includes("octet-stream") && fmtHint === "mp4"
              ? "video/mp4"
              : rawCt,
          "Accept-Ranges": upstream.headers.get("accept-ranges") ?? "bytes",
        };
        const cl0 = upstream.headers.get("content-length");
        if (cl0) passthroughHeaders["Content-Length"] = cl0;
        const cr0 = upstream.headers.get("content-range");
        if (cr0) passthroughHeaders["Content-Range"] = cr0;
        res.writeHead(upstream.status, passthroughHeaders);
        try {
          for (const chunk of prefetchedChunks) {
            if (res.writableEnded || ac.signal.aborted) break;
            if (!res.write(chunk)) {
              await new Promise<void>((resolve) => res.once("drain", resolve));
            }
          }
          while (!res.writableEnded && !ac.signal.aborted) {
            const { done, value } = await reader.read();
            if (done || res.writableEnded || ac.signal.aborted) break;
            if (value) {
              const buf = Buffer.from(value);
              if (!res.write(buf)) {
                await new Promise<void>((resolve) => res.once("drain", resolve));
              }
            }
          }
        } finally {
          try {
            await reader.cancel();
          } catch {}
          if (!res.writableEnded) res.end();
        }
        return;
      }

      if (shouldRewritePlaylist && upstream.ok && method !== "HEAD" && !dl) {
        const m3u8Text = await upstream.text();
        const rewritten = rewriteM3u8(
          m3u8Text,
          targetUrl,
          headers,
          proxyBaseOrigin,
        );
        const bytes = Buffer.from(rewritten, "utf8");
        headersSent = true;
        res.writeHead(200, {
          ...buildCorsHeaders(reqOrigin),
          "Content-Type": "application/vnd.apple.mpegurl",
          "Content-Length": String(bytes.length),
          "Cache-Control": "no-cache",
        });
        res.end(bytes);
        return;
      }

      let contentType = rawCt;
      if (rawCt.toLowerCase().includes("octet-stream")) {
        if (fmtHint === "mkv" || lowerPath.endsWith(".mkv")) {
          contentType = "video/x-matroska";
        } else if (fmtHint === "webm" || lowerPath.endsWith(".webm")) {
          contentType = "video/webm";
        } else if (fmtHint === "mp4" || lowerPath.endsWith(".mp4")) {
          contentType = "video/mp4";
        }
      }

      const outHeaders: Record<string, string> = {
        ...buildCorsHeaders(reqOrigin),
        "Content-Type": contentType,
        "Accept-Ranges": upstream.headers.get("accept-ranges") ?? "bytes",
      };
      const cl = upstream.headers.get("content-length");
      if (cl) outHeaders["Content-Length"] = cl;
      const cr = upstream.headers.get("content-range");
      if (cr) outHeaders["Content-Range"] = cr;
      if (dl) {
        const safeFn = (fileName ?? "video.mp4").replace(
          /[^a-zA-Z0-9._()\[\] -]/g,
          "_",
        );
        outHeaders["Content-Disposition"] = `attachment; filename="${safeFn}"`;
      }

      headersSent = true;
      res.writeHead(upstream.status, outHeaders);
      if (method === "HEAD" || !upstream.body) {
        res.end();
        return;
      }

      const nodeStream = Readable.fromWeb(
        upstream.body as unknown as import("node:stream/web").ReadableStream,
      );
      nodeStream.on("error", () => {
        if (!res.writableEnded) res.end();
      });
      nodeStream.pipe(res);
      await new Promise<void>((resolve) => {
        res.on("close", resolve);
        res.on("finish", resolve);
      });
    } catch {
      if (!headersSent) {
        sendJson(
          res,
          502,
          { error: "Upstream stream connection interrupted" },
          reqOrigin,
        );
      }
    } finally {
      this.activeStreams = Math.max(0, this.activeStreams - 1);
    }
  }

  private async delegateToWebHandler(
    req: IncomingMessage,
    parsedUrl: URL,
    res: ServerResponse,
    reqOrigin: string | null,
  ): Promise<void> {
    const method = (req.method ?? "GET").toUpperCase();
    const hdrs = new Headers();
    for (const [k, v] of Object.entries(req.headers)) {
      if (typeof v === "string") hdrs.set(k, v);
      else if (Array.isArray(v)) hdrs.set(k, v.join(", "));
    }
    const barrier = process.env.ZENKAI_BARRIER ?? "";
    if (barrier) hdrs.set("X-Zenkai-Barrier", barrier);

    const hasBody = method !== "GET" && method !== "HEAD" && method !== "OPTIONS";
    const bodyBuf = hasBody ? await readBodyBuffer(req) : undefined;
    const webReq = new Request(parsedUrl.toString(), {
      method,
      headers: hdrs,
      body: bodyBuf ? new Uint8Array(bodyBuf) : undefined,
    });

    const webRes = await handleWebApi(webReq, {
      ...process.env,
      IS_DEV: "1",
    });

    if (!webRes) {
      sendJson(res, 404, { error: "Route not found" }, reqOrigin);
      return;
    }

    const outHeaders: Record<string, string> = {};
    webRes.headers.forEach((value: string, key: string) => {
      outHeaders[key] = value;
    });
    if (!outHeaders["access-control-allow-origin"]) {
      Object.assign(outHeaders, buildCorsHeaders(reqOrigin));
    }

    res.writeHead(webRes.status, outHeaders);
    if (!webRes.body || method === "HEAD") {
      res.end();
      return;
    }
    const stream = Readable.fromWeb(
      webRes.body as unknown as import("node:stream/web").ReadableStream,
    );
    stream.on("error", () => {
      if (!res.writableEnded) res.end();
    });
    stream.pipe(res);
  }
}

export const localServer = new LocalHttpServer();
