import { app, BrowserWindow } from "electron";
import { once } from "node:events";
import fs from "node:fs";
import fsp from "node:fs/promises";
import path from "node:path";
import { Readable } from "node:stream";
import { finished } from "node:stream/promises";
import { resolveStream } from "../api/stream";
import { resolveExtensionHeadersForUrl } from "../extension-rules";
import { log } from "../logger";
import { showNotification } from "../notify";
import { getSettings } from "../settings";
import {
  downloadHlsStream,
  verifyMediaFileIntegrity,
} from "./hls-download";
import { sanitizeFilename } from "./sanitize";
import { downloadSubtitles } from "./subtitles";

export interface DownloadEntry {
  id: string;
  name: string;
  status: "queued" | "active" | "paused" | "done" | "error";
  bytes: number;
  total: number;
  url?: string; // persisted for relaunch resume; never returned over IPC
  anilistId?: number;
  episode?: number;
  audio?: "sub" | "dub";
  server?: string;
  withSubtitles?: boolean;
  segmentsTotal?: number;
  segmentsDone?: number;
  path?: string;
  title?: string;
  format?: string;
  headers?: Record<string, string>;
  error?: string;
}

export type PublicDownload = Omit<DownloadEntry, "url">;

export const MAX_ACTIVE = 3;

const items = new Map<string, DownloadEntry>();
const controllers = new Map<string, AbortController>();
const activeRuns = new Map<string, Promise<void>>();
const pausingIds = new Set<string>();
let loaded = false;

const indexFile = (): string =>
  path.join(app.getPath("userData"), "downloads.json");
const downloadDir = (): string => getSettings().downloadDir;
const partOf = (e: DownloadEntry): string =>
  path.join(downloadDir(), `${e.name}.part`);
const finalOf = (e: DownloadEntry): string => path.join(downloadDir(), e.name);

function syncBytesFromPart(e: DownloadEntry): void {
  try {
    e.bytes = fs.statSync(partOf(e)).size;
  } catch {
    e.bytes = 0;
    if (e.anilistId !== undefined) {
      e.segmentsDone = 0;
    }
  }
}

function persist(): void {
  const file = indexFile();
  fs.mkdirSync(path.dirname(file), { recursive: true });
  const tmp = `${file}.tmp`;
  fs.writeFileSync(tmp, JSON.stringify([...items.values()], null, 2));
  fs.renameSync(tmp, file);
}

export function updateTaskbarProgress(): void {
  try {
    if (typeof BrowserWindow === "undefined" || !BrowserWindow.getAllWindows) {
      return;
    }
    const win = BrowserWindow.getAllWindows().find((w) => !w.isDestroyed());
    if (!win || typeof win.setProgressBar !== "function") return;
    const active = [...items.values()].filter((d) => d.status === "active");
    if (active.length === 0) {
      win.setProgressBar(-1);
      return;
    }
    const avg =
      active.reduce(
        (acc, d) => acc + (d.total > 0 ? d.bytes / d.total : 0),
        0,
      ) / active.length;
    win.setProgressBar(Math.max(0, Math.min(1, avg)));
  } catch {
    // Non-fatal if running in headless or test environment
  }
}

export async function canFitDownload(
  estimatedBytes = 250 * 1024 * 1024,
): Promise<{
  ok: boolean;
  freeBytes: number;
  requiredBytes: number;
}> {
  const dir = downloadDir();
  try {
    fs.mkdirSync(dir, { recursive: true });
    const st = await fsp.statfs(dir);
    const freeBytes = st.bavail * st.bsize;
    const requiredBytes = Math.round(estimatedBytes * 1.15); // 15% safety headroom
    return { ok: freeBytes >= requiredBytes, freeBytes, requiredBytes };
  } catch {
    return { ok: true, freeBytes: 0, requiredBytes: estimatedBytes };
  }
}

