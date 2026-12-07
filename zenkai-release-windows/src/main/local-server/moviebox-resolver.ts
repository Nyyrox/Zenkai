import { createHash, createHmac, randomBytes } from "node:crypto";
import { logBuffer } from "./log-buffer";
import { fetchOpenSubtitlesByTmdb, getTmdbJson, normalizeLanguage } from "./tmdb-subs";
import {
  CHROME_UA,
  MOBILE_WEB_UA,
  type HelperDub,
  type HelperStream,
  type HelperStreamResult,
  type HelperSubtitle,
} from "./types";

const SECRET_KEY_DEFAULT_B64 =
  "NzZpUmwwN3MweFNOOWpxbUVXQXQ3OUVCSlp1bElRSXNWNjRGWnIyTw==";
const SECRET_KEY_ALT_B64 =
  "WHFuMm5uTzQxL0w5Mm8xaXVYaFNMSFRiWHZZNFo1Wlo2Mm04bVNMQQ==";
const MODERN_USER_AGENT =
  "com.community.mbox.in/50020130 (Linux; U; Android 14; en_IN; Pixel 8; Build/UD1A.230803.041; Cronet/145.0.7582.0)";
const NATIVE_API_BASE = "https://api3.aoneroom.com";
const BOOTSTRAP_URLS = [
  "https://apig.inmoviebox.com/wefeed-mobile-bff/tab/ranking-list?tabId=0&categoryType=4516404531735022304&page=1&perPage=1",
  "https://api3.aoneroom.com/wefeed-mobile-bff/tab/ranking-list?tabId=0&categoryType=4516404531735022304&page=1&perPage=1",
  "https://api6.aoneroom.com/wefeed-mobile-bff/tab/ranking-list?tabId=0&categoryType=4516404531735022304&page=1&perPage=1",
] as const;

const WEB_DOMAINS = [
  "https://123moviesfree.club",
  "https://sflix.film",
  "https://movieboxonline.net",
  "https://moviebox.ph",
] as const;

const VALID_DUB_REGEX =
  /hindi|tamil|telugu|kannada|malayalam|bengali|marathi|punjabi|english|spanish|esla|portuguese|ptbr|french|german|italian|russian|japanese|korean|chinese|mandarin|cantonese|arabic|turkish|thai|indonesian|vietnamese|tagalog|filipino|\b(?:eng|hin|tam|tel|kan|mal|ben|mar|pun|spa|fre|ger|ita|rus|jap|jpn|kor|chi|ara|tur|ind|vie|fil|tl|dub|dual|multi)\b|dual\s*audio|multi\s*audio/i;

const IGNORE_TAG_REGEX =
  /spoilers?|cameos?|full\s*movie|clips?|trailers?|teasers?|scenes?|review|bts|behind\s*the\s*scenes/i;

const REGIONAL_LANG_REGEX =
  /\b(hindi|hin|tamil|tam|telugu|tel|kannada|kan|malayalam|mal|bengali|ben|marathi|mar|punjabi|pun)\b/i;

const BRACKET_TAG_GLOBAL_RE = /\[([^\]]+)\]|\(([^)]+)\)|\{([^}]+)\}/g;

function normalizeDubTokenLabel(rawToken: string): string {
  const clean = rawToken.replace(/^[\[{(\s]+|[\]})\s]+$/g, "").trim();
  const low = clean.toLowerCase();
  const aliasMap: Record<string, string> = {
    eng: "English",
    en: "English",
    hin: "Hindi",
    hi: "Hindi",
    tam: "Tamil",
    ta: "Tamil",
    tel: "Telugu",
    te: "Telugu",
    kan: "Kannada",
    mal: "Malayalam",
    ben: "Bengali",
    mar: "Marathi",
    pun: "Punjabi",
    kor: "Korean",
    ko: "Korean",
    jap: "Japanese",
    jpn: "Japanese",
    ja: "Japanese",
    spa: "Spanish",
    fre: "French",
    fra: "French",
    ger: "German",
    deu: "German",
    ita: "Italian",
    rus: "Russian",
    chi: "Chinese",
    zho: "Chinese",
    ara: "Arabic",
    tur: "Turkish",
    ind: "Indonesian",
    vie: "Vietnamese",
    fil: "Filipino",
    tl: "Tagalog",
  };
  if (low.startsWith("esla")) return "Spanish";
  if (low.startsWith("ptbr")) return "Portuguese";
  if (aliasMap[low]) return aliasMap[low];
  return clean ? clean.charAt(0).toUpperCase() + clean.slice(1) : "";
}

function formatDubTagLabel(rawTitleOrLang: string, allowRawLang = false): string {
  const matches = Array.from(rawTitleOrLang.matchAll(BRACKET_TAG_GLOBAL_RE))
    .map((m) => (m[1] || m[2] || m[3] || "").trim())
    .filter((tok) => tok && !IGNORE_TAG_REGEX.test(tok) && VALID_DUB_REGEX.test(tok));

  const tokens =
    matches.length > 0
      ? matches
      : allowRawLang && rawTitleOrLang.trim()
        ? [rawTitleOrLang.trim()]
        : [];
  if (tokens.length === 0) return "";

  const normalized = Array.from(
    new Set(tokens.map((t) => normalizeDubTokenLabel(t)).filter(Boolean)),
  );
  if (normalized.length === 0) return "";
  const joined = normalized.join(" + ");
  const low = joined.toLowerCase();
  return low.includes("dub") || low.includes("audio") ? joined : `${joined} Dub`;
}

interface MbCandidate {
  subjectId: string;
  title: string;
  type: "movie" | "tv";
  releaseDate?: string;
  detailPath: string;
}

interface MbDetails {
  subjectId: string;
  title: string;
  detailPath: string;
  resourceDetectors: Array<Record<string, unknown>>;
  dubs: Array<{ id: string; label: string }>;
}

interface RawStream {
  quality: string;
  resolutionNum: number;
  url: string;
  size: number;
  duration: number;
}

function md5Hex(input: string | Buffer): string {
  return createHash("md5").update(input).digest("hex");
}

function getSecretKey(useAlt = false): Buffer {
  const outer = useAlt ? SECRET_KEY_ALT_B64 : SECRET_KEY_DEFAULT_B64;
  const inner = Buffer.from(outer, "base64").toString("utf8");
  return Buffer.from(inner, "base64");
}

