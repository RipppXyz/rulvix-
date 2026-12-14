# CLAUDE.md

Guidance for AI coding assistants working on Rulvix-.

## Project

Android media app (Kotlin, Jetpack Compose, Media3 ExoPlayer, Room, DataStore). Modules: `:app`, `:core`.
Package/applicationId: `com.rulvix`. Display name: **Rulvix-**. Header wordmark intentionally stays "REU".
Legacy class names such as `EuthopiarApp` are intentionally kept; do not mass-rename them.

## Working agreements

- The maintainer is called Arip and prefers short, direct, casual Indonesian in chat; repository content (docs, comments, commit messages) is **English**.
- Prefer free services and check that they are still free before suggesting a provider.
- Do not claim code works unless it was compiled. The sandbox usually has no Gradle network access, so the only real compile is GitHub Actions. Say plainly what is untested.
- Make small edits and verify statically (balanced braces, `grep` for leftover symbols, valid XML/YAML).
- **Commits: no AI attribution trailers** (no `Co-Authored-By`, no "Generated with ..."). The maintainer asked for this explicitly.
- Never add sensitive permissions, analytics SDKs or new third-party endpoints without approval.
- Never change the plugin source repository (third-party, `OFFICIAL_EUTHOPIAR_REPO_URL`).

## Build and release

- CI: `.github/workflows/build-apk.yml` (push to `main` or manual). Version = `2.0.<run number>`, `versionCode = 100 + run number`.
- Releases are published only if signing secrets exist; the in-app updater reads `RipppXyz/rulvix-` releases.
- Required secret: `TMDB_API_KEY`. Optional (needed for updates): `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
- When delivering zips, put files at the zip root and compare `git ls-files` against files on disk (`.gitignore` hides png/jpg/html/zip/apk outside whitelisted folders).

## Feature rules

- Unreleased titles are locked (`ReleaseLock`): playable only 2 days after the release date. Enforce in every play path.
- No haptic feedback (global no-op in `Theme.kt`) and no heavy blur: target devices have 3 GB RAM.
- The launch animation must ignore reduce-motion / animator-scale settings so it always plays.
- Plugin auto-sync runs once per app `versionCode`; manual sync stays available.
- The details screen has no "Play on TV" button.

## Known gaps / ideas

- Home hero card, search page and details layout are not pixel-matched to the reference app yet.
- A toggle for plugin auto-sync in Settings.
- Removing unused gift/supporter assets (`app/src/main/assets/profiles`) must be done carefully (`PixelArtCatalog`).

## Entry flow and theme (v29)

- First launch: `ui/auth/AuthFlowHost` -> Welcome (poster wall + "Continue with Google" / "Continue as Guest") -> Sign in / Create account (Google path only) -> existing profile + customize onboarding.
- "Google" = Android account chooser (`AccountManager.newChooseAccountIntent`, Google accounts only). No OAuth, no token, no new SDK. Accounts live only on the phone (`LocalAccountStore`, PBKDF2 hash).
- Guest has no e-mail and no password.
- Profile icons are 24 original square smileys drawn in code (`ui/profile/NetflixAvatars.kt`, ids `nf01..nf24`); old `default1..8` ids map to `nf01..nf08`.
- Theme accent is Netflix red (`Accent`, `GoldAccent` and Material `primary`/`secondary`).
- `CrashReporter` stores the last uncaught crash in `files/last_crash.txt` and shows it once with a Copy button on the next launch.
- The Music tab is back to a plain "Coming soon" screen; all music engine work is on hold.

## Google Sign-In and Sign Out (v30)

- Real Google Sign-In uses Credential Manager (`ui/auth/GoogleSignIn.kt`). It needs the OAuth **Web** client ID in `app/src/main/res/values/google_auth.xml`; if it is empty the app falls back to the phone's account picker.
- Google Cloud also needs an **Android** OAuth client (package `com.rulvix` + SHA-1 of the signing key CI uses).
- Sign Out lives at the bottom of the Profile sheet (`ProfileSheet.kt`); it sets `LocalAccountStore.signedOut`, which makes `AppNavHost` show the Welcome flow again without redoing profile creation.