function loadIndex(): void {
  if (loaded) return;
  loaded = true;
  let raw: string;
  try {
    raw = fs.readFileSync(indexFile(), "utf8");
  } catch {
    return; // no index yet
  }
  let parsed: unknown;
  try {
    parsed = JSON.parse(raw);
  } catch {
    console.warn("[downloads] corrupt index ignored");
    return;
  }
  if (!Array.isArray(parsed)) {
    console.warn("[downloads] malformed index ignored");
    return;
  }
  for (const e of parsed as Partial<DownloadEntry>[]) {
    if (!e || typeof e.id !== "string" || typeof e.name !== "string") continue;
    const entry: DownloadEntry = {
      id: e.id,
      name: e.name,
      status:
        e.status === "done" || e.status === "error" || e.status === "paused"
          ? e.status
          : "queued",
      bytes: typeof e.bytes === "number" ? e.bytes : 0,
      total: typeof e.total === "number" ? e.total : 0,
      url: typeof e.url === "string" ? e.url : undefined,
      anilistId: typeof e.anilistId === "number" ? e.anilistId : undefined,
      episode: typeof e.episode === "number" ? e.episode : undefined,
      audio: e.audio === "sub" || e.audio === "dub" ? e.audio : undefined,
      server: typeof e.server === "string" ? e.server : undefined,
      withSubtitles: e.withSubtitles,
      segmentsTotal: e.segmentsTotal,
      segmentsDone: e.segmentsDone,
      path: e.path,
      title: e.title,
      format: e.format,
      error: e.error,
    };
    if (entry.status === "queued" || entry.status === "paused") {
      if (!entry.url && !entry.anilistId) {
        entry.status = "error"; // nothing to resume from
      } else {
        // .part on disk is the source of truth for bytes
        syncBytesFromPart(entry);
      }
    }
    items.set(entry.id, entry);
  }
}

function pump(): void {
  let active = 0;
  for (const e of items.values()) if (e.status === "active") active++;
  for (const e of items.values()) {
    if (active >= MAX_ACTIVE) break;
    if (
      e.status === "queued" &&
      !activeRuns.has(e.id) &&
      (e.url || e.anilistId)
    ) {
      active++;
      const p = run(e);
      activeRuns.set(e.id, p);
    }
  }
}

async function run(e: DownloadEntry): Promise<void> {
  e.status = "active";
  e.error = undefined;
  const controller = new AbortController();
  controllers.set(e.id, controller);
  persist();
  updateTaskbarProgress();
  log.download.info(`Starting download worker for "${e.name}" (${e.id})`);
  try {
    // Disk space guard (B3)
    const dir = downloadDir();
    try {
      fs.mkdirSync(dir, { recursive: true });
      const st = await fsp.statfs(dir);
      const freeBytes = st.bavail * st.bsize;
      const estimated = e.total > 0 ? e.total : 250 * 1024 * 1024;
      const required = Math.round(estimated * 1.15); // 15% safety margin
      if (freeBytes > 0 && freeBytes < required) {
        const needMb = Math.round(required / (1024 * 1024));
        const freeMb = Math.round(freeBytes / (1024 * 1024));
        throw new Error(
          `Insufficient disk space: need at least ${needMb}MB, available ${freeMb}MB`,
        );
      }
    } catch (err) {
      if (
        err instanceof Error &&
        err.message.startsWith("Insufficient disk space")
      ) {
        throw err;
      }
    }

    if (e.anilistId && e.episode && e.server && e.audio) {
      await downloadHls(e, controller.signal);
    } else {
      await downloadDirect(e, controller.signal);
    }

    if (!items.has(e.id)) return;
    if (
      pausingIds.has(e.id) ||
      controller.signal.aborted ||
      (e.status as DownloadEntry["status"]) === "paused"
    ) {
      e.status = "paused";
      e.error = undefined;
      syncBytesFromPart(e);
      return;
    }

    e.status = "done";
    e.error = undefined;
    log.download.success(`Download completed: "${e.name}" (${e.path})`);
    try {
      showNotification({
        id: e.id,
        title: "Download complete",
        body: e.name,
      });
    } catch (err) {
      console.warn(
        "[notify] failed:",
        err instanceof Error ? err.message : err,
      );
    }
  } catch (err) {
    if (!items.has(e.id)) return; // removed mid-flight
    if (
      pausingIds.has(e.id) ||
      (e.status as DownloadEntry["status"]) === "paused"
    ) {
      e.status = "paused";
      e.error = undefined;
      syncBytesFromPart(e);
      log.download.info(`Download paused: "${e.name}" (${e.id})`);
      return;
    }
    e.status = "error";
    e.error = err instanceof Error ? err.message : String(err);
    log.download.error(`Download failed ["${e.name}"]:`, e.error);
    console.error(
      `[downloads] ${e.id} failed:`,
      err instanceof Error ? err.message : err,
    );
  } finally {
    pausingIds.delete(e.id);
    controllers.delete(e.id);
    activeRuns.delete(e.id);
    if (items.has(e.id)) persist();
    updateTaskbarProgress();
    pump();
  }
}

