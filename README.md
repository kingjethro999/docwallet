# Instant Docs

Instant Docs (launcher label: Docs) is an offline-first Android document wallet
built for pulling up important files in seconds: an admission letter at a school
gate, an ID card or NIN slip away from your wallet, or a payment receipt on the
spot. The package ID and repository remain `com.docwallet.app` and `docwallet`
so existing installs update in place.

Everything stays in private app storage. OCR runs on the device with bundled
Google ML Kit Text Recognition, and search runs in memory without a network
call. The interface follows Apple's Human Interface Guidelines (HIG) in Light
and Dark Mode, using a monochrome palette with one orange accent taken from
`icon.jpg`, bundled Inter fonts, and Iconsax vector icons.

## What it does

- Scans physical documents with the camera or imports images and PDFs from a
  bottom-anchored modal sheet (pull down to dismiss, blurred background) or
  directly from the expanding bottom-right `+ New` button (shrinks to `+` on
  scroll or touch, long press opens Scan and Upload quick actions).
- Extracts text on the device and suggests a title and category (`Identity`,
  `School`, `Receipt`, or `Other`).
- Searches by plain wording with stop-word removal, synonyms, typo tolerance,
  OCR content matching, and date hints (`today`, `yesterday`, `last week`,
  `last month`, `last year`), with a category filter bar.
- Lists recently and frequently viewed documents first when search is empty.
- Opens documents in a zoomable viewer with tap-to-hide chrome, a document info
  sheet, an edit details sheet, an action sheet, and a delete confirmation
  alert.
- Adapts to Light Mode, Dark Mode, system font scaling, and Reduce Motion.
- Keeps Android backups disabled (`android:allowBackup="false"`).

## Project layout

App sources live under `app/src/main/java/com/docwallet/app/`:

- `model.kt`: `DocItem` model (no Android imports) and `Categories` classifier.
- `store.kt`: `DocStore` internal file vault and JSON metadata index.
- `search.kt`: `SearchEngine` in-memory search and ranking.
- `ocr.kt`: sampled image decoding, PDF first-page rendering, offline ML Kit
  OCR, and title suggestion.
- `theme.kt`: `DocWalletTheme` bridging system appearance and bar icon contrast
  to `AppleTheme`.
- `MainActivity.kt`: entry point, push/pop transitions, and modal sheet flow.
- `ui/theme/AppleTokens.kt`: HIG colors, steady brand orange accent, Inter
  Dynamic Type scale, spacing, radii, and motion tokens.
- `ui/icons/AppleSymbols.kt`: bundled Iconsax vector drawable references.
- `ui/components/AppleComponents.kt`: reusable HIG controls.
- `ui/screens/HomeScreen.kt`: large title library, search bar, category filter,
  and inset grouped list.
- `ui/screens/AddDocumentSheet.kt`: capture, upload, offline OCR status, and
  review sheet.
- `ui/screens/ViewerScreen.kt`: viewer with info, edit, action sheet, and
  delete alert.
- `ui/previews/DocWalletPreviews.kt`: Light and Dark Mode `@Preview` suite.

Tests live in `app/src/test/java/com/docwallet/app/SearchEngineTest.kt`,
`app/src/test/java/com/docwallet/app/AppleDesignTokensTest.kt`, and
`scripts/test_bump_version.py`.

## Setup and commands

Install the pre-commit version bump hook once after cloning:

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

## CI and releases

`.github/workflows/ci.yml` runs on pushes to `main` and pull requests. It runs
`scripts/test_bump_version.py`, `ktlintCheck`, `testDebugUnitTest`,
`lintDebug`, and `assembleDebug`, then uploads the debug APK artifact.

`.github/workflows/release.yml` runs on `v*` tag pushes that match `VERSION`,
or manually via `workflow_dispatch`. It builds release and debug APKs, creates
`SHA256SUMS.txt`, and publishes a GitHub Release on tag pushes. When
`ANDROID_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, and
`RELEASE_KEY_PASSWORD` secrets exist, the release APK is signed; otherwise the
workflow attaches an unsigned release APK.

## Versioning and commits

Commits are atomic, one logical change per commit. Every commit increments
`VERSION` by `0.0.1` (`0.0.9 -> 0.1.0`, `0.99.9 -> 1.0.0`) and syncs
`versionCode` and `versionName` in `app/build.gradle.kts` through
`.githooks/pre-commit` and `scripts/bump_version.py`. See `AGENTS.md` and
`CONTRIBUTING.md`.

## License

MIT. See [LICENSE](LICENSE).
