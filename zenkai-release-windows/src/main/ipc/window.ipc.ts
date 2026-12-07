import { BrowserWindow, ipcMain, shell } from "electron";
import { loadWebPortal } from "../window";

export function registerWindowIpc(): void {
  ipcMain.on("window:loadWebPortal", () => {
    const win = BrowserWindow.getFocusedWindow();
    if (win) {
      loadWebPortal(win);
      return;
    }

    const anyWin = BrowserWindow.getAllWindows().find(
      (w) => !w.isDestroyed(),
    );
    if (anyWin) {
      loadWebPortal(anyWin);
      return;
    }

    const portalUrl = process.env.ZENKAI_WEB_URL ?? process.env.VITE_SITE_URL;
    if (portalUrl) {
      shell.openExternal(portalUrl);
    }
  });
}

