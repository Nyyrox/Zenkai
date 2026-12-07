import { spawn, spawnSync, type ChildProcessWithoutNullStreams } from "node:child_process";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import zlib from "node:zlib";
import {
  extractAny,
  extractDirectStreamsFromPageHtml,
  filterPlayable,
  isKnownEmbedHost,
} from "./cloudstream-extractor";
import { logBuffer } from "./log-buffer";
import { CHROME_UA, type ExtractedVideoLink, type HelperStream, type HelperSubtitle } from "./types";

export interface Cs3ArchiveMetadata {
  id: string;
  name: string;
  version: string;
  entryClassName: string;
  description: string;
  authors: string[];
  iconUrl: string;
  types: string[];
  hasClassesDex: boolean;
}

export interface Cs3ApiDescriptor {
  name: string;
  mainUrl: string;
  lang: string;
  hasMainPage: boolean;
  supportedTypes: string[];
  mainPage: Array<{ name: string; data: string; horizontalImages: boolean }>;
}

export interface Cs3CatalogItem {
  title: string;
  url: string;
  apiName: string;
  type: string;
  posterUrl: string;
  year: number | null;
  quality: string;
  score: string | null;
  episodes: number | null;
}

export interface Cs3EpisodeItem {
  season: number;
  episode: number;
  name: string;
  overview: string;
  posterUrl: string;
  runtime: number | null;
  data: string;
  dubStatus: string;
}

export interface Cs3LoadedDetail {
  title: string;
  url: string;
  apiName: string;
  type: string;
  posterUrl: string;
  backdropUrl: string;
  year: number | null;
  plot: string;
  rating: number | null;
  duration: number | null;
  tags: string[];
  dubStatuses: string[];
  episodes: Cs3EpisodeItem[];
  recommendations: Cs3CatalogItem[];
  directMovieDataUrl: string | null;
  tmdbIdHint: number | null;
  imdbIdHint: string | null;
}

export interface Cs3RuntimeStatus {
  available: boolean;
  running: boolean;
  javaPath: string | null;
  javaVersion: string | null;
  hostJarPath: string | null;
  loadedCount: number;
  loadedPlugins: string[];
  reason?: string;
}

interface PendingRpc {
  resolve: (value: Record<string, unknown>) => void;
  reject: (err: Error) => void;
  timer: NodeJS.Timeout;
}

function getWindowsProgramDirs(): string[] {
  const dirs: string[] = [];
  const home = os.homedir();
  for (const base of [
    path.join(home, ".jdks"),
    "C:\\Program Files\\Java",
    "C:\\Program Files\\Eclipse Adoptium",
    "C:\\Program Files\\Microsoft",
    "C:\\Program Files\\BellSoft",
    "C:\\Program Files\\Zulu",
    "C:\\Program Files\\Amazon Corretto",
  ]) {
    if (fs.existsSync(base)) {
      try {
        for (const entry of fs.readdirSync(base)) {
          dirs.push(path.join(base, entry, "bin"));
        }
      } catch {}
    }
  }
  return dirs;
}

export function findJavaExecutable(): string | null {
  const binName = process.platform === "win32" ? "java.exe" : "java";
  const candidates: string[] = [];
  if (process.env.ZENKAI_JAVA_HOME) {
    candidates.push(path.join(process.env.ZENKAI_JAVA_HOME, "bin", binName));
  }
  if (process.env.JAVA_HOME) {
    candidates.push(path.join(process.env.JAVA_HOME, "bin", binName));
  }
  if (process.env.JDK_HOME) {
    candidates.push(path.join(process.env.JDK_HOME, "bin", binName));
  }
  if (process.platform === "win32") {
    for (const dir of getWindowsProgramDirs()) {
      candidates.push(path.join(dir, binName));
    }
  }
  for (const c of candidates) {
    if (fs.existsSync(c)) return c;
  }

  try {
    const cmd = process.platform === "win32" ? "where.exe" : "which";
    const probe = spawnSync(cmd, ["java"], { encoding: "utf8", timeout: 2500 });
    if (probe.status === 0 && probe.stdout) {
      const first = probe.stdout
        .split(/\r?\n/)
        .map((s) => s.trim())
        .find((s) => Boolean(s) && fs.existsSync(s));
      if (first) return first;
    }
  } catch {}

  return null;
}

