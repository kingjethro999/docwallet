# Changelog

Notable changes are listed here. Version numbers bump by `0.0.1` on every
commit (`0.0.9 -> 0.1.0`, `0.99.9 -> 1.0.0`); see `AGENTS.md`. Run
`git log --oneline` for the full commit history.

## [Unreleased]

### Changed

- Renamed app branding to Instant Docs with installed Android launcher label
  Docs (keeping `com.docwallet.app` so existing installs update in place),
  and updated project and CI/release artifact names to `InstantDocs`.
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
