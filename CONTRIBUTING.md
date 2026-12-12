# Contributing

1. Fork the repository and create a branch from `main`.
2. Keep changes small and focused; match the existing Kotlin/Compose style.
3. Do not add analytics SDKs, new sensitive permissions or new network endpoints without discussion.
4. Do not add haptic feedback or heavy blur effects (see `docs/ARCHITECTURE.md`, performance rules).
5. Make sure `./gradlew :app:assembleRelease` succeeds (or that the GitHub Actions run is green) before opening a pull request.
6. Write commit messages in the imperative mood (`Fix crash on empty profile list`).