export function resolveCs3RuntimeDir(): string | null {
  let appPath = "";
  try {
    // eslint-disable-next-line @typescript-eslint/no-require-imports
    const { app } = require("electron") as { app?: { getAppPath?: () => string } };
    if (app?.getAppPath) appPath = app.getAppPath();
  } catch {}

  const candidates = [
    typeof process.resourcesPath === "string"
      ? path.join(process.resourcesPath, "cs3-runtime")
      : "",
    appPath ? path.resolve(appPath, "..", "cs3-runtime") : "",
    appPath ? path.resolve(appPath, "resources", "cs3-runtime") : "",
    path.resolve(__dirname, "..", "..", "..", "cs3-runtime"),
    path.resolve(process.cwd(), "resources", "cs3-runtime"),
    path.resolve(__dirname, "..", "..", "resources", "cs3-runtime"),
    path.resolve(__dirname, "..", "..", "..", "resources", "cs3-runtime"),
  ].filter(Boolean);

  for (const dir of candidates) {
    const hostJar = path.join(dir, "zenkai-cs3-host.jar");
    const libDir = path.join(dir, "lib");
    if (fs.existsSync(hostJar) && fs.existsSync(libDir)) {
      return dir;
    }
  }
  return null;
}

export function mapTvTypesToZenkai(tvTypes: string[]): string[] {
  const out = new Set<string>();
  for (const raw of tvTypes) {
    switch (raw.trim().toLowerCase()) {
      case "movie":
      case "movies":
      case "film":
        out.add("movie");
        break;
      case "documentary":
        out.add("movie");
        out.add("documentary");
        break;
      case "tvseries":
      case "tv":
      case "series":
      case "show":
      case "tvshow":
        out.add("series");
        break;
      case "asiandrama":
        out.add("series");
        out.add("asiandrama");
        break;
      case "cartoon":
        out.add("series");
        out.add("cartoon");
        break;
      case "anime":
      case "ova":
      case "donghua":
        out.add("anime");
        break;
      case "animemovie":
      case "animemovies":
        out.add("anime");
        out.add("movie");
        out.add("animemovie");
        break;
      case "live":
      case "livetv":
      case "iptv":
      case "channel":
        out.add("live");
        break;
      case "torrent":
      case "torrents":
        out.add("torrent");
        break;
      case "manga":
      case "manhwa":
      case "manhua":
        out.add("manga");
        break;
      case "novel":
      case "novels":
      case "lightnovel":
        out.add("novel");
        break;
      default:
        break;
    }
  }
  return out.size > 0 ? Array.from(out) : ["movie", "series"];
}

/**
 * Pure Node ZIP central-directory reader for CloudStream .cs3 plugins.
 * Extracts `classes.dex` presence & parses `manifest.json` without spawning Java.
 */
