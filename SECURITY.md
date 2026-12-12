# Security policy

## Reporting a vulnerability

Please open a private security advisory on GitHub (*Security → Report a vulnerability*) instead of a public issue.

## Security model

* No analytics, advertising ID, location or phone-state permissions.
* Update checks only contact this repository's GitHub Releases.
* Plugins are third-party JavaScript executed in QuickJS. Install plugins only from sources you trust; a plugin repository can change its content at any time.
* The bundled torrent engine is a closed binary and exposes your IP address to peers.

## Publishing this repository

* **Never commit** keystores (`*.jks`), passwords or `local.properties`. Use GitHub Secrets.
* The `TMDB_API_KEY` is compiled into the APK and can be extracted by anyone who downloads it. Use a dedicated free key, and rotate it if abused.
* Keep the keystore backed up. Losing it means users must uninstall before they can update.
* Releases are only published when signing secrets exist, so an unsigned or debug-signed build is never offered to the updater.
