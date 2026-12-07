import { app, ipcMain } from "electron";
import fs from "node:fs";
import path from "node:path";
import { z } from "zod";

const Input = z.undefined();

function resolveAppVersion(): string {
  const reported = app.getVersion();
  // Unpackaged `electron out/main/index.js` launches on Linux/CI can report Electron's
  // own binary version (e.g. 45.3.2) instead of package.json.version.
  if (!app.isPackaged && reported === process.versions.electron) {
    try {
      const pkgPath = path.join(app.getAppPath(), "package.json");
      const raw = JSON.parse(fs.readFileSync(pkgPath, "utf8")) as { version?: string };
      if (raw?.version) return raw.version;
    } catch {
      // fall back to reported version
    }
  }
  return reported;
}

// §7.3 pattern: validate first, then act. Invalid payload → log + throw
// (renderer's invoke() rejects; main keeps running).
ipcMain.handle("app:version", async (_e, raw: unknown) => {
  const parsed = Input.safeParse(raw);
  if (!parsed.success) {
    console.error("[ipc] invalid payload for app:version");
    throw new Error("invalid payload for app:version");
  }
  return resolveAppVersion();
});
