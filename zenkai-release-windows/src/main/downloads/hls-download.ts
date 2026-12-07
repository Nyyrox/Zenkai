import crypto from "node:crypto";
import fs from "node:fs";
import path from "node:path";
import { fetchViaProxy } from "../api/proxy";
import { HlsError, type HlsSegment, parseM3u8 } from "./hls";

export const MAX_PENDING_WRITES = 16;
const MAX_SEGMENT_ATTEMPTS = 3;
const SEGMENT_RETRY_BASE_MS = 300;
const MP4_BOX_TYPES = new Set([
  "ftyp",
  "moov",
  "mdat",
  "styp",
  "free",
  "wide",
  "skip",
  "sidx",
  "moof",
]);

export interface HlsDownloadOptions {
  masterM3uUrl: string;
  allowedHosts: string[];
  referer?: string;
  outputPath: string; // Destination .ts file
  startSegmentIndex?: number;
  onProgress?: (
    done: number,
    total: number,
    bytesDone?: number,
    estimatedTotalBytes?: number,
  ) => void;
  signal?: AbortSignal;
}

export interface HlsDownloadResult {
  segmentsTotal: number;
  segmentsDone: number;
  bytesDone: number;
  bytesTotal: number;
  outputPath: string;
}

function abortError(): Error {
  return new Error("Download aborted");
}

function raceAbort<T>(promise: Promise<T>, signal?: AbortSignal): Promise<T> {
  if (!signal) return promise;
  if (signal.aborted) {
    promise.catch(() => {});
    return Promise.reject(abortError());
  }
  return new Promise<T>((resolve, reject) => {
    const onAbort = () => {
      promise.catch(() => {});
      reject(abortError());
    };
    signal.addEventListener("abort", onAbort, { once: true });
    promise.then(
      (val) => {
        signal.removeEventListener("abort", onAbort);
        resolve(val);
      },
      (err) => {
        signal.removeEventListener("abort", onAbort);
        reject(err);
      },
    );
  });
}

function sleepWithAbort(ms: number, signal?: AbortSignal): Promise<void> {
  if (signal?.aborted) return Promise.reject(abortError());
  return new Promise<void>((resolve, reject) => {
    const onAbort = () => {
      clearTimeout(timer);
      reject(abortError());
    };
    const timer = setTimeout(() => {
      signal?.removeEventListener("abort", onAbort);
      resolve();
    }, ms);
    signal?.addEventListener("abort", onAbort, { once: true });
  });
}

/**
 * Verifies that a downloaded media `.part` file is non-empty and matches
 * expected container headers before renaming it to its final path.
 */
export async function verifyMediaFileIntegrity(
  filePath: string,
  expectedExt?: string,
): Promise<void> {
  const stat = await fs.promises.stat(filePath);
  if (stat.size <= 0) {
    throw new HlsError("Media integrity check failed: output file is empty");
  }

  const ext = (expectedExt ?? path.extname(filePath)).toLowerCase();
  const fd = await fs.promises.open(filePath, "r");
  let header = Buffer.alloc(0);
  try {
    const buf = Buffer.alloc(Math.min(512, stat.size));
    const { bytesRead } = await fd.read(buf, 0, buf.length, 0);
    header = buf.subarray(0, bytesRead);
  } finally {
    await fd.close();
  }

  if (ext === ".ts") {
    const hasTsSync =
      header[0] === 0x47 ||
      (header.length >= 3 &&
        header.subarray(0, 3).toString("ascii") === "ID3" &&
        header.includes(0x47));
    if (!hasTsSync) {
      throw new HlsError(
        "Media integrity check failed: missing MPEG-TS sync byte (0x47)",
      );
    }
    return;
  }

  if (ext === ".mp4" || ext === ".m4v" || ext === ".m4a" || ext === ".mov") {
    if (header.length < 8) {
      throw new HlsError(
        "Media integrity check failed: MP4 file truncated before box header",
      );
    }
    const boxType = header.subarray(4, 8).toString("ascii");
    if (!MP4_BOX_TYPES.has(boxType)) {
      throw new HlsError(
        `Media integrity check failed: invalid MP4 container header (${boxType})`,
      );
    }
    return;
  }

  if (ext === ".mkv" || ext === ".webm") {
    if (
      header.length < 4 ||
      header[0] !== 0x1a ||
      header[1] !== 0x45 ||
      header[2] !== 0xdf ||
      header[3] !== 0xa3
    ) {
      throw new HlsError(
        "Media integrity check failed: invalid Matroska/WebM EBML header",
      );
    }
  }
}

