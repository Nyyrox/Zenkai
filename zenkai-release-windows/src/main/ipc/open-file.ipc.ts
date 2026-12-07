import { app, ipcMain, shell } from "electron";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { z } from "zod";
import { getSettings } from "../settings";

const OpenFileInput = z.string().min(1);

const BLOCKED_EXECUTABLE_EXTS = new Set([
  ".exe",
  ".sh",
  ".bat",
  ".cmd",
  ".msi",
  ".appimage",
  ".com",
  ".scr",
  ".pif",
  ".vbs",
  ".vbe",
  ".js",
  ".jse",
  ".wsf",
  ".wsh",
  ".ps1",
  ".psm1",
  ".psd1",
  ".msp",
  ".msu",
  ".cpl",
  ".hta",
  ".inf",
  ".reg",
  ".lnk",
  ".url",
  ".bash",
  ".zsh",
  ".fish",
  ".csh",
  ".ksh",
  ".run",
  ".bin",
  ".deb",
  ".rpm",
  ".apk",
  ".app",
  ".command",
  ".pkg",
  ".dmg",
  ".workflow",
  ".action",
  ".jar",
  ".py",
  ".rb",
  ".pl",
  ".php",
  ".elf",
  ".so",
  ".dll",
  ".dylib",
]);

function isUncOrNetworkPath(raw: string): boolean {
  if (/^\\\\/.test(raw) || /^\/\//.test(raw)) return true;
  if (/^file:\/\/(?!\/)/i.test(raw)) return true;
  return false;
}

function getAllowedRoots(): string[] {
  const candidates: string[] = [];
  try {
    const dlDir = getSettings().downloadDir;
    if (dlDir) candidates.push(dlDir);
  } catch {}
  for (const key of ["videos", "downloads", "userData"] as const) {
    try {
      const p = app.getPath(key);
      if (p) candidates.push(p);
    } catch {}
  }

  const roots = new Set<string>();
  for (const dir of candidates) {
    const resolved = path.resolve(dir);
    try {
      roots.add(fs.realpathSync(resolved));
    } catch {
      roots.add(resolved);
    }
  }
  return [...roots];
}

function isWithinRoot(target: string, root: string): boolean {
  const t = process.platform === "win32" ? target.toLowerCase() : target;
  const r = process.platform === "win32" ? root.toLowerCase() : root;
  const rel = path.relative(r, t);
  if (rel === "") return true;
  return !rel.startsWith("..") && !path.isAbsolute(rel);
}

ipcMain.handle("app:openFile", async (_e, raw: unknown) => {
  const parsed = OpenFileInput.safeParse(raw);
  if (!parsed.success) {
    console.error("[ipc] invalid payload for app:openFile");
    throw new Error("invalid payload for app:openFile");
  }

  const rawPath = parsed.data.trim();
  if (!rawPath || rawPath.includes("\0") || isUncOrNetworkPath(rawPath)) {
    throw new Error("invalid or unsafe path for app:openFile");
  }

  let stripped: string;
  if (/^file:\/\//i.test(rawPath)) {
    // Decode canonical file URLs with the platform-correct decoder: it
    // resolves drive letters on Windows and percent-encoded segments on
    // every platform, which naive prefix stripping never did.
    try {
      stripped = fileURLToPath(new URL(rawPath));
    } catch {
      throw new Error("invalid or unsafe path for app:openFile");
    }
  } else {
    stripped = rawPath;
  }

  if (isUncOrNetworkPath(stripped)) {
    throw new Error("UNC and network paths are blocked for app:openFile");
  }

  if (process.platform === "win32") {
    stripped = stripped.replace(/^\/+([a-zA-Z]:[\\/])/, "$1");
  } else {
    stripped = stripped.replace(/^\/+/, "/");
  }

  const candidate = path.resolve(stripped);

  let resolvedTarget: string;
  try {
    resolvedTarget = fs.realpathSync(candidate);
  } catch {
    throw new Error("Target path does not exist for app:openFile");
  }

  const allowedRoots = getAllowedRoots();
  if (!allowedRoots.some((root) => isWithinRoot(resolvedTarget, root))) {
    throw new Error("Path outside allowed directories for app:openFile");
  }

  const stat = fs.statSync(resolvedTarget);
  const ext = path.extname(resolvedTarget).toLowerCase();
  const candidateExt = path.extname(candidate).toLowerCase();

  // macOS .app bundles are directories that launch executables via shell.openPath
  if (ext === ".app" || candidateExt === ".app") {
    throw new Error("Execution of application bundles is blocked for app:openFile");
  }

  if (!stat.isDirectory()) {
    if (BLOCKED_EXECUTABLE_EXTS.has(ext) || BLOCKED_EXECUTABLE_EXTS.has(candidateExt)) {
      throw new Error("Execution of executable files is blocked for app:openFile");
    }
    if (process.platform !== "win32" && ext === "" && (stat.mode & 0o111) !== 0) {
      throw new Error("Execution of executable binaries is blocked for app:openFile");
    }
  }

  await shell.openPath(resolvedTarget);
});