export function inspectCs3Buffer(
  buf: Buffer,
  fallbackName = "",
  sourceUrl = "",
): Cs3ArchiveMetadata {
  if (buf.length < 64 || buf[0] !== 0x50 || buf[1] !== 0x4b) {
    throw new Error("Invalid .cs3 plugin archive (expected ZIP header)");
  }

  let eocdOffset = -1;
  const minOff = Math.max(0, buf.length - 65558);
  for (let i = buf.length - 22; i >= minOff; i--) {
    if (buf.readUInt32LE(i) === 0x06054b50) {
      eocdOffset = i;
      break;
    }
  }
  if (eocdOffset < 0) {
    throw new Error("Corrupted .cs3 archive (missing ZIP directory)");
  }

  const totalEntries = buf.readUInt16LE(eocdOffset + 10);
  const cdOffset = buf.readUInt32LE(eocdOffset + 16);

  let pos = cdOffset;
  let hasClassesDex = false;
  let manifestText = "";

  for (let i = 0; i < totalEntries && pos + 46 <= buf.length; i++) {
    if (buf.readUInt32LE(pos) !== 0x02014b50) break;
    const compressionMethod = buf.readUInt16LE(pos + 10);
    const compressedSize = buf.readUInt32LE(pos + 20);
    const nameLen = buf.readUInt16LE(pos + 28);
    const extraLen = buf.readUInt16LE(pos + 30);
    const commentLen = buf.readUInt16LE(pos + 32);
    const localHeaderOffset = buf.readUInt32LE(pos + 42);
    const entryName = buf.toString("utf8", pos + 46, pos + 46 + nameLen);

    if (entryName === "classes.dex" || /^classes\d*\.dex$/i.test(entryName)) {
      hasClassesDex = true;
    } else if (entryName === "manifest.json" && localHeaderOffset + 30 <= buf.length) {
      const lfhNameLen = buf.readUInt16LE(localHeaderOffset + 26);
      const lfhExtraLen = buf.readUInt16LE(localHeaderOffset + 28);
      const dataStart = localHeaderOffset + 30 + lfhNameLen + lfhExtraLen;
      const dataSlice = buf.subarray(dataStart, dataStart + compressedSize);
      if (compressionMethod === 0) {
        manifestText = dataSlice.toString("utf8");
      } else if (compressionMethod === 8) {
        manifestText = zlib.inflateRawSync(dataSlice).toString("utf8");
      } else {
        throw new Error(`Unsupported ZIP compression ${compressionMethod} in manifest.json`);
      }
    }

    pos += 46 + nameLen + extraLen + commentLen;
  }

  if (!hasClassesDex) {
    throw new Error("Archive is not a CloudStream .cs3 plugin (missing classes.dex)");
  }
  if (!manifestText.trim()) {
    throw new Error("Archive is missing manifest.json");
  }

  const parsed = JSON.parse(manifestText) as {
    name?: string;
    internalName?: string;
    id?: string;
    version?: string | number;
    pluginClassName?: string;
    description?: string;
    authors?: string[];
    iconUrl?: string;
    tvTypes?: string[];
  };

  const entryClassName = (parsed.pluginClassName ?? "").trim();
  if (!entryClassName) {
    throw new Error("manifest.json does not specify pluginClassName");
  }

  const baseNameHint =
    fallbackName.trim() ||
    sourceUrl
      .split("?")[0]
      .split("/")
      .pop()
      ?.replace(/\.cs3$/i, "")
      ?.trim() ||
    "CS3 Plugin";
  const name = (parsed.name ?? "").trim() || baseNameHint;
  const rawId =
    (parsed.internalName ?? "").trim() ||
    (parsed.id ?? "").trim() ||
    name;
  const id =
    rawId
      .toLowerCase()
      .replace(/[^a-z0-9_]+/g, "_")
      .replace(/^_+|_+$/g, "") || `cs3_${Date.now()}`;
  const version =
    parsed.version !== undefined && parsed.version !== null
      ? String(parsed.version).trim() || "1"
      : "1";
  const tvRaw = Array.isArray(parsed.tvTypes) ? parsed.tvTypes : [];

  return {
    id,
    name,
    version,
    entryClassName,
    description: (parsed.description ?? "").trim(),
    authors: Array.isArray(parsed.authors)
      ? parsed.authors.map((a) => String(a).trim()).filter(Boolean)
      : [],
    iconUrl: (parsed.iconUrl ?? "").trim(),
    types: tvRaw.length > 0 ? mapTvTypesToZenkai(tvRaw) : [],
    hasClassesDex,
  };
}

export function inspectCs3File(
  filePath: string,
  fallbackName = "",
  sourceUrl = "",
): Cs3ArchiveMetadata {
  const buf = fs.readFileSync(filePath);
  return inspectCs3Buffer(buf, fallbackName, sourceUrl);
}

export function buildGitHubMirrorCandidates(rawUrl: string): string[] {
  const trimmed = rawUrl.trim();
  if (!trimmed) return [];
  const out = new Set<string>();

  // Rewrite github.com/<owner>/<repo>/blob/<branch>/<path> to raw
  const blobMatch = /^https?:\/\/github\.com\/([^/]+)\/([^/]+)\/blob\/(.+)$/i.exec(trimmed);
  const normalized = blobMatch
    ? `https://raw.githubusercontent.com/${blobMatch[1]}/${blobMatch[2]}/${blobMatch[3]}`
    : trimmed;

  // Prefer jsDelivr before raw.githubusercontent when India/ISP networks block raw
  const rawMatch =
    /^https?:\/\/raw\.githubusercontent\.com\/([^/]+)\/([^/]+)\/(?:refs\/heads\/)?([^/]+)\/(.+)$/i.exec(
      normalized,
    );
  if (rawMatch) {
    out.add(`https://cdn.jsdelivr.net/gh/${rawMatch[1]}/${rawMatch[2]}@${rawMatch[3]}/${rawMatch[4]}`);
    out.add(normalized);
  } else {
    out.add(normalized);
    const jsdMatch =
      /^https?:\/\/cdn\.jsdelivr\.net\/gh\/([^/]+)\/([^/@]+)@([^/]+)\/(.+)$/i.exec(
        normalized,
      );
    if (jsdMatch) {
      out.add(
        `https://raw.githubusercontent.com/${jsdMatch[1]}/${jsdMatch[2]}/${jsdMatch[3]}/${jsdMatch[4]}`,
      );
    }
  }
  return Array.from(out);
}

