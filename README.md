<p align="center">
  <img src="App%20logo/banner.png" alt="Rulvix- Superapp" width="100%">
</p>

<p align="center">
  <a href="https://github.com/RipppXyz/rulvix-/releases/latest/download/Rulvix.apk">
    <img src="App%20logo/download.png" alt="Download APK" width="100%">
  </a>
</p>

<p align="center">
  <a href="https://github.com/RipppXyz/rulvix-/releases/latest"><img src="https://img.shields.io/github/v/release/RipppXyz/rulvix-?style=for-the-badge&label=version&color=E50914" alt="Latest version"></a>
  <a href="https://github.com/RipppXyz/rulvix-/releases"><img src="https://img.shields.io/github/downloads/RipppXyz/rulvix-/total?style=for-the-badge&label=downloads&color=E50914" alt="Total downloads"></a>
  <a href="https://github.com/RipppXyz/rulvix-/actions/workflows/build-apk.yml"><img src="https://img.shields.io/github/actions/workflow/status/RipppXyz/rulvix-/build-apk.yml?style=for-the-badge&label=build" alt="Build status"></a>
  <a href="https://github.com/RipppXyz/rulvix-/stargazers"><img src="https://img.shields.io/github/stars/RipppXyz/rulvix-?style=for-the-badge&color=E50914" alt="Stars"></a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Kotlin-2.0-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin">
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose">
  <img src="https://img.shields.io/badge/Media3-ExoPlayer-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Media3">
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 8.0+">
  <img src="https://img.shields.io/github/languages/top/RipppXyz/rulvix-?style=for-the-badge&label=top%20language" alt="Top language">
  <img src="https://img.shields.io/github/repo-size/RipppXyz/rulvix-?style=for-the-badge&label=repo%20size" alt="Repo size">
</p>

# Rulvix-

Rulvix- is a lightweight, Netflix-inspired media app for Android, built with Kotlin, Jetpack Compose and Media3 ExoPlayer.
It is tuned for low-end phones (3 GB RAM and up): no analytics, no ads, no haptic feedback, minimal animation overhead.

> **Disclaimer.** Rulvix- does not host, upload or distribute any media. Metadata comes from public APIs
> (such as TMDB), and playback sources come from optional third-party plugins that you choose to install.
> You are responsible for how you use the app and for complying with the laws of your country.
> This project is not affiliated with, endorsed by or sponsored by Netflix or any streaming service.

## Download

