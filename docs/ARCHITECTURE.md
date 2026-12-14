# Architecture

| Module | Purpose |
| --- | --- |
| `:app` | UI (Jetpack Compose), navigation, player, profiles, settings, updater |
| `:core` | Models, repositories, TMDB bridge, plugin runtime (QuickJS), sync clients |
| `core/libs/*.aar` | Closed-source torrent engine (binary, cannot be audited) |

Package / applicationId: `com.rulvix`. Some internal class names still start with `Euthopiar` (legacy, intentionally not renamed).

## Key places

| Concern | Location |
| --- | --- |
| Launch animation | `app/.../ui/splash/AppIgnitionSequence.kt`, `AppLaunchCoordinator.kt` |
| Profile picker (cold start) | `app/.../ui/profile/ProfilePickerOverlay.kt` |
| Home header / chips | `ui/components/TopHeaderBar.kt`, `ui/home/HomeCategoryChips.kt` |
| Bottom navigation | `ui/navigation/FloatingNavbar.kt` |
| Release lock (unreleased titles) | `core/.../model/ReleaseLock.kt` (used by details, hero, nav host) |
| Updater | `data/update/AppUpdateManager.kt` |
| Plugin auto-sync | `EuthopiarApp.kt` (`maybeAutoSyncPlugins`) |
| Haptics (disabled globally) | `ui/theme/Theme.kt` (`NoHapticFeedback`) |
| Player extras flag | `ui/player/PlayerControls.kt` (`ShowPlayerExtras`) |

## Performance rules (target: 3 GB RAM devices)

* No blur or heavy shaders on scrolling screens; flat colours for chips and overlays.
* No haptic feedback anywhere.
* Prefer `graphicsLayer` animations; avoid per-frame state reads in composition.
* Keep image crossfades short.

## Music engine

`music/` holds the `common`, `domain`, `ktorExt`, `kotlinYtmusicScraper` and `lyricsService` modules copied from
[SimpMusic](https://github.com/maxrave-dev/SimpMusic) (GPL-3.0), built for Android only. They contact YouTube Music,
lyrics providers, and (for stream signature decoding) `api.pipepipe.dev` and player tables on `raw.githubusercontent.com`.
