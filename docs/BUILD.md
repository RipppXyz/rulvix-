# Build guide

This guide takes you from a fresh GitHub account to an installed, auto-updating APK.

## 1. Requirements

| Item | Value |
| --- | --- |
| JDK | 17 |
| Gradle | 8.10.2 (use the included wrapper) |
| Android Gradle Plugin | 8.7.3 |
| Kotlin | 2.0.21 |
| compileSdk / minSdk | 36 / 26 |
| ABIs | `arm64-v8a`, `armeabi-v7a` |

You do **not** need Android Studio if you build with GitHub Actions.

## 2. Create the repository

1. Create a new repository on GitHub (the app expects `RipppXyz/rulvix-`; if you use another name, change `GITHUB_OWNER` and
   `GITHUB_REPO` in `app/src/main/java/com/rulvix/data/update/AppUpdateManager.kt`).
2. Upload the project files to the `main` branch. In GitHub Codespaces:

   ```bash
   git pull
   unzip -o Rulvix-v4.zip && rm Rulvix-v4.zip
   git add -A
   git commit -m "Update project"
   git push
   ```

## 3. Add secrets

*Settings → Secrets and variables → Actions → New repository secret*

| Secret | Required | Description |
| --- | --- | --- |
| `TMDB_API_KEY` | yes | TMDB **API Key (v3)**, free |
| `KEYSTORE_BASE64` | for releases | Base64 of your signing keystore |
| `KEYSTORE_PASSWORD` | for releases | Keystore password |
| `KEY_ALIAS` | for releases | Key alias |
| `KEY_PASSWORD` | for releases | Key password |

Create a keystore once and keep it safe (if you lose it, users must uninstall to update):

```bash
keytool -genkeypair -keystore my.jks -alias rulvix -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 my.jks      # paste the output into KEYSTORE_BASE64
```

Never commit the `.jks` file (it is git-ignored).

## 4. Build

Every push to `main` triggers **Build APK**. You can also run it manually: *Actions → Build APK → Run workflow*.
The first build takes 15–25 minutes; later ones are faster thanks to Gradle caching.

Versioning is automatic: `versionName = 2.0.<run number>` and `versionCode = 100 + <run number>`.

## 5. Install

* With signing secrets: open *Releases*, download `Rulvix-v2.0.N.apk`.
* Without signing secrets: download the APK from the workflow run's *Artifacts*. It is signed with a throwaway debug key and no Release is created, so you must uninstall before installing the next build.

## 6. Local build (optional)

```bash
echo "TMDB_API_KEY=your_key_here" >> local.properties
./gradlew :app:assembleRelease
# output: app/build/outputs/apk/release/
```

Set `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` in your environment to sign with your own key.

## 7. Troubleshooting

| Symptom | Fix |
| --- | --- |
| R8 warning "error occurred when parsing kotlin metadata" | Harmless |
| Movies/shows do not load | `TMDB_API_KEY` secret is missing or wrong |
| "App not installed" when updating | The new APK is signed with a different key; configure the keystore secrets |
| Release step skipped | The keystore secrets are not set (by design, see above) |
