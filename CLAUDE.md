# Instant Docs: agent instructions

Instant Docs (installed Android launcher label: Docs) is an offline-first
Android document wallet written in Kotlin and Jetpack Compose, with bundled
Google ML Kit Text Recognition. The Android package ID is `com.instantdocs.app`,
while the repository remains `docwallet`. Users scan or import documents such as passports, IDs, diplomas, transcripts,
employment contracts, offer letters, course registrations, and receipts, index
their text on the device, search in plain language, share files cleanly, and
open any file full screen. The UI
follows Apple's Human Interface Guidelines (HIG) in Light and Dark Mode using a
monochrome palette with one brand orange accent derived from `icon.jpg`,
bundled Inter typography, and Iconsax vector icons.

## Versioning (every commit bumps by 0.0.1)

- `VERSION` is the source of truth, starting at `0.0.1` on the first commit.
- `.githooks/pre-commit` runs `scripts/bump_version.py` on every commit (enable
  it with `./scripts/install-hooks.sh`, which sets
  `git config core.hooksPath .githooks`). It re-stages `VERSION` and
  `app/build.gradle.kts` once tracked so they always match.
- Rollover rule: patch increments by 1; `x.x.9` rolls to `x.(x+1).0`; `x.99.9`
  rolls to `(x+1).0.0`. For example, `0.0.1 -> 0.0.2`, `0.0.9 -> 0.1.0`,
  `0.9.9 -> 0.10.0`, and `0.99.9 -> 1.0.0`.
- Android `versionCode` stays monotonic via `major * 1000 + minor * 10 + patch`
  (`0.0.1 -> 1`, `0.1.0 -> 10`, `1.0.0 -> 1000`). Ten commits from `0.0.0`
  gives `v0.1.0`. Verify with `cat VERSION` and `git log --oneline | wc -l`.
- Never commit with `--no-verify`, never amend or rebase published history, and
  never hand-edit `VERSION`, `versionCode`, or `versionName`. If the hook is
  not active, run `./scripts/install-hooks.sh`.
- If `app/build.gradle.kts` is not tracked or staged yet, the hook skips
  staging it so bootstrap commits stay clean.

## Atomic commits

- Commit every logical change separately (feature, fix, revision, refactor,
  deletion, test, doc, style, or build edit) using conventional messages such
  as `type(scope): summary` (`feat`, `fix`, `refactor`, `style`, `test`, `docs`,
  `chore`, `build`, `assets`, `ci`).
- Keep commits small enough that `git revert <sha>` undoes one decision. Do not
  squash or batch unrelated edits.
- Run the relevant checks before committing so the tree stays working.

## Workflow

1. Read the relevant files first and follow existing patterns.
2. Reuse tokens, icons, and components from `ui/theme/`, `ui/icons/`, and
   `ui/components/` instead of hardcoding colors, font sizes, or radii.
3. Make the smallest complete change and add or update tests.
4. Update docs in their own commit when user-visible behavior changes.
5. Commit (the hook bumps `VERSION` and syncs `app/build.gradle.kts`) and push
   `main` when ready.

## Test, lint, and build commands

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

- `.github/workflows/ci.yml` runs Python bumper tests, `ktlintCheck`,
  `testDebugUnitTest`, `lintDebug`, and `assembleDebug` on pushes to `main` and
  pull requests, then uploads the debug APK artifact.
- `.github/workflows/release.yml` runs on `v*` tags matching `VERSION` or on
  `workflow_dispatch`. It builds release (signed when keystore secrets are set,
  otherwise unsigned) and debug APKs, writes `SHA256SUMS.txt`, and publishes a
  GitHub Release on tag pushes.

## Architecture map

All app sources live under `app/src/main/java/com/instantdocs/app/`:

- `model.kt`: `DocItem` data model (plain Kotlin, no Android imports) and
  `Categories` heuristic classifier.
- `store.kt`: `DocStore` local-first internal file vault and JSON metadata
  index.
- `search.kt`: `SearchEngine` on-device search with stop words, synonyms, fuzzy
  matching, OCR text lookup, date hints, and ready-to-show ranking.
- `ocr.kt`: sampled bitmap decoding, PDF first-page rendering, bundled offline
  ML Kit OCR, and title suggestion.
- `permissions.kt`: runtime camera permission check and app settings helper.
- `onboarding.kt`: onboarding steps, tour targets, and persisted
  `OnboardingPrefs`.
- `theme.kt`: `InstantDocsTheme` bridging system appearance and edge-to-edge
  bar icon contrast to `AppleTheme`.
- `MainActivity.kt`: entry point, splash screen, onboarding, settings, push/pop
  transitions, and modal sheet presentation.
- `ui/theme/AppleTokens.kt`: iOS HIG semantic colors (Light, Dark Base, Dark
  Elevated), steady brand orange accent, bundled Inter Dynamic Type scale,
  spacing, radii, and motion springs with Reduce Motion support.
- `ui/icons/AppleSymbols.kt`: references to bundled Iconsax vector drawables
  (`app/src/main/res/drawable/ic_ax_*.xml`).
- `ui/components/AppleComponents.kt`: reusable HIG controls (navigation bar
  with zero-overlap layout, search bar, segmented control, inset grouped
  sections, list rows, buttons, `AppleToggle`, radial activity indicator, alert
  dialog, action sheet, pull-down compact modal sheet container, expanding FAB
  and quick-action menu, `AppleTipPopover`, `AppleTourOverlay`,
  content-unavailable state, category badges, inline banners, document
  thumbnail).
- `ui/screens/SplashScreen.kt`: adaptive boot splash screen with app icon and
  Instant Docs wordmark.
- `ui/screens/OnboardingSheet.kt`: Welcome sheet and 3-step inset grouped
  personalization survey.
- `ui/screens/SettingsSheet.kt`: camera permission row, tour/onboarding replay,
  and about section.
- `ui/screens/HomeScreen.kt`: collapsing large title library, search, category
  filter, settings trigger, inset grouped list, contextual tour anchors, and
  expanding bottom-right `+ New` FAB with long-press Scan and Upload quick
  actions.
- `ui/screens/AddDocumentSheet.kt`: modal sheet for camera scan (with runtime
  permission check) or file import, offline OCR status, title field, and
  category picker.
- `ui/screens/ViewerScreen.kt`: Quick Look-style viewer with pinch and
  double-tap zoom, tap-to-hide chrome, info sheet, edit details sheet, action
  sheet, and delete confirmation alert.
- `ui/previews/InstantDocsPreviews.kt`: Light and Dark Mode `@Preview` suite at
  393x852 logical size.
- `app/src/test/java/com/instantdocs/app/SearchEngineTest.kt`: unit tests for
  `SearchEngine` and `Categories`.
- `app/src/test/java/com/instantdocs/app/AppleDesignTokensTest.kt`: WCAG AA
  contrast and minimum font-size tests.
- `app/src/test/java/com/instantdocs/app/OnboardingFlowTest.kt`: onboarding
  and tour state progression tests.

## Privacy and offline rules

- Keep `android:allowBackup="false"` and store documents only inside internal
  app storage (`context.filesDir`).
- Never commit `idea.md`, `doc/`, `local.properties`, keystores (`*.jks`,
  `*.keystore`), `.env*`, or real user documents.
- Keep OCR (`com.google.mlkit:text-recognition:16.0.1`), fonts
  (`app/src/main/res/font/inter_*.ttf`), and Iconsax icons bundled so the app
  works completely offline after install.
