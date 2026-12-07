export type Settings = import("./settings.schema").Settings;

export type DownloadItem = {
  id: string;
  name: string;
  status: "queued" | "active" | "paused" | "done" | "error";
  bytes: number;
  total: number;
  anilistId?: number;
  episode?: number;
  audio?: "sub" | "dub";
  server?: string;
  segmentsTotal?: number;
  segmentsDone?: number;
  path?: string;
  error?: string;
};

export type UpdateDiagnostics = {
  currentVersion: string;
  channel: "stable" | "beta" | "internal";
  lastCheckTime?: string;
  updateAvailable: boolean;
  availableVersion?: string;
  downloadState: "idle" | "downloading" | "downloaded" | "failed";
  downloadedVersion?: string;
  downloadedFile?: string;
  verificationState: "none" | "pending" | "verified" | "failed";
  computedHash?: string;
  expectedHash?: string;
  installationState: "idle" | "ready" | "in_progress" | "failed";
  lastFailureReason?: string;
  lastSuccessfulUpdate?: string;
};

export type IpcContract = {
  "settings:get": () => Promise<Settings>;
  "settings:set": (patch: Partial<Settings>) => Promise<Settings>;
  "settings:pickDownloadDir": () => Promise<{ canceled: boolean; path?: string }>;
  "downloads:start": (
    p:
      | {
          id: string;
          anilistId: number;
          episode: number;
          audio: "sub" | "dub";
          server: string;
          withSubtitles: boolean;
          name?: string;
          title?: string;
          format?: string;
        }
      | {
          id: string;
          url: string;
          name: string;
          headers?: Record<string, string>;
        },
  ) => Promise<void>;
  "downloads:resolve": (p: {
    anilistId: number;
    episode: number;
    audio: "sub" | "dub";
    server: string;
  }) => Promise<{
    playable: boolean;
    streamUrl?: string;
    rawUrl?: string;
    subtitles?: import("./api-types").SubtitleTrack[];
    audioTracks?: import("./api-types").AudioTrack[];
    intro?: { start: number; end: number } | null;
    outro?: { start: number; end: number } | null;
    referer?: string;
    reason?: string;
  }>;
  "downloads:list": () => Promise<DownloadItem[]>;
  "downloads:remove": (id: string) => Promise<void>;
  "downloads:pause": (id: string) => Promise<void>;
  "downloads:resume": (id: string) => Promise<void>;
  "downloads:retry": (id: string) => Promise<void>;
  "downloads:storage": () => Promise<{ usedBytes: number; freeBytes: number }>;
  "rpc:set": (p: {
    title: string;
    details?: string;
    startedAt?: number;
  }) => Promise<void>;
  "rpc:clear": () => Promise<void>;
  "app:version": () => Promise<string>;
  "app:checkUpdate": () => Promise<{
    updateAvailable: boolean;
    version?: string;
    channel?: string;
    releaseDate?: string;
    notes?: string;
    mandatory?: boolean;
    releaseUrl?: string;
    assetUrl?: string;
    assetName?: string;
    assetSize?: number;
    reason?: string;
  }>;
  "app:startUpdateDownload": () => Promise<{ success: boolean; message?: string }>;
  "app:installUpdate": () => Promise<void>;
  "app:updateDiagnostics": () => Promise<UpdateDiagnostics>;
  "app:openFile": (path: string) => Promise<void>;
  "window:loadWebPortal": () => void;
  "updater:check": () => Promise<{
    updateAvailable: boolean;
    version?: string;
    channel?: string;
    releaseDate?: string;
    notes?: string;
    mandatory?: boolean;
    releaseUrl?: string;
    assetUrl?: string;
    reason?: string;
    sha256?: string;
    sha512?: string;
  }>;
  "updater:start-download": () => Promise<{ success: boolean; message?: string }>;
  "updater:install": () => Promise<void>;
  "updater:diagnostics": () => Promise<UpdateDiagnostics>;
  "gpu:getDiagnostics": () => Promise<import("./gpu-types").UnifiedGpuDiagnostics>;
  "server:getUrl": () => Promise<string>;
  "server:status": () => Promise<{
    running: boolean;
    port: number;
    url: string;
    lanIp: string | null;
    lanUrl: string | null;
    requestsServed: number;
    activeStreams: number;
    lastActivity: string;
    tokenCached: boolean;
    tokenExpiresAt: number;
  }>;
  "server:logs": () => Promise<
    Array<{
      id: number;
      time: string;
      level: "INFO" | "OK" | "WARN" | "ERR";
      tag: string;
      message: string;
    }>
  >;
  "server:clearLogs": () => Promise<void>;
  "server:refreshToken": () => Promise<{
    success: boolean;
    token?: string;
    deviceId?: string;
    expiresAt?: number;
    error?: string;
  }>;
  "server:restart": () => Promise<{
    running: boolean;
    port: number;
    url: string;
    lanIp: string | null;
    lanUrl: string | null;
    requestsServed: number;
    activeStreams: number;
    lastActivity: string;
    tokenCached: boolean;
    tokenExpiresAt: number;
  }>;
  "server:pickExtensionFile": () => Promise<{ canceled: boolean; path?: string }>;
};

export type IpcEvents = {
  "playback:pause": void;
  "notify:click": { id: string };
  "auth:callback": { token: string };
  "updater:status": {
    status:
      | "idle"
      | "checking"
      | "available"
      | "not-available"
      | "downloading"
      | "verifying"
      | "downloaded"
      | "ready_to_install"
      | "error";
    version?: string;
    notes?: string;
    progress?: number;
    error?: string;
    releaseUrl?: string;
    releaseDate?: string;
    currentVersion?: string;
  };
};