class Cs3RuntimeHost {
  private proc: ChildProcessWithoutNullStreams | null = null;
  private startPromise: Promise<void> | null = null;
  private lineBuf = "";
  private nextId = 1;
  private pending = new Map<number, PendingRpc>();
  private queue: Promise<unknown> = Promise.resolve();
  private loadedPlugins = new Map<string, { cs3Path: string; entryClassName: string; apis: Cs3ApiDescriptor[] }>();
  private lastJavaVersion: string | null = null;
  private workDir: string | null = null;

  setWorkDir(dir: string): void {
    this.workDir = dir;
  }

  getStatus(): Cs3RuntimeStatus {
    const javaPath = findJavaExecutable();
    const runtimeDir = resolveCs3RuntimeDir();
    const hostJarPath = runtimeDir ? path.join(runtimeDir, "zenkai-cs3-host.jar") : null;
    if (!javaPath) {
      return {
        available: false,
        running: false,
        javaPath: null,
        javaVersion: null,
        hostJarPath,
        loadedCount: 0,
        loadedPlugins: [],
        reason: "Java 17+ runtime (java.exe) not found on PATH, JAVA_HOME, or ~/.jdks",
      };
    }
    if (!runtimeDir || !hostJarPath) {
      return {
        available: false,
        running: false,
        javaPath,
        javaVersion: this.lastJavaVersion,
        hostJarPath: null,
        loadedCount: 0,
        loadedPlugins: [],
        reason: "Compiled resources/cs3-runtime host JAR not found",
      };
    }
    return {
      available: true,
      running: Boolean(this.proc && !this.proc.killed && this.proc.exitCode === null),
      javaPath,
      javaVersion: this.lastJavaVersion,
      hostJarPath,
      loadedCount: this.loadedPlugins.size,
      loadedPlugins: Array.from(this.loadedPlugins.keys()),
    };
  }

  private async ensureStarted(): Promise<void> {
    if (this.proc && !this.proc.killed && this.proc.exitCode === null) {
      return;
    }
    if (this.startPromise) {
      return this.startPromise;
    }

    this.startPromise = (async () => {
      const javaPath = findJavaExecutable();
      const runtimeDir = resolveCs3RuntimeDir();
      if (!javaPath) {
        throw new Error(
          "Java 17+ runtime not detected on this system. Install Eclipse Temurin / Java 21 to execute .cs3 plugins.",
        );
      }
      if (!runtimeDir) {
        throw new Error("Zenkai CS3 runtime assets (resources/cs3-runtime) are missing.");
      }

      const hostJar = path.join(runtimeDir, "zenkai-cs3-host.jar");
      const libGlob = path.join(runtimeDir, "lib", "*");
      const cp = `${hostJar}${path.delimiter}${libGlob}`;
      const workDir = this.workDir || path.join(os.tmpdir(), "zenkai_cs3_runtime");
      fs.mkdirSync(workDir, { recursive: true });

      const child = spawn(
        javaPath,
        [
          "-Xmx512m",
          "-Xss32m",
          "-Djava.net.preferIPv4Stack=true",
          "-cp",
          cp,
          "com.nyyrox.zenkai.cs3host.Cs3HostServer",
        ],
        {
          stdio: ["pipe", "pipe", "pipe"],
          windowsHide: true,
          env: {
            ...process.env,
            ZENKAI_CS3_WORKDIR: workDir,
          },
        },
      );

      this.proc = child;
      this.lineBuf = "";

      child.stdout.setEncoding("utf8");
      child.stdout.on("data", (chunk: string) => {
        this.lineBuf += chunk;
        while (true) {
          const idx = this.lineBuf.indexOf("\n");
          if (idx < 0) break;
          const line = this.lineBuf.slice(0, idx).trim();
          this.lineBuf = this.lineBuf.slice(idx + 1);
          if (!line) continue;
          try {
            const msg = JSON.parse(line) as Record<string, unknown>;
            const id = Number(msg.id);
            const p = this.pending.get(id);
            if (p) {
              clearTimeout(p.timer);
              this.pending.delete(id);
              p.resolve(msg);
            }
          } catch {}
        }
      });

      child.stderr.setEncoding("utf8");
      child.stderr.on("data", (chunk: string) => {
        const clean = chunk.trim();
        if (clean && !clean.includes("No Server matched")) {
          logBuffer.info("CS3", clean.slice(0, 260));
        }
      });

      child.on("exit", (code) => {
        if (this.proc === child) {
          this.proc = null;
        }
        for (const [id, p] of this.pending) {
          clearTimeout(p.timer);
          p.reject(new Error(`CS3 host exited unexpectedly (code ${code ?? -1})`));
          this.pending.delete(id);
        }
      });

      const pingRes = await this.rawRpc({ action: "ping" }, 12_000);
      if (pingRes.ok && typeof pingRes.javaVersion === "string") {
        this.lastJavaVersion = pingRes.javaVersion;
      }
      logBuffer.ok("CS3", `CloudStream .cs3 host ready (Java ${this.lastJavaVersion ?? "JVM"})`);
    })();

    try {
      await this.startPromise;
    } finally {
      this.startPromise = null;
    }
  }

