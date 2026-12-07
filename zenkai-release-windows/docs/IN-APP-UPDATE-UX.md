# Zenkai Desktop — In-App Update Notification UX

The update popup (`src/renderer/src/components/UpdatePrompt.tsx`) is the single in-app surface
that tells existing users a newer stable release exists and lets them act on it without leaving
the application.

---

## 1. When the popup appears

- A newer compatible **stable** release is detected (startup check, 6-hour interval check, or a
  manual check). Draft and prerelease releases never trigger it on the stable channel.
- The installed version is current → **no popup** (`not-available`, `checking`, `idle` states
  render nothing).
- The popup is a non-modal, bottom-right glass card (`aria-label="Application Update Notification"`).
  It never blocks playback controls, and the main process defers system notifications while media
  playback is active.

## 2. Content

For the `available` state the popup shows:

- **Installed version** and **Available version** (monospace, e.g. `Installed: v1.0.7 · Available: v1.1.0`).
- **Release date** (localized, from `published_at`).
- **What's new** — up to three summary lines distilled from the release notes markdown
  (`summarizeReleaseNotes` in `src/renderer/src/lib/updateNotice.ts`).
- Full notes remain available through **View Release Notes**.

State transitions render in the same card: download progress (`downloading` with a progress bar),
verified/ready (`downloaded`, "Restart & Apply Update"), and `error` with a **Retry** action.

## 3. Actions

| Action | Behavior |
|---|---|
| **Update Now** | Starts the guarded download (`app:startUpdateDownload`). The renderer blocks re-entry while a request is in flight; the main process additionally serializes downloads, so multiple simultaneous downloads are impossible. |
| **Later** | Dismisses the popup **for that exact version** and persists the version to `localStorage` (`zenkai.update.dismissedVersion`). Repeated availability events for the same version stay hidden, including across app restarts. A newer version dismisses the stale dismissal and re-shows the popup. Download/ready/error states are never suppressed by a dismissal. |
| **View Release Notes** | Opens the release URL externally (routed through the main-process window-open handler, https-only). |
| **Retry** (error state) | Re-runs the update check and reports success ("up to date"), a new update, or a fresh error. |
| **Escape** | Keyboard equivalent of Later (available state) or Dismiss (error state). |

The X button in the card header is equivalent to **Later**.

## 4. Deduplication & consent rules

- Repeated `updater:status` events (`available` for the same version from both the electron-updater
  feed and the direct GitHub check) never duplicate the popup: there is one component instance in
  `App.tsx`, and per-version dismissal is idempotent.
- An `available` event cannot clobber an in-progress `downloading` state.
- Nothing downloads or installs without an explicit click; the application keeps working normally
  if the user declines.

## 5. Accessibility & theming

- Semantic buttons with visible labels; the card is a labeled `region` with `aria-live="polite"`.
- The progress bar exposes `role="progressbar"` with `aria-valuenow/min/max`.
- Styling uses the app's design tokens (`bg-card`, `text-muted`, `accent`, `font-display`) and
  follows the light/dark theme automatically; layout is responsive down to narrow windows
  (`max-w-[calc(100vw-3rem)]`).

## 6. Tests

- Unit: `tests/unit/update-notice.test.ts` — visibility rules (new version, up to date, prerelease
  filtering lives main-side in `tests/unit/updater.test.ts`), per-version dismissal persistence,
  summary extraction, date formatting.
- E2E: `tests/e2e/update-notification.spec.ts` — rendering, all three actions, per-version
  persistence across broadcasts, duplicate-event deduplication, progress and error/retry states,
  dark/light screenshots (`qa/screenshots/update-popup-*.png`). The E2E fixture path sets
  `ZENKAI_DISABLE_STARTUP_UPDATE_CHECK=1` (exposed by the preload bridge) so controlled status
  broadcasts are deterministic; real-GitHub discovery is covered separately by
  `tests/e2e/ota-updater-lifecycle.spec.ts`.
