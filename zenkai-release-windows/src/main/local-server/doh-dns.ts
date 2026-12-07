import dns from "node:dns";
import dnsPromises from "node:dns/promises";
import http from "node:http";
import https from "node:https";
import net from "node:net";
import { Readable } from "node:stream";
import zlib from "node:zlib";
// @ts-expect-error JS module resolved cleanly by Vite bundler
import { isPrivateAddress } from "../../../server/ssrf.js";

const DOH_CACHE_TTL_MS = 5 * 60 * 1000;
const BAD_IP_TTL_MS = 10 * 60 * 1000;
const PROVIDER_COOLDOWN_MS = 15 * 1000;

const KNOWN_SINKHOLE_PREFIXES = ["49.44.79."];

const DOH_PROVIDERS = [
  {
    name: "Cloudflare",
    url: (h: string) => `https://1.1.1.1/dns-query?name=${encodeURIComponent(h)}&type=A`,
  },
  {
    name: "Cloudflare-2",
    url: (h: string) => `https://1.0.0.1/dns-query?name=${encodeURIComponent(h)}&type=A`,
  },
  {
    name: "Google",
    url: (h: string) => `https://8.8.8.8/resolve?name=${encodeURIComponent(h)}&type=A`,
  },
  {
    name: "Quad9",
    url: (h: string) => `https://9.9.9.9:5053/dns-query?name=${encodeURIComponent(h)}&type=A`,
  },
];

interface CachedDnsEntry {
  ips: string[];
  expiresAtMs: number;
}

const dohCache = new Map<string, CachedDnsEntry>();
const badIpMap = new Map<string, number>();
const providerCooldownUntil = new Map<string, number>();
const originalFetch = globalThis.fetch.bind(globalThis);
let globalDohInstalled = false;

export function isKnownSinkholeIp(ip: string): boolean {
  if (!ip) return true;
  if (isPrivateAddress(ip)) return true;
  return KNOWN_SINKHOLE_PREFIXES.some((prefix) => ip.startsWith(prefix));
}

function badIpKey(hostname: string, ip: string): string {
  return `${hostname.toLowerCase()}|${ip}`;
}

export function markBadHostIp(hostname: string, ip: string): void {
  if (!hostname || !ip || net.isIP(ip) === 0) return;
  if (isPrivateAddress(ip)) return;
  badIpMap.set(badIpKey(hostname, ip), Date.now() + BAD_IP_TTL_MS);
  const cached = dohCache.get(hostname.toLowerCase());
  if (cached) {
    const filtered = cached.ips.filter((x) => x !== ip);
    if (filtered.length > 0) cached.ips = filtered;
    else dohCache.delete(hostname.toLowerCase());
  }
}

function isBadIpForHost(hostname: string, ip: string): boolean {
  const exp = badIpMap.get(badIpKey(hostname, ip));
  if (!exp) return false;
  if (Date.now() > exp) {
    badIpMap.delete(badIpKey(hostname, ip));
    return false;
  }
  return true;
}

export async function resolveViaDoh(hostname: string): Promise<string[]> {
  const lower = hostname.trim().toLowerCase();
  if (!lower || net.isIP(lower) !== 0 || lower === "localhost" || lower.endsWith(".local")) {
    return [];
  }

  const now = Date.now();
  const cached = dohCache.get(lower);
  if (cached && cached.expiresAtMs > now) {
    const valid = cached.ips.filter((ip) => !isBadIpForHost(lower, ip));
    if (valid.length > 0) return valid;
  }

  for (const provider of DOH_PROVIDERS) {
    const cd = providerCooldownUntil.get(provider.name) ?? 0;
    if (now < cd) continue;
    try {
      const resp = await originalFetch(provider.url(lower), {
        headers: { Accept: "application/dns-json" },
        signal: AbortSignal.timeout(2500),
      });
      if (!resp.ok) {
        providerCooldownUntil.set(provider.name, Date.now() + PROVIDER_COOLDOWN_MS);
        continue;
      }
      const json = (await resp.json()) as {
        Answer?: Array<{ type?: number; data?: string }>;
      };
      const ips = Array.from(
        new Set(
          (json.Answer ?? [])
            .filter((a) => a.type === 1 && typeof a.data === "string")
            .map((a) => a.data!.trim())
            .filter(
              (ip) =>
                net.isIPv4(ip) &&
                !isKnownSinkholeIp(ip) &&
                !isBadIpForHost(lower, ip),
            ),
        ),
      );
      if (ips.length > 0) {
        dohCache.set(lower, { ips, expiresAtMs: Date.now() + DOH_CACHE_TTL_MS });
        return ips;
      }
      // NXDOMAIN / empty answer -> try next provider without penalizing this provider globally
    } catch {
      providerCooldownUntil.set(provider.name, Date.now() + PROVIDER_COOLDOWN_MS);
    }
  }

  return [];
}