  private rawRpc(payload: Record<string, unknown>, timeoutMs = 35_000): Promise<Record<string, unknown>> {
    return new Promise((resolve, reject) => {
      const child = this.proc;
      if (!child || child.killed || child.exitCode !== null) {
        reject(new Error("CS3 runtime process is not running"));
        return;
      }
      const id = this.nextId++;
      const timer = setTimeout(() => {
        this.pending.delete(id);
        reject(new Error(`CS3 action '${String(payload.action)}' timed out after ${timeoutMs}ms`));
      }, timeoutMs);
      this.pending.set(id, { resolve, reject, timer });
      try {
        child.stdin.write(`${JSON.stringify({ id, ...payload })}\n`);
      } catch (err) {
        clearTimeout(timer);
        this.pending.delete(id);
        reject(err instanceof Error ? err : new Error(String(err)));
      }
    });
  }

  private async callRpcConcurrent<T = Record<string, unknown>>(
    payload: Record<string, unknown>,
    timeoutMs = 20_000,
  ): Promise<T> {
    await this.ensureStarted();
    const res = await this.rawRpc(payload, timeoutMs);
    if (!res.ok) {
      throw new Error(typeof res.error === "string" ? res.error : "CS3 invocation failed");
    }
    return res as T;
  }

  private callRpcSerialized<T = Record<string, unknown>>(
    payload: Record<string, unknown>,
    timeoutMs = 35_000,
  ): Promise<T> {
    const run = async () => {
      await this.ensureStarted();
      const res = await this.rawRpc(payload, timeoutMs);
      if (!res.ok) {
        throw new Error(typeof res.error === "string" ? res.error : "CS3 invocation failed");
      }
      return res as T;
    };
    const next = this.queue.then(run, run);
    this.queue = next.catch(() => {});
    return next;
  }

  async ping(): Promise<Cs3RuntimeStatus> {
    try {
      await this.callRpcConcurrent({ action: "ping" }, 10_000);
    } catch {}
    return this.getStatus();
  }

  async loadPlugin(
    pluginId: string,
    cs3Path: string,
    entryClassName = "",
  ): Promise<Cs3ApiDescriptor[]> {
    const res = await this.callRpcSerialized<{ apis?: Cs3ApiDescriptor[] }>({
      action: "load",
      pluginId,
      cs3Path,
      entryClassName,
    });
    const apis = Array.isArray(res.apis) ? res.apis : [];
    this.loadedPlugins.set(pluginId, { cs3Path, entryClassName, apis });
    return apis;
  }

