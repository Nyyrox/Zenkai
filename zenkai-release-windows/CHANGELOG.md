# Changelog

All notable changes to the **Zenkai Desktop** application will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [Unreleased]

## [1.1.1] - 2026-12-03

### Fixed
- **Session Storage Flush on Quit**: Flushed Chromium session storage (`flushStorageData()`) during `before-quit` in `src/main/index.ts` so persisted renderer state (including changelog/update modal dismissals) survives fast restarts.
- **App Version vs. Release Version Decoupling**: Added `resolveAppVersion()` fallback in `src/main/ipc/app.ipc.ts` and decoupled display `appVersion` from `release.version` in `changelog.ts` and `Footer.tsx`, preventing `ChangelogModal` from falsely reopening on version mismatches.

### Infrastructure & QA
- **Upstream Sync & Release Hardening**: Added automated upstream sync manifest/detector (`scripts/check-upstream-sync.mjs`, `.github/workflows/upstream-sync.yml`), least-privilege workflow permissions, CI failure diagnostics, and strict SHA-512 / DEB / RPM / Portable ZIP verification in `scripts/verify-artifacts.mjs`.
- **Cross-Platform Unit Test Alignment**: Fixed macOS path (`/etc/hosts`) and `.dmg` asset selection assertions in `tests/unit/desktop-integration.test.ts`.

## [1.1.0] - 2026-12-02

### Added
- **Upstream Community Parity**: Post replies, emoji reactions (12 bundled reaction sprites), GIF/media attachments in party chat, session-required posting aligned with Supabase RLS, and refreshed community profile cards (`ChatMedia`, `ChatMenu`, `PartyChatPanel`, `CommunityPage`).
- **Ascension Quest Cloud Sync**: Quest claims push through the `claim_user_quest` RPC with authoritative `user_quests` pull; new daily/weekly community and watch-party quest types.
- **WebRTC Reliability**: Configurable STUN/TURN ICE servers (`iceServers.ts`, `VITE_TURN_*` overridable), pending-ICE candidate flushing, host promotion watchdogs, and echo-cancellation-first microphone constraints for voice calls and watch parties.
- **Download Pause / Resume / Retry**: Byte-range `.part` resume with abort-signal plumbing in the HLS downloader, download storage usage reporting (`downloads:storage`), and matching controls in the Downloads page.
- **In-App Update Notification Popup**: Polished glass notification showing installed vs. available version, release date, and a "What's new" summary with **Update Now / Later / View Release Notes** actions; per-version dismissal persisted across restarts, duplicate-event deduplication, download progress with `progressbar` semantics, and error/retry states (`docs/IN-APP-UPDATE-UX.md`, `docs/UPDATE-SYSTEM.md`).
- **Window Bounds Persistence**: Main-window size/position saved and restored with off-screen clamping; native download-directory picker (`settings:pickDownloadDir`); voice-actor language toggle on details pages; `/watchlist` route alias.

### Fixed
- **SSRF Guard Hardening**: Manual redirect loop refactored into `fetchWithSafeRedirects` with per-hop safety validation; local-media serving now enforces `realpath` containment, HTTP 416 on invalid ranges, and origin-allowlisted CORS headers.
- **`app:openFile` Containment**: UNC/network path rejection, allowed-root enforcement (downloads/videos/userData), executable-extension and `.app` bundle blocking, and symlink-realpath resolution.
- **Trailer & Embed Sandboxing**: `sandbox` attribute applied to the trailer modal iframe alongside the existing Watch/Movie embed quarantine.
- **Regional Movie Search**: Parallel Hindi/Tamil/Telugu regional search with auto-dub preference (`moviebox-regional` provider); removed hardcoded third-party proxy fallbacks in favor of `VITE_MOVIEBOX_PROXY_URL`.
- **Upstream Ad-Network Service Worker Removed**: `sw.js` (3nbf4.com ad network) deleted from both public roots; it was never registered by the desktop build.

## [1.0.7] - 2026-11-26

### Added
- **Upstream Web Feature Parity**: Full parity migration from `johan-droid/Zenkai-web` (`c29cea9`).
- **Offline Manga & Novel Chapter Storage**: Zero-dependency browser IndexedDB chapter cache engine (`chapter-cache.ts`) enabling seamless offline reading in both Manga and Novel readers.
- **Catalogue Sort Normalization & Prototype Defense**: Safe sort normalization with null prototype dictionary (`Object.create(null)`), shielding against prototype pollution (`__proto__`, `constructor`, `prototype`) and guiding `TRENDING` to the discovery endpoint.
- **Embed Quarantine & Origin Allowlisting**: Strict allowlisting (`ALLOWED_EMBED_ORIGINS`) and security card quarantine (`ShieldAlert`) for untrusted stream mirrors, with user confirmation before opening external links.