export async function resolveHostWithAutoDoh(
  hostname: string,
  opts?: { forceDoh?: boolean },
): Promise<{ ips: string[]; source: "literal" | "cache" | "system" | "doh" }> {
  const lower = hostname.trim().toLowerCase();
  if (!lower) throw new Error("Empty hostname");
  if (net.isIP(lower) !== 0) {
    return { ips: [lower], source: "literal" };
  }
  if (lower === "localhost" || lower.endsWith(".local") || lower.endsWith(".lan") || lower.endsWith(".internal")) {
    const sys = await dnsPromises.lookup(lower, { all: true });
    return { ips: sys.map((r) => r.address), source: "system" };
  }

  const now = Date.now();
  const cached = dohCache.get(lower);
  if (cached && cached.expiresAtMs > now) {
    const valid = cached.ips.filter((ip) => !isBadIpForHost(lower, ip));
    if (valid.length > 0) return { ips: valid, source: "cache" };
  }

  if (!opts?.forceDoh) {
    try {
      const sysRecords = await Promise.race([
        dnsPromises.lookup(lower, { all: true, verbatim: false }),
        new Promise<never>((_, reject) =>
          setTimeout(() => reject(new Error("SYS_DNS_TIMEOUT")), 1500),
        ),
      ]);
      const cleanSys = sysRecords
        .map((r) => r.address)
        .filter((ip) => !isKnownSinkholeIp(ip) && !isBadIpForHost(lower, ip));
      if (cleanSys.length > 0 && sysRecords.every((r) => !isKnownSinkholeIp(r.address))) {
        return { ips: cleanSys, source: "system" };
      }
    } catch {
      // Fall through to DoH on system DNS timeout/failure
    }
  }

  const dohIps = await resolveViaDoh(lower);
  if (dohIps.length > 0) {
    return { ips: dohIps, source: "doh" };
  }

  const fallback = await dnsPromises.lookup(lower, { all: true });
  return { ips: fallback.map((r) => r.address), source: "system" };
}

export function createDohLookupFunction(
  forceDoh = false,
): NonNullable<http.AgentOptions["lookup"]> {
  return (hostname, options, callback) => {
    const opts = typeof options === "function" ? {} : options ?? {};
    const cb = (typeof options === "function" ? options : callback) as (
      err: NodeJS.ErrnoException | null,
      address: string | dns.LookupAddress[],
      family?: number,
    ) => void;
    const wantAll = Boolean((opts as { all?: boolean }).all);

    resolveHostWithAutoDoh(hostname, { forceDoh })
      .then(({ ips }) => {
        if (!ips.length) {
          cb(Object.assign(new Error(`ENOTFOUND ${hostname}`), { code: "ENOTFOUND" }), wantAll ? [] : "", 4);
          return;
        }
        if (wantAll) {
          cb(
            null,
            ips.map((addr) => ({ address: addr, family: net.isIPv6(addr) ? 6 : 4 })),
          );
        } else {
          const picked = ips[0];
          cb(null, picked, net.isIPv6(picked) ? 6 : 4);
        }
      })
      .catch((err) => {
        cb(err as NodeJS.ErrnoException, wantAll ? [] : "", 4);
      });
  };
}

function normalizeHeadersToRecord(initHeaders?: HeadersInit): Record<string, string> {
  const out: Record<string, string> = {};
  if (!initHeaders) return out;
  if (initHeaders instanceof Headers) {
    initHeaders.forEach((v, k) => {
      out[k] = v;
    });
  } else if (Array.isArray(initHeaders)) {
    for (const [k, v] of initHeaders) {
      if (k) out[k] = v;
    }
  } else {
    for (const [k, v] of Object.entries(initHeaders)) {
      if (v !== undefined && v !== null) out[k] = String(v);
    }
  }
  return out;
}

async function readRequestBodyBuffer(body: BodyInit | null | undefined): Promise<Buffer | undefined> {
  if (body == null) return undefined;
  if (typeof body === "string") return Buffer.from(body, "utf8");
  if (Buffer.isBuffer(body)) return body;
  if (body instanceof Uint8Array) return Buffer.from(body);
  if (body instanceof ArrayBuffer) return Buffer.from(body);
  if (body instanceof URLSearchParams) return Buffer.from(body.toString(), "utf8");
  const arrBuf = await new Response(body).arrayBuffer();
  return Buffer.from(arrBuf);
}

