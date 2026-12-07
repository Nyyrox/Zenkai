import crypto from "node:crypto";
import fs from "node:fs";
import http from "node:http";
import os from "node:os";
import path from "node:path";
import { pathToFileURL } from "node:url";
import { afterAll, afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { IpcContract } from "../../src/shared/ipc-contract";
import { SettingsSchema, defaultDownloadDir } from "../../src/shared/settings.schema";

type InvokeHandler = (event: unknown, ...args: unknown[]) => Promise<unknown>;
type OnListener = (event: unknown, ...args: unknown[]) => void;

const host = await vi.hoisted(async () => {
  const fsM = await import("node:fs");
  const osM = await import("node:os");
  const pathM = await import("node:path");
  const userData = fsM.mkdtempSync(pathM.join(osM.tmpdir(), "zenkai-desktop-int-"));
  const downloadsDir = pathM.join(userData, "downloads");
  fsM.mkdirSync(downloadsDir, { recursive: true });

  const invokeHandlers = new Map<string, InvokeHandler>();
  const onListeners = new Map<string, OnListener[]>();
  const rendererListeners = new Map<string, Array<(event: unknown, ...args: unknown[]) => void>>();
  const exposedGlobals = new Map<string, unknown>();

  const autoUpdater = {
    autoDownload: false,
    autoInstallOnAppQuit: false,
    channel: "",
    allowPrerelease: false,
    handlers: {} as Record<string, (...args: unknown[]) => void>,
    on: vi.fn((ev: string, cb: (...args: unknown[]) => void) => {
      autoUpdater.handlers[ev] = cb;
    }),
    setFeedURL: vi.fn(),
    checkForUpdates: vi.fn(async () => undefined),
    downloadUpdate: vi.fn(async () => undefined),
    quitAndInstall: vi.fn(),
  };

  const shell = {
    openExternal: vi.fn(async () => {}),
    openPath: vi.fn(async () => ""),
    showItemInFolder: vi.fn(),
  };

  const app = {
    isPackaged: true,
    getVersion: vi.fn(() => "1.0.7"),
    getPath: vi.fn((name: string) => (name === "downloads" ? downloadsDir : userData)),
    whenReady: vi.fn(() => Promise.resolve()),
    quit: vi.fn(),
    relaunch: vi.fn(),
  };

  const BrowserWindow = {
    getAllWindows: vi.fn(() => []),
    getFocusedWindow: vi.fn(() => null),
  };

  return {
    userData,
    downloadsDir,
    invokeHandlers,
    onListeners,
    rendererListeners,
    exposedGlobals,
    autoUpdater,
    shell,
    app,
    BrowserWindow,
  };
});

vi.mock("electron", () => ({
  app: host.app,
  BrowserWindow: host.BrowserWindow,
  Notification: { isSupported: () => false },
  dialog: { showMessageBox: vi.fn(async () => ({ response: 1 })) },
  shell: host.shell,
  contextBridge: {
    exposeInMainWorld: (key: string, api: unknown) => {
      host.exposedGlobals.set(key, api);
    },
  },
  ipcMain: {
    handle: (channel: string, fn: InvokeHandler) => {
      host.invokeHandlers.set(channel, fn);
    },
    on: (channel: string, fn: OnListener) => {
      const list = host.onListeners.get(channel) ?? [];
      list.push(fn);
      host.onListeners.set(channel, list);
    },
  },
  ipcRenderer: {
    invoke: async (channel: string, ...args: unknown[]) => {
      const handler = host.invokeHandlers.get(channel);
      if (!handler) throw new Error(`No IPC handler registered for ${channel}`);
      return handler({}, ...args);
    },
    send: (channel: string, ...args: unknown[]) => {
      const listeners = host.onListeners.get(channel) ?? [];
      for (const fn of listeners) fn({}, ...args);
    },
    on: (channel: string, cb: (event: unknown, ...args: unknown[]) => void) => {
      const list = host.rendererListeners.get(channel) ?? [];
      list.push(cb);
      host.rendererListeners.set(channel, list);
    },
    off: (channel: string, cb: (event: unknown, ...args: unknown[]) => void) => {
      const list = host.rendererListeners.get(channel) ?? [];
      host.rendererListeners.set(
        channel,
        list.filter((fn) => fn !== cb),
      );
    },
  },
}));

vi.mock("electron-updater", () => ({
  autoUpdater: host.autoUpdater,
}));

function resetTempDir() {
  for (const entry of fs.readdirSync(host.userData)) {
    if (entry === "downloads") continue;
    fs.rmSync(path.join(host.userData, entry), { force: true, recursive: true });
  }
  for (const entry of fs.readdirSync(host.downloadsDir)) {
    fs.rmSync(path.join(host.downloadsDir, entry), { force: true, recursive: true });
  }
}

async function startLocalRangeServer(payload: Buffer, opts?: { force416Once?: boolean }) {
  let force416 = opts?.force416Once ?? false;
  let requests = 0;

  const server = http.createServer((req, res) => {
    requests++;
    const range = req.headers.range;
    if (force416 && range) {
      force416 = false;
      res.writeHead(416, { "Content-Range": `bytes */${payload.length}` });
      res.end();
      return;
    }
    if (range) {
      const m = /bytes=(\d+)-/.exec(String(range));
      const start = m ? Number(m[1]) : 0;
      if (start >= payload.length) {
        res.writeHead(416, { "Content-Range": `bytes */${payload.length}` });
        res.end();
        return;
      }
      const slice = payload.subarray(start);
      res.writeHead(206, {
        "Content-Range": `bytes ${start}-${payload.length - 1}/${payload.length}`,
        "Content-Length": String(slice.length),
      });
      res.end(slice);
      return;
    }
    res.writeHead(200, { "Content-Length": String(payload.length) });
    res.end(payload);
  });

  await new Promise<void>((resolve) => server.listen(0, "127.0.0.1", resolve));
  const addr = server.address();
  if (!addr || typeof addr === "string") throw new Error("Failed to bind local test server");
  return {
    url: `http://127.0.0.1:${addr.port}/artifact.bin`,
    getRequests: () => requests,
    close: () => new Promise<void>((resolve) => server.close(() => resolve())),
  };
}

async function waitFor(predicate: () => boolean, timeoutMs = 4000): Promise<void> {
  const start = Date.now();
  while (!predicate()) {
    if (Date.now() - start > timeoutMs) {
      throw new Error(`Timed out waiting after ${timeoutMs}ms`);
    }
    await new Promise((r) => setTimeout(r, 20));
  }
}

describe("Desktop Integration Suite", () => {
  const openServers: Array<{ close: () => Promise<void> }> = [];
  const originalFetch = globalThis.fetch;

  beforeEach(() => {
    vi.clearAllMocks();
    host.invokeHandlers.clear();
    host.onListeners.clear();
    host.rendererListeners.clear();
    host.exposedGlobals.clear();
    resetTempDir();
  });

  afterEach(async () => {
    globalThis.fetch = originalFetch;
    while (openServers.length) {
      await openServers.pop()!.close();
    }
    vi.resetModules();
  });

  afterAll(() => {
    fs.rmSync(host.userData, { force: true, recursive: true });
  });

  it("1. Main <-> Preload <-> IPC Zod validation across all IpcContract channels", async () => {
    await import("../../src/main/ipc/index");
    await import("../../src/preload/index");

    expect(host.exposedGlobals.get("isElectron")).toBe(true);
    const zenkai = host.exposedGlobals.get("zenkai") as {
      isDesktop: boolean;
      platform: string;
      settings: { get: IpcContract["settings:get"]; set: IpcContract["settings:set"] };
      downloads: {
        start: (p: unknown) => Promise<void>;
        resolve: (p: unknown) => Promise<unknown>;
        list: IpcContract["downloads:list"];
        remove: (id: unknown) => Promise<void>;
      };
      rpc: { set: (p: unknown) => Promise<void>; clear: () => Promise<void> };
      app: {
        version: IpcContract["app:version"];
        checkUpdate: IpcContract["app:checkUpdate"];
        startUpdateDownload: IpcContract["app:startUpdateDownload"];
        installUpdate: IpcContract["app:installUpdate"];
        diagnostics: IpcContract["app:updateDiagnostics"];
        openFile: IpcContract["app:openFile"];
        loadWebPortal: IpcContract["window:loadWebPortal"];
        onStatus: (cb: (p: unknown) => void) => () => void;
      };
      gpu: { getDiagnostics: IpcContract["gpu:getDiagnostics"] };
    };

    expect(zenkai.isDesktop).toBe(true);
    expect(zenkai.platform).toBe(process.platform);

    // Every invoked IpcContract channel has a live handler registered
    const expectedInvokeChannels: Array<keyof IpcContract> = [
      "settings:get",
      "settings:set",
      "downloads:start",
      "downloads:resolve",
      "downloads:list",
      "downloads:remove",
      "rpc:set",
      "rpc:clear",
      "app:version",
      "app:checkUpdate",
      "app:startUpdateDownload",
      "app:installUpdate",
      "app:updateDiagnostics",
      "app:openFile",
      "updater:check",
      "updater:start-download",
      "updater:install",
      "updater:diagnostics",
      "gpu:getDiagnostics",
    ];
    for (const ch of expectedInvokeChannels) {
      expect(host.invokeHandlers.has(ch)).toBe(true);
    }
    expect(host.onListeners.has("window:loadWebPortal")).toBe(true);
    expect(host.onListeners.has("playback:state")).toBe(true);

    // app:version contract + invalid argument rejection
    expect(await zenkai.app.version()).toBe("1.0.7");
    const errSpy = vi.spyOn(console, "error").mockImplementation(() => {});
    await expect(
      (zenkai.app.version as unknown as (arg: unknown) => Promise<string>)({ extra: true }),
    ).rejects.toThrow(/invalid payload for app:version/);

    // settings:get / settings:set Zod schema validation & real file persistence
    const initial = await zenkai.settings.get();
    expect(initial.channel).toBe("stable");

    const updated = await zenkai.settings.set({
      theme: "dark",
      gpuPreference: "high-performance",
      aiUpscale: true,
      channel: "beta",
    });
    expect(updated.theme).toBe("dark");
    expect(updated.gpuPreference).toBe("high-performance");
    expect(updated.aiUpscale).toBe(true);
    expect(updated.channel).toBe("beta");
    expect(updated.pauseOnClose).toBe(true); // untouched field not reset

    await expect(zenkai.settings.set({ theme: "invalid-theme" } as never)).rejects.toThrow(
      /invalid payload for settings:set/,
    );
    await expect(zenkai.settings.set({ unknownField: 42 } as never)).rejects.toThrow(
      /invalid payload for settings:set/,
    );

    // downloads:start / list / remove Zod boundary checks
    await expect(
      zenkai.downloads.start({
        id: "bad-1",
        anilistId: -5,
        episode: 1,
        audio: "sub",
        server: "megaplay",
        withSubtitles: true,
      }),
    ).rejects.toThrow(/invalid payload for downloads:start/);
    await expect(
      zenkai.downloads.start({
        id: "bad-2",
        url: "ftp://evil.example/video.mp4",
        name: "video.mp4",
      }),
    ).rejects.toThrow(/invalid payload for downloads:start/);
    await expect(zenkai.downloads.remove("")).rejects.toThrow(/invalid payload for downloads:remove/);

    // rpc:set Zod validation
    await zenkai.rpc.set({ title: "Watching One Piece", details: "Episode 1100" });
    await zenkai.rpc.clear();
    await expect(zenkai.rpc.set({ title: "" })).rejects.toThrow(/invalid payload for rpc:set/);

    // app:openFile path normalization, empty rejection, and containment hardening
    await expect(zenkai.app.openFile("")).rejects.toThrow(/invalid payload for app:openFile/);

    // Files inside an allowed root (userData/downloads) open normally
    const episodeFile = path.join(host.downloadsDir, "zenkai-ep1.ts");
    fs.writeFileSync(episodeFile, "episode-bytes");
    // pathToFileURL builds a canonical file URL on every platform
    // (file:///C:/... on Windows, where `file://C:\...` is correctly
    // rejected by the IPC UNC guard).
    await zenkai.app.openFile(pathToFileURL(episodeFile).href);
    // The handler canonicalizes via fs.realpath before opening; on CI
    // runners the temp dir can be an 8.3 short name (C:\Users\RUNNER~1\...)
    // or a symlink (macOS /tmp), so assert against the canonical path.
    expect(host.shell.openPath).toHaveBeenCalledWith(fs.realpathSync(episodeFile));

    // Nonexistent target inside an allowed root is rejected
    await expect(
      zenkai.app.openFile(path.join(host.downloadsDir, "missing-episode.ts")),
    ).rejects.toThrow(/Target path does not exist for app:openFile/);

    // Paths outside every allowed root are rejected. Each platform uses a
    // real existing path outside the allowed roots (drive-less file URLs
    // are rejected as unsafe on Windows before containment is checked).
    const outsideUrl =
      process.platform === "win32"
        ? "file:///C:/Windows/System32/drivers/etc/hosts"
        : "file:///etc/hosts";
    await expect(zenkai.app.openFile(outsideUrl)).rejects.toThrow(
      /Path outside allowed directories for app:openFile/,
    );

    // Executable payloads hidden inside an allowed root are rejected
    const sneakyExe = path.join(host.downloadsDir, "patch-notes.exe");
    fs.writeFileSync(sneakyExe, "MZ");
    await expect(zenkai.app.openFile(sneakyExe)).rejects.toThrow(
      /Execution of executable files is blocked for app:openFile/,
    );

    // updater diagnostics round-trip
    const diag = await zenkai.app.diagnostics();
    expect(diag.currentVersion).toBe("1.0.7");
    expect(diag.channel).toBe("beta");

    // window:loadWebPortal send channel
    zenkai.app.loadWebPortal();
    expect(host.shell.openExternal).toHaveBeenCalledTimes(1);

    errSpy.mockRestore();
  });

  it("2. Settings persistence survives reload, preserves partial keys, and recovers corrupt files", async () => {
    const settingsMod1 = await import("../../src/main/settings");
    const file = settingsMod1.settingsFile();

    const customDownloadDir = path.join(host.downloadsDir, "custom-folder");
    const saved = settingsMod1.updateSettings({
      downloadDir: customDownloadDir,
      subtitleDelay: 1.25,
      gpuPreference: "power-saving",
      windowState: { x: 10, y: 20, width: 1440, height: 900, maximized: true },
    });
    expect(saved.downloadDir).toBe(customDownloadDir);
    expect(fs.existsSync(file)).toBe(true);
    expect(fs.existsSync(`${file}.tmp`)).toBe(false);

    // Simulate app restart by resetting modules and reading from disk again
    vi.resetModules();
    const settingsMod2 = await import("../../src/main/settings");
    const reloaded = settingsMod2.getSettings();
    expect(reloaded.downloadDir).toBe(customDownloadDir);
    expect(reloaded.subtitleDelay).toBe(1.25);
    expect(reloaded.gpuPreference).toBe("power-saving");
    expect(reloaded.windowState).toEqual({
      x: 10,
      y: 20,
      width: 1440,
      height: 900,
      maximized: true,
    });

    // Corrupt settings file triggers .bak recovery and falls back to schema defaults
    fs.writeFileSync(file, "{corrupt json!!!");
    vi.resetModules();
    const warnSpy = vi.spyOn(console, "warn").mockImplementation(() => {});
    const settingsMod3 = await import("../../src/main/settings");
    const recovered = settingsMod3.getSettings();
    expect(recovered).toEqual(SettingsSchema.parse({}));
    expect(recovered.downloadDir).toBe(defaultDownloadDir());
    expect(fs.existsSync(`${file}.bak`)).toBe(true);
    warnSpy.mockRestore();
  });

  it("3. Download queue persistence, HTTP 206 byte-range resume, 416 recovery & MAX_ACTIVE concurrency", async () => {
    const settingsMod = await import("../../src/main/settings");
    settingsMod.updateSettings({ downloadDir: host.downloadsDir });

    const payload = Buffer.from("ZENKAI_RESUME_PAYLOAD_0123456789_COMPLETE");
    const srv = await startLocalRangeServer(payload);
    openServers.push(srv);

    // Simulate a previously active download interrupted mid-stream with 14 bytes on disk
    const indexFile = path.join(host.userData, "downloads.json");
    const partPath = path.join(host.downloadsDir, "ep1.bin.part");
    const finalPath = path.join(host.downloadsDir, "ep1.bin");
    fs.writeFileSync(partPath, payload.subarray(0, 14));
    fs.writeFileSync(
      indexFile,
      JSON.stringify([
        {
          id: "resume-ep1",
          name: "ep1.bin",
          status: "active",
          bytes: 9999, // stale value; .part size (14) must win
          total: payload.length,
          url: srv.url,
        },
      ]),
    );

    vi.resetModules();
    const mgr1 = await import("../../src/main/downloads/manager");
    const beforeResume = mgr1.listDownloads();
    expect(beforeResume).toHaveLength(1);
    expect(beforeResume[0].status).toBe("queued");
    expect(beforeResume[0].bytes).toBe(14);

    mgr1.resumeDownloads();
    await waitFor(() => mgr1.listDownloads()[0]?.status === "done");

    const doneEntry = mgr1.listDownloads()[0];
    expect(doneEntry.bytes).toBe(payload.length);
    expect(fs.readFileSync(finalPath)).toEqual(payload);
    expect(fs.existsSync(partPath)).toBe(false);

    // Persisted index reflects done state on subsequent reload
    vi.resetModules();
    const mgr2 = await import("../../src/main/downloads/manager");
    expect(mgr2.listDownloads()[0]).toMatchObject({
      id: "resume-ep1",
      status: "done",
      bytes: payload.length,
    });

    // Test 416 Range Not Satisfiable recovery when .part exceeds server file length
    const srv416 = await startLocalRangeServer(Buffer.from("SHORT_OK"), { force416Once: true });
    openServers.push(srv416);
    fs.writeFileSync(path.join(host.downloadsDir, "retry416.bin.part"), Buffer.alloc(64));
    fs.writeFileSync(
      indexFile,
      JSON.stringify([
        {
          id: "dl-416",
          name: "retry416.bin",
          status: "queued",
          bytes: 64,
          total: 8,
          url: srv416.url,
        },
      ]),
    );
    vi.resetModules();
    const mgr3 = await import("../../src/main/downloads/manager");
    mgr3.resumeDownloads();
    await waitFor(() => mgr3.listDownloads()[0]?.status === "done");
    expect(fs.readFileSync(path.join(host.downloadsDir, "retry416.bin"), "utf8")).toBe("SHORT_OK");

    // Test MAX_ACTIVE concurrency cap + queueing drain across 5 downloads
    const srvMulti = await startLocalRangeServer(Buffer.alloc(1024, 0x41));
    openServers.push(srvMulti);
    fs.rmSync(indexFile, { force: true });
    vi.resetModules();
    const mgr4 = await import("../../src/main/downloads/manager");
    for (let i = 1; i <= mgr4.MAX_ACTIVE + 2; i++) {
      mgr4.startDownload({ id: `q-${i}`, url: srvMulti.url, name: `q-${i}.bin` });
    }
    const activeAtStart = mgr4.listDownloads().filter((d) => d.status === "active").length;
    expect(activeAtStart).toBeLessThanOrEqual(mgr4.MAX_ACTIVE);

    await waitFor(() => mgr4.listDownloads().every((d) => d.status === "done"));
    expect(mgr4.listDownloads()).toHaveLength(5);
  });

  it("4. Updater semver downgrade prevention, SHA-256 verification, and playback readiness boundaries", async () => {
    host.app.getVersion.mockReturnValue("1.0.7");
    const updater = await import("../../src/main/updater");
    const { setPlaybackState } = await import("../../src/main/playback");

    // Semver & downgrade boundary checks
    expect(updater.isStrictlyNewer("1.0.8", "1.0.7")).toBe(true);
    expect(updater.isStrictlyNewer("1.0.7", "1.0.7")).toBe(false);
    expect(updater.isStrictlyNewer("1.0.6", "1.0.7")).toBe(false); // no downgrade
    expect(updater.isStrictlyNewer("1.0.7", "1.0.7-beta.1")).toBe(true);
    expect(updater.isStrictlyNewer("1.0.7-beta.1", "1.0.7")).toBe(false);

    // GitHub check returning an older release must NOT offer a downgrade
    globalThis.fetch = vi.fn(async () =>
      new Response(
        JSON.stringify([
          {
            tag_name: "v1.0.6",
            prerelease: false,
            draft: false,
            body: "Older release",
            published_at: "2026-11-01T00:00:00Z",
            html_url: "https://github.com/johan-droid/Zenkai-Desktop-/releases/tag/v1.0.6",
            assets: [],
          },
        ]),
        { status: 200 },
      ),
    ) as typeof fetch;

    const noDowngrade = await updater.checkForUpdatesClient();
    expect(noDowngrade.updateAvailable).toBe(false);

    // Newer release with SHA-256 mismatch must abort and delete .part
    const genuinePayload = Buffer.from("Zenkai-Desktop-1.0.8-binary-bytes");
    const goodSha256 = crypto.createHash("sha256").update(genuinePayload).digest("hex");
    const badSha256 = "0".repeat(64);
    const assetName =
      process.platform === "win32"
        ? "Zenkai-Desktop-1.0.8-Setup.exe"
        : process.platform === "darwin"
          ? "Zenkai-Desktop-1.0.8-arm64.dmg"
          : "Zenkai-Desktop-1.0.8-x86_64.AppImage";

    process.env.APPIMAGE = "/tmp/Zenkai-Desktop-1.0.7-x86_64.AppImage";
    let serveBadSha = true;

    globalThis.fetch = vi.fn(async (input: RequestInfo | URL) => {
      const u = typeof input === "string" ? input : input.toString();
      if (u.includes("api.github.com/repos/")) {
        return new Response(
          JSON.stringify([
            {
              tag_name: "v1.0.8",
              prerelease: false,
              draft: false,
              body: "v1.0.8",
              published_at: "2026-12-01T00:00:00Z",
              html_url: "https://github.com/johan-droid/Zenkai-Desktop-/releases/tag/v1.0.8",
              assets: [
                {
                  name: assetName,
                  browser_download_url: `https://github.com/releases/download/v1.0.8/${assetName}`,
                  size: genuinePayload.length,
                },
                {
                  name: "SHA256SUMS.txt",
                  browser_download_url: "https://github.com/releases/download/v1.0.8/SHA256SUMS.txt",
                  size: 128,
                },
              ],
            },
          ]),
          { status: 200 },
        );
      }
      if (u.includes("SHA256SUMS.txt")) {
        return new Response(`${serveBadSha ? badSha256 : goodSha256}  ${assetName}\n`, { status: 200 });
      }
      if (u.includes(assetName)) {
        return new Response(genuinePayload, {
          status: 200,
          headers: { "Content-Length": String(genuinePayload.length) },
        });
      }
      return new Response("not found", { status: 404 });
    }) as typeof fetch;

    // Make autoUpdater.checkForUpdates fail so direct SHA-256 verified binary pull runs
    host.autoUpdater.checkForUpdates.mockRejectedValueOnce(new Error("404 latest-linux.yml"));
    await updater.checkForUpdatesClient();
    const mismatchRes = await updater.startUpdateDownload();
    expect(mismatchRes.success).toBe(false);
    expect(mismatchRes.message).toMatch(/checksum mismatch/i);
    expect(fs.existsSync(path.join(host.downloadsDir, `${assetName}.part`))).toBe(false);
    expect(updater.getUpdateDiagnostics().verificationState).toBe("failed");

    // Playback readiness guard blocks update download & install while playing
    setPlaybackState(true);
    const deferred = await updater.startUpdateDownload();
    expect(deferred.success).toBe(false);
    expect(deferred.message).toMatch(/active media playback/i);
    await expect(updater.applyUpdateAndRestart()).rejects.toThrow(/media playback is in progress/);
    setPlaybackState(false);

    // Valid SHA-256 passes verification and stages update as ready
    serveBadSha = false;
    host.autoUpdater.checkForUpdates.mockRejectedValueOnce(new Error("404 latest-linux.yml"));
    await updater.checkForUpdatesClient();
    const okRes = await updater.startUpdateDownload();
    expect(okRes.success).toBe(true);
    const finalUpdatePath = path.join(host.downloadsDir, assetName);
    expect(fs.existsSync(finalUpdatePath)).toBe(true);
    expect(updater.getUpdateDiagnostics()).toMatchObject({
      downloadState: "downloaded",
      downloadedVersion: "1.0.8",
      verificationState: "verified",
      installationState: "ready",
      computedHash: goodSha256,
    });

    delete process.env.APPIMAGE;
  });

  it("5. Chapter-cache offline persistence across IndexedDB and non-IndexedDB fallback paths", async () => {
    // Part A: Non-DOM memory fallback path
    vi.resetModules();
    const fallbackCache = await import("../../src/renderer/src/lib/offline/chapter-cache");
    const novelRec = await fallbackCache.saveNovelChapterOffline({
      mediaId: "shadow-slave",
      unit: 12,
      title: "Chapter 12: Nightmare",
      content: "Sunless stepped into the mist.",
    });
    expect(novelRec.sizeBytes).toBe(new TextEncoder().encode("Sunless stepped into the mist.").length);
    expect(await fallbackCache.isChapterOffline("novel", "shadow-slave", 12)).toBe(true);

    // Part B: Full IndexedDB v1 store & composite index transaction path
    const idbRecords = new Map<string, Record<string, unknown>>();
    const makeReq = <T>(exec: () => T) => {
      const req: Record<string, unknown> = { result: undefined, error: null, onsuccess: null, onerror: null };
      queueMicrotask(() => {
        try {
          req.result = exec();
          if (typeof req.onsuccess === "function") (req.onsuccess as () => void)();
        } catch (err) {
          req.error = err;
          if (typeof req.onerror === "function") (req.onerror as () => void)();
        }
      });
      return req;
    };

    const fakeDb = {
      objectStoreNames: { contains: () => false },
      createObjectStore: () => ({ createIndex: vi.fn() }),
      transaction: () => ({
        objectStore: () => ({
          put: (record: Record<string, unknown>) =>
            makeReq(() => {
              idbRecords.set(String(record.id), record);
              return record.id;
            }),
          get: (id: string) => makeReq(() => idbRecords.get(id)),
          delete: (id: string) =>
            makeReq(() => {
              idbRecords.delete(id);
              return undefined;
            }),
          index: (indexName: string) => ({
            getAll: (key: [string, string]) =>
              makeReq(() => {
                expect(indexName).toBe("kind_mediaId");
                return Array.from(idbRecords.values()).filter(
                  (r) => r.kind === key[0] && r.mediaId === key[1],
                );
              }),
          }),
        }),
      }),
    };

    (globalThis as Record<string, unknown>).indexedDB = {
      open: (name: string, version: number) => {
        expect(name).toBe("zenkai_offline");
        expect(version).toBe(1);
        const req: Record<string, unknown> = {
          result: fakeDb,
          error: null,
          onupgradeneeded: null,
          onsuccess: null,
          onerror: null,
        };
        queueMicrotask(() => {
          if (typeof req.onupgradeneeded === "function") (req.onupgradeneeded as (e: unknown) => void)({});
          if (typeof req.onsuccess === "function") (req.onsuccess as () => void)();
        });
        return req;
      },
    };

    try {
      vi.resetModules();
      const idbCache = await import("../../src/renderer/src/lib/offline/chapter-cache");
      await idbCache.saveMangaChapterOffline({
        mediaId: "kagurabachi",
        unit: 5,
        title: "Ch 5",
        pages: ["p1.jpg", "p2.jpg"],
      });
      await idbCache.saveMangaChapterOffline({
        mediaId: "kagurabachi",
        unit: 2,
        title: "Ch 2",
        pages: ["p1.jpg"],
      });

      const fetched = await idbCache.getOfflineChapter("manga", "kagurabachi", 5);
      expect(fetched?.title).toBe("Ch 5");
      expect(fetched?.pages).toEqual(["p1.jpg", "p2.jpg"]);

      const listed = await idbCache.listOfflineChapters("manga", "kagurabachi");
      expect(listed.map((c) => c.unit)).toEqual([2, 5]);

      await idbCache.deleteOfflineChapter("manga", "kagurabachi", 2);
      expect(await idbCache.isChapterOffline("manga", "kagurabachi", 2)).toBe(false);
    } finally {
      delete (globalThis as Record<string, unknown>).indexedDB;
    }
  });
});
