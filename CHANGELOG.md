# Changelog

All notable changes are recorded here. Version numbers bump by `0.0.1` on
every commit (see `AGENTS.md` / `CLAUDE.md`): `0.0.9 -> 0.1.0`,
`0.99.9 -> 1.0.0`. `git log --oneline` is the complete commit-level history.

## [Unreleased]

### Added

- Every-commit versioning hook (`.githooks/pre-commit`, `scripts/bump_version.py`, `scripts/install-hooks.sh`), syncing `VERSION`, `versionCode`, and `versionName` starting at `0.0.1`.
- Unit tests for version bump rollover rules and Gradle version syncing (`scripts/test_bump_version.py`).
- Repository standards: `.gitignore`, `.editorconfig`, `.gitattributes`, MIT `LICENSE`, `CLAUDE.md`, `AGENTS.md`, `CONTRIBUTING.md`, `CHANGELOG.md`, and `README.md`.
- Android app scaffold (`com.docwallet.app`) using Kotlin, Jetpack Compose, Material 3, and bundled ML Kit Text Recognition (`16.0.1`).
- Offline-first document vault (`DocStore`) backed by internal storage and an in-memory JSON metadata index.
- On-device natural-language search engine (`SearchEngine`) with stop-word filtering, synonym expansion, Levenshtein fuzzy matching, OCR text matching, loose date hints, and ready-to-show ranking, covered by `SearchEngineTest`.
- Category classifier (`Categories`) for School, Identity, Receipt, and Other documents.
- On-device OCR pipeline (`ocr.kt`) with sampled image decoding, PDF first-page rendering, bundled ML Kit text recognition, and title suggestion.
- Home, Add (camera scan or photo/PDF upload), and pinch-to-zoom full-screen Viewer screens with Material 3 light and dark themes.
