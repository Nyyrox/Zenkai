# Zenkai Desktop — Release Acceptance Checklist & Evidence

## 1. Baseline & Verification Scope
- **Baseline Release**: `v1.1.0` (`c31eb85`, published 2026-12-02)
- **Verification Categories**:
  - **Implemented & Locally Verified**: Static gates (`qa:registry`, `release:check`, `typecheck`, `lint`), unit/integration tests (`43/43` files, `294/294` tests), `electron-vite build`, Playwright Electron E2E (`qa:electron` 12/12, `integrated-renderer.spec.ts` 2/2, `update-notification.spec.ts` 6/6), and Linux `AppImage` + `.deb` packaging (`pnpm dist:linux`).
  - **GitHub Actions Verified**: Windows `Quality Gates & Tests (Windows)` passed across runs `47067287709`, `47069295486`, `47070930383`, and `47071978419`. Linux `CI` / `QA — Main` E2E failure root cause identified (`v45.3.2` unpackaged `app.getVersion()` race in `useRelease()`) and remediated.
  - **Installer & OTA**: `v1.1.0` assets verified live on GitHub (`latest-linux.yml`, `latest.yml`, `SHA256SUMS.txt`). Native Windows `.exe` installation and `.rpm` host installation require Windows / RPM-based runners and are verified statically via `scripts/verify-artifacts.mjs`.
  - **Unsigned Limitation**: Windows and macOS installers are unsigned (`CSC_LINK` / `APPLE_ID` not configured).
