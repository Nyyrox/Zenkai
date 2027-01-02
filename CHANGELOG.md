# Zenkai Changelog

## v1.7.2

### Fixes
- **Request & Egress Reduction**: Added local APK caching for profiles, sync state, notifications, rankings, direct messages, and community chat; replaced 30s polling and redundant writes with delta queries and longer intervals across Android and Web.
- **WatchTogether Heartbeat & Sync**: Changed active room database heartbeat from 3 seconds to 1 minute and fixed WatchTogether audio selection sync across peers.
- **P2P + WebSocket Messaging**: Sent WatchTogether chat, reactions, and sync messages over WebRTC `RTCDataChannel` first with automatic fallback to Supabase WebSocket Broadcast.

### Updates
- **WatchTogether Voice Mic**: Added live WebRTC microphone support and per-peer mute controls in Android WatchTogether rooms.
- **In-Player Live Chat**: Added Live Chat and quick Mic controls inside the player during WatchTogether sessions.
- **Anime Mode**: Added Anime Mode toggle in Profile Preferences to show only Anime, Manga, and Light Novels and hide Movies & TV Series across the app.
- **GitHub Release APK Extractor & Updater**: Added direct GitHub release `.apk` extraction, in-app APK download/install, and browser download fallback.

**Version:** `1.7.2`
**Build:** `172`

---

## v1.1.1

### ✨ What's New
- Improved overall app performance and responsiveness.
- Enhanced anime, manga, and novel browsing experience.
- Improved video player and episode navigation.
- Added smoother media-card animations and screen transitions.
- Improved loading states and skeleton animations.
- Enhanced glassmorphic UI and visual polish.
- Optimized streaming source handling.
- Improved reader experience for manga and novels.

### 🐛 Bug Fixes
- Fixed various video playback issues.
- Fixed episodes occasionally getting stuck while loading.
- Fixed blank content appearing in some sections.
- Fixed navigation issues between media and episode pages.
- Fixed minor manga and novel reader issues.
- Fixed media cards occasionally displaying incorrect states.
- Fixed several UI alignment, spacing, and layout issues.

### 🔧 Performance & Stability
- Reduced unnecessary network requests.
- Improved handling of unavailable or failed sources.
- Improved scrolling performance across large media lists.
- Optimized animations for smoother performance.
- Improved app startup and screen transitions.
- Improved memory and resource handling.
- General stability improvements and minor fixes.

**Version:** `1.1.1`  
**Build:** `111`  
**Release:** Minor update & bug-fix release
