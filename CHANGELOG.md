# Changelog

Notable changes are listed here. Version numbers bump by `0.0.1` on every
commit (`0.0.9 -> 0.1.0`, `0.99.9 -> 1.0.0`); see `AGENTS.md`. Run
`git log --oneline` for the full commit history.

## [Unreleased]

### Changed

- Moved the `Instant Docs` wordmark on `SplashScreen` to the bottom safe area
  while keeping the app icon centered.
- Replaced the camera-only permission helper with a single live
  `AppPermissionsController` for both Camera and Photos/Files access across
  Android API 26 to 35, re-checking immediately on callbacks, `ON_RESUME`,
  window focus, and return from Android Settings.
- Globalized document categories (`Identity`, `Education`, `Work`, `Receipts`,
  `Other` with automatic legacy migration), search synonyms, onboarding copy,
  and previews for an international audience.
- Replaced static tap handlers with immediate frame-zero Apple HIG tactile
  press feedback (opacity dims, `pressSpring` micro-scale, full-bleed row
  highlights, `AppleToggle` thumb elongation, pointer hover states, and
  selection/long-press haptics) across every control.
- Added a centralized `CameraPermissionController` in `permissions.kt` that
  persists whether camera access was requested, detects permanent denial
  (`shouldShowRequestPermissionRationale`), re-checks permission on
  `ON_RESUME` and return from Android App Settings, and launches Settings in
  the same task when opened from an Activity.
- Updated `OnboardingSheet` Step 3 to request camera access cleanly once
  shown and made the full `Camera Access` and `Show Interactive Tour` rows
  clickable.
- Updated `AddDocumentSheet` to clear the error banner and resume scanning
  automatically after granting camera permission in Android Settings, and
  updated `SettingsSheet` to reflect `Allowed`, `Not Allowed`, and `Open
  Settings` accurately.
- Renamed Android package ID and namespace to `com.instantdocs.app` (keeping
  the repository name `docwallet`), set `Instant Docs` as the full app name,
  and set `Docs` on both the main activity and launcher intent filter.
- Renamed app branding to Instant Docs with installed Android launcher label
  Docs, and updated project and CI/release artifact names to `InstantDocs`.
- Rebuilt the UI around Apple's Human Interface Guidelines (HIG) with Light,
  Dark, and Dark Elevated semantic surfaces, one steady brand orange accent
  derived from `icon.jpg` (no multi-color category switching), bundled offline
  Inter typography, inset grouped lists, translucent chrome, modal sheets,
  action sheets, confirmation alerts, and Reduce Motion support.
- Replaced hand-drawn vector icons with 20 bundled Iconsax linear and bold
  vector drawables (`app/src/main/res/drawable/ic_ax_*.xml`).
- Replaced the overlapping navigation bar layout with a measured 3-slot layout
  that keeps titles clear of back buttons and trailing icons at any length.
- Rebuilt the adaptive launcher icon and round/square mipmaps (mdpi to xxxhdpi)
  directly from `icon.jpg` (`#121214` background, `#F7F6F4` stacked sheets,
  `#FF5101` folded corner).
- Migrated `kotlinOptions.jvmTarget` to the `compilerOptions` DSL and removed
  the legacy Material `screens.kt`.
- Humanized repository documentation and removed em and en dashes.

### Added

- Document sharing (`shareDocument` via `FileProvider`) from `ViewerScreen`'s
  toolbar and action sheet, plus a long-press context menu on library rows
  (`Open Document`, `Share Document`, `Delete Document`).
- Official Iconsax `export-square` (`ic_ax_share.xml`) and `briefcase`
  (`ic_ax_briefcase.xml`) vector drawables.
- Branded adaptive boot splash screen (`SplashScreen.kt`) with the app icon
  and `Instant Docs` wordmark (`Instant` adapts to Light/Dark Mode, `Docs` uses
  brand orange) plus Android 12+ system splash themes.
- Runtime camera permission helper (`permissions.kt`) and safe denial fallback
  with an `Open Settings` button in `AddDocumentSheet`, fixing the
  `SecurityException` crash when tapping Scan without camera access.
- First-time Apple HIG onboarding flow (`OnboardingSheet.kt`): What's New
  Welcome sheet, 3-step inset grouped personalization survey with native
  `AppleToggle` switch, persisted preferences (`onboarding.kt`), and unit tests
  (`OnboardingFlowTest.kt`).
- Contextual 4-step TipKit app tour (`AppleTipPopover`, `AppleTourOverlay`)
  with non-blocking highlight rings, directional arrow beaks, `Skip`,
  `Previous`, `Next`/`Done` actions, VoiceOver focus management, and replay
  from `SettingsSheet.kt`.
- Official Iconsax `setting-2` vector drawable (`ic_ax_setting.xml`).
- Expanding bottom-right `+ New` floating action button that shrinks to `+` on
  scroll or screen touch, opens the Add Document sheet on tap, and opens a
  blurred Scan and Upload quick-action menu on long press.
- Interactive 1:1 pull-down-to-dismiss gesture with momentum projection on
  compact, bottom-anchored modal sheets (`AddDocumentSheet`, `DocumentInfoSheet`,
  and `EditDetailsSheet`) with blurred backgrounds and tap-outside dismissal.
- Official Iconsax `scanner` and `document-upload` vector drawables
  (`ic_ax_scanner.xml`, `ic_ax_upload.xml`).
- Gradle wrapper (`gradlew`, `gradlew.bat`, Gradle 8.14.8).
- `ktlint-gradle` (`14.2.0`) formatting checks and Android Lint with
  `abortOnError = true`.
- Optional environment-driven release signing config in `app/build.gradle.kts`.
- Document Info sheet, Edit Details sheet wired to `DocStore.rename`, action
  sheet, and accessible high-contrast alert dialogs in `ViewerScreen`.
- Light and Dark Mode `@Preview` suite (`DocWalletPreviews.kt`) and WCAG AA
  token contrast tests (`AppleDesignTokensTest.kt`).
- GitHub Actions CI (`.github/workflows/ci.yml`), APK Release CD
  (`.github/workflows/release.yml`), and funding config (`.github/FUNDING.yml`).
- Every-commit versioning hook (`.githooks/pre-commit`,
  `scripts/bump_version.py`, `scripts/install-hooks.sh`), syncing `VERSION`,
  `versionCode`, and `versionName` from `0.0.1`, with tests in
  `scripts/test_bump_version.py`.
- Initial Android app scaffold (`com.docwallet.app`) with Kotlin, Jetpack
  Compose, bundled ML Kit Text Recognition (`16.0.1`), `DocStore`,
  `SearchEngine`, `Categories`, `ocr.kt`, and `SearchEngineTest`.
