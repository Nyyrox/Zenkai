import { app, BrowserWindow, screen } from "electron";
import fs from "node:fs";
import { join } from "node:path";
import { WEB_URL } from "../shared/config";
import { getSettings, updateSettings } from "./settings";
import { getActiveRendererPath, setupCanaryHealthCheck } from "./renderer-updater";
import { log } from "./logger";

export function getAppIconPath(): string | undefined {
  const iconName = process.platform === "win32" ? "icon.ico" : "icon.png";
  const candidates = [
    join(process.resourcesPath, iconName),
    join(app.getAppPath(), "..", iconName),
    join(__dirname, "../../resources", iconName),
    join(process.cwd(), "resources", iconName),
    join(__dirname, "../../resources/icon.png"),
    join(app.getAppPath(), "..", "icon.png"),
    join(process.cwd(), "resources/icon.png"),
    join(__dirname, "../../public/logo.png"),
  ];
  for (const c of candidates) {
    if (fs.existsSync(c)) return c;
  }
  return undefined;
}

export function getAppEntryTarget(): { type: "url" | "file"; path: string } {
  const customUrl = process.env.ZENKAI_WEB_URL;
  if (customUrl) {
    return { type: "url", path: customUrl };
  }
  if (process.env.ZENKAI_MODE === "web") {
    return { type: "url", path: WEB_URL };
  }
  if (process.env.ELECTRON_RENDERER_URL) {
    return { type: "url", path: process.env.ELECTRON_RENDERER_URL };
  }
  const rendererPath = getActiveRendererPath();
  if (fs.existsSync(rendererPath)) {
    return { type: "file", path: rendererPath };
  }
  return { type: "url", path: WEB_URL };
}

export function loadStandaloneUI(win: BrowserWindow): void {
  if (process.env.ELECTRON_RENDERER_URL) {
    void win.loadURL(process.env.ELECTRON_RENDERER_URL);
  } else {
    void win.loadFile(join(__dirname, "../renderer/index.html"));
  }
}

export function loadWebPortal(win: BrowserWindow): void {
  void win.loadURL(WEB_URL);
}

const DEFAULT_WINDOW_WIDTH = 1280;
const DEFAULT_WINDOW_HEIGHT = 800;
const MIN_WINDOW_WIDTH = 960;
const MIN_WINDOW_HEIGHT = 600;

type SavedWindowState = {
  x: number;
  y: number;
  width: number;
  height: number;
  maximized: boolean;
};

export function resolveWindowBounds(state?: SavedWindowState): {
  x?: number;
  y?: number;
  width: number;
  height: number;
} {
  if (!state) {
    return { width: DEFAULT_WINDOW_WIDTH, height: DEFAULT_WINDOW_HEIGHT };
  }

  let width = Number.isFinite(state.width)
    ? Math.max(MIN_WINDOW_WIDTH, Math.round(state.width))
    : DEFAULT_WINDOW_WIDTH;
  let height = Number.isFinite(state.height)
    ? Math.max(MIN_WINDOW_HEIGHT, Math.round(state.height))
    : DEFAULT_WINDOW_HEIGHT;
  const hasCoords = Number.isFinite(state.x) && Number.isFinite(state.y);

  let displays: Electron.Display[] = [];
  try {
    displays = screen.getAllDisplays();
  } catch {
    displays = [];
  }

  if (!hasCoords || displays.length === 0) {
    return { width, height };
  }

  const x = Math.round(state.x);
  const y = Math.round(state.y);

  const visibleOnDisplay = displays.find((d) => {
    const wa = d.workArea;
    const overlapX = Math.max(
      0,
      Math.min(x + width, wa.x + wa.width) - Math.max(x, wa.x),
    );
    const overlapY = Math.max(
      0,
      Math.min(y + height, wa.y + wa.height) - Math.max(y, wa.y),
    );
    return (
      overlapX >= Math.min(width, 100) &&
      overlapY >= Math.min(height, 60) &&
      y >= wa.y &&
      y <= wa.y + wa.height - 40
    );
  });

  if (visibleOnDisplay) {
    const wa = visibleOnDisplay.workArea;
    return {
      x,
      y,
      width: Math.min(width, wa.width),
      height: Math.min(height, wa.height),
    };
  }

  let targetDisplay: Electron.Display | undefined;
  try {
    targetDisplay = screen.getDisplayMatching({ x, y, width, height });
  } catch {
    targetDisplay = undefined;
  }
  if (!targetDisplay) {
    try {
      targetDisplay = screen.getPrimaryDisplay();
    } catch {
      targetDisplay = displays[0];
    }
  }

  const wa = targetDisplay?.workArea ?? displays[0].workArea;
  width = Math.max(Math.min(MIN_WINDOW_WIDTH, wa.width), Math.min(width, wa.width));
  height = Math.max(
    Math.min(MIN_WINDOW_HEIGHT, wa.height),
    Math.min(height, wa.height),
  );
  const clampedX = Math.max(wa.x, Math.min(x, wa.x + wa.width - width));
  const clampedY = Math.max(wa.y, Math.min(y, wa.y + wa.height - height));

  return { x: clampedX, y: clampedY, width, height };
}