### Fixed
- **SSRF DNS-Level Resolution & Hop Validation**: Asynchronous DNS resolution via `assertSafeUrl` and strict CIDR/IP classification (`isPrivateAddress`) blocking loopback, RFC 1918, CGNAT (`100.64.0.0/10`), cloud metadata (`169.254.169.254`), and IPv6 mapped subnets across all redirect hops in the streaming proxy.
- **In-App Direct OTA Updater Engine**: Resolved "Please check update first" error state by ensuring update readiness before download initiation, verified in-app cryptographic asset fetching, atomic replacement, and eliminated unwanted external browser redirects to GitHub.
- **Subtitle Track Sanitization & Single Authoritative Default**: Filtered invalid and pseudo-protocol tracks (`javascript:`, `data:`), deduplicated tracks by URL, and enforced a single authoritative default track in CinePlayer.
- **Upstream Anime4K WebGPU Fidelity**: Restored exact upstream WebGPU upscaler implementation and clean player settings UI under Video -> 4K upscaler (GPU). Removed all experimental/unprompted custom Vision AI tabs and split sliders.

## [1.0.6] - 2026-11-23

### Added
- **In-App Direct OTA Updater Engine**: Direct GitHub asset downloading with streaming SHA-256 verification and atomic binary staging.
- **Anime4K WebGPU Upscaler**: Consolidated WebGPU shader pipeline for real-time video super-resolution.

## [1.0.5] - 2026-11-23

### Added
- **UI Modernization & Upstream Parity**: Full feature parity with latest upstream Zenkai, including Ascension progression, ranking leaderboards, and bundled local display fonts.
- **OTA Acceptance Workflow**: Dedicated Windows x64 CI acceptance workflow validating NSIS silent upgrade and user data preservation.

### Fixed
- **Updater Concurrency Locks**: Mutex locks preventing duplicate simultaneous update downloads or overlapping installer invocations.
- **Dual-Hash Integrity Gate**: Windows OTA assets verified against both SHA-256 and Base64 SHA-512 digests before execution.
- **E2E Benchmark Display Isolation**: Video benchmark elements rendered invisibly and tests run headlessly under Xvfb to prevent UI overlays.

### Changed
- **GPU Architecture Consolidation**: Vision Studio batch processing removed; real-time WebGPU neural enhancement consolidated in CinePlayer with adaptive degradation.

## [1.0.1] - 2026-11-18

### Fixed
- **Streaming servers connect again in the packaged AppImage**: direct servers (MegaPlay, Vidstream, FlixCloud, ACDN) now send the player identity header on hash routes (`#/watch/...`) used by the desktop shell. The API previously answered `403 Direct stream extraction is private`, so every direct server failed to start.
- **Embed players are sandboxed**: anime embed and multi-audio iframes now use a sandbox that keeps playback, fullscreen and storage working while blocking top-level navigation and pop-up ad redirects.
- **Ad pop-ups no longer open in the system browser**: pop-up windows requested by embed frames are denied; only links clicked in Zenkai's own UI open externally.

## [1.0.2] - 2026-11-18

### Fixed
- **Movies and TV play again**: `vidsrc.su` is now the default movie/TV server and was verified playing (`readyState: 4`, active playback) for both a movie and a TV episode in the packaged build.
- **Dead movie servers removed from the picker**: CinemaOS, Videasy, VidUp, VidCore, VidSrc.ru, VidLove and 1Embed no longer respond (connection aborted, TLS failure, upstream 500, parked domain, DNS gone). They are hidden instead of showing a black player.
- **Movie embeds are no longer sandboxed**: the main movie player refused to start inside a sandboxed frame (`Restricted Embed Detected` / `Please Disable Sandbox`). Pop-ups and external navigation are still blocked in the Electron main process, so ad redirects stay contained.

## [1.0.3] - 2026-11-18

### Fixed
- **Update checks always see the newest release**: the GitHub releases API is ordered by creation time, so a late-published older hotfix could shadow a newer version and the app reported "up to date" while an update existed. The checker now selects the highest semantic version.
- **Rate limits no longer read as "up to date"**: when the releases list is rate-limited or fails, the check falls back to `/releases/latest`; if both fail the UI reports the real GitHub status instead of claiming the app is current.