async function singleIpHttpRequest(
  targetUrl: string,
  resolvedIp: string,
  method: string,
  reqHeaders: Record<string, string>,
  bodyBuf: Buffer | undefined,
  signal?: AbortSignal | null,
  disableKeepAlive = false,
): Promise<Response> {
  const u = new URL(targetUrl);
  const isHttps = u.protocol === "https:";
  const port = u.port ? Number(u.port) : isHttps ? 443 : 80;
  const isIpLiteral = net.isIP(u.hostname) !== 0;

  return new Promise<Response>((resolve, reject) => {
    if (signal?.aborted) {
      reject(signal.reason instanceof Error ? signal.reason : new Error("Aborted"));
      return;
    }

    const headers: Record<string, string> = { ...reqHeaders };
    if (!Object.keys(headers).some((k) => k.toLowerCase() === "host")) {
      headers.Host = u.host;
    }
    if (!Object.keys(headers).some((k) => k.toLowerCase() === "accept-encoding")) {
      headers["Accept-Encoding"] = "gzip, deflate, br";
    }
    if (bodyBuf && !Object.keys(headers).some((k) => k.toLowerCase() === "content-length")) {
      headers["Content-Length"] = String(bodyBuf.length);
    }

    const reqOpts: https.RequestOptions = {
      host: resolvedIp,
      port,
      path: `${u.pathname}${u.search}`,
      method,
      headers,
      servername: isHttps && !isIpLiteral ? u.hostname : undefined,
      timeout: 15_000,
      ...(disableKeepAlive ? { agent: false } : {}),
    };

    const transport = isHttps ? https : http;
    let settled = false;

    const onAbort = () => {
      if (!settled) {
        settled = true;
        req.destroy(signal?.reason instanceof Error ? signal.reason : new Error("Aborted"));
        reject(signal?.reason instanceof Error ? signal.reason : new Error("The operation was aborted"));
      }
    };
    signal?.addEventListener("abort", onAbort, { once: true });

    const req = transport.request(reqOpts, (incoming) => {
      if (settled) {
        incoming.resume();
        return;
      }
      settled = true;

      const cleanupSignal = () => signal?.removeEventListener("abort", onAbort);
      const status = incoming.statusCode ?? 200;
      const respHeaders = new Headers();
      for (const [k, v] of Object.entries(incoming.headers)) {
        if (Array.isArray(v)) {
          for (const item of v) respHeaders.append(k, item);
        } else if (typeof v === "string") {
          respHeaders.set(k, v);
        }
      }

      const enc = (incoming.headers["content-encoding"] ?? "").toLowerCase().trim();
      let streamOut: Readable = incoming;
      if (method !== "HEAD" && status !== 204 && status !== 304) {
        if (enc === "gzip") {
          const gz = zlib.createGunzip();
          incoming.on("error", (err) => gz.destroy(err));
          incoming.pipe(gz);
          streamOut = gz;
          respHeaders.delete("content-encoding");
          respHeaders.delete("content-length");
        } else if (enc === "deflate") {
          const inf = zlib.createInflate();
          incoming.on("error", (err) => inf.destroy(err));
          incoming.pipe(inf);
          streamOut = inf;
          respHeaders.delete("content-encoding");
          respHeaders.delete("content-length");
        } else if (enc === "br") {
          const br = zlib.createBrotliDecompress();
          incoming.on("error", (err) => br.destroy(err));
          incoming.pipe(br);
          streamOut = br;
          respHeaders.delete("content-encoding");
          respHeaders.delete("content-length");
        }
      }

      incoming.on("close", cleanupSignal);
      const rawWebBody =
        method === "HEAD" || status === 204 || status === 304
          ? null
          : (Readable.toWeb(streamOut) as unknown as ReadableStream);
      const webBody = rawWebBody;

      const webResp = new Response(webBody, {
        status,
        statusText: incoming.statusMessage ?? "",
        headers: respHeaders,
      });
      Object.defineProperty(webResp, "url", { value: targetUrl });
      resolve(webResp);
    });

    req.on("timeout", () => {
      req.destroy(Object.assign(new Error(`Connect/read timeout to ${u.hostname}`), { code: "ETIMEDOUT" }));
    });
    req.on("error", (err) => {
      signal?.removeEventListener("abort", onAbort);
      if (!settled) {
        settled = true;
        reject(err);
      }
    });

    if (bodyBuf && bodyBuf.length > 0) req.write(bodyBuf);
    req.end();
  });
}

