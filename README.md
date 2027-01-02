<div align="center">

<img src=".github/assets/zenkai-logo.png" alt="Zenkai Logo" width="84" height="84" />

# Zenkai

**Open-source Jetpack Compose media client for Android & Android TV**

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-18181b.svg?style=flat-square)](LICENSE)
[![Platform: Android & Android TV](https://img.shields.io/badge/Platform-Android%20%7C%20Android%20TV-18181b.svg?style=flat-square)](#project-structure)
[![PR CI](https://img.shields.io/badge/CI-PR%20Checks-18181b.svg?style=flat-square)](.github/workflows/pr-ci.yml)

[Releases](https://github.com/Nyyrox/Zenkai/releases) · [Sources & API Docs](https://zenkai-api.zenkai-docs-web.workers.dev) · [Contributing](CONTRIBUTING.md) · [Security](SECURITY.md)

</div>

---

## Overview

**Zenkai** is a modern, monochrome-first **Jetpack Compose** application built for **Android phones, tablets, and Android TV**.

To keep the open-source codebase clean, safe, and easy to contribute to, `Nyyrox/Zenkai` ships **only** the core application, player, metadata integration, local security, and dynamic extension loader. External media sources and extractors are loaded separately through `ZenkaiPluginManager` / `ServerExtensionManager`.

---

## Key Features

| Area | Highlights |
|---|---|
| **Mobile & Tablet (`app`)** | Adaptive Material 3 Compose UI, Home hero banners, Browse & Search, AniList + TMDB metadata, Watchlist & Library |
| **Android TV (`zenkai-2.0`)** | Dedicated D-pad TV shell, focus-aware player controls, progressive subtitle placement, and in-app GitHub APK updater |
| **CinePlayer** | Media3 + NextLib FFmpeg audio/video decoding, quality & audio switching, customizable subtitle styling, gesture controls, and Range streaming |
| **Security & Privacy** | Android Keystore-backed `AES-256-GCM` encryption for sensitive local preferences, tokens, and session state |
| **Extensible Sources** | Load external JS / Stremio / CloudStream-compatible extension repositories without bundling scrapers into the core repo |

---

## Project Structure

```text
Zenkai/
├── app/                     # Main Zenkai Android app (com.nyyrox.aniverse)
├── zenkai-2.0/              # Dedicated Android TV & cross-form-factor client (com.zenkai.v2)
├── capacitor-android/       # Hybrid container module
├── .github/
│   ├── workflows/pr-ci.yml  # Read-only PR checks for zenkai-app & zenkai-tv
│   ├── workflows/android.yml# Maintainer-only signed release workflow
│   └── CODEOWNERS           # Maintainer approval rules
├── contributors.json        # Structured contributor attribution for in-app credits
└── LICENSE                  # GNU GPL v3.0
```

---

## Architecture

```mermaid
flowchart LR
    A[Zenkai App / TV] --> B[AniList & TMDB Metadata]
    A --> C[ZenkaiPluginManager]
    C --> D[External Extension Repo / Mirror]
    A --> E[CinePlayer · Media3 + NextLib]
```

---

## Building from Source

### Prerequisites
- **JDK 17** (Temurin or equivalent)
- **Android SDK** (`compileSdk 37`, `targetSdk 36`, `minSdk 26`)
- **Gradle 8.13** (via `./gradlew`)

### Commands

```bash
# Clone the repository
git clone https://github.com/Nyyrox/Zenkai.git
cd Zenkai

# Build & test zenkai-app (Mobile / Tablet)
./gradlew :app:assembleDebug :app:testDebugUnitTest

# Build zenkai-tv (Android TV)
cd zenkai-2.0
./gradlew :app:assembleDebug
```

> **Signing note:** Official release keystores and `.env` secrets are never stored in this repository. Community and PR builds automatically fall back to debug signing.

---

## Contributing & Governance

Contributions of bug fixes, performance improvements, UI/UX refinements, and translations are welcome!

- Read [CONTRIBUTING.md](CONTRIBUTING.md) and [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) before opening a PR.
- Pull requests are validated automatically by [`.github/workflows/pr-ci.yml`](.github/workflows/pr-ci.yml) (`contents: read`, no secrets).
- Accepted contributors are credited in [CONTRIBUTORS.md](CONTRIBUTORS.md) and [`contributors.json`](contributors.json).
- Report security issues privately via [SECURITY.md](SECURITY.md).

---

## Branding & Official Releases

Official signed **Zenkai** and **Zenkai TV** APKs are built and published exclusively by the project owner (`@mahfoozzzzz` / `@Nyyrox`) on [GitHub Releases](https://github.com/Nyyrox/Zenkai/releases).

Community forks are permitted under the [GNU General Public License v3.0](LICENSE), provided unofficial builds are clearly labeled and do not use official Zenkai signing keys, release tags, or domains.

---

## License

Licensed under the [GNU General Public License v3.0](LICENSE).