function hmacMd5Base64(key: Buffer, data: string): string {
  return createHmac("md5", key).update(data, "utf8").digest("base64");
}

function generateXClientToken(ts: number): string {
  const tsStr = String(ts);
  const reversed = tsStr.split("").reverse().join("");
  return `${tsStr},${md5Hex(reversed)}`;
}

function generateClientInfo(devId: string): string {
  return JSON.stringify({
    package_name: "com.community.mbox.in",
    version_name: "4.0.03.0920.03",
    version_code: 50020130,
    os: "android",
    os_version: "14",
    device_id: devId,
    install_store: "official",
    gaid: "1b2212c1-dadf-43c3-a0c8-bd6ce48ae22d",
    brand: "Google",
    model: "Pixel 8",
    system_language: "en",
    net: "NETWORK_WIFI",
    region: "IN",
    timezone: "Asia/Calcutta",
    sp_code: "",
  });
}

function buildCanonicalString(
  method: string,
  accept: string,
  contentType: string,
  urlStr: string,
  body: string | null,
  ts: number,
): string {
  const u = new URL(urlStr);
  const path = u.pathname || "/";
  let canonicalUrl = path;
  const rawQuery = u.search ? u.search.slice(1) : "";
  if (rawQuery) {
    const qParts = rawQuery.split("&").sort();
    canonicalUrl = `${path}?${qParts.join("&")}`;
  }

  let bodyLength = "";
  let bodyHash = "";
  if (body && body.length > 0) {
    const buf = Buffer.from(body, "utf8");
    bodyLength = String(buf.length);
    bodyHash = md5Hex(buf.subarray(0, Math.min(buf.length, 102400)));
  }

  return [
    method.toUpperCase(),
    accept,
    contentType,
    bodyLength,
    String(ts),
    bodyHash,
    canonicalUrl,
  ].join("\n");
}

function generateXTrSignature(
  method: string,
  accept: string,
  contentType: string,
  urlStr: string,
  body: string | null,
  ts: number,
  useAlt = false,
): string {
  const canonical = buildCanonicalString(
    method,
    accept,
    contentType,
    urlStr,
    body,
    ts,
  );
  return `${ts}|2|${hmacMd5Base64(getSecretKey(useAlt), canonical)}`;
}

