import { BrowserWindow, dialog, ipcMain } from "electron";
import { localServer } from "../local-server/http-server";
import { logBuffer } from "../local-server/log-buffer";
import { movieBoxResolver } from "../local-server/moviebox-resolver";

if (typeof ipcMain?.on === "function") {
  ipcMain.on("server:getUrlSync", (event) => {
    event.returnValue = localServer.getBaseUrl();
  });
}

ipcMain.handle("server:getUrl", async () => {
  return localServer.getBaseUrl();
});

ipcMain.handle("server:status", async () => {
  return localServer.getStats();
});

ipcMain.handle("server:logs", async () => {
  return logBuffer.snapshot();
});

ipcMain.handle("server:clearLogs", async () => {
  logBuffer.clear();
});

ipcMain.handle("server:refreshToken", async () => {
  return movieBoxResolver.getTokenSnapshot(true);
});

ipcMain.handle("server:restart", async () => {
  return localServer.restart();
});

ipcMain.handle("server:pickExtensionFile", async () => {
  const win = BrowserWindow.getFocusedWindow() ?? BrowserWindow.getAllWindows()[0];
  const opts: Electron.OpenDialogOptions = {
    title: "Select CloudStream (.cs3) or JS Extension",
    properties: ["openFile"],
    filters: [
      { name: "Zenkai Extensions (.cs3, .js)", extensions: ["cs3", "js"] },
      { name: "CloudStream Plugin (.cs3)", extensions: ["cs3"] },
      { name: "JavaScript Plugin (.js)", extensions: ["js"] },
    ],
  };
  const res = win
    ? await dialog.showOpenDialog(win, opts)
    : await dialog.showOpenDialog(opts);
  if (res.canceled || res.filePaths.length === 0) {
    return { canceled: true };
  }
  return { canceled: false, path: res.filePaths[0] };
});