  async unloadPlugin(pluginId: string): Promise<void> {
    this.loadedPlugins.delete(pluginId);
    if (!this.proc || this.proc.killed || this.proc.exitCode !== null) return;
    await this.callRpcSerialized({ action: "unload", pluginId }, 8_000).catch(() => {});
  }

  getCachedApis(pluginId: string): Cs3ApiDescriptor[] {
    return this.loadedPlugins.get(pluginId)?.apis ?? [];
  }

  async getMainPage(
    pluginId: string,
    page = 1,
    requestData = "",
    requestName = "",
    apiName = "",
  ): Promise<{
    hasNext: boolean;
    items: Cs3CatalogItem[];
    sections: Array<{ name: string; isHorizontal: boolean; items: Cs3CatalogItem[] }>;
  }> {
    const res = await this.callRpcConcurrent<{
      hasNext?: boolean;
      items?: Cs3CatalogItem[];
      sections?: Array<{ name: string; isHorizontal: boolean; items: Cs3CatalogItem[] }>;
    }>(
      {
        action: "getMainPage",
        pluginId,
        page,
        requestData,
        requestName,
        apiName,
      },
      18_000,
    );
    return {
      hasNext: Boolean(res.hasNext),
      items: Array.isArray(res.items) ? res.items : [],
      sections: Array.isArray(res.sections) ? res.sections : [],
    };
  }

  async search(pluginId: string, query: string): Promise<Cs3CatalogItem[]> {
    const res = await this.callRpcConcurrent<{ items?: Cs3CatalogItem[] }>(
      {
        action: "search",
        pluginId,
        query,
      },
      16_000,
    );
    return Array.isArray(res.items) ? res.items : [];
  }

  async loadDetail(pluginId: string, url: string, apiName = ""): Promise<Cs3LoadedDetail> {
    const res = await this.callRpcConcurrent<{ detail: Cs3LoadedDetail }>(
      {
        action: "loadDetail",
        pluginId,
        url,
        apiName,
      },
      28_000,
    );
    return res.detail;
  }