function isFakeStream(url: string, duration: number, size: number): boolean {
  const trimmed = (url || "").trim();
  if (!trimmed) return true;
  // Reject malformed triple-slash URLs such as https:///mkvcinemas.cat/...
  if (/^https?:\/\/\//i.test(trimmed)) return true;
  let host = "";
  try {
    const parsed = new URL(trimmed);
    if (parsed.protocol !== "http:" && parsed.protocol !== "https:") return true;
    host = parsed.hostname.toLowerCase();
  } catch {
    return true;
  }
  const low = trimmed.toLowerCase();
  if (
    host.includes("mkvcinemas") ||
    host.includes("ailok.") ||
    host.includes("fzmovies") ||
    low.includes("80da52722ee7de7a") ||
    low.includes("b164fbfb4347792950bdfbfb563d39d9") ||
    low.includes("/other/2026/10/10/") ||
    low.includes("fzmovies") ||
    low.includes("ailok.pe") ||
    low.includes(".cms") ||
    low.includes("fake")
  ) {
    return true;
  }
  if (duration >= 1 && duration <= 59) return true;
  if (size > 0 && size <= 5 * 1024 * 1024 && duration >= 1 && duration <= 120) {
    return true;
  }
  return false;
}

function formatSize(bytes: number): string | null {
  if (!bytes || bytes <= 0) return null;
  if (bytes >= 1024 * 1024 * 1024) {
    return `${(bytes / (1024 * 1024 * 1024)).toFixed(1)} GB`;
  }
  return `${Math.floor(bytes / (1024 * 1024))} MB`;
}

function normalizeTitle(t: string): string {
  if (!t || !t.trim()) return "";
  return t
    .normalize("NFD")
    .replace(/\p{M}/gu, "")
    .toLowerCase()
    .replace(/\[.*?\]|\(.*?\)|\{.*?\}/g, "")
    .replace(/\b(part|episode|season)\s+ii\b/g, "$1 2")
    .replace(/\b(part|episode|season)\s+iii\b/g, "$1 3")
    .replace(/\b(part|episode|season)\s+iv\b/g, "$1 4")
    .replace(/\b(part|episode|season)\s+v\b/g, "$1 5")
    .replace(/\bii\b/g, "2")
    .replace(/\biii\b/g, "3")
    .replace(/\biv\b/g, "4")
    .replace(/\bv\b/g, "5")
    .replace(/&/g, "and")
    .replace(/[^a-z0-9]/g, " ")
    .replace(/\s+/g, " ")
    .trim();
}

function hashHex(input: string): string {
  return md5Hex(input).slice(0, 8);
}

function parseExtCaptionsArray(
  arr: unknown,
  out: HelperSubtitle[],
  seenUrls: Set<string>,
): void {
  if (!Array.isArray(arr) || arr.length === 0) return;
  const perLangCount = new Map<string, number>();

  for (let i = 0; i < arr.length; i++) {
    const c = arr[i] as Record<string, unknown> | null;
    if (!c) continue;
    const rawUrl = String(c.url || c.file || "").trim();
    if (!rawUrl || seenUrls.has(rawUrl)) continue;
    seenUrls.add(rawUrl);

    const lan = String(c.lan || c.language || "")
      .replace(/^[\[{(\s]+|[\]})\s]+$/g, "")
      .trim();
    const lanName = String(c.lanName || c.label || "")
      .replace(/^[\[{(\s]+|[\]})\s]+$/g, "")
      .trim();
    const normLang = normalizeLanguage(lan || lanName || "English");
    const count = (perLangCount.get(normLang) ?? 0) + 1;
    perLangCount.set(normLang, count);

    let displayLabel = normLang;
    if (lanName && lanName.toLowerCase() !== normLang.toLowerCase()) {
      displayLabel = `${normLang} (${lanName})`;
    } else if (count > 1) {
      displayLabel = `${normLang} #${count}`;
    }

    const subId = String(c.id || "").trim() || `mb_${hashHex(rawUrl)}_${i}`;
    out.push({
      id: `mb_${subId}_${hashHex(rawUrl)}`,
      label: displayLabel,
      language: normLang,
      url: rawUrl,
      source: "MovieBox",
    });
  }
}

function parseResolution(
  raw: string | undefined,
  fallbackInt = 1080,
): { resVal: number; qualLabel: string } {
  const s = (raw ?? "").trim();
  const low = s.toLowerCase();
  if (low.includes("4k") || low.includes("2160")) {
    return { resVal: 2160, qualLabel: "4K" };
  }
  const digits = s.replace(/\D+/g, "");
  const num = digits ? Number.parseInt(digits, 10) : fallbackInt;
  if (num >= 2160 || num === 4) {
    return { resVal: 2160, qualLabel: "4K" };
  }
  return { resVal: num, qualLabel: `${num}p` };
}

class MovieBoxResolver {
  private cachedToken: string | null = null;
  private tokenExpiresAt = 0;
  private deviceId: string | null = null;
  private lastAuthError: string | null = null;
  private bootstrapPromise: Promise<string> | null = null;

  hasValidCachedToken(): boolean {
    return Boolean(this.cachedToken && Date.now() < this.tokenExpiresAt);
  }

  cachedExpiry(): number {
    return this.tokenExpiresAt;
  }

  lastError(): string | null {
    return this.lastAuthError;
  }

  invalidateToken(): void {
    this.cachedToken = null;
    this.tokenExpiresAt = 0;
  }

  private getDeviceId(): string {
    if (!this.deviceId) {
      this.deviceId = randomBytes(16).toString("hex");
    }
    return this.deviceId;
  }

  buildAuthHeaders(
    method: string,
    urlStr: string,
    body: string | null = null,
    token: string | null = null,
    devId: string | null = null,
    useAltKey = false,
  ): Record<string, string> {
    const ts = Math.floor(Date.now() / 1000);
    const effectiveDevId = devId ?? this.getDeviceId();
    const accept = "application/json";
    const contentType = body !== null ? "application/json" : "";

    const headers: Record<string, string> = {
      Accept: accept,
      "User-Agent": MODERN_USER_AGENT,
      "x-client-info": generateClientInfo(effectiveDevId),
      "x-client-status": "0",
      "x-client-token": generateXClientToken(ts),
      "x-device-id": effectiveDevId,
      "x-request-lang": "en",
      "x-source": "moviebox",
      "x-tr-signature": generateXTrSignature(
        method,
        accept,
        contentType,
        urlStr,
        body,
        ts,
        useAltKey,
      ),
    };
    if (contentType) headers["Content-Type"] = contentType;
    if (token) headers.authorization = `Bearer ${token}`;
    return headers;
  }

  async ensureFreshTokenInBackground(): Promise<boolean> {
    try {
      if (
        this.hasValidCachedToken() &&
        this.tokenExpiresAt - Date.now() > 15 * 60 * 1000
      ) {
        return true;
      }
      await this.getTokenSnapshot(!this.hasValidCachedToken());
      return true;
    } catch {
      return false;
    }
  }

  async getTokenSnapshot(forceRefresh = false): Promise<{
    success: true;
    token: string;
    deviceId: string;
    expiresAt: number;
    userAgent: string;
  }> {
    if (forceRefresh) {
      this.invalidateToken();
    }
    const token = await this.bootstrapToken();
    return {
      success: true,
      token,
      deviceId: this.getDeviceId(),
      expiresAt: this.tokenExpiresAt,
      userAgent: MODERN_USER_AGENT,
    };
  }

  async signRequest(
    method: string,
    urlStr: string,
    body: string | null = null,
  ): Promise<{
    success: true;
    url: string;
    token: string;
    deviceId: string;
    expiresAt: number;
    headers: Record<string, string>;
  }> {
    const token = await this.bootstrapToken();
    const fullUrl = urlStr.startsWith("http")
      ? urlStr
      : `${NATIVE_API_BASE}${urlStr.startsWith("/") ? urlStr : `/${urlStr}`}`;
    const headers = this.buildAuthHeaders(
      method,
      fullUrl,
      body,
      token,
      this.getDeviceId(),
    );
    return {
      success: true,
      url: fullUrl,
      token,
      deviceId: this.getDeviceId(),
      expiresAt: this.tokenExpiresAt,
      headers,
    };
  }

  private async bootstrapToken(): Promise<string> {
    if (this.cachedToken && Date.now() < this.tokenExpiresAt) {
      return this.cachedToken;
    }
    if (this.bootstrapPromise) {
      return this.bootstrapPromise;
    }

    this.bootstrapPromise = (async () => {
      let lastErr: unknown = null;
      const attempts: Array<{ url: string; useAlt: boolean }> = [
        { url: BOOTSTRAP_URLS[0], useAlt: false },
        { url: BOOTSTRAP_URLS[0], useAlt: true },
        { url: BOOTSTRAP_URLS[1], useAlt: false },
        { url: BOOTSTRAP_URLS[2], useAlt: true },
      ];

      for (let idx = 0; idx < attempts.length; idx++) {
        const { url, useAlt } = attempts[idx];
        try {
          if (idx > 0) {
            this.deviceId = null;
            await new Promise((r) => setTimeout(r, 250 * idx));
          }
          const devId = this.getDeviceId();
          const headers = this.buildAuthHeaders(
            "GET",
            url,
            null,
            null,
            devId,
            useAlt,
          );
          const resp = await fetch(url, {
            method: "GET",
            headers,
            signal: AbortSignal.timeout(10000),
          });
          if (!resp.ok) {
            const errText = await resp.text().catch(() => "");
            throw new Error(`HTTP ${resp.status}: ${errText.slice(0, 120)}`);
          }
          const xUser = resp.headers.get("x-user");
          if (!xUser) throw new Error("No x-user header");
          const parsed = JSON.parse(xUser) as { token?: string };
          if (!parsed.token) throw new Error("Empty token in x-user");

          this.cachedToken = parsed.token;
          this.tokenExpiresAt = Date.now() + 90 * 60 * 1000;
          this.lastAuthError = null;
          logBuffer.ok(
            "MovieBox",
            `Token bootstrapped cleanly (${parsed.token.slice(0, 12)}...)`,
          );
          return parsed.token;
        } catch (err) {
          lastErr = err;
          logBuffer.warn(
            "MovieBox",
            `Token attempt ${idx + 1} failed: ${err instanceof Error ? err.message : String(err)}`,
          );
        }
      }

      const msg = `MovieBox token bootstrap failed: ${
        lastErr instanceof Error ? lastErr.message : String(lastErr)
      }`;
      this.lastAuthError = msg;
      logBuffer.err("MovieBox", msg);
      throw new Error(msg);
    })().finally(() => {
      this.bootstrapPromise = null;
    });

    return this.bootstrapPromise;
  }

  private async apiRequest(
    method: string,
    pathOrUrl: string,
    bodyStr: string | null = null,
    attempt = 0,
  ): Promise<Record<string, unknown>> {
    const fullUrl = pathOrUrl.startsWith("http")
      ? pathOrUrl
      : `${NATIVE_API_BASE}${pathOrUrl}`;
    const token = await this.bootstrapToken();
    const headers = this.buildAuthHeaders(
      method,
      fullUrl,
      bodyStr,
      token,
      this.getDeviceId(),
      attempt === 2,
    );

    try {
      const resp = await fetch(fullUrl, {
        method: method.toUpperCase(),
        headers,
        body:
          bodyStr !== null &&
          (method.toUpperCase() === "POST" || method.toUpperCase() === "PUT")
            ? bodyStr
            : undefined,
        signal: AbortSignal.timeout(14000),
      });
      const text = await resp.text().catch(() => "{}");
      let parsed: Record<string, unknown> | null = null;
      try {
        parsed = JSON.parse(text) as Record<string, unknown>;
      } catch {}

      const innerCode = Number(parsed?.code ?? 0);
      const authFailed =
        resp.status === 401 ||
        resp.status === 403 ||
        resp.status === 407 ||
        resp.status === 441 ||
        innerCode === 401 ||
        innerCode === 403 ||
        innerCode === 1004 ||
        innerCode === 407 ||
        (!parsed && !text.trim());

      if (authFailed && attempt < 2) {
        logBuffer.warn(
          "MovieBox",
          `Auth/response ${resp.status}/${innerCode} on ${pathOrUrl} -> refreshing token & retrying`,
        );
        this.invalidateToken();
        await new Promise((r) => setTimeout(r, 250));
        return this.apiRequest(method, pathOrUrl, bodyStr, attempt + 1);
      }

      return parsed ?? {};
    } catch (err) {
      if (attempt < 2) {
        logBuffer.warn(
          "MovieBox",
          `API glitch (${err instanceof Error ? err.message : String(err)}), retrying attempt ${attempt + 2}`,
        );
        await new Promise((r) => setTimeout(r, 300 * (attempt + 1)));
        return this.apiRequest(method, pathOrUrl, bodyStr, attempt + 1);
      }
      throw err;
    }
  }

  private async searchMovieBox(query: string): Promise<MbCandidate[]> {
    const res = await this.apiRequest(
      "POST",
      "/wefeed-mobile-bff/subject-api/search",
      JSON.stringify({ keyword: query.trim(), page: 1, perPage: 15 }),
    );
    const data = res.data as Record<string, unknown> | undefined;
    const items = (data?.items || data?.list || []) as Array<
      Record<string, unknown>
    >;
    const list: MbCandidate[] = [];

    for (const item of items) {
      const sub = (item?.subject as Record<string, unknown>) || item;
      const subId = String(sub?.subjectId || "");
      const subTitle = String(sub?.title || "");
      const subType = Number(sub?.subjectType ?? 1) === 1 ? "movie" : "tv";
      const relDate = String(sub?.releaseDate || "") || undefined;
      const rawDetail = String(sub?.detailUrl || item?.detailUrl || "");
      const detailPath = rawDetail ? rawDetail.split("/").pop() || "" : "";
      if (subId && subTitle) {
        list.push({
          subjectId: subId,
          title: subTitle,
          type: subType,
          releaseDate: relDate,
          detailPath,
        });
      }
    }
    return list;
  }

  private async searchMovieBoxWeb(query: string): Promise<MbCandidate[]> {
    const clean = query.trim();
    if (!clean) return [];
    for (const domain of WEB_DOMAINS.slice(0, 2)) {
      try {
        const resp = await fetch(`${domain}/wefeed-h5api-bff/subject/search`, {
          method: "POST",
          headers: {
            "User-Agent": MOBILE_WEB_UA,
            Accept: "application/json",
            "Content-Type": "application/json",
            Referer: `${domain}/`,
            Origin: domain,
            "x-client-info": '{"timezone":"Asia/Calcutta"}',
            "x-request-lang": "en",
            "x-source": "moviebox",
          },
          body: JSON.stringify({
            keyword: clean,
            page: 1,
            perPage: 20,
            subjectType: 0,
          }),
          signal: AbortSignal.timeout(7000),
        });
        if (!resp.ok) continue;
        const json = (await resp.json().catch(() => null)) as {
          data?: { items?: Array<Record<string, unknown>>; list?: Array<Record<string, unknown>> };
        } | null;
        const items = json?.data?.items || json?.data?.list || [];
        const list: MbCandidate[] = [];
        for (const item of items) {
          const sub = (item?.subject as Record<string, unknown>) || item;
          const subId = String(sub?.subjectId || "");
          const subTitle = String(sub?.title || "");
          const subType = Number(sub?.subjectType ?? 1) === 1 ? "movie" : "tv";
          const relDate = String(sub?.releaseDate || "") || undefined;
          const rawDetail = String(sub?.detailUrl || sub?.detailPath || item?.detailUrl || "");
          const detailPath = rawDetail ? rawDetail.split("/").pop() || "" : "";
          if (subId && subTitle) {
            list.push({
              subjectId: subId,
              title: subTitle,
              type: subType,
              releaseDate: relDate,
              detailPath,
            });
          }
        }
        if (list.length > 0) return list;
      } catch {}
    }
    return [];
  }

  private async getMovieBoxDetails(subjectId: string): Promise<MbDetails> {
    const res = await this.apiRequest(
      "GET",
      `/wefeed-mobile-bff/subject-api/get?subjectId=${encodeURIComponent(subjectId)}`,
    );
    const data = (res.data as Record<string, unknown>) || {};
    const title = String(data.title || "");
    const rawDetail = String(data.detailUrl || "");
    const detailPath = rawDetail ? rawDetail.split("/").pop() || "" : "";
    const detectors = Array.isArray(data.resourceDetectors)
      ? (data.resourceDetectors as Array<Record<string, unknown>>)
      : [];
    const dubs: Array<{ id: string; label: string }> = [];
    const dubsArr = Array.isArray(data.dubs)
      ? (data.dubs as Array<Record<string, unknown>>)
      : [];

    for (const d of dubsArr) {
      const dId = String(d?.subjectId || "");
      const dName = String(d?.lanName || d?.language || "").trim();
      if (!dId) continue;
      const cleanLabel = formatDubTagLabel(dName, true) || dName || "Dub";
      dubs.push({ id: dId, label: cleanLabel });
    }

    return {
      subjectId,
      title,
      detailPath,
      resourceDetectors: detectors,
      dubs,
    };
  }

  private async fetchMovieBoxCaptions(
    domain: string,
    subjectId: string,
    streamId: string,
    format: string,
    detailPath: string,
    token: string,
  ): Promise<HelperSubtitle[]> {
    if (!streamId || !subjectId) return [];
    const list: HelperSubtitle[] = [];
    const seenUrls = new Set<string>();
    try {
      const baseDomain = domain.replace(/\/+$/, "");
      const capUrl = `${baseDomain}/wefeed-h5api-bff/subject/caption?format=${encodeURIComponent(
        format || "MP4",
      )}&id=${encodeURIComponent(streamId)}&subjectId=${encodeURIComponent(subjectId)}`;
      const resp = await fetch(capUrl, {
        headers: {
          "User-Agent": MOBILE_WEB_UA,
          Referer: `${baseDomain}/movies/${detailPath}`,
          Accept: "application/json",
          "x-client-info": '{"timezone":"Asia/Calcutta"}',
          "x-request-lang": "en",
          "x-source": "moviebox",
          Authorization: `Bearer ${token}`,
        },
        signal: AbortSignal.timeout(6000),
      });
      if (resp.ok) {
        const root = (await resp.json()) as {
          data?: { captions?: unknown; subtitles?: unknown };
        };
        parseExtCaptionsArray(
          root?.data?.captions || root?.data?.subtitles,
          list,
          seenUrls,
        );
      }
    } catch {}
    return list;
  }

  async resolveStream(params: {
    tmdbId: number;
    type: string;
    season?: number;
    episode?: number;
    title?: string | null;
    year?: string | number | null;
    dubId?: string | null;
    imdbId?: string | null;
    regional?: boolean;
  }): Promise<HelperStreamResult> {
    const tmdbId = params.tmdbId;
    const targetType = params.type.toLowerCase() === "tv" ? "tv" : "movie";
    const season = Math.max(1, params.season ?? 1);
    const episode = Math.max(1, params.episode ?? 1);
    const callerTitle = (params.title ?? "").trim();
    let resolvedTitle = callerTitle;
    let resolvedYear = String(params.year ?? "").trim().slice(0, 4);
    let originalTitle = "";
    const altTitles: string[] = [];

    if (tmdbId > 0) {
      try {
        const root = await getTmdbJson(
          `/${targetType}/${tmdbId}?language=en-US&append_to_response=alternative_titles`,
        );
        if (root) {
          const tmdbCanon = String(root.title || root.name || "").trim();
          if (tmdbCanon) {
            if (!resolvedTitle) resolvedTitle = tmdbCanon;
            else if (tmdbCanon.toLowerCase() !== resolvedTitle.toLowerCase()) {
              altTitles.unshift(resolvedTitle);
              resolvedTitle = tmdbCanon;
            }
          }
          originalTitle = String(
            root.original_title || root.original_name || "",
          );
          const tmdbDate = String(
            root.release_date || root.first_air_date || "",
          ).slice(0, 4);
          if (tmdbDate) resolvedYear = tmdbDate;
          const altObj = root.alternative_titles as
            | Record<string, unknown>
            | undefined;
          const altArr = altObj?.[
            targetType === "tv" ? "results" : "titles"
          ] as Array<Record<string, unknown>> | undefined;
          if (Array.isArray(altArr)) {
            for (const entry of altArr) {
              const at = String(entry?.title || entry?.name || "").trim();
              if (at) altTitles.push(at);
            }
          }
        }
      } catch {}
    }

    if (!resolvedTitle) resolvedTitle = callerTitle || "Movie";
    const targetYearNum = Number.parseInt(resolvedYear, 10) || 0;

    const searchQueries: string[] = [];
    const addQuery = (q?: string | null) => {
      const clean = (q ?? "").trim();
      if (
        clean.length >= 2 &&
        !searchQueries.some((x) => x.toLowerCase() === clean.toLowerCase())
      ) {
        searchQueries.push(clean);
      }
    };
    addQuery(resolvedTitle);
    addQuery(callerTitle);
    addQuery(originalTitle);
    addQuery(resolvedTitle.replace(/^(?:the|an?)\s+/i, ""));
    addQuery(resolvedTitle.split(/[:\-–]/)[0]);
    const subTail = resolvedTitle.split(/[:\-–]/).slice(1).join(":").trim();
    if (subTail.length >= 4) addQuery(subTail);
    addQuery(callerTitle.split(/[:\-–]/)[0]);
    for (const alt of altTitles.slice(0, 4)) addQuery(alt);
    for (const lang of ["Hindi", "Tamil", "Telugu"]) {
      addQuery(`${resolvedTitle} ${lang}`);
    }

    const validNormTargets = [
      normalizeTitle(resolvedTitle),
      ...(originalTitle ? [normalizeTitle(originalTitle)] : []),
      ...altTitles.map((t) => normalizeTitle(t)),
    ].filter(Boolean);

    const tokenOverlap = (a: string, b: string): number => {
      const ta = new Set(a.split(" ").filter((x) => x.length > 1));
      const tb = new Set(b.split(" ").filter((x) => x.length > 1));
      if (ta.size === 0 || tb.size === 0) return 0;
      let hit = 0;
      for (const tok of ta) if (tb.has(tok)) hit++;
      return hit / Math.max(ta.size, tb.size);
    };

    const isTargetMatch = (candTitle: string): number => {
      const cNorm = normalizeTitle(candTitle);
      let best = 0;
      for (const target of validNormTargets) {
        if (!target) continue;
        if (cNorm === target) return 100;
        if (cNorm.startsWith(target) || target.startsWith(cNorm)) {
          best = Math.max(best, 85);
        }
        const ov = tokenOverlap(cNorm, target);
        if ((cNorm.includes(target) || target.includes(cNorm)) && ov >= 0.6) {
          best = Math.max(best, 70);
        }
        if (ov >= 0.75) best = Math.max(best, 65);
        else if (ov >= 0.5) best = Math.max(best, 40);
      }
      return best;
    };

    const hasBrackets = (t: string) => /\[.*?\]|\(.*?\)|\{.*?\}/.test(t);
    const targetHasBrackets = hasBrackets(resolvedTitle);

    const scoreCandidate = (c: MbCandidate): number => {
      const baseMatch = isTargetMatch(c.title);
      if (baseMatch === 0) return 0;
      let score = baseMatch;
      const cYear = Number.parseInt((c.releaseDate ?? "").slice(0, 4), 10) || 0;
      if (targetYearNum > 0 && cYear > 0) {
        const diff = Math.abs(cYear - targetYearNum);
        const maxAllowed = targetType === "tv" ? 5 : 2;
        if (diff > maxAllowed) return 0;
        if (diff === 0) score += 50;
        else if (diff === 1) score += 20;
        else if (diff === 2) score += 5;
      }
      const clean = c.title.trim();
      if (clean.toLowerCase() === resolvedTitle.toLowerCase()) score += 70;
      else if (!targetHasBrackets && !hasBrackets(clean)) score += 45;
      else if (!targetHasBrackets && hasBrackets(clean)) score -= 60;
      if (c.detailPath) score += 20;
      score += c.type === targetType ? 25 : -30;
      return score;
    };

    const allCandidates: MbCandidate[] = [];
    const seenSubIds = new Set<string>();
    const addCandidates = (items: MbCandidate[]) => {
      for (const item of items) {
        if (!seenSubIds.has(item.subjectId)) {
          seenSubIds.add(item.subjectId);
          allCandidates.push(item);
        }
      }
    };

    const hindiQuery = `${resolvedTitle} Hindi`;
    const primaryRes = await Promise.allSettled([
      this.searchMovieBox(searchQueries[0] || resolvedTitle),
      ...(searchQueries.includes(hindiQuery)
        ? [this.searchMovieBox(hindiQuery)]
        : []),
    ]);
    for (const r of primaryRes) {
      if (r.status === "fulfilled") addCandidates(r.value);
    }

    const hasMatchedCandidate = () =>
      allCandidates.some((item) => scoreCandidate(item) >= 70);

    if (!hasMatchedCandidate()) {
      for (const q of searchQueries.slice(1)) {
        if (q === hindiQuery) continue;
        try {
          const res = await this.searchMovieBox(q);
          addCandidates(res);
          if (hasMatchedCandidate()) break;
        } catch {}
      }
    }

    if (!hasMatchedCandidate()) {
      for (const q of searchQueries.slice(0, 3)) {
        const webRes = await this.searchMovieBoxWeb(q);
        addCandidates(webRes);
        if (hasMatchedCandidate()) break;
      }
    }

    if (allCandidates.length === 0) {
      throw new Error(`No MovieBox results found for '${resolvedTitle}'`);
    }

    const matched = allCandidates
      .map((c) => ({ c, s: scoreCandidate(c) }))
      .filter((x) => x.s > 0)
      .sort((a, b) => b.s - a.s)[0]?.c;
    if (!matched) {
      throw new Error(`No matching MovieBox result for '${resolvedTitle}'`);
    }

    const details = await this.getMovieBoxDetails(matched.subjectId);
    const formattedDubs: HelperDub[] = [
      {
        id: matched.subjectId,
        label: "Original",
        selected: !params.dubId || params.dubId === matched.subjectId,
        detailPath: matched.detailPath,
      },
    ];

    for (const d of details.dubs) {
      if (
        d.id !== matched.subjectId &&
        !formattedDubs.some((x) => x.id === d.id)
      ) {
        const sibPath = allCandidates.find(
          (x) => x.subjectId === d.id,
        )?.detailPath;
        formattedDubs.push({
          id: d.id,
          label: d.label,
          selected: params.dubId === d.id,
          detailPath: sibPath,
        });
      }
    }

    for (const sr of allCandidates) {
      if (sr.subjectId === matched.subjectId) continue;
      const srYear =
        Number.parseInt((sr.releaseDate ?? "").slice(0, 4), 10) || 0;
      if (
        targetYearNum > 0 &&
        srYear > 0 &&
        Math.abs(srYear - targetYearNum) > 1
      ) {
        continue;
      }
      if (isTargetMatch(sr.title) > 0) {
        const cleanLabel = formatDubTagLabel(sr.title, false);
        if (!cleanLabel) continue;
        if (
          !formattedDubs.some(
            (x) =>
              x.id === sr.subjectId ||
              x.label.toLowerCase() === cleanLabel.toLowerCase(),
          )
        ) {
          formattedDubs.push({
            id: sr.subjectId,
            label: cleanLabel,
            selected: params.dubId === sr.subjectId,
            detailPath: sr.detailPath,
          });
        }
      }
    }

    const cleanDubId = (params.dubId ?? "").replace(/^-/, "").trim();
    const autoRegionalDub =
      params.regional && !cleanDubId
        ? formattedDubs.find(
            (d) =>
              d.label.toLowerCase() !== "original" &&
              REGIONAL_LANG_REGEX.test(d.label),
          )
        : undefined;
    const targetDub = cleanDubId
      ? formattedDubs.find((d) => d.id === cleanDubId)
      : autoRegionalDub;

    const playSubjectId = targetDub?.id ?? matched.subjectId;
    const playDetailPath =
      (targetDub?.detailPath && targetDub.detailPath.trim()) ||
      matched.detailPath;
    const finalDubs = formattedDubs.map((d) => ({
      ...d,
      selected: d.id === playSubjectId,
    }));

    const activeDetails =
      playSubjectId === matched.subjectId
        ? details
        : await this.getMovieBoxDetails(playSubjectId);

    const rawStreams: RawStream[] = [];
    const seenUrls = new Set<string>();
    const extractedSubtitles: HelperSubtitle[] = [];
    const seenSubUrls = new Set<string>();

    for (const rd of activeDetails.resourceDetectors) {
      parseExtCaptionsArray(
        rd.extCaptions,
        extractedSubtitles,
        seenSubUrls,
      );
      const resList = Array.isArray(rd.resolutionList)
        ? (rd.resolutionList as Array<Record<string, unknown>>)
        : [];
      for (const r of resList) {
        if (targetType === "tv") {
          const itemSe = Number(r.se ?? r.season ?? 0);
          const itemEp = Number(r.ep ?? r.episode ?? 0);
          if (
            itemSe > 0 &&
            itemEp > 0 &&
            (itemSe !== season || itemEp !== episode)
          ) {
            continue;
          }
        }
        parseExtCaptionsArray(r.extCaptions, extractedSubtitles, seenSubUrls);
        const resLink = String(r.resourceLink || "");
        if (!resLink || seenUrls.has(resLink)) continue;
        const dur = Number(r.duration ?? 0);
        const size = Number(r.size ?? 0);
        if (isFakeStream(resLink, dur, size)) continue;
        seenUrls.add(resLink);
        const { resVal, qualLabel } = parseResolution(
          String(r.resolution || ""),
          1080,
        );
        rawStreams.push({
          quality: qualLabel,
          resolutionNum: resVal,
          url: resLink,
          size,
          duration: dur,
        });
      }

      const directUrl = String(rd.downloadUrl || rd.resourceLink || "");
      if (directUrl && !seenUrls.has(directUrl)) {
        const rdSize = Number(rd.firstSize ?? rd.totalSize ?? 0);
        const rdDur = Number(rd.duration ?? 0);
        if (!isFakeStream(directUrl, rdDur, rdSize)) {
          seenUrls.add(directUrl);
          const { resVal, qualLabel } = parseResolution(
            String(rd.resolution || ""),
            1080,
          );
          rawStreams.push({
            quality: qualLabel,
            resolutionNum: resVal,
            url: directUrl,
            size: rdSize,
            duration: rdDur,
          });
        }
      }
    }

    let activeReferer = "https://123moviesfree.club/";
    let captionDomain = "https://123moviesfree.club";
    let captionStreamId: string | null = null;
    let captionFormat = "MP4";
    const effectiveDetailPath = playDetailPath || activeDetails.detailPath;

    if (effectiveDetailPath) {
      try {
        let token = await this.bootstrapToken();
        const querySe = targetType === "tv" ? season : 0;
        const queryEp = targetType === "tv" ? episode : 0;
        let retriedFreshToken = false;

        for (const domain of WEB_DOMAINS) {
          for (let attempt = 0; attempt < 2; attempt++) {
            let shouldRetry = false;
            try {
              const encPath = encodeURIComponent(effectiveDetailPath);
              const playUrl = `${domain}/wefeed-h5api-bff/subject/play?subjectId=${encodeURIComponent(
                playSubjectId,
              )}&se=${querySe}&ep=${queryEp}&detailPath=${encPath}&streamSignType=0&supportCodecs%5Bhevc%5D=0&supportCodecs%5Bh264%5D=1`;
              const refUrl = `${domain}/movies/${effectiveDetailPath}?id=${encodeURIComponent(
                playSubjectId,
              )}&type=/movie/detail&detailSe=&detailEp=&lang=en`;
              const resp = await fetch(playUrl, {
                headers: {
                  "User-Agent": MOBILE_WEB_UA,
                  Referer: refUrl,
                  Accept: "application/json",
                  "x-client-info": '{"timezone":"Asia/Calcutta"}',
                  "x-request-lang": "en",
                  "x-vip-restrict": "0",
                  "x-no-high-risk-restrict": "0",
                  "x-source": "moviebox",
                  Authorization: `Bearer ${token}`,
                },
                signal: AbortSignal.timeout(7000),
              });
              if (
                (resp.status === 401 ||
                  resp.status === 403 ||
                  resp.status === 441) &&
                !retriedFreshToken
              ) {
                retriedFreshToken = true;
                this.invalidateToken();
                token = await this.bootstrapToken();
                shouldRetry = true;
              } else if (resp.ok) {
                const rootObj = (await resp.json()) as {
                  code?: number;
                  data?: {
                    captions?: unknown;
                    subtitles?: unknown;
                    streams?: Array<Record<string, unknown>>;
                  };
                };
                const innerCode = Number(rootObj.code ?? 0);
                if (
                  (innerCode === 401 ||
                    innerCode === 403 ||
                    innerCode === 1004) &&
                  !retriedFreshToken
                ) {
                  retriedFreshToken = true;
                  this.invalidateToken();
                  token = await this.bootstrapToken();
                  shouldRetry = true;
                } else {
                  const dataObj = rootObj.data;
                  parseExtCaptionsArray(
                    dataObj?.captions || dataObj?.subtitles,
                    extractedSubtitles,
                    seenSubUrls,
                  );
                  const sArr = Array.isArray(dataObj?.streams)
                    ? dataObj.streams
                    : [];
                  for (const st of sArr) {
                    if (!captionStreamId && st.id) {
                      captionStreamId = String(st.id);
                      captionFormat = String(st.format || "MP4");
                      captionDomain = domain;
                    }
                    const stUrl = String(st.url || "");
                    const stDur = Number(st.duration ?? 0);
                    const stSize = Number(st.size ?? 0);
                    if (isFakeStream(stUrl, stDur, stSize)) continue;
                    if (seenUrls.has(stUrl)) continue;
                    const rawRes = String(st.resolutions || st.resolution || "");
                    const { resVal, qualLabel } = parseResolution(
                      rawRes,
                      Number(st.resolution ?? 1080) || 1080,
                    );
                    const isStHevc =
                      stUrl.toLowerCase().includes("/h265/") ||
                      String(st.codecName || "").toLowerCase() === "hevc";
                    const existingIdx = rawStreams.findIndex(
                      (x) => x.resolutionNum === resVal,
                    );
                    if (existingIdx >= 0) {
                      const existingUrl = rawStreams[existingIdx].url;
                      const existingIsHevc = existingUrl
                        .toLowerCase()
                        .includes("/h265/");
                      const isVerifiedCdn = (u: string) =>
                        /hakunaymatata\.com|aoneroom\.com|inmoviebox\.com/i.test(u);
                      if (
                        (existingIsHevc && !isStHevc) ||
                        (!isVerifiedCdn(existingUrl) && isVerifiedCdn(stUrl))
                      ) {
                        seenUrls.delete(existingUrl);
                        seenUrls.add(stUrl);
                        rawStreams[existingIdx] = {
                          quality: qualLabel,
                          resolutionNum: resVal,
                          url: stUrl,
                          size: stSize,
                          duration: stDur,
                        };
                      }
                      continue;
                    }
                    seenUrls.add(stUrl);
                    rawStreams.push({
                      quality: qualLabel,
                      resolutionNum: resVal,
                      url: stUrl,
                      size: stSize,
                      duration: stDur,
                    });
                  }
                  if (captionStreamId && rawStreams.length > 0) {
                    activeReferer = `${domain}/`;
                  }
                }
              }
            } catch {}
            if (!shouldRetry) break;
          }
          if (captionStreamId && rawStreams.length > 0) break;
        }

        if (captionStreamId) {
          const webCaps = await this.fetchMovieBoxCaptions(
            captionDomain,
            playSubjectId,
            captionStreamId,
            captionFormat,
            effectiveDetailPath,
            token,
          );
          for (const cap of webCaps) {
            if (!seenSubUrls.has(cap.url)) {
              seenSubUrls.add(cap.url);
              extractedSubtitles.push(cap);
            }
          }
        }
      } catch {}
    }

    if (targetType === "tv" && rawStreams.length === 0) {
      try {
        const nativeRes = await this.apiRequest(
          "GET",
          `/wefeed-mobile-bff/subject-api/play-info?subjectId=${encodeURIComponent(
            playSubjectId,
          )}&se=${season}&ep=${episode}`,
        );
        const nativeData = nativeRes.data as Record<string, unknown> | undefined;
        parseExtCaptionsArray(
          nativeData?.captions || nativeData?.subtitles,
          extractedSubtitles,
          seenSubUrls,
        );
        const rawArr = Array.isArray(nativeData?.streams)
          ? (nativeData.streams as Array<Record<string, unknown>>)
          : [];
        for (const st of rawArr) {
          const stUrl = String(st.url || "");
          const stDur = Number(st.duration ?? 0);
          const stSize = Number(st.size ?? 0);
          if (isFakeStream(stUrl, stDur, stSize) || seenUrls.has(stUrl)) continue;
          const rawRes = String(st.resolutions || st.resolution || "");
          const { resVal, qualLabel } = parseResolution(
            rawRes,
            Number(st.resolution ?? 1080) || 1080,
          );
          if (rawStreams.some((x) => x.resolutionNum === resVal)) continue;
          seenUrls.add(stUrl);
          rawStreams.push({
            quality: qualLabel,
            resolutionNum: resVal,
            url: stUrl,
            size: stSize,
            duration: stDur,
          });
        }
      } catch {}
    }

    if (rawStreams.length === 0) {
      if (playSubjectId !== matched.subjectId) {
        return this.resolveStream({
          ...params,
          dubId: null,
          regional: false,
        });
      }
      throw new Error(`No valid streams available on MovieBox for '${matched.title}'`);
    }

    if (extractedSubtitles.length === 0) {
      const osSubs = await fetchOpenSubtitlesByTmdb(
        tmdbId,
        targetType,
        season,
        episode,
        params.imdbId,
      );
      for (const s of osSubs) {
        if (!seenSubUrls.has(s.url)) {
          seenSubUrls.add(s.url);
          extractedSubtitles.push(s);
        }
      }
    }

    extractedSubtitles.sort((a, b) => {
      const aEn = a.language.toLowerCase() === "english" ? 0 : 1;
      const bEn = b.language.toLowerCase() === "english" ? 0 : 1;
      return aEn - bEn || a.language.localeCompare(b.language);
    });

    const tier = (s: RawStream) =>
      s.url.toLowerCase().includes("/h265/")
        ? 2
        : s.size > 4_800_000_000
          ? 1
          : 0;
    rawStreams.sort(
      (a, b) => tier(a) - tier(b) || b.resolutionNum - a.resolutionNum,
    );

    const isTv = targetType === "tv";
    const epTag = isTv
      ? `S${String(season).padStart(2, "0")}E${String(episode).padStart(2, "0")}`
      : resolvedYear
        ? `(${resolvedYear})`
        : "";
    const activeDubObj = finalDubs.find((d) => d.id === playSubjectId);
    const dubTag =
      activeDubObj && !activeDubObj.label.startsWith("Original")
        ? `[${activeDubObj.label}]`
        : "";

    const formattedStreams: HelperStream[] = rawStreams.map((s) => {
      const fileBase = [matched.title, epTag, dubTag, `[${s.quality}]`]
        .filter(Boolean)
        .join(" ")
        .trim();
      const downloadFileName = `${fileBase}.mp4`;
      let host = "";
      try {
        host = new URL(s.url).hostname.toLowerCase();
      } catch {}
      const isWebCdn =
        host.includes("bcdnxw") ||
        host.includes("123moviesfree") ||
        host.includes("sflix") ||
        s.url.includes("/bt/");
      const isNativeCdn =
        !isWebCdn &&
        (host.includes("hakunaymatata") || host.includes("aoneroom"));
      const headers: Record<string, string> = isNativeCdn
        ? { "User-Agent": "ExoPlayerLib/2.19.1" }
        : isWebCdn
          ? {
              Referer: activeReferer || "https://123moviesfree.club/",
              "User-Agent": CHROME_UA,
            }
          : {};

      return {
        quality: s.quality,
        resolutionNum: s.resolutionNum,
        format: "mp4",
        size: s.size > 0 ? s.size : null,
        sizeLabel: formatSize(s.size),
        duration: s.duration > 0 ? s.duration : null,
        streamUrl: s.url,
        downloadUrl: s.url,
        downloadFileName,
        headers,
      };
    });

    const best = formattedStreams[0];
    return {
      success: true,
      server: "moviebox",
      title: matched.title,
      subjectId: matched.subjectId,
      streamUrl: best.streamUrl,
      downloadUrl: best.downloadUrl,
      downloadFileName: best.downloadFileName,
      quality: best.quality,
      format: "mp4",
      duration: best.duration,
      dubs: finalDubs,
      streams: formattedStreams,
      subtitles: extractedSubtitles,
      headers: best.headers,
      referer: activeReferer,
    };
  }
}

export const movieBoxResolver = new MovieBoxResolver();