async function downloadHls(
  e: DownloadEntry,
  signal: AbortSignal,
): Promise<void> {
  const dir = downloadDir();
  fs.mkdirSync(dir, { recursive: true });
  const finalPath = finalOf(e);
  e.path = finalPath;

  const streamInfo = await resolveStream({
    anilistId: e.anilistId!,
    episode: e.episode!,
    audio: e.audio!,
    server: e.server!,
    title: e.title,
    format: e.format,
  });

  if (signal.aborted) {
    throw new Error("Download aborted");
  }

  const res = await downloadHlsStream({
    masterM3uUrl: streamInfo.m3uUrl,
    allowedHosts: streamInfo.allowedHosts,
    referer: streamInfo.referer,
    outputPath: finalPath,
    startSegmentIndex: e.segmentsDone ?? 0,
    signal,
    onProgress: (done, total, bytesDone, estimatedTotalBytes) => {
      e.segmentsDone = done;
      e.segmentsTotal = total;
      if (typeof bytesDone === "number") e.bytes = bytesDone;
      if (typeof estimatedTotalBytes === "number") e.total = estimatedTotalBytes;
      persist();
      updateTaskbarProgress();
    },
  });

  e.segmentsDone = res.segmentsDone;
  e.segmentsTotal = res.segmentsTotal;
  e.bytes = res.bytesDone;
  e.total = res.bytesTotal;

  // Subtitles (best-effort)
  if (e.withSubtitles && !signal.aborted) {
    await downloadSubtitles({
      anilistId: e.anilistId!,
      episode: e.episode!,
      destinationTsPath: finalPath,
      title: e.title,
      format: e.format,
      allowedHosts: streamInfo.allowedHosts,
      referer: streamInfo.referer,
    }).catch((err) => {
      console.info("[downloads] subtitles failed:", err);
    });
  }
}

function unwrapDirectTarget(
  rawUrl: string,
  explicitHeaders?: Record<string, string>,
): { fetchUrl: string; fetchHeaders: Record<string, string> } {
  let fetchUrl = rawUrl;
  const unwrappedHeaders: Record<string, string> = {};

  try {
    const parsed = new URL(rawUrl);
    const host = parsed.hostname.toLowerCase();
    if (
      (host === "127.0.0.1" || host === "localhost") &&
      parsed.pathname === "/proxy" &&
      parsed.searchParams.has("url")
    ) {
      const inner = parsed.searchParams.get("url");
      if (inner && /^https?:\/\//i.test(inner)) {
        fetchUrl = inner;
        const hdrParam = parsed.searchParams.get("headers");
        if (hdrParam) {
          try {
            const obj = JSON.parse(hdrParam) as Record<string, string>;
            for (const [k, v] of Object.entries(obj)) {
              if (typeof v === "string" && v) unwrappedHeaders[k] = v;
            }
          } catch {}
        }
        const ref = parsed.searchParams.get("referer");
        if (ref && !unwrappedHeaders.Referer) unwrappedHeaders.Referer = ref;
        const org = parsed.searchParams.get("origin");
        if (org && !unwrappedHeaders.Origin) unwrappedHeaders.Origin = org;
        const ua = parsed.searchParams.get("ua");
        if (ua && !unwrappedHeaders["User-Agent"]) unwrappedHeaders["User-Agent"] = ua;
      }
    }
  } catch {}

  const { headers: extHeaders } = resolveExtensionHeadersForUrl(fetchUrl);
  const fetchHeaders: Record<string, string> = {
    ...extHeaders,
    ...unwrappedHeaders,
    ...(explicitHeaders ?? {}),
  };
  return { fetchUrl, fetchHeaders };
}

function isHlsUrlPath(u: string): boolean {
  return /\.(?:m3u8|m3u)(?:$|\?)/i.test(u);
}

