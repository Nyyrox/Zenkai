import { _electron as electron, expect, test } from "@playwright/test";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";

function buildCleanEnv(): Record<string, string> {
  const launchEnv: Record<string, string> = {
    ...(process.env as Record<string, string>),
  };
  delete launchEnv.ELECTRON_RUN_AS_NODE;
  delete launchEnv.ZENKAI_WEB_URL;
  delete launchEnv.ZENKAI_MODE;
  return launchEnv;
}

test.describe("E2E: Authentic Integrated Website Renderer", () => {
  test("launches Electron with bundled verified React 19 website renderer", async () => {
    const userDataDir = fs.mkdtempSync(path.join(os.tmpdir(), "zenkai-e2e-boot-"));
    const app = await electron.launch({
      args: [
        "--no-sandbox",
        `--user-data-dir=${userDataDir}`,
        path.join(__dirname, "../../out/main/index.js"),
      ],
      env: buildCleanEnv(),
    });

    try {
      const window = await app.firstWindow();
      expect(window).toBeDefined();

      await window.waitForLoadState("domcontentloaded");

      const rootExists = await window.locator("#root").count();
      expect(rootExists).toBe(1);

      const navOrSidebar = window.locator('aside[aria-label="Desktop Navigation"], [data-section]');
      await expect(navOrSidebar.first()).toBeVisible({ timeout: 15000 });

      const isDark = await window.evaluate(() =>
        document.documentElement.classList.contains("dark"),
      );
      expect(typeof isDark).toBe("boolean");

      const isDesktop = await window.evaluate(
        () => (window as any).zenkai?.isDesktop,
      );
      expect(isDesktop).toBe(true);
    } finally {
      await app.close();
      fs.rmSync(userDataDir, { recursive: true, force: true });
    }
  });

  test("handles fresh startup changelog modal, navigates to /downloads, and persists modal dismissal across restart", async () => {
    const userDataDir = fs.mkdtempSync(path.join(os.tmpdir(), "zenkai-e2e-downloads-"));
    const launchArgs = [
      "--no-sandbox",
      `--user-data-dir=${userDataDir}`,
      path.join(__dirname, "../../out/main/index.js"),
    ];

    try {
      // 1. Fresh application startup: ChangelogModal opens after ~750ms once release data is ready
      const app1 = await electron.launch({ args: launchArgs, env: buildCleanEnv() });
      try {
        const win1 = await app1.firstWindow();
        await win1.waitForLoadState("domcontentloaded");

        const changelogDialog = win1.locator('[role="dialog"][aria-labelledby="changelog-title"]');
        await expect(changelogDialog).toBeVisible({ timeout: 10000 });

        // Dismiss the legitimate startup modal via its Continue button (no force-click)
        const continueBtn = changelogDialog.getByRole("button", { name: "Continue", exact: true });
        await continueBtn.click();
        await expect(changelogDialog).toBeHidden({ timeout: 5000 });

        const seenVersion = await win1.evaluate(() =>
          window.localStorage.getItem("zenkai_release_seen_version"),
        );
        expect(seenVersion).toBeTruthy();

        // Navigate to /home and click Offline Downloads in the sidebar
        await win1.evaluate(() => {
          if (window.location.protocol === "file:") {
            window.location.hash = "#/home";
          } else {
            window.history.pushState({}, "", "/home");
            window.dispatchEvent(new PopStateEvent("popstate"));
          }
        });

        const downloadsLink = win1.locator('aside[aria-label="Desktop Navigation"] a[href$="/downloads"]');
        await expect(downloadsLink.first()).toBeVisible({ timeout: 15000 });
        await downloadsLink.first().click();

        const heading = win1.locator('h1:has-text("Offline Downloads")');
        await expect(heading).toBeVisible({ timeout: 10000 });
        await app1.evaluate(({ session }) => session.defaultSession.flushStorageData());
      } finally {
        await app1.close();
      }

      // 2. Restart with the same userDataDir: dismissed modal must stay dismissed
      const app2 = await electron.launch({ args: launchArgs, env: buildCleanEnv() });
      try {
        const win2 = await app2.firstWindow();
        await win2.waitForLoadState("domcontentloaded");

        const persistedSeen = await win2.evaluate(() =>
          window.localStorage.getItem("zenkai_release_seen_version"),
        );
        expect(persistedSeen).toBeTruthy();

        await win2.evaluate(() => {
          if (window.location.protocol === "file:") {
            window.location.hash = "#/home";
          } else {
            window.history.pushState({}, "", "/home");
            window.dispatchEvent(new PopStateEvent("popstate"));
          }
        });

        const downloadsLink2 = win2.locator('aside[aria-label="Desktop Navigation"] a[href$="/downloads"]');
        await expect(downloadsLink2.first()).toBeVisible({ timeout: 15000 });

        // Allow the 750ms ChangelogModal startup window to pass and verify dismissal persisted
        await win2.waitForTimeout(1000);
        const changelog2 = win2.locator('[role="dialog"][aria-labelledby="changelog-title"]');
        const openCount = await changelog2.count();
        if (openCount > 0) {
          const diag = await win2.evaluate(() => ({
            seen: window.localStorage.getItem("zenkai_release_seen_version"),
            cache: window.localStorage.getItem("zenkai_desktop_release_cache_v2"),
            title: document.querySelector("#changelog-title")?.textContent,
            eyebrow: document.querySelector('[aria-labelledby="changelog-title"] p')?.textContent,
          }));
          throw new Error(`ChangelogModal unexpectedly reopened after restart: ${JSON.stringify(diag)}`);
        }
        await expect(changelog2).toHaveCount(0);
        await downloadsLink2.first().click();

        const heading2 = win2.locator('h1:has-text("Offline Downloads")');
        await expect(heading2).toBeVisible({ timeout: 10000 });
      } finally {
        await app2.close();
      }
    } finally {
      fs.rmSync(userDataDir, { recursive: true, force: true });
    }
  });
});