  async loadLinks(
    pluginId: string,
    data: string,
    apiName = "",
  ): Promise<{ streams: HelperStream[]; subtitles: HelperSubtitle[] }> {
    const res = await this.callRpcConcurrent<{
      streams?: Array<{
        url: string;
        source: string;
        name: string;
        quality: string;
        qualityNum?: number;
        type: string;
        referer?: string;
        headers?: Record<string, string>;
      }>;
      subtitles?: Array<{ lang: string; label?: string; url: string }>;
    }>(
      {
        action: "loadLinks",
        pluginId,
        data,
        apiName,
      },
      38_000,
    );

    const isLikelyDirectCs3Url = (u: string, rawType: string): boolean => {
      const lower = u.toLowerCase().split("?")[0];
      const t = (rawType || "").toLowerCase();
      return (
        t === "m3u8" ||
        t === "dash" ||
        (t === "video" && !isKnownEmbedHost(u)) ||
        lower.endsWith(".mp4") ||
        lower.endsWith(".mkv") ||
        lower.endsWith(".webm") ||
        lower.endsWith(".m3u8") ||
        lower.endsWith(".m3u") ||
        lower.endsWith(".ts") ||
        u.includes("googleusercontent.com/videoplayback") ||
        u.includes("video-downloads.googleusercontent.com") ||
        u.includes("pixeldrain.") ||
        u.includes("workers.dev/") ||
        u.includes(".r2.cloudflarestorage.com/") ||
        u.includes(".r2.dev/")
      );
    };

    const inferCs3StreamFormat = (u: string, rawType: string): string => {
      const lower = u.toLowerCase().split("?")[0];
      if (rawType === "m3u8" || lower.endsWith(".m3u8") || lower.endsWith(".m3u")) return "hls";
      if (
        lower.endsWith(".mkv") ||
        /filename(?:%3d|=)[^&]*\.mkv/i.test(u) ||
        /%2emkv/i.test(u)
      ) {
        return "mkv";
      }
      if (lower.endsWith(".webm")) return "webm";
      return "mp4";
    };

    const candidatePriorityScore = (
      u: string,
      name: string,
      resNum: number,
      fmt: string,
    ): number => {
      const lowUrl = u.toLowerCase();
      let score = resNum;
      if (fmt === "hls") score += 200;
      if (lowUrl.includes("pixeldrain.")) score += 400;
      else if (lowUrl.includes(".r2.")) score += 350;
      if (lowUrl.includes("video-downloads.googleusercontent.com")) score -= 600;
      if (lowUrl.includes("settlar.io") || lowUrl.includes("vidtube.site")) score -= 700;
      if (/\b(dd2\.?0|ddp?\d|e?ac-?3)\b/i.test(name)) score -= 500;
      return score;
    };

    const detectCs3AudioHint = (text: string): string => {
      if (!text) return "";
      const m = text.match(
        /\b(hindi|english|japanese|tamil|telugu|malayalam|bengali|korean|indonesian|spanish|dual[\s._-]*audio|multi[\s._-]*audio|dubbed|subbed|dub|sub)\b/i,
      );
      if (!m) return "";
      const raw = m[1].toLowerCase();
      if (raw.startsWith("dual")) return "Dual Audio";
      if (raw.startsWith("multi")) return "Multi Audio";
      if (raw === "dub" || raw === "dubbed") return "Dub";
      if (raw === "sub" || raw === "subbed") return "Sub";
      return raw.charAt(0).toUpperCase() + raw.slice(1);
    };

    const formatCs3DisplayLabel = (
      qualityLabel: string,
      rawName: string,
      sourceName: string,
    ): string => {
      const q = (qualityLabel || "Auto").trim();
      const nameClean = rawName
        .replace(/https?:\/\/\S+/gi, "")
        .replace(/\b(1080p|720p|480p|360p|2160p|4k|auto)\b/gi, "")
        .replace(/^[\s\-·|]+|[\s\-·|]+$/g, "")
        .trim();
      const extra =
        nameClean && !q.toLowerCase().includes(nameClean.toLowerCase())
          ? nameClean
          : sourceName &&
              sourceName !== "CS3" &&
              !q.toLowerCase().includes(sourceName.toLowerCase())
            ? sourceName
            : "";
      return extra ? `${q} · ${extra}` : q;
    };

    const directCandidates: ExtractedVideoLink[] = [];
    const embedCandidates: Array<{
      url: string;
      source: string;
      name: string;
      quality: string;
      qualityNum: number;
      hdrs: Record<string, string>;
      referer: string;
    }> = [];
    const seen = new Set<string>();

    for (const raw of res.streams ?? []) {
      const u = (raw.url ?? "").trim();
      if (!u || seen.has(u)) continue;
      seen.add(u);

      const hdrs: Record<string, string> = { ...(raw.headers ?? {}) };
      if (raw.referer && !hdrs.Referer) hdrs.Referer = raw.referer;

      if (isLikelyDirectCs3Url(u, raw.type)) {
        const fmt = inferCs3StreamFormat(u, raw.type);
        const resNum = raw.qualityNum || 720;
        directCandidates.push({
          source: raw.source || "CS3",
          label: raw.name || raw.quality || "Auto",
          url: u,
          qualityLabel: raw.quality || "Auto",
          resolutionNum: resNum,
          format: fmt,
          headers: hdrs,
          isSeekable: fmt === "hls",
          responseMs: -candidatePriorityScore(u, raw.name || "", resNum, fmt),
        });
      } else {
        embedCandidates.push({
          url: u,
          source: raw.source || "CS3",
          name: raw.name || "",
          quality: raw.quality || "Auto",
          qualityNum: raw.qualityNum || 720,
          hdrs,
          referer: raw.referer || "",
        });
      }
    }

    directCandidates.sort((a, b) => a.responseMs - b.responseMs);

    const probedDirect =
      directCandidates.length > 0
        ? await filterPlayable(directCandidates).catch(() => [])
        : [];

    const extractedEmbedGroups = await Promise.all(
      embedCandidates.slice(0, 6).map(async (item) => {
        const extracted = await extractAny(item.source, item.url, item.referer, 0).catch(() => []);
        const verified = await filterPlayable(extracted).catch(() => []);
        return { item, links: verified };
      }),
    );

    let chosenDirect = probedDirect;
    const hasVerifiedEmbeds = extractedEmbedGroups.some((g) => g.links.length > 0);
    if (chosenDirect.length === 0 && !hasVerifiedEmbeds) {
      const pageUrls = new Set<string>();
      const addPageUrlCandidate = (candidate: string) => {
        const trimmed = candidate.trim();
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) return;
        try {
          const parsed = new URL(trimmed);
          if (parsed.pathname === "/" && !parsed.search) return;
          pageUrls.add(trimmed);
        } catch {}
      };

      const rawData = (data ?? "").trim();
      if (rawData.startsWith("{")) {
        try {
          const parsedData = JSON.parse(rawData) as { url?: string };
          if (typeof parsedData.url === "string") addPageUrlCandidate(parsedData.url);
        } catch {}
      } else {
        addPageUrlCandidate(rawData);
      }

      for (const raw of res.streams ?? []) {
        if (raw.referer) addPageUrlCandidate(raw.referer);
      }

      const fallbackSource = res.streams?.[0]?.source || apiName || "CS3";
      const fallbackGroups = await Promise.all(
        [...pageUrls]
          .slice(0, 3)
          .map((pageUrl) =>
            extractDirectStreamsFromPageHtml(pageUrl, fallbackSource, pageUrl).catch(() => []),
          ),
      );
      chosenDirect = fallbackGroups.flat();
    }

