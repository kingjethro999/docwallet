# Changelog

All notable changes are recorded here. Version numbers bump by `0.0.1` on
every commit (see `AGENTS.md` / `CLAUDE.md`): `0.0.9 -> 0.1.0`,
`0.99.9 -> 1.0.0`. `git log --oneline` is the complete commit-level history.

## [Unreleased]

### Changed

- Rebuilt the entire UI from the ground up following Apple's Human Interface
  Guidelines (HIG) with semantic Light, Dark, and Dark Elevated color palettes,
  a WCAG AA calibrated brand orange accent derived from `icon.jpg`, bundled
  offline Inter typography matching the iOS Dynamic Type scale, SF
  Symbols-style vector icons, inset grouped lists, translucent chrome, modal
  sheets, action sheets, alerts, and Reduce Motion support.
- Rebuilt the adaptive launcher icon and legacy round/square mipmaps
  (`mdpi`–`xxxhdpi`) directly from `icon.jpg` (`#121214` background, `#F7F6F4`
  stacked sheets, `#FF5101` folded corner).
- Replaced deprecated `kotlinOptions.jvmTarget` with modern `compilerOptions`
  DSL and removed the legacy Material `screens.kt`.

### Added

- Gradle wrapper (`gradlew`, `gradlew.bat`, Gradle 8.14.8) for reproducible
  local and CI builds.
- `ktlint-gradle` (`14.2.0`) formatting/linting checks and Android Lint
  enforcement (`abortOnError = true`).
- Optional environment-driven release signing config in `app/build.gradle.kts`.
- Document Info sheet, Edit Details sheet (wired to `DocStore.rename`), action
  sheet, and accessible high-contrast alert dialogs in `ViewerScreen`.
- Light and Dark Mode `@Preview` suite (`DocWalletPreviews.kt`) and WCAG AA
  token contrast tests (`AppleDesignTokensTest.kt`).
- GitHub Actions CI (`.github/workflows/ci.yml`) and APK Release CD
  (`.github/workflows/release.yml`) workflows.
- Every-commit versioning hook (`.githooks/pre-commit`, `scripts/bump_version.py`, `scripts/install-hooks.sh`), syncing `VERSION`, `versionCode`, and `versionName` starting at `0.0.1`.
- Unit tests for version bump rollover rules and Gradle version syncing (`scripts/test_bump_version.py`).
- Repository standards: `.gitignore`, `.editorconfig`, `.gitattributes`, MIT `LICENSE`, `CLAUDE.md`, `AGENTS.md`, `CONTRIBUTING.md`, `CHANGELOG.md`, and `README.md`.
- Android app scaffold (`com.docwallet.app`) using Kotlin, Jetpack Compose, and bundled ML Kit Text Recognition (`16.0.1`).
- Offline-first document vault (`DocStore`) backed by internal storage and an in-memory JSON metadata index.
- On-device natural-language search engine (`SearchEngine`) with stop-word filtering, synonym expansion, Levenshtein fuzzy matching, OCR text matching, loose date hints, and ready-to-show ranking, covered by `SearchEngineTest`.
- Category classifier (`Categories`) for School, Identity, Receipt, and Other documents.
- On-device OCR pipeline (`ocr.kt`) with sampled image decoding, PDF first-page rendering, bundled ML Kit text recognition, and title suggestion.
