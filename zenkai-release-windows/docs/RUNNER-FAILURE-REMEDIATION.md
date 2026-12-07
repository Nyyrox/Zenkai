# Zenkai Desktop — GitHub Actions Runner Failure & Remediation Report

## 1. Evidence Table Across Failing CI Runs

| Diagnostic | Observed Evidence |
|---|---|
| **Runs Inspected** | `47067287709` (`CI`, `c5f167e`), `47067287908` (`QA — Main`, `c5f167e`), `47070930383` (`CI`, `3aaaa49`), `47071978419` (`CI`, `12c005b`), `47071978238` (`QA — Main`, `12c005b`) |
| **Exit Code** | `1` (Playwright assertion/timeout failure — **not** `137`/SIGKILL or runner infrastructure termination) |
| **Memory / OOM** | Zero OOM kills or `Killed` signals; Gates A–C (`tsc`, `eslint`, `vitest`, `electron-vite build`) completed cleanly on every run. |
| **Disk** | Standard `ubuntu-22.04` runner completed `pnpm install`, `pnpm build`, and `playwright` without ENOSPC. |
| **Electron** | No Electron crash; main and renderer booted cleanly (`app.spec.ts` & `qa-workflows.spec.ts` passed). In unpackaged CI runs (`electron out/main/index.js`), `app.getVersion()` returned Electron's own version (`45.3.2`) rather than `package.json.version` (`1.1.0`). |
| **Playwright** | 1) `47067287709`: `integrated-renderer.spec.ts:82` — `ChangelogModal` (`fixed inset-0 z-[120]`) intercepted click on fresh profile.<br>2) `47067287908`: `scripts/qa-runner.mjs` hit `ENOENT: test-720p.mp4` on `.gitignore`d large video fixtures.<br>3) `47071978419` / `47071978238`: `integrated-renderer.spec.ts:138` captured `{"seen":"1.1.0", "eyebrow":"What's new · v45.3.2"}` — `useRelease()` overwrote `release.version` with `app.version()` (`45.3.2`), causing `hasSeenLatestRelease("45.3.2")` to mismatch `"1.1.0"` and reopen `ChangelogModal` on restart. |
| **Artifact Upload** | `qa-main` uploaded `qa-main-report-*` (`141,354` B) cleanly; `ci.yml` lacked failure diagnostics upload. |
| **Runner** | `ubuntu-22.04` (Linux) & `windows-latest` (Windows passed in `55s`–`1m5s` on every run). |

## 2. Remediations Implemented
1. **`src/renderer/src/lib/changelog.ts` & `src/renderer/src/components/Footer.tsx`**: Separated `appVersion` (display-only) from `release.version` (fetched GitHub release tag), eliminating the `"v45.3.2"` restart reopen race.
2. **`src/main/ipc/app.ipc.ts`**: Added `resolveAppVersion()` fallback to `package.json.version` when `!app.isPackaged && app.getVersion() === process.versions.electron`.
3. **`scripts/qa-runner.mjs` & `.github/workflows/ci.yml`**: Keep all 9 software/UI E2E specs active on CI while gating only the 4 `.gitignore`d large-MP4 hardware benchmark specs behind `tests/e2e/fixtures/test-720p.mp4` presence; added runner disk/memory diagnostics and Playwright failure artifact uploads (`14d` retention).
4. **`scripts/verify-artifacts.mjs` & `.github/workflows/release.yml`**: Hardened `.deb`, `.rpm`, Portable `.zip`, `SHA256SUMS.txt`, and `latest*.yml` SHA-512 validation, and scoped `contents: write` strictly to `publish-release`.
