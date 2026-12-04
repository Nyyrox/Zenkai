# Zenkai Changelog

## Windows Desktop · v1.1.1-windows

### ✨ What's New (Windows)
- **Windows Release Sync & Auto App Extractor**: Replaces legacy static notes with live Windows version tracking (`v*-windows` / `win-v*` releases from `Nyyrox/Zenkai`), SHA-256 verified downloads, in-app auto-extraction/relaunch, direct `.exe` download, web download links, and multi-version changelog viewer.
- **Direct Windows & APK Downloads**: Windows `.exe` builds and Android APKs are both surfaced directly on `/app` and in the Windows release hub.
- **CS3 Provider & Playback Fixes**: Repaired `AllMovieLandProvider`, `AnimeDubHindi`, `OnePace AD` (`AnimeDekhoProvider`), `AniKoto`, `Anikage`, `AniPm`, and `AnimeSalt` with dedicated full-bleed player routing and healthy AAC/HLS stream selection.

### 🙏 Credits
- Core Electron desktop shell, updater framework, and foundational engineering credited to **[johan-droid/Zenkai-Desktop-](https://github.com/johan-droid/Zenkai-Desktop-)**.

---

## v1.6.9

### ✨ What's New
- **Movies & TV Series Integration**: Full catalog browsing powered by TMDB Cloudflare Gateway with Direct HD MovieBox playback.
- **Harmonized OTT Experience**: Rebuilt Anime home screen to seamlessly match the Movies, Manga, and Novel layouts.
- **Direct Messaging & Inbox**: Added private 1-on-1 messaging with instant profile caching and a dedicated Messages Inbox accessible directly from your profile.
- **Ascension & Gamification**: Complete quest system with unified level calculation across watched anime hours, read manga chapters, and novel pages.
- **Monochrome Community Chat**: Clean, modern monochrome bubble redesign with optimistic instant sending and auto-scroll to latest.
- **Multi-Source Manga & Novel Readers**: Multi-provider support for WeebCentral, Demonic Scans, Comick, MangaDex, Lnori, NovelFull, and NovelFire.
- **Dub & Sub Audio Engine**: Automatic audio track detection in CinePlayer with instant switching between Sub and Dub tracks.
- **Resilient Background Downloads**: Multi-threaded download service with persistent notification status and storage management.

### 🐛 Bug Fixes
- Fixed profile UUID flicker on direct message opens by caching user profile data.
- Fixed community scrolling jitter and opening scroll position to focus the latest messages.
- Fixed rectangle background cuts on rounded borders across message bubbles and composer inputs.
- Fixed audio track selection and sync on multi-audio HLS streams.
- Fixed watchlist deletion and sync issues across sessions.

---

## v1.6.5

### ✨ Highlights
- Added 4K streaming links and multi-tier TMDB fallbacks.
- Single-audio episode downloads with file size optimization.
- Improved FlixCloud audio streams and server resolution speed.

---

## v1.5.3

### ✨ Highlights
- Fixed notification display and interaction handling.
- Improved automatic pause on app close and Picture-in-Picture mode.
- Fixed Discord Rich Presence integration.
- Improved download list visibility and scrolling.