### Changed
- **One release path**: pushing a `v*` tag no longer starts a duplicate release build, so a published release can't be overwritten or cancelled by a concurrent CI run. `release.yml` is now `workflow_dispatch` only (manual fallback), and `docs/releases/RELEASE_PROCESS.md` documents the single local-build + `gh release create` flow.

## [1.0.4] - 2026-11-18

### Added
- **Version is visible in About**: the About & Legal panel now shows the installed Zenkai Desktop version, read from the packaged application, with a link to the release notes.

### Fixed
- **One authoritative version source**: stale `0.0.1` fallbacks in updater diagnostics, the startup log, the extension compatibility floor and the Settings header are gone. Settings no longer flashes `v0.0.1` while the real version loads.
- **Release versions can no longer drift from the tag**: the release workflow no longer rewrites `package.json`; it refuses to build unless the pushed tag matches the committed version exactly.

### Changed
- **Tag-driven release pipeline**: pushing an approved `v*` tag builds Linux (AppImage, deb, rpm) and Windows (NSIS setup, portable zip) on their native runners, verifies every artifact, and publishes one GitHub Release. Re-running the workflow never overwrites a published release.
- **Duplicate release workflows removed**: `release-linux.yml`, `release-windows.yml` and `release-verify.yml` repeated jobs already inlined in `release.yml`, so they are gone.

### Added
- **Production Distribution Packages (Linux & Windows)**:
  - Linux: Fully self-contained AppImage (`dist/linux/Zenkai-Desktop-0.0.1-x86_64.AppImage`) with high-resolution desktop integration, MIME associations, and automatic updater integration.
  - Windows: Fully featured NSIS installer (`dist/windows/Zenkai-Desktop-Setup-0.0.1-x64.exe`) with dual-mode per-user/all-users support, custom installation directory picker, Start Menu & Desktop shortcuts, and dedicated clean uninstaller (`Uninstall Zenkai.exe`).
  - Cryptographic SHA-256 release manifest (`dist/SHA256SUMS.txt`).
- **Comprehensive Release Documentation Suite (`docs/releases/`)**:
  - `PACKAGING_BASELINE_AUDIT.md`: Complete dependency classification, toolchain baseline, and platform profiles.
  - `PRODUCTION_DATA_INTEGRITY_AUDIT.md`: Verification of zero mock data in production bundles and real external service connectivity.
  - `PACKAGING_ARCHITECTURE.md`: Hardened ASAR layout, native ONNX Runtime unpack mechanics, and security controls.
  - `INSTALLATION_GUIDE.md`: Linux and Windows installation steps, system requirements, and troubleshooting.
  - `UNINSTALL_AND_DATA_PRESERVATION.md`: Non-destructive user data policy (preserves downloads, watch progress, and models; cleans binaries).
  - `BUILDING.md`: Step-by-step developer build and packaging instructions.
  - `RELEASE_CHECKLIST.md`: Release verification matrix confirming all Quality Gates (A through F) passed.
- **Zenkai Vision AI Enhancement Engine**:
  - Hardware-Aware Multi-Vendor Detection: Enumerates NVIDIA CUDA, AMD ROCm/DirectML, Intel oneAPI/DirectML, and CPU fallback without simulated metrics.
  - Live AI Playback Upscaler: Real-time WebGPU shader enhancement in `CinePlayer.tsx` with dynamic split-screen comparison slider (`before/after`) and 60 FPS frame drop watchdog.
  - Offline AI Video Enhancement Pipeline: Tiled ONNX Runtime inference engine supporting up to 8K upscale with automatic out-of-memory prevention.
  - Vision Studio UI (`/vision`): Offline job submission queue, model selector, progress telemetry, and output video player.
- **Desktop Product Stabilization & Feature Integration**:
  - Dedicated Downloads Center (`/downloads`): Complete offline library management view with file size metrics, playback launcher, and active download progress.
  - Desktop Auto-Pause IPC: Expands video selectors to CinePlayer elements; automatically pauses active video playback when window is minimized or hidden.
  - Discord Rich Presence: Live presence broadcasting show title, episode number, elapsed playback timestamp, and artwork to Discord.
  - Deep-Link Authentication: Seamless OAuth token capture via `zenkai://auth/callback` routing directly into `AuthContext`.
  - Notification Click Routing: Clicking OS download notifications navigates directly to the downloads management view.
  - 60 FPS Compositor Optimizations: Applied GPU hardware acceleration hints (`transform: translateZ(0)`, `backface-visibility: hidden`) and CSS paint containment to eliminate scroll jitter.

