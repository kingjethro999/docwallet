# DocWallet

Fast, offline-first Android document wallet for saving important documents once
and pulling them up in seconds.

DocWallet targets the moments when you need an admission letter at a school
gate, an ID card or NIN slip away from your wallet, or a payment receipt on the
spot. Documents are stored locally in internal app storage, OCR runs on-device
with bundled Google ML Kit Text Recognition, and search runs directly over an
in-memory index with no network dependency.

## Features

- Scan physical documents with the camera or import existing images and PDFs.
- Extract text offline with bundled ML Kit Text Recognition and suggest a title
  and category (`Identity`, `School`, `Receipt`, or `Other`).
- Search naturally with stop-word handling, synonym expansion, typo tolerance,
  OCR content matching, and loose date hints (`today`, `yesterday`, `last week`,
  `last month`, `last year`).
- Show recently and frequently viewed documents first when the search bar is
  empty.
- Open any saved document in a full-screen viewer with pinch-to-zoom.
- Keep backups disabled (`android:allowBackup="false"`) and store files in
  private app storage.

## Architecture

Sources live under `app/src/main/java/com/docwallet/app/`:

- `model.kt`: `DocItem` model (no Android dependencies) and `Categories`
  classifier.
- `store.kt`: `DocStore` local-first file vault and JSON metadata index.
- `search.kt`: `SearchEngine` in-memory natural-language search and ranking.
- `ocr.kt`: sampled image decoding, PDF first-page rendering, offline ML Kit
  OCR, and title suggestion.
- `theme.kt`: Material 3 light and dark themes.
- `screens.kt`: `HomeScreen`, `AddScreen`, `ViewerScreen`, and `DocThumbnail`.
- `MainActivity.kt`: app entry point and screen navigation.

Unit tests:

- `app/src/test/java/com/docwallet/app/SearchEngineTest.kt`
- `scripts/test_bump_version.py`

## Setup and commands

Enable the pre-commit version hook once after cloning:

```sh
./scripts/install-hooks.sh
```

Run tests and build:

```sh
python3 -m unittest scripts/test_bump_version.py -v
python3 scripts/bump_version.py --check
gradle --no-daemon testDebugUnitTest
gradle --no-daemon assembleDebug
```

## Versioning and commits

This repository uses atomic commits and an automatic every-commit version bump.
Every commit increments `VERSION` by `0.0.1` (`0.0.9 -> 0.1.0`,
`0.99.9 -> 1.0.0`) and updates `versionCode` and `versionName` in
`app/build.gradle.kts` via `.githooks/pre-commit` and
`scripts/bump_version.py`. See `AGENTS.md` and `CONTRIBUTING.md` for details.

## License

MIT. See [LICENSE](LICENSE).
