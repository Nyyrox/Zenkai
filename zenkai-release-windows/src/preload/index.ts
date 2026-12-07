import { contextBridge, ipcRenderer } from "electron";
import type { IpcContract, IpcEvents } from "../shared/ipc-contract";

const COMPANION_VERSION = "1.3.0";
const COMPANION_CAPABILITIES = [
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
] as const;

const call =
  <K extends keyof IpcContract>(ch: K) =>
  (...a: Parameters<IpcContract[K]>) =>
    ipcRenderer.invoke(ch, ...a) as ReturnType<IpcContract[K]>;

const on = <K extends keyof IpcEvents>(
  ch: K,
  cb: (p: IpcEvents[K]) => void,
) => {
  const h = (_: unknown, p: IpcEvents[K]) => cb(p);
  ipcRenderer.on(ch, h);
  return () => ipcRenderer.off(ch, h);
};

function resolveLocalServerUrl(): string {
  try {
    const rendererWithSync = ipcRenderer as typeof ipcRenderer & {
      sendSync?: (channel: string) => unknown;
    };
    if (typeof rendererWithSync?.sendSync === "function") {
      const val = rendererWithSync.sendSync("server:getUrlSync");
      if (typeof val === "string" && val.startsWith("http")) {
        return val;
      }
    }
  } catch {}
  try {
    if (process.env.ZENKAI_LOCAL_SERVER_URL) {
      return process.env.ZENKAI_LOCAL_SERVER_URL;
    }
  } catch {}
  return "http://127.0.0.1:48912";
}

const localServerUrl = resolveLocalServerUrl();

try {
  sessionStorage.setItem("zenkai_shield_token", "desktop-session-token");
  sessionStorage.setItem("zenkai_shield_exp", String(Date.now() + 315360000000));
} catch {}

const companionMeta = {
  active: true,
  version: COMPANION_VERSION,
  capabilities: [...COMPANION_CAPABILITIES],
  desktop: true,
  serverUrl: localServerUrl,
};

contextBridge.exposeInMainWorld("isElectron", true);
contextBridge.exposeInMainWorld("__ZENKAI_COMPANION__", companionMeta);
contextBridge.exposeInMainWorld("zenkai", {
  isDesktop: true as const,
  platform: process.platform,
  serverUrl: localServerUrl,
  server: {
    getUrl: call("server:getUrl"),
    status: call("server:status"),
    logs: call("server:logs"),
    clearLogs: call("server:clearLogs"),
    refreshToken: call("server:refreshToken"),
    restart: call("server:restart"),
    pickExtensionFile: call("server:pickExtensionFile"),
  },
  settings: {
    get: call("settings:get"),
    set: call("settings:set"),
    pickDownloadDir: call("settings:pickDownloadDir"),
  },
  downloads: {
    start: call("downloads:start"),
    resolve: call("downloads:resolve"),
    list: call("downloads:list"),
    remove: call("downloads:remove"),
    pause: call("downloads:pause"),
    resume: call("downloads:resume"),
    retry: call("downloads:retry"),
    storage: call("downloads:storage"),
  },
  rpc: { set: call("rpc:set"), clear: call("rpc:clear") },
  app: {
    version: call("app:version"),
    checkUpdate: call("app:checkUpdate"),
    startUpdateDownload: call("app:startUpdateDownload"),
    installUpdate: call("app:installUpdate"),
    diagnostics: call("app:updateDiagnostics"),
    openFile: call("app:openFile"),
    loadWebPortal: () => ipcRenderer.send("window:loadWebPortal"),
    onStatus: (cb: (p: IpcEvents["updater:status"]) => void) =>
      on("updater:status", cb),
    // E2E determinism: allows tests to suppress the renderer's startup update check.
    // Sandboxed preloads expose only a subset of `process` — guard the env read.
    flags: (() => {
      try {
        return {
          disableStartupUpdateCheck:
            process.env.ZENKAI_DISABLE_STARTUP_UPDATE_CHECK === "1",
        };
      } catch {
        return { disableStartupUpdateCheck: false };
      }
    })(),
  },
  gpu: {
    getDiagnostics: call("gpu:getDiagnostics"),
  },
  onPlaybackPause: (cb: () => void) => on("playback:pause", () => cb()),
  onNotifyClick: (cb: (p: IpcEvents["notify:click"]) => void) =>
    on("notify:click", cb),
  onAuthCallback: (cb: (p: IpcEvents["auth:callback"]) => void) =>
    on("auth:callback", cb),
});