async function downloadDirect(
  e: DownloadEntry,
  signal: AbortSignal,
): Promise<void> {
  const dir = downloadDir();
  fs.mkdirSync(dir, { recursive: true });
  const { fetchUrl, fetchHeaders } = unwrapDirectTarget(e.url!, e.headers);

  const runDirectAsHls = async (): Promise<void> => {
    const tsName = /\.(?:mp4|mkv|webm|m4v)$/i.test(e.name)
      ? e.name.replace(/\.(?:mp4|mkv|webm|m4v)$/i, ".ts")
      : e.name.toLowerCase().endsWith(".ts")
        ? e.name
        : `${e.name}.ts`;
    e.name = sanitizeFilename(tsName);
    const outPath = finalOf(e);
    e.path = outPath;
    e.format = "hls";
    let host = "";
    try {
      host = new URL(fetchUrl).hostname.toLowerCase();
    } catch {}
    const referer =
      fetchHeaders.Referer ?? fetchHeaders.referer ?? undefined;
    const hlsRes = await downloadHlsStream({
      masterM3uUrl: fetchUrl,
      allowedHosts: host ? [host] : [],
      referer,
      outputPath: outPath,
      startSegmentIndex: e.segmentsDone ?? 0,
      signal,
      onProgress: (done, total, bytesDone, estimatedTotalBytes) => {
        e.segmentsDone = done;
        e.segmentsTotal = total;
        if (typeof bytesDone === "number") e.bytes = bytesDone;
        if (typeof estimatedTotalBytes === "number") e.total = estimatedTotalBytes;
        persist();
        updateTaskbarProgress();
      },
    });
    e.segmentsDone = hlsRes.segmentsDone;
    e.segmentsTotal = hlsRes.segmentsTotal;
    e.bytes = hlsRes.bytesDone;
    e.total = hlsRes.bytesTotal;
  };

  if (isHlsUrlPath(fetchUrl)) {
    await runDirectAsHls();
    return;
  }

  const part = partOf(e);
  const finalPath = finalOf(e);
  e.path = finalPath;

  let offset = 0;
  try {
    offset = fs.statSync(part).size;
  } catch {
    offset = 0;
  }

  let append = false;
  let res: Response;
  if (offset > 0) {
    res = await fetch(fetchUrl, {
      headers: { ...fetchHeaders, Range: `bytes=${offset}-` },
      signal,
    });
    if (res.status === 206) {
      append = true;
    } else if (res.status === 416) {
      void res.body?.cancel().catch(() => {});
      fs.rmSync(part, { force: true });
      offset = 0;
      res = await fetch(fetchUrl, {
        headers: Object.keys(fetchHeaders).length > 0 ? fetchHeaders : undefined,
        signal,
      });
    } else {
      offset = 0;
    }
  } else {
    res = await fetch(fetchUrl, {
      headers: Object.keys(fetchHeaders).length > 0 ? fetchHeaders : undefined,
      signal,
    });
  }
  if (!res.ok) throw new Error(`HTTP ${res.status}`);

  const ct = (res.headers.get("content-type") ?? "").toLowerCase();
  if (ct.includes("mpegurl")) {
    void res.body?.cancel().catch(() => {});
    fs.rmSync(part, { force: true });
    await runDirectAsHls();
    return;
  }

  let total = 0;
  if (append) {
    const cr = res.headers.get("content-range");
    const m = cr ? /\/(\d+)\s*$/.exec(cr) : null;
    total = m ? Number(m[1]) : 0;
  } else {
    const cl = res.headers.get("content-length");
    total = cl ? Number(cl) : 0;
  }
  e.total = total;
  e.bytes = offset;

  const ws = fs.createWriteStream(part, { flags: append ? "a" : "w" });
  let bytes = offset;
  try {
    if (!res.body) throw new Error("empty response body");
    for await (const chunk of Readable.fromWeb(
      res.body as unknown as import("node:stream/web").ReadableStream,
    )) {
      if (signal.aborted) throw new Error("Download aborted");
      const buf = Buffer.isBuffer(chunk)
        ? chunk
        : Buffer.from(chunk as Uint8Array);
      bytes += buf.length;
      e.bytes = bytes;
      if (!ws.write(buf)) await once(ws, "drain");
    }
    ws.end();
    await finished(ws);
  } catch (err) {
    ws.destroy();
    throw err;
  }
  await verifyMediaFileIntegrity(part, path.extname(finalPath).toLowerCase());
  fs.renameSync(part, finalPath);
  e.bytes = bytes;
}