export function createMainWindow(): BrowserWindow {
  const state = getSettings().windowState;
  const bounds = resolveWindowBounds(state);
  const iconPath = getAppIconPath();
  const win = new BrowserWindow({
    x: bounds.x,
    y: bounds.y,
    width: bounds.width,
    height: bounds.height,
    minWidth: MIN_WINDOW_WIDTH,
    minHeight: MIN_WINDOW_HEIGHT,
    show: false,
    backgroundColor: "#050506",
    icon: iconPath,
    autoHideMenuBar: true,
    titleBarStyle: process.platform === "darwin" ? "hiddenInset" : "default",
    trafficLightPosition: process.platform === "darwin" ? { x: 16, y: 14 } : undefined,
    webPreferences: {
      preload: join(__dirname, "../preload/index.js"),
      contextIsolation: true,
      sandbox: true,
      nodeIntegration: false,
      webSecurity: true,
      allowRunningInsecureContent: false,
      webviewTag: false,
    },
  });

  if (state?.maximized) win.maximize();

  win.on("close", () => {
    if (!win.isDestroyed()) {
      updateSettings({
        windowState: { ...win.getBounds(), maximized: win.isMaximized() },
      });
    }
  });

  win.once("ready-to-show", () => {
    log.window.info("Main window ready to show — making visible");
    win.show();
  });

  const target = getAppEntryTarget();
  log.window.info(`Loading UI entry target: [${target.type}] ${target.path}`);

  win.webContents.on("did-finish-load", () => {
    log.window.success(`UI loaded successfully: ${win.webContents.getURL()}`);
  });

  win.webContents.on("did-fail-load", (_e, code, desc, url) => {
    log.window.error(`UI load failure: ${url} (${desc}, code ${code})`);
  });

  win.webContents.on("render-process-gone", (_e, details) => {
    log.window.error(
      `Renderer process terminated unexpectedly: reason=${details.reason}, exitCode=${details.exitCode}`,
    );
  });

  // Forward renderer console logs to terminal using single event parameter signature
  win.webContents.on("console-message", (event: any) => {
    const isEventObj = event && typeof event === "object" && typeof event.message === "string";
    const level: number = isEventObj ? (event.level ?? 0) : 0;
    const message: string = isEventObj ? (event.message ?? "") : "";
    const line: number = isEventObj ? (event.lineNumber ?? event.line ?? 0) : 0;
    const sourceId: string = isEventObj ? (event.sourceId ?? "") : "";

    if (
      message.includes("Download the React DevTools") ||
      message.includes("React Router Future Flag")
    ) {
      return;
    }
    const shortSrc = sourceId ? sourceId.split("/").pop()?.split("?")[0] : "";
    const loc = shortSrc ? ` (${shortSrc}:${line})` : "";
    if (level === 3) {
      log.ui.error(`${message}${loc}`);
    } else if (level === 2) {
      log.ui.warn(`${message}${loc}`);
    } else if (level === 1) {
      log.ui.info(`${message}${loc}`);
    } else {
      log.ui.debug(`${message}${loc}`);
    }
  });

  if (target.type === "file") {
    setupCanaryHealthCheck(win, target.path);
    void win.loadFile(target.path);
  } else {
    void win.loadURL(target.path);
  }

  if (process.platform !== "darwin") {
    win.removeMenu();
  }

  // OS-level mouse button (mouse 4 / 5) and multimedia back/forward support
  win.on("app-command", (_e, cmd) => {
    if (cmd === "browser-backward") {
      if (win.webContents.canGoBack()) {
        win.webContents.goBack();
      }
    } else if (cmd === "browser-forward") {
      if (win.webContents.canGoForward()) {
        win.webContents.goForward();
      }
    }
  });

  win.webContents.on("before-input-event", (event, input) => {
    if (input.type !== "keyDown") return;
    if (input.key === "F11") {
      win.setFullScreen(!win.isFullScreen());
      event.preventDefault();
    } else if (
      (input.control || input.meta) &&
      input.key.toLowerCase() === "r"
    ) {
      win.webContents.reload();
      event.preventDefault();
    } else if (input.alt && input.key === "ArrowLeft") {
      if (win.webContents.canGoBack()) {
        win.webContents.goBack();
        event.preventDefault();
      }
    } else if (input.alt && input.key === "ArrowRight") {
      if (win.webContents.canGoForward()) {
        win.webContents.goForward();
        event.preventDefault();
      }
    } else if (
      !app.isPackaged &&
      (input.control || input.meta) &&
      input.shift &&
      input.key.toLowerCase() === "i"
    ) {
      win.webContents.toggleDevTools();
      event.preventDefault();
    }
  });

  return win;
}