export async function dohAwareFetch(
  input: RequestInfo | URL,
  init?: RequestInit,
): Promise<Response> {
  const reqObj = input instanceof Request ? input : null;
  const rawUrl = reqObj ? reqObj.url : input instanceof URL ? input.href : String(input);

  let parsed: URL;
  try {
    parsed = new URL(rawUrl);
  } catch {
    return originalFetch(input, init);
  }

  const host = parsed.hostname.toLowerCase();
  if (
    (parsed.protocol !== "http:" && parsed.protocol !== "https:") ||
    host === "localhost" ||
    host === "127.0.0.1" ||
    host === "::1" ||
    host === "[::1]" ||
    host.endsWith(".local")
  ) {
    return originalFetch(input, init);
  }

  // Raw numeric DoH/local IP lookups bypass wrapper cleanly
  if (net.isIP(host) !== 0) {
    return originalFetch(input, init);
  }

  const method = (init?.method ?? reqObj?.method ?? "GET").toUpperCase();
  const baseHeaders = normalizeHeadersToRecord(init?.headers ?? reqObj?.headers);
  const redirectMode = init?.redirect ?? reqObj?.redirect ?? "follow";
  const signal = init?.signal ?? reqObj?.signal;
  const bodyBuf =
    init?.body !== undefined
      ? await readRequestBodyBuffer(init.body)
      : reqObj && method !== "GET" && method !== "HEAD"
        ? Buffer.from(await reqObj.arrayBuffer())
        : undefined;

  let currentUrl = rawUrl;
  let currentMethod = method;
  let currentHeaders = { ...baseHeaders };

  for (let hop = 0; hop < 8; hop++) {
    const hopUrl = new URL(currentUrl);
    const hopHost = hopUrl.hostname.toLowerCase();

    if (hopHost === "localhost" || hopHost === "127.0.0.1" || hopHost === "::1") {
      return originalFetch(currentUrl, {
        ...init,
        method: currentMethod,
        headers: currentHeaders,
        redirect: redirectMode,
      });
    }

    let resolved = await resolveHostWithAutoDoh(hopHost);
    let resp: Response | null = null;
    let lastErr: unknown = null;

    // Try resolved IPs; if a system-DNS IP times out/fails (e.g., silent ISP blackhole), auto-failover to DoH IPs
    for (let attempt = 0; attempt < 2 && !resp; attempt++) {
      const ipList = resolved.ips;
      for (const ip of ipList.slice(0, 2)) {
        if (isPrivateAddress(ip)) continue;
        try {
          resp = await singleIpHttpRequest(
            currentUrl,
            ip,
            currentMethod,
            currentHeaders,
            currentMethod !== "GET" && currentMethod !== "HEAD" ? bodyBuf : undefined,
            signal,
          );
          break;
        } catch (err) {
          lastErr = err;
          if (signal?.aborted) throw err;
          const code = (err as { code?: string })?.code ?? "";
          if (code === "ECONNRESET" || code === "EPIPE") {
            try {
              resp = await singleIpHttpRequest(
                currentUrl,
                ip,
                currentMethod,
                currentHeaders,
                currentMethod !== "GET" && currentMethod !== "HEAD" ? bodyBuf : undefined,
                signal,
                true,
              );
              break;
            } catch (retryErr) {
              lastErr = retryErr;
            }
          }
          if (code === "ETIMEDOUT" || code === "ECONNREFUSED" || code === "EHOSTUNREACH" || code === "ENETUNREACH") {
            markBadHostIp(hopHost, ip);
          }
        }
      }
      if (!resp && resolved.source === "system") {
        resolved = await resolveHostWithAutoDoh(hopHost, { forceDoh: true });
      } else {
        break;
      }
    }

    if (!resp) {
      throw lastErr instanceof Error ? lastErr : new Error(`Fetch failed for ${currentUrl}`);
    }

    const isRedirect = resp.status >= 300 && resp.status < 400;
    const loc = resp.headers.get("location");
    if (!isRedirect || !loc || redirectMode !== "follow") {
      return resp;
    }

    try {
      await resp.body?.cancel();
    } catch {}
    const nextUrl = new URL(loc, currentUrl).href;
    const prevHost = hopUrl.host;
    const nextHost = new URL(nextUrl).host;
    if (prevHost !== nextHost) {
      for (const k of Object.keys(currentHeaders)) {
        if (k.toLowerCase() === "host" || k.toLowerCase() === "authorization" || k.toLowerCase() === "cookie") {
          delete currentHeaders[k];
        }
      }
    }
    if (resp.status === 303 || ((resp.status === 301 || resp.status === 302) && currentMethod === "POST")) {
      currentMethod = "GET";
    }
    currentUrl = nextUrl;
  }

  throw new Error(`Too many redirects fetching ${rawUrl}`);
}

export function installGlobalDohDns(): void {
  if (globalDohInstalled) return;
  globalDohInstalled = true;
  globalThis.fetch = dohAwareFetch as typeof globalThis.fetch;
}