function announceCompanion(): void {
  if (typeof document === "undefined" || typeof window === "undefined") return;
  try {
    if (document.documentElement) {
      document.documentElement.dataset.zenkaiCompanion = "true";
      document.documentElement.dataset.zenkaiCompanionVersion =
        COMPANION_VERSION;
      document.documentElement.dataset.zenkaiCompanionCaps =
        COMPANION_CAPABILITIES.join(",");
    }
    window.dispatchEvent(
      new CustomEvent("zenkai:companion-ready", { detail: companionMeta }),
    );
  } catch {}
}

if (typeof window !== "undefined") {
  announceCompanion();

  window.addEventListener("zenkai:ping-companion", () => {
    announceCompanion();
    try {
      window.dispatchEvent(
        new CustomEvent("zenkai:companion-pong", { detail: companionMeta }),
      );
    } catch {}
  });

  window.addEventListener("zenkai:extension-download", (event) => {
    const detail = (event as CustomEvent<{ url?: string; filename?: string; headers?: Record<string, string> }>)
      ?.detail;
    const rawUrl = detail?.url?.trim();
    if (!rawUrl) {
      window.dispatchEvent(
        new CustomEvent("zenkai:extension-download-result", {
          detail: { ok: false, error: "Missing download URL" },
        }),
      );
      return;
    }

    let resolvedUrl = rawUrl;
    if (rawUrl.startsWith("/")) {
      resolvedUrl = `${localServerUrl.replace(/\/+$/, "")}${rawUrl}`;
    }

    if (!/^https?:\/\//i.test(resolvedUrl)) {
      window.dispatchEvent(
        new CustomEvent("zenkai:extension-download-result", {
          detail: { ok: false, error: "Only http/https download URLs are allowed" },
        }),
      );
      return;
    }

    const name = (detail?.filename || "video.mp4").trim() || "video.mp4";
    const id = `direct_${Date.now()}_${Math.random().toString(36).slice(2, 8)}`;

    ipcRenderer
      .invoke("downloads:start", {
        id,
        url: resolvedUrl,
        name,
        ...(detail?.headers ? { headers: detail.headers } : {}),
      })
      .then(() => {
        window.dispatchEvent(
          new CustomEvent("zenkai:extension-download-result", {
            detail: { ok: true, id, filename: name },
          }),
        );
      })
      .catch((err: unknown) => {
        window.dispatchEvent(
          new CustomEvent("zenkai:extension-download-result", {
            detail: {
              ok: false,
              error: err instanceof Error ? err.message : String(err),
            },
          }),
        );
      });
  });

  window.addEventListener("DOMContentLoaded", () => {
    announceCompanion();

    const mobileBanner = document.getElementById("mobileAppBanner");
    if (mobileBanner) {
      mobileBanner.style.display = "none";
    }

    ipcRenderer.on("playback:pause", () => {
      const v = (document.getElementById("zenkaiVideo") ||
        document.querySelector("video.zp-v") ||
        document.querySelector("video")) as HTMLVideoElement | null;
      if (v && !v.paused) v.pause();
    });

    const notifyPlayback = (isPlaying: boolean) => {
      try {
        ipcRenderer.send("playback:state", { isPlaying });
      } catch {
        // ignore if ipc is tearing down
      }
    };

    document.addEventListener(
      "play",
      (e) => {
        if (e.target instanceof HTMLMediaElement) notifyPlayback(true);
      },
      true,
    );

    document.addEventListener(
      "pause",
      (e) => {
        if (e.target instanceof HTMLMediaElement) notifyPlayback(false);
      },
      true,
    );

    document.addEventListener(
      "ended",
      (e) => {
        if (e.target instanceof HTMLMediaElement) notifyPlayback(false);
      },
      true,
    );
  });
}