/**
 * Downloads an HLS stream:
 * - Fetches master playlist, selects highest bandwidth variant
 * - Fetches media playlist and parses segments & AES-128 keys
 * - Concurrency 6 segments with 3-attempt per-segment retry + backoff
 * - In-memory AES-128 decryption (keys never touch disk per §8 security rules)
 * - Bounded pendingWrites window written strictly in sequential order to .part file
 * - Verifies non-empty media integrity before renaming .part -> final path
 */
export async function downloadHlsStream(
  opts: HlsDownloadOptions,
): Promise<HlsDownloadResult> {
  const {
    masterM3uUrl,
    allowedHosts,
    referer,
    outputPath,
    startSegmentIndex = 0,
    onProgress,
    signal,
  } = opts;

  if (signal?.aborted) {
    throw abortError();
  }

  // 1. Fetch playlist
  const allowed = [...allowedHosts];
  try {
    const uHost = new URL(masterM3uUrl).hostname.toLowerCase();
    if (!allowed.includes(uHost)) allowed.push(uHost);
  } catch {}

  const initialRes = await raceAbort(
    fetchViaProxy(masterM3uUrl, allowed, referer),
    signal,
  );
  const initialText = await raceAbort(initialRes.text(), signal);
  let playlist = parseM3u8(initialText, masterM3uUrl);

  let mediaPlaylistUrl = masterM3uUrl;

  // If master playlist, select highest bandwidth variant
  if (playlist.isMaster) {
    if (playlist.variants.length === 0) {
      throw new HlsError("Master playlist contains no variants");
    }
    const bestVariant = playlist.variants[0];
    mediaPlaylistUrl = bestVariant.uri;

    try {
      const vHost = new URL(mediaPlaylistUrl).hostname.toLowerCase();
      if (!allowed.includes(vHost)) allowed.push(vHost);
    } catch {}

    const variantRes = await raceAbort(
      fetchViaProxy(mediaPlaylistUrl, allowed, referer),
      signal,
    );
    const variantText = await raceAbort(variantRes.text(), signal);
    playlist = parseM3u8(variantText, mediaPlaylistUrl);
  }

  const allSegments = playlist.segments;
  const segmentsTotal = allSegments.length;
  if (segmentsTotal === 0) {
    throw new HlsError("Media playlist contains no segments");
  }

  // Collect hostnames of all segment & key URLs
  for (const seg of allSegments) {
    try {
      const sHost = new URL(seg.uri).hostname.toLowerCase();
      if (!allowed.includes(sHost)) allowed.push(sHost);
    } catch {}
    if (seg.key?.uri) {
      try {
        const kHost = new URL(seg.key.uri).hostname.toLowerCase();
        if (!allowed.includes(kHost)) allowed.push(kHost);
      } catch {}
    }
  }

  const partPath = outputPath.endsWith(".part")
    ? outputPath
    : `${outputPath}.part`;

  let existingPartBytes = 0;
  if (startSegmentIndex > 0 && fs.existsSync(partPath)) {
    try {
      existingPartBytes = fs.statSync(partPath).size;
    } catch {
      existingPartBytes = 0;
    }
  }

  // File open mode: 'a' only when resuming with an existing non-empty .part file
  const canResume = startSegmentIndex > 0 && existingPartBytes > 0;
  const effectiveStart = canResume
    ? Math.min(startSegmentIndex, segmentsTotal)
    : 0;
  const writeFlags = canResume ? "a" : "w";
  const fileHandle = await fs.promises.open(partPath, writeFlags);

  let nextWriteIndex = effectiveStart;
  let segmentsDone = effectiveStart;
  let bytesDone = canResume ? existingPartBytes : 0;

  // In-memory key cache: URL -> Buffer (kept in memory only!)
  const keyCache = new Map<string, Buffer>();

  async function getKeyBytes(keyUri: string): Promise<Buffer> {
    const cached = keyCache.get(keyUri);
    if (cached) return cached;

    const res = await raceAbort(fetchViaProxy(keyUri, allowed, referer), signal);
    const keyBuf = Buffer.from(await raceAbort(res.arrayBuffer(), signal));
    keyCache.set(keyUri, keyBuf);
    return keyBuf;
  }

  // Bounded buffer for completed segments waiting to be written in sequence
  const pendingWrites = new Map<number, Buffer>();
  const windowWaiters: Array<() => void> = [];
  let failed = false;
  let writeChain: Promise<void> = Promise.resolve();

  function notifyWindow(): void {
    while (windowWaiters.length > 0) {
      windowWaiters.shift()!();
    }
  }

  function waitForWindow(segIndex: number): Promise<void> {
    if (
      signal?.aborted ||
      failed ||
      segIndex - nextWriteIndex < MAX_PENDING_WRITES
    ) {
      return Promise.resolve();
    }
    return new Promise<void>((resolve) => {
      const onAbort = () => {
        signal?.removeEventListener("abort", onAbort);
        resolve();
      };
      signal?.addEventListener("abort", onAbort, { once: true });
      windowWaiters.push(() => {
        signal?.removeEventListener("abort", onAbort);
        resolve();
      });
    });
  }

  function writePending(): Promise<void> {
    writeChain = writeChain.then(async () => {
      while (pendingWrites.has(nextWriteIndex)) {
        if (signal?.aborted) break;
        const chunk = pendingWrites.get(nextWriteIndex)!;
        pendingWrites.delete(nextWriteIndex);
        await fileHandle.write(chunk);
        bytesDone += chunk.length;
        nextWriteIndex++;
        segmentsDone = nextWriteIndex;
        const estimatedTotal =
          segmentsDone >= segmentsTotal
            ? bytesDone
            : Math.max(
                bytesDone,
                Math.round((bytesDone / segmentsDone) * segmentsTotal),
              );
        onProgress?.(segmentsDone, segmentsTotal, bytesDone, estimatedTotal);
        notifyWindow();
      }
    });
    return writeChain;
  }

  async function fetchSegmentWithRetry(seg: HlsSegment): Promise<Buffer> {
    let lastError: unknown;
    for (let attempt = 0; attempt < MAX_SEGMENT_ATTEMPTS; attempt++) {
      if (signal?.aborted) throw abortError();
      try {
        const res = await raceAbort(
          fetchViaProxy(seg.uri, allowed, referer),
          signal,
        );
        if (!res.ok && res.status !== 206) {
          throw new HlsError(`Segment ${seg.index} failed with HTTP ${res.status}`);
        }
        let segmentData = Buffer.from(
          await raceAbort(res.arrayBuffer(), signal),
        );
        if (segmentData.length === 0) {
          throw new HlsError(`Segment ${seg.index} returned empty payload`);
        }

        if (seg.key?.method === "AES-128" && seg.key.uri) {
          const keyBytes = await getKeyBytes(seg.key.uri);
          const iv = seg.key.iv || Buffer.alloc(16);
          const decipher = crypto.createDecipheriv("aes-128-cbc", keyBytes, iv);
          segmentData = Buffer.concat([
            decipher.update(segmentData),
            decipher.final(),
          ]);
        }

        return segmentData;
      } catch (err) {
        if (signal?.aborted) throw abortError();
        lastError = err;
        if (attempt < MAX_SEGMENT_ATTEMPTS - 1) {
          await sleepWithAbort(
            SEGMENT_RETRY_BASE_MS * Math.pow(2, attempt),
            signal,
          );
        }
      }
    }
    throw lastError instanceof Error ? lastError : new Error(String(lastError));
  }

  try {
    const remainingSegments = allSegments.slice(effectiveStart);
    let currentQueueIdx = 0;
    const concurrency = 6;

    async function worker(): Promise<void> {
      try {
        while (true) {
          if (signal?.aborted) throw abortError();
          if (failed) return;
          if (currentQueueIdx >= remainingSegments.length) return;

          const candidate = remainingSegments[currentQueueIdx];
          if (!candidate) return;

          if (candidate.index - nextWriteIndex >= MAX_PENDING_WRITES) {
            await waitForWindow(candidate.index);
            continue;
          }

          currentQueueIdx++;
          const segmentData = await fetchSegmentWithRetry(candidate);
          pendingWrites.set(candidate.index, segmentData);
          await writePending();
        }
      } catch (err) {
        failed = true;
        notifyWindow();
        throw err;
      }
    }

    const workers = Array.from({ length: concurrency }, () => worker());
    await Promise.all(workers);
    await writePending();
  } finally {
    await writeChain.catch(() => {});
    await fileHandle.close();
  }

  if (signal?.aborted) {
    throw abortError();
  }

  // Verify integrity & rename .part -> final path on completion
  if (segmentsDone >= segmentsTotal) {
    const finalTsPath = partPath.endsWith(".part")
      ? partPath.slice(0, -5)
      : outputPath;
    const rawExt = path.extname(finalTsPath).toLowerCase();
    const expectedExt =
      rawExt === ".mp4" ||
      rawExt === ".m4v" ||
      rawExt === ".mov" ||
      rawExt === ".mkv" ||
      rawExt === ".webm"
        ? rawExt
        : ".ts";
    await verifyMediaFileIntegrity(partPath, expectedExt);
    await fs.promises.rename(partPath, finalTsPath);
    return {
      segmentsTotal,
      segmentsDone,
      bytesDone,
      bytesTotal: bytesDone,
      outputPath: finalTsPath,
    };
  }

  return {
    segmentsTotal,
    segmentsDone,
    bytesDone,
    bytesTotal:
      segmentsDone > 0
        ? Math.max(
            bytesDone,
            Math.round((bytesDone / segmentsDone) * segmentsTotal),
          )
        : 0,
    outputPath: partPath,
  };
}
