# Zenkai

**Zenkai** is an open-source, Jetpack Compose Android & Android TV media platform for anime, movies, series, manga, and live features.

---

## Features

- **Mobile, Tablet & Android TV:** Adaptive Jetpack Compose UI with dedicated D-pad navigation for Android TV (`zenkai-2.0`).
- **Anime, Movies & Series:** Rich discovery powered by AniList and TMDB metadata, episode tracking, AniList sync, and Watchlist/Library management.
- **CinePlayer:** Custom Media3/ExoPlayer experience with multi-server probing, quality/audio switching, subtitle styling & positioning, gesture controls, and auto-next episode.
- **Local Security:** Android Keystore-backed AES-256-GCM encryption for sensitive local data, tokens, and preferences.

---

## Project Structure

- `app/` — Main Zenkai Android application (`com.nyyrox.aniverse`).
- `zenkai-2.0/` — Dedicated Android TV & cross-form-factor Compose client (`com.zenkai.v2`).
- `capacitor-android/` — Hybrid container module.
- `contributors.json` / `CONTRIBUTORS.md` — Structured contributor recognition data.

---

## Building from Source

### Prerequisites
- JDK 17
- Android SDK (`compileSdk 37`, `targetSdk 36`, `minSdk 26`)
- Gradle 8.13 (included via `./gradlew`)

### Debug Build & Tests
```bash
# Main Android app
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest

# Zenkai TV (zenkai-2.0)
cd zenkai-2.0
./gradlew :app:assembleDebug
```

> Release signing credentials are **not** included in the repository. Local and PR builds fall back to debug signing automatically.

---

## Contributing

We welcome community contributions! Please read:
- [Contributing Guide](CONTRIBUTING.md)
- [Code of Conduct](CODE_OF_CONDUCT.md)
- [Security Policy](SECURITY.md)

---

## Branding & Official Releases

Official **Zenkai** releases are built, signed, and published exclusively by the project owner (`@mahfoozzzzz` / `@Nyyrox`) via official GitHub Releases.

Community developers may fork and distribute modified builds under the [GNU GPL v3.0](LICENSE) license, provided unofficial builds are clearly distinguished and do not misrepresent themselves as official Zenkai releases or use official Zenkai signing keys, branding channels, or domains.

---

## License

Zenkai is licensed under the [GNU General Public License v3.0](LICENSE).
