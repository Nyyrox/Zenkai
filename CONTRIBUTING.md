# Contributing to Zenkai

Thank you for your interest in contributing to **Zenkai**! We welcome bug fixes, performance improvements, UI/UX refinements, translations, and new features from developers worldwide.

## Project Governance & Ownership

- **Project Owner & Release Authority:** `@mahfoozzzzz` / `@Nyyrox`
- All pull requests require maintainer review and approval before merging into `main`.
- Official signed APKs and releases are built and published exclusively by the project owner.

---

## Getting Started

1. **Fork** the repository on GitHub.
2. **Clone** your fork locally:
   ```bash
   git clone https://github.com/<your-username>/Zenkaii.git
   cd Zenkaii
   ```
3. **Create a feature branch** from `main`:
   ```bash
   git checkout -b fix/my-bug-fix
   ```
4. **Configure local environment (optional):**
   - Copy `.env.example` to `.env` if needed for local scripts.
   - Never commit `.env`, `local.properties`, `keystore.properties`, or any `.jks`/`.keystore` files.

---

## Building & Testing Locally

### Requirements
- **JDK 17** (Temurin or equivalent)
- **Android SDK** (`compileSdk 37` / `targetSdk 36`, `minSdk 26`)
- **Gradle 8.13** (via `./gradlew`)

### Commands
- **Build Debug APK (Mobile):**
  ```bash
  ./gradlew :app:assembleDebug
  ```
- **Run Unit Tests:**
  ```bash
  ./gradlew :app:testDebugUnitTest
  ```
- **Build Zenkai TV Debug APK (if modifying `zenkai-2.0`):**
  ```bash
  cd zenkai-2.0 && ./gradlew :app:assembleDebug
  ```

> **Note:** Community builds automatically fall back to the debug signing config. Do not modify `applicationId`, package names (`com.nyyrox.aniverse` / `com.zenkai.v2`), or release signing configurations in PRs.

---

## Pull Request Guidelines

- Keep PRs focused and scoped to one feature or fix.
- Follow Kotlin official code style (`kotlin.code.style=official`).
- Ensure `./gradlew :app:assembleDebug` and `:app:testDebugUnitTest` pass before submitting.
- Include screenshots or short screen recordings for UI changes (phone, tablet, or Android TV).
- Do not include hardcoded API keys, tokens, credentials, or `.apk`/`.zip` binaries.

---

## Contributor Recognition

Accepted contributions are recognized in [CONTRIBUTORS.md](CONTRIBUTORS.md) and [`contributors.json`](contributors.json), which powers in-app contributor credits. Recognition is purely for attribution and does not grant repository write permissions or release access.

---

## Branding & Forks

You are free to fork and distribute Zenkai under the terms of the [GNU GPL v3.0](LICENSE), provided you:
- Retain copyright and license notices.
- Do **not** represent unofficial or modified builds as official Zenkai releases.
- Do **not** use official Zenkai signing keys, release tags, or official domain/distribution channels for third-party builds.