1. Tap **[Download Now](https://github.com/RipppXyz/rulvix-/releases/latest/download/Rulvix.apk)** (the APK downloads directly) or browse the **[latest release](https://github.com/RipppXyz/rulvix-/releases/latest)**.
2. Open `Rulvix.apk` on your phone.
3. If Android asks, allow *Install unknown apps* for your browser or file manager.

After the first install the app updates itself (see [Updates](#updates)).

## Tech stack

| Area | Technology |
| --- | --- |
| Language | Kotlin 2.0 |
| UI | Jetpack Compose, Material 3 |
| Playback | AndroidX Media3 (ExoPlayer) |
| Storage | Room, DataStore |
| Plugins | JavaScript in a sandboxed QuickJS runtime |
| Build | Gradle 8.10, Android Gradle Plugin 8.7, JDK 17 |
| CI/CD | GitHub Actions (auto build, signed release, in-app update feed) |
| Min / target SDK | 26 (Android 8.0) / 36 |

## Features

- Netflix-style UI: floating bottom navigation, category chips, "Choose your profile" screen, profile switching.
- Cinematic launch animation that is smooth and light on RAM.
- Multiple local profiles with optional PIN lock.
- Title details, episodes, collections, downloads and a library.
- Unreleased titles are **locked**: playback unlocks 2 days after the release date.
- In-app updates with a **Download Now** button.
- Plugin system: playback sources are JavaScript plugins that run in a sandboxed QuickJS runtime.
- Privacy-minded defaults: no advertising ID, no location, no phone-state permission, backups disabled.

## Updates

Rulvix- checks this repository's GitHub Releases (and only this repository). When a newer version exists
a badge appears on the bell icon in the Home header. Tap it, then tap **Download Now** to download and install the update.
Details: [docs/AUTO_UPDATE.md](docs/AUTO_UPDATE.md).

Plugins are synchronised automatically **once per app version** (first launch after an install or update).
You can still sync at any time manually from *Settings → Plugins & Scrapers*.

## Build it yourself

The short version (full walkthrough in [docs/BUILD.md](docs/BUILD.md)):

1. Fork or push this repository to your own GitHub account (private is recommended, see [SECURITY.md](SECURITY.md)).
2. Add the repository secret `TMDB_API_KEY` (free key from <https://www.themoviedb.org/settings/api>).
3. Optional but required for in-app updates: add the four signing secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`).
4. Push to `main`. GitHub Actions builds the APK, bumps the version automatically and publishes a Release.

## Documentation

| Document | Purpose |
| --- | --- |
| [docs/BUILD.md](docs/BUILD.md) | Step-by-step build and release guide |
| [docs/AUTO_UPDATE.md](docs/AUTO_UPDATE.md) | How versioning and in-app updates work |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Code layout and key design decisions |
| [CONTRIBUTING.md](CONTRIBUTING.md) | How to contribute |
| [SECURITY.md](SECURITY.md) | Security model and responsible disclosure |
| [CLAUDE.md](CLAUDE.md) | Guide for AI coding assistants working on this repo |

## Third-party services

The app talks to: TMDB, Cinemeta, AniList, Jikan, OpenSubtitles, SubDL, AniSkip, ani.zip, Cloudflare/Google DNS-over-HTTPS,
and the plugin repository you configure. A closed-source torrent engine (`core/libs/*.aar`) is bundled; it opens peer-to-peer
connections, so your IP address is visible to peers when you use torrent-based sources.

## Credits

Rulvix- stands on the work of many people and projects. Thank you to all of them.

| Project | Author | Used for |
|---------|--------|----------|
| Euthopiar | Euthopiar authors | The original app Rulvix- is built from |
| [Plugins repository](https://github.com/TheARCreactorGUY/Plugins) | TheARCreactorGUY | Plugin source the app syncs from |
| [SimpMusic](https://github.com/maxrave-dev/SimpMusic) | maxrave-dev | The music engine and music UI (GPL-3.0) |
| [InnerTune](https://github.com/z-huang/InnerTune) | Zion Huang | YouTube Music client work used by SimpMusic |
| [SmartTube](https://github.com/yuliskov/SmartTube) | Yuriy L | YouTube client work used by SimpMusic |
| [Metrolist](https://github.com/MetrolistGroup) | MetrolistGroup | Listen-together protocol used by SimpMusic |
| Nuvio engine | Nuvio contributors | Closed-source torrent engine bundled as an AAR |
| [TMDB](https://www.themoviedb.org) | TMDB | Movie and series metadata (this product uses the TMDB API but is not endorsed or certified by TMDB) |
| Cinemeta, AniList, Jikan, OpenSubtitles, SubDL, AniSkip, ani.zip | their respective teams | Metadata, subtitles and skip times |
| Jetpack Compose, Media3, Room, Coil, Haze, OkHttp | Google, JetBrains and open-source contributors | App framework and libraries |

Rulvix- is an independent, non-commercial personal project and is not affiliated with Netflix, Spotify, YouTube or any of the services above.

## License

Rulvix- includes code from SimpMusic, which is licensed under the **GNU General Public License v3.0**. As a result, Rulvix- is
distributed under the same license (see [LICENSE](LICENSE)). You may use, study, modify and share it, as long as derivative
works stay open source under GPL-3.0 and keep the credits above.