    const streams: HelperStream[] = [];
    const emittedUrls = new Set<string>();
    const appendLink = (
      link: ExtractedVideoLink,
      headersOverride?: Record<string, string>,
      rawNameHint = "",
    ) => {
      if (!link.url || emittedUrls.has(link.url)) return;
      emittedUrls.add(link.url);
      const qLabel = link.qualityLabel || "Auto";
      const displayLabel = formatCs3DisplayLabel(
        qLabel,
        rawNameHint || link.label || "",
        link.source || "",
      );
      const audioLang = detectCs3AudioHint(`${rawNameHint} ${link.label} ${link.source}`);
      streams.push({
        quality: displayLabel,
        label: displayLabel,
        audioLang: audioLang || undefined,
        resolutionNum: link.resolutionNum || 720,
        format: link.format || "mp4",
        streamUrl: link.url,
        downloadUrl: link.url,
        headers: headersOverride ?? link.headers,
      });
    };

    for (const d of chosenDirect) appendLink(d);
    for (const { item, links } of extractedEmbedGroups) {
      for (const link of links) {
        appendLink(
          {
            ...link,
            qualityLabel: link.qualityLabel || item.quality,
            resolutionNum: link.resolutionNum || item.qualityNum,
          },
          { ...item.hdrs, ...link.headers },
          item.name || item.source,
        );
      }
    }

    const subtitles: HelperSubtitle[] = (res.subtitles ?? []).map((s, idx) => ({
      id: `cs3_sub_${idx}`,
      label: s.label || s.lang || "Subtitle",
      language: s.lang || "en",
      url: s.url,
      source: "cs3",
    }));

    return { streams, subtitles };
  }

  dispose(): void {
    this.loadedPlugins.clear();
    if (this.proc && !this.proc.killed) {
      try {
        this.proc.stdin.end();
      } catch {}
      const ref = this.proc;
      setTimeout(() => {
        try {
          if (ref.exitCode === null) ref.kill();
        } catch {}
      }, 600);
    }
    this.proc = null;
  }
}

export async function downloadFileWithMirrors(
  url: string,
  destPath: string,
  maxBytes = 50 * 1024 * 1024,
): Promise<Buffer> {
  const candidates = buildGitHubMirrorCandidates(url);
  let lastErr: Error | null = null;
  for (const cand of candidates) {
    try {
      const resp = await fetch(cand, {
        headers: { "User-Agent": CHROME_UA },
        signal: AbortSignal.timeout(25_000),
      });
      if (!resp.ok) {
        throw new Error(`HTTP ${resp.status} fetching ${cand}`);
      }
      const arrBuf = await resp.arrayBuffer();
      const buf = Buffer.from(arrBuf);
      if (buf.length < 32 || buf.length > maxBytes) {
        throw new Error(`Unexpected file size (${buf.length} bytes) from ${cand}`);
      }
      fs.mkdirSync(path.dirname(destPath), { recursive: true });
      fs.writeFileSync(destPath, buf);
      return buf;
    } catch (err) {
      lastErr = err instanceof Error ? err : new Error(String(err));
    }
  }
  throw lastErr ?? new Error(`Failed downloading ${url}`);
}

export const cs3Runtime = new Cs3RuntimeHost();