export function startDownload(p: {
  id: string;
  url?: string;
  name?: string;
  anilistId?: number;
  episode?: number;
  audio?: "sub" | "dub";
  server?: string;
  withSubtitles?: boolean;
  title?: string;
  format?: string;
  headers?: Record<string, string>;
}): void {
  loadIndex();
  const existing = items.get(p.id);
  if (
    existing &&
    (existing.status === "active" || existing.status === "queued")
  ) {
    return;
  }

  const filename = p.name
    ? sanitizeFilename(p.name)
    : p.anilistId && p.episode
      ? sanitizeFilename(
          `${p.title ? `${p.title}_` : ""}${p.anilistId}_E${p.episode}_${p.audio || "sub"}_${p.server || "megaplay"}.ts`,
        )
      : sanitizeFilename(`download_${p.id}.ts`);

  items.set(p.id, {
    id: p.id,
    url: p.url,
    name: filename,
    status: "queued",
    bytes: 0,
    total: 0,
    anilistId: p.anilistId,
    episode: p.episode,
    audio: p.audio,
    server: p.server,
    withSubtitles: p.withSubtitles,
    segmentsTotal: 0,
    segmentsDone: 0,
    title: p.title,
    format: p.format,
    headers: p.headers,
  });
  persist();
  pump();
}

export function pauseDownload(id: string): void {
  loadIndex();
  const e = items.get(id);
  if (!e) return;
  if (e.status !== "active" && e.status !== "queued") return;

  if (e.status === "active") {
    pausingIds.add(id);
  }
  e.status = "paused";
  e.error = undefined;
  controllers.get(id)?.abort();
  persist();
  updateTaskbarProgress();
}

export function resumeDownload(id: string): void {
  loadIndex();
  const e = items.get(id);
  if (!e || e.status !== "paused") return;
  if (!e.url && !e.anilistId) {
    e.status = "error";
    e.error = "Missing download source";
    persist();
    return;
  }

  pausingIds.delete(id);
  syncBytesFromPart(e);
  e.status = "queued";
  e.error = undefined;
  persist();
  pump();
}

export function retryDownload(id: string): void {
  loadIndex();
  const e = items.get(id);
  if (!e || e.status !== "error") return;
  if (!e.url && !e.anilistId) return;

  const resetPart =
    Boolean(e.error && /integrity/i.test(e.error)) ||
    (e.segmentsTotal !== undefined &&
      e.segmentsTotal > 0 &&
      (e.segmentsDone ?? 0) >= e.segmentsTotal);

  if (resetPart) {
    try {
      fs.rmSync(partOf(e), { force: true });
    } catch {}
    e.bytes = 0;
    e.total = 0;
    if (e.anilistId !== undefined) e.segmentsDone = 0;
  } else {
    syncBytesFromPart(e);
  }

  e.error = undefined;
  e.status = "queued";
  persist();
  pump();
}

export function listDownloads(): PublicDownload[] {
  loadIndex();
  return [...items.values()].map((e) => {
    const item: PublicDownload = {
      id: e.id,
      name: e.name,
      status: e.status,
      bytes: e.bytes,
      total: e.total,
    };
    if (e.anilistId !== undefined) {
      item.anilistId = e.anilistId;
      item.episode = e.episode;
      item.audio = e.audio;
      item.server = e.server;
      item.segmentsTotal = e.segmentsTotal;
      item.segmentsDone = e.segmentsDone;
    }
    if (e.path !== undefined) item.path = e.path;
    if (e.error !== undefined) item.error = e.error;
    return item;
  });
}

export function removeDownload(id: string): void {
  loadIndex();
  const e = items.get(id);
  if (!e) return;
  pausingIds.delete(id);
  controllers.get(id)?.abort();
  items.delete(id);
  if (e.status !== "done") {
    try {
      fs.rmSync(partOf(e), { force: true });
    } catch {}
  }
  persist();
  updateTaskbarProgress();
}

export function resumeDownloads(): void {
  loadIndex();
  pump();
}

export async function storageUsage(): Promise<{
  usedBytes: number;
  freeBytes: number;
}> {
  loadIndex();
  let usedBytes = 0;
  for (const e of items.values()) usedBytes += e.bytes;
  const dir = downloadDir();
  try {
    fs.mkdirSync(dir, { recursive: true });
    const st = await fsp.statfs(dir);
    return { usedBytes, freeBytes: st.bavail * st.bsize };
  } catch {
    return { usedBytes, freeBytes: 0 };
  }
}