### Added
- **Official Trademark Logo Integration**: Embedded authentic Zenkai 512x512 trademark logo and OpenMoji character assets into the application bundle (`src/renderer/src/assets/logo.ts`, `DesktopSidebar`, `Logo`, `LogoFill`, `ExtensionPage`), eliminating missing asset errors and blank placeholder boxes on `file://` desktop runtimes.
- **Native OS Packaging Brand Assets**: Replaced placeholder blue squares in `scripts/gen-icons.mjs` and `scripts/gen-tray-icon.mjs` with genuine multi-resolution asset pipelines producing authentic `resources/icon.png`, `resources/icons/*`, `resources/icon.ico`, `resources/icon.icns`, and `resources/tray.png`.
- **Production README Documentation Overhaul**: Rebuilt `README.md` with official trademark branding header, application architecture diagrams, real application showcase screenshots, and verified setup instructions.
- **Scraped Home & Catalog Fallback Dataset**: Bundled authentic pre-scraped home and catalog dataset (`src/renderer/src/data/fallback-home.json` and `public/home-data.json`) via `scripts/scrape-zenkai-home.mjs`, ensuring discovery shelves and hero carousels remain populated during upstream API rate limits or network outages.
- **Outbound API Header Normalization**: Added `onBeforeSendHeaders` interceptor in `src/main/security.ts` to attach genuine web origin and user-agent headers to AniList, Kitsu, Jikan, and TMDB queries from the desktop runtime.
- **Desktop Shield Exemption**: Updated `src/renderer/src/lib/shield.ts` to recognize the native desktop runtime (`window.zenkai` / `file://`), preventing false-positive headless bot locks and 403 "Automated Access Denied" errors in desktop automation and testing.
- **Authentic Application Showcase Captures**: Captured high-resolution screenshots (`docs/screenshots/`) directly from the populated desktop application displaying real anime titles, hero carousel, catalog shelves, manga, and movies.
- **Desktop & Updates Settings Hub**: Integrated desktop-specific configuration panel inside `ProfilePage.tsx` with release channel switching (`stable` vs `beta`), manual update checks, and download storage folder opener.
- **Playback Health Center**: Real-time diagnostic latency probes to AniList GraphQL API, GitHub Releases, and Cloud CDN.

---

## [0.0.2] - 2026-11-15

### Major Milestone — Authentic React 19 Engine Integration, Dual-Track Updates & Playback Protection

### Added
* **Authentic React 19 WebApp Integration**:
  * Direct integration of the authentic production frontend from `nyyrox2/Zenkai` into the standalone Electron client.
  * Over 36 complete pages and 113 UI components including `DesktopSidebar`, `MobileDock`, and `DiscoverHero`.
  * **CinePlayer Playback Engine**: Multi-server streaming (MegaPlay, Vidstream, FlixCloud, AnimeSalt, ACDN) with instant failover.
  * **WebGPU Neural Upscaler**: Hardware-accelerated Anime4K GLSL/WGSL shader pipeline running locally on the desktop GPU.
  * **Advanced Subtitle Engine**: OctoSub / JSSubtitles WebGL parser supporting ASS/SSA styled karaoke, positioning, and font styling, alongside SRT/VTT.
  * **Multi-Track Audio**: Native sub and dub stream switching directly in the player.
  * **Manga & Novel Readers**: Continuous vertical webtoon scroll, single/double page reading, chapter caching, and EPUB/text reading progress synchronization.
  * **Movies & TV Series**: TMDB catalog integration with season/episode browsing.
* **Dual-Track Update Management Engine**:
  * **Track A (Over-The-Air Frontend Updates)**: Independent renderer updates without requiring full desktop reinstalls, verified via SHA-256 integrity checks.
  * **5-Second Canary Health Check & Rollback**: OTA updates are monitored for 5 seconds after window creation; any crash or fatal load failure triggers an automatic rollback to the known-good previous build or the bundled offline fallback.
  * **Track B (Native Runtime Updates)**: Differential update delivery via `electron-updater` (Windows NSIS / Linux AppImage) and direct one-click downloads for Linux native packages (`.deb` / `.rpm`) into the user's `Downloads` folder.
  * **Active Playback Guard**: Zero-interruption invariant; suppresses intrusive popups, background bandwidth consumption, and application restarts while video playback is active.
* **Anti-Cross-Title Deterministic Identity Resolution**:
  * Canonical AniList ID mapping (`public/anime-mapping.json` & `server/mapping.js`) preventing cross-title stream pollution across disparate upstream provider scrapers.
  * Title integrity validation in stream resolver discarding corrupted or mismatched episode streams.

