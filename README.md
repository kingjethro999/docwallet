# Instant Docs

Instant Docs (installed Android launcher label: Docs) is an offline-first
Android document wallet built for keeping important files organized,
searchable, and ready to share anywhere: passports, driver's licenses,
diplomas, transcripts, employment contracts, offer letters, course
registrations, and receipts. The Android package ID is `com.instantdocs.app`,
while the repository remains `docwallet`.

Everything stays in private app storage. OCR runs on the device with bundled
Google ML Kit Text Recognition, and search runs in memory without a network
call. The interface follows Apple's Human Interface Guidelines (HIG) in Light
and Dark Mode, using a monochrome palette with one orange accent taken from
`icon.jpg`, bundled Inter fonts, and Iconsax vector icons.

## What it does

- Opens with a branded adaptive boot splash screen with the centered app icon
  and `Instant Docs` anchored at the bottom (`Instant` adapting to Light and
  Dark Mode, `Docs` in brand orange).
- Walks first-time users through an optional Apple-style Welcome sheet,
  inset-grouped personalization survey, Camera and Photos/Files permission
  toggles, and a 4-step contextual TipKit tour anchored to live controls (with
  `Skip`, `Previous`, `Next`/`Done`, and replay from Settings).
- Requests and re-checks runtime Camera and Photos/Files permissions live on
  callback, resume, window focus, and return from Android Settings, with an
  `Open Settings` fallback if denied.
- Applies immediate frame-zero Apple HIG tactile press feedback (opacity
  dimming, subtle spring micro-scale, full-bleed row highlights, switch thumb
  elongation, pointer hover highlights, and purposeful haptics) with no
  Material ripples and full Reduce Motion support.
- Scans physical documents with the camera or imports images and PDFs from a
  bottom-anchored modal sheet (pull down to dismiss, blurred background) or
  directly from the expanding bottom-right `+ New` button (shrinks to `+` on
  scroll or touch, long press opens Scan and Upload quick actions).
- Extracts text on the device and suggests a title and category (`Identity`,
  `Education`, `Work`, `Receipts`, or `Other`, migrating legacy categories
  automatically).
- Shares any saved document cleanly via Android's share sheet from the viewer
  toolbar, viewer actions menu, or long-press context menu on the library list.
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

App sources live under `app/src/main/java/com/instantdocs/app/`:

- `model.kt`: `DocItem` model (no Android imports) and `Categories` classifier.
- `store.kt`: `DocStore` internal file vault and JSON metadata index.
- `search.kt`: `SearchEngine` in-memory search and ranking.
- `ocr.kt`: sampled image decoding, PDF first-page rendering, offline ML Kit
  OCR, and title suggestion.
- `permissions.kt`: runtime camera permission check and app settings helper.
- `onboarding.kt`: onboarding step model, tour targets, and `OnboardingPrefs`
  storage.
- `theme.kt`: `InstantDocsTheme` bridging system appearance and bar icon
  contrast to `AppleTheme`.
- `MainActivity.kt`: entry point, splash screen, push/pop transitions,
  onboarding, settings, and modal sheet flow.
- `ui/theme/AppleTokens.kt`: HIG colors, steady brand orange accent, Inter
  Dynamic Type scale, spacing, radii, and motion tokens.
- `ui/icons/AppleSymbols.kt`: bundled Iconsax vector drawable references.
- `ui/components/AppleComponents.kt`: reusable HIG controls including
  `AppleToggle`, `AppleTipPopover`, and `AppleTourOverlay`.
- `ui/screens/SplashScreen.kt`: adaptive boot splash screen.
- `ui/screens/OnboardingSheet.kt`: Welcome sheet and 3-step inset grouped
  survey.
- `ui/screens/SettingsSheet.kt`: camera permission status, tour replay, and
  app details.
- `ui/screens/HomeScreen.kt`: large title library, search bar, category filter,
  settings trigger, inset grouped list, and expanding FAB.
- `ui/screens/AddDocumentSheet.kt`: capture, upload, offline OCR status, and
  review sheet.
- `ui/screens/ViewerScreen.kt`: viewer with info, edit, action sheet, and
  delete alert.
- `ui/previews/InstantDocsPreviews.kt`: Light and Dark Mode `@Preview` suite.

Tests live in `app/src/test/java/com/instantdocs/app/SearchEngineTest.kt`,
`app/src/test/java/com/instantdocs/app/AppleDesignTokensTest.kt`,
`app/src/test/java/com/instantdocs/app/OnboardingFlowTest.kt`, and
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
