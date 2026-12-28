# DocWallet

Fast, offline-first Android document wallet for saving important documents once
and pulling them up in seconds.

DocWallet targets the moments when you need an admission letter at a school
gate, an ID card or NIN slip away from your wallet, or a payment receipt on the
spot. Documents are stored locally in internal app storage, OCR runs on-device
with bundled Google ML Kit Text Recognition, and search runs directly over an
in-memory index with no network dependency.

The UI follows Apple's Human Interface Guidelines (HIG) with semantic Light,
Dark, and Dark Elevated color palettes, a brand orange accent derived from
`icon.jpg`, bundled offline Inter typography matching the iOS Dynamic Type
scale, SF Symbols-style vector icons, inset grouped lists, translucent
navigation chrome, modal sheets, and Reduce Motion support.

## Features

- Scan physical documents with the camera or import existing images and PDFs
  from a native modal sheet with live offline OCR feedback.
- Extract text offline with bundled ML Kit Text Recognition and suggest a title
  and category (`Identity`, `School`, `Receipt`, or `Other`).
- Search naturally with stop-word handling, synonym expansion, typo tolerance,
  OCR content matching, and loose date hints (`today`, `yesterday`, `last week`,
  `last month`, `last year`), plus instant category filtering.
- Show recently and frequently viewed documents first when the search bar is
  empty.
- Open any saved document in a Quick Look-style viewer with pinch-to-zoom,
  double-tap zoom, tap-to-hide full-screen chrome, document info sheet, edit
  details sheet, action sheet, and confirmation alert.
- Adapt automatically to Light Mode, Dark Mode, system font scaling, and
  Reduce Motion preferences.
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
- `theme.kt`: `DocWalletTheme` bridging system appearance and bar icon contrast
  to `AppleTheme`.
- `MainActivity.kt`: entry point, push/pop transitions, and modal sheet flow.
- `ui/theme/AppleTokens.kt`: centralized HIG colors, typography, spacing, radii,
  and motion tokens.
- `ui/icons/AppleSymbols.kt`: SF Symbols-style vector icon library.
- `ui/components/AppleComponents.kt`: reusable HIG component library.
- `ui/screens/HomeScreen.kt`: Large Title library, search bar, category filter,
  and inset grouped list.
- `ui/screens/AddDocumentSheet.kt`: capture, upload, offline OCR status, and
  metadata review sheet.
- `ui/screens/ViewerScreen.kt`: zoomable viewer with info, edit, action sheet,
  and delete alert.
- `ui/previews/DocWalletPreviews.kt`: Light and Dark Mode `@Preview` suite.

Unit tests:

- `app/src/test/java/com/docwallet/app/SearchEngineTest.kt`
- `app/src/test/java/com/docwallet/app/AppleDesignTokensTest.kt`
- `scripts/test_bump_version.py`

## Setup and commands

Enable the pre-commit version hook once after cloning:

```sh
./scripts/install-hooks.sh
```

Run checks, format code, test, and build:

```sh
python3 -m unittest scripts/test_bump_version.py -v
python3 scripts/bump_version.py --check
./gradlew ktlintCheck
./gradlew ktlintFormat
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
```

## CI / CD

- **CI** (`.github/workflows/ci.yml`): runs on pushes to `main` and pull
  requests. Verifies `scripts/test_bump_version.py`, `ktlintCheck`,
  `testDebugUnitTest`, `lintDebug`, and `assembleDebug`, uploading the debug
  APK artifact.
- **Release** (`.github/workflows/release.yml`): runs on `v*` tag pushes
  matching `VERSION` (or manually via `workflow_dispatch`). Builds release and
  debug APKs, generates `SHA256SUMS.txt`, and publishes a GitHub Release. If
  `ANDROID_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, and
  `RELEASE_KEY_PASSWORD` secrets are configured, the release APK is signed;
  otherwise an unsigned release APK is attached.

## Versioning and commits

This repository uses atomic commits and an automatic every-commit version bump.
Every commit increments `VERSION` by `0.0.1` (`0.0.9 -> 0.1.0`,
`0.99.9 -> 1.0.0`) and updates `versionCode` and `versionName` in
`app/build.gradle.kts` via `.githooks/pre-commit` and
`scripts/bump_version.py`. See `AGENTS.md` and `CONTRIBUTING.md` for details.

## License

MIT. See [LICENSE](LICENSE).