### Fixed
* Fixed cross-title playback mix-ups where disparate provider IDs returned wrong show streams.
* Resolved Electron singleton lock collisions during headless testing.
* Fixed WebGPU types and TypeScript ambient declarations for Vite production builds.

---

## [0.0.1] - 2026-11-15

### Initial Release — Standalone Architecture, Secure HLS Engine & Multi-Platform Packaging

This is the inaugural release of **Zenkai Desktop**, transitioning from a web-wrapper concept into a complete, high-performance, standalone desktop client for anime streaming, offline downloading, and watch tracking.

### Added
* **Standalone Desktop Interface**:
  * AniList GraphQL live discovery engine with real-time trending titles, season populars, and genre filters.
  * Resilient offline catalog fallback ensuring the interface is navigable even with zero internet connectivity.
  * Custom claymorphic & obsidian dark theme optimized for desktop viewports.
* **Integrated Streaming Player**:
  * Hardware-accelerated `hls.js` video playback engine with adaptive bitrate streaming.
  * Multi-server resolution supporting primary and fallback stream providers.
  * Picture-in-Picture (PiP) mode and fullscreen support.
  * Audio track selection (Sub / Dub switching) and integrated subtitle overlay.
* **Native HLS & MPEG-TS Download Pipeline**:
  * Multi-connection concurrent segment downloading (up to 6 parallel connections per download job).
  * Safe **in-memory AES-128 decryption** — decryption keys and initialization vectors are processed strictly in RAM and never written to persistent disk.
  * Automated WebVTT/ASS subtitle downloading with instant transcoding into standard `.srt` format saved beside media files.
  * Persistent download queue with atomic index management, pause/resume, cancellation, and corrupt segment recovery.
* **Offline Media Library**:
  * Local media player capable of loading and playing stored `.ts` video files directly with accompanying `.srt` subtitles.
  * Disk usage monitoring and one-click file removal from the local library.
* **Native Desktop Integrations**:
  * Real-time **Discord Rich Presence (RPC)** reporting the current anime title, episode number, and live elapsed playback time.
  * System tray integration with quick actions (Show/Hide, Pause/Resume, Quit).
  * Native OS desktop notifications for download completion and playback alerts via `libnotify` (Linux) and Windows Action Center.
  * Configurable auto-pause functionality triggered on window minimize, focus loss, screen lock, or system suspend.
  * Single-instance application lock with `zenkai://` deep linking protocol handler.
* **Cloud Web Portal Toggle**:
  * Dual-mode architecture supporting both local standalone operation and cloud portal web view (`https://example.com/`).
  * Keyboard shortcuts (`Ctrl+Shift+D` for Standalone Desktop UI, `Ctrl+Shift+W` for Web Portal).

### Security
* **Strict Navigation Lockdown**: All external HTTP/HTTPS hyperlinks are intercepted and forced to open safely in the user's default system browser.
* **Hardened Content Security Policy (CSP)**: Disallows `unsafe-eval` and unauthorized script injections.
* **Context Isolation & Zero Leakage**: The renderer process is strictly sandboxed with `nodeIntegration: false` and `contextIsolation: true`. Zero Electron or Node.js internal APIs are exposed to the DOM.
* **Zod-Validated IPC Boundary**: All Inter-Process Communication channels enforce strict runtime type and schema validation via Zod schemas.

### Packaging & Release
* **Windows Distributions (x64)**:
  * `Zenkai-Desktop-v0.0.1-Windows-x64-Setup.exe`: Full NSIS installer with start menu shortcut, desktop icon, and clean uninstaller.
  * `Zenkai-Desktop-v0.0.1-Windows-x64-Portable.zip`: Zero-install portable archive with standalone `Zenkai.exe`.
* **Linux Distributions (x64)**:
  * `Zenkai-Desktop-v0.0.1-Linux-x64.AppImage`: Self-contained portable executable with integrated desktop metadata.
  * `Zenkai-Desktop-v0.0.1-Linux-x64.deb`: Debian / Ubuntu native package registering `/usr/share/applications/zenkai.desktop` and hicolor icons.
  * `Zenkai-Desktop-v0.0.1-Linux-x64.rpm`: Red Hat / Fedora / openSUSE native package.
* **Automated CI/CD Release Pipeline**:
  * GitHub Actions matrix workflow generating Windows, Linux, and macOS builds independently.
  * Automated `SHA256SUMS.txt` cryptographic checksum verification for every release asset.

---

