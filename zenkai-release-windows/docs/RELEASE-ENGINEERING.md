# Zenkai Desktop — Release Engineering Guide

Canonical tag-driven release pipeline for Windows and Linux (`johan-droid/Zenkai-Desktop-`).

## 1. Release Lifecycle
1. Ensure `package.json.version` and `CHANGELOG.md` (`## [<version>]`) are committed on `main` and all CI/QA gates pass (`pnpm qa:registry && pnpm release:check && pnpm typecheck && pnpm lint && pnpm test`).
2. Tag the verified commit (`git tag v<version> && git push origin v<version>`).
3. `.github/workflows/release.yml` executes:
   - `determine-version`: enforces `tag == v<package.json.version>` and strictly newer semver than existing tags.
   - `build-linux` (`ubuntu-22.04`): builds `Zenkai-Desktop-<version>-x86_64.AppImage`, `Zenkai-Desktop-v<version>-Linux-x64.deb`, `Zenkai-Desktop-v<version>-Linux-x64.rpm`, `latest-linux.yml`, and `checksums-linux.txt`.
   - `build-windows` (`windows-latest`): builds `Zenkai-Desktop-Setup-<version>-x64.exe`, `.blockmap`, `Zenkai-Desktop-v<version>-Windows-x64-Portable.zip`, `latest.yml`, and `checksums-windows.txt`.
   - `verify-artifacts`: consolidates `SHA256SUMS.txt` and runs `node scripts/verify-artifacts.mjs --dir dist` (verifying ELF/PE/DEB/RPM/ZIP headers, AppImage extraction + `AppRun`/`app.asar` smoke test, `SHA256SUMS.txt` coverage, and `latest*.yml` SHA-512 hard-match).
   - `publish-release`: refuses to overwrite an existing tag/release, verifies all mandatory assets exist, publishes via `softprops/action-gh-release@v2`, and verifies HTTP 200 availability of updater feeds.

## 2. Authenticity & Signing Status
- Current `v1.1.0` installers are **unsigned** and protected by **SHA-512 (`latest*.yml`) + SHA-256 (`SHA256SUMS.txt`) checksum integrity**.
- See [`docs/UPDATE-SYSTEM.md`](UPDATE-SYSTEM.md) §7 for the zero-paid-API signing roadmap (SignPath Foundation OSS Windows Authenticode + Sigstore Cosign Linux attestations).
