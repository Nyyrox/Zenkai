import { _electron as electron, expect, test } from "@playwright/test";
import path from "node:path";

/**
 * E2E: In-app update notification popup.
 *
 * Uses controlled `updater:status` fixtures broadcast from the main process so the
 * popup behavior is deterministic and fully separated from real GitHub release
 * checks (real-GitHub discovery is covered by ota-updater-lifecycle.spec.ts).
 */

type StatusFixture = {
  status: string;
  version?: string;
  notes?: string;
  releaseUrl?: string;
  releaseDate?: string;
  currentVersion?: string;
  progress?: number;
  error?: string;
};

async function broadcast(app: Awaited<ReturnType<typeof electron.launch>>, payload: StatusFixture) {
  await app.evaluate(({ BrowserWindow }, p) => {
    for (const w of BrowserWindow.getAllWindows()) {
      if (!w.isDestroyed()) w.webContents.send("updater:status", p);
    }
  }, payload);
}

test.describe("E2E: Update Notification Popup", () => {
  test.setTimeout(120000);

  async function launchApp() {
    const launchEnv: Record<string, string> = {
      ...(process.env as Record<string, string>),
      // Suppress the renderer's startup GitHub check so its terminal broadcast
      // cannot race (and overwrite) the controlled fixtures below.
      ZENKAI_DISABLE_STARTUP_UPDATE_CHECK: "1",
    };
    // Load the real local renderer bundle (no ZENKAI_WEB_URL override): the popup is
    // part of the bundled React app and localStorage must behave like production.
    delete launchEnv.ELECTRON_RUN_AS_NODE;
    delete launchEnv.ZENKAI_WEB_URL;
    const app = await electron.launch({
      args: [path.join(__dirname, "../../out/main/index.js")],
      env: launchEnv,
    });
    const window = await app.firstWindow();
    await window.waitForLoadState("domcontentloaded");
    // Wait for the React shell to mount so UpdatePrompt's IPC listener is registered
    await window.getByRole("link", { name: "Zenkai home" }).waitFor({ timeout: 20000 });
    // Electron reuses the shared profile across launches: clear any dismissal state
    // persisted by an earlier test, then remount with clean storage.
    await window.evaluate(() => window.localStorage.clear());
    await window.reload();
    await window.waitForLoadState("domcontentloaded");
    await window.getByRole("link", { name: "Zenkai home" }).waitFor({ timeout: 20000 });
    return { app, window };
  }

  const availableFixture: StatusFixture = {
    status: "available",
    version: "9.9.9",
    notes: "- Improved application stability.\n- New features and interface improvements.",
    releaseUrl: "https://github.com/Nyyrox/Zenkai/releases/tag/win-v9.9.9",
    releaseDate: "2026-12-01T00:00:00Z",
    currentVersion: "1.0.7",
  };

  test("popup renders with versions, summary, and all three actions", async () => {
    const { app, window } = await launchApp();
    try {
      await broadcast(app, availableFixture);
      const popup = window.locator('aside[aria-label="Application Update Notification"]');
      await expect(popup).toBeVisible();
      await expect(popup.getByText("v9.9.9")).toBeVisible();
      await expect(popup.getByText("v1.0.7")).toBeVisible();
      await expect(popup.getByText("Improved application stability.")).toBeVisible();
      await expect(popup.getByRole("button", { name: "Update Now" })).toBeVisible();
      await expect(popup.getByRole("button", { name: "Later" })).toBeVisible();
      await expect(popup.getByRole("button", { name: "View Changelogs" })).toBeVisible();
      await expect(popup.getByRole("button", { name: "Download via Web" })).toBeVisible();
    } finally {
      await app.close();
    }
  });

  test("no popup when no update exists or the app is up to date", async () => {
    const { app, window } = await launchApp();
    try {
      await broadcast(app, { status: "not-available" });
      await broadcast(app, { status: "checking" });
      const popup = window.locator('aside[aria-label="Application Update Notification"]');
      await expect(popup).toHaveCount(0);
    } finally {
      await app.close();
    }
  });

  test("Later dismisses per version, persists, and different versions re-show", async () => {
    const { app, window } = await launchApp();
    try {
      const popup = window.locator('aside[aria-label="Application Update Notification"]');

      await broadcast(app, availableFixture);
      await expect(popup).toBeVisible();
      // Allow the entrance spring to settle before interacting
      await window.waitForTimeout(700);
      // dispatchEvent: the entrance spring never fully settles under xvfb
      // (backdrop-blur repaints keep the bounding box jittering)
      await popup.getByRole("button", { name: "Later" }).dispatchEvent("click");
      await expect(popup).toHaveCount(0);
      const dismissed = await window.evaluate(() =>
        window.localStorage.getItem("zenkai.update.dismissedVersion"),
      );
      expect(dismissed).toBe("9.9.9");

      // Repeated availability events for the same version stay hidden
      await broadcast(app, availableFixture);
      await broadcast(app, availableFixture);
      await expect(popup).toHaveCount(0);

      // A different version breaks the dismissal
      await broadcast(app, { ...availableFixture, version: "10.0.0" });
      await expect(popup).toBeVisible();
      await expect(popup.getByText("v10.0.0")).toBeVisible();
    } finally {
      await app.close();
    }
  });

  test("duplicate status events never duplicate the popup", async () => {
    const { app, window } = await launchApp();
    try {
      for (let i = 0; i < 5; i++) {
        await broadcast(app, availableFixture);
      }
      const popups = window.locator('aside[aria-label="Application Update Notification"]');
      await expect(popups).toHaveCount(1);
    } finally {
      await app.close();
    }
  });

  test("download progress state renders and error state offers Retry", async () => {
    const { app, window } = await launchApp();
    try {
      const popup = window.locator('aside[aria-label="Application Update Notification"]');
      await broadcast(app, { status: "downloading", version: "9.9.9", progress: 42 });
      await expect(popup.getByText("42%")).toBeVisible();

      await broadcast(app, { status: "error", error: "Network unreachable" });
      await expect(popup.getByText("Network unreachable")).toBeVisible();
      await expect(popup.getByRole("button", { name: "Retry" })).toBeVisible();
    } finally {
      await app.close();
    }
  });

  test("popup screenshots in dark and light themes", async () => {
    const { app, window } = await launchApp();
    try {
      const popup = window.locator('aside[aria-label="Application Update Notification"]');
      await broadcast(app, availableFixture);
      await expect(popup).toBeVisible();
      await window.screenshot({ path: "qa/screenshots/update-popup-dark.png" });

      // Cycle to light theme via the existing settings control, then re-capture
      const themeButton = window.getByRole("button", { name: /theme|appearance/i }).first();
      if (await themeButton.isVisible().catch(() => false)) {
        await themeButton.dispatchEvent("click");
        await window.waitForTimeout(300);
        await window.screenshot({ path: "qa/screenshots/update-popup-light.png" });
      }
    } finally {
      await app.close();
    }
  });
});
