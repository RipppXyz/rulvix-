# Versioning and in-app updates

## How a release is produced

1. You push to `main`.
2. `.github/workflows/build-apk.yml` runs with `APP_RUN_NUMBER=<run number>`.
3. Gradle sets `versionName = 2.0.<N>` and `versionCode = 100 + N`.
4. If the signing secrets are configured, the workflow publishes the GitHub Release `v2.0.<N>` with the asset `Rulvix.apk` (fixed name, so the direct-download link never changes).

## How the app finds an update

`AppUpdateManager` calls the GitHub API for `RipppXyz/rulvix-` (`releases/latest`), compares the tag with the installed
`versionName`, and picks the first `.apk` asset. If a newer version exists:

* a red badge appears on the bell icon in the Home header;
* tapping it opens the update dialog with the changelog and a **Download Now** button;
* the APK is downloaded to the app cache and handed to the Android installer (you confirm the installation).

The app needs the `REQUEST_INSTALL_PACKAGES` permission only for this hand-off.

## Plugin synchronisation

Plugins are synchronised automatically once per installed `versionCode` (first launch after install or update). If that
attempt fails (offline), it is retried at a later app start (at least 10 minutes later). Manual sync from
*Settings → Plugins & Scrapers* always works. The plugin source repository is third-party and intentionally unchanged.

## Requirements for updates to install over the old app

* Same package name (`com.rulvix`).
* Same signing key as the installed app (configure the keystore secrets once and never change them).
* Higher `versionCode` (guaranteed by the run number).
