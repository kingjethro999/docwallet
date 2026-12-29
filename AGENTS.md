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
./gradlew assembleDebug -PsplitApks=true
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
- `ocr.kt`: EXIF-aware bitmap decoding, PDF first-page rendering, multi-pass
  bundled offline ML Kit OCR with normalized word bounding boxes, and title
  suggestion.
- `search/SearchModels.kt`: pure Kotlin data models for word boxes, integer
  minor-unit amounts, search hits, match kinds, and indexing progress.
- `search/SearchNormalizer.kt`: deterministic offline NLP query normalizer,
  currency/shorthand amount extractor, multi-signal document classifier,
  synonyms, OCR-weighted edit distance, and contextual snippet builder.
- `search/SearchIndexDb.kt`: SQLite FTS5 (`unicode61` + `trigram` +
  `fts5vocab`) inverted index in WAL mode with integer minor-unit `amounts`,
  user notes, and multi-signal document ranking.
- `search/DocumentExtractor.kt`: multi-page PDF text-layer extractor (lazy
  `PDFBox-Android`) with per-page OCR fallback, multi-pass image OCR, and
  native DOCX/text extraction.
- `search/DocumentIndexRuntime.kt`: `SearchRuntime` singleton storing
  `search_index.db` in `context.noBackupFilesDir`, plus `DocumentIndexWorker`
  (`WorkManager`) for prioritized indexing and crash-resumable backfill.
- `scanner/ScanGeometry.kt`: pure Kotlin 4-point quad ordering, strict convexity
  validation, bowtie-proof drag clamping, output sizing, and fit-rect math.
- `scanner/ExifBitmapLoader.kt`: `ExifInterface` orientation normalization and
  quarter-turn bitmap rotation helpers.
- `scanner/OpenCvEngine.kt`: lazily initialized OpenCV (`OpenCVLoader.initLocal`)
  running sub-50ms corner detection, homography perspective warp, and
  non-destructive filters (`Original`, `MagicEnhance`, `Grayscale`, `BwReceipt`).
- `scanner/PdfBundler.kt`: native `PdfDocument` multi-page PDF bundler and
  offline `MediaStore.Downloads` exporter.
- `preview/DocumentKind.kt`: pure Kotlin MIME/extension dispatcher, type labels,
  and file-size formatter.
- `preview/PdfPageCache.kt`: mutex-serialized `PdfRenderer` wrapper with
  `LruCache` and `currentPage +/- 1` prefetching.
- `preview/DocxParser.kt`: 100% native streaming OOXML `.docx` parser
  (`ZipInputStream` + `XmlPullParser` + Kotlin `Flow`, zero WebView).
- `preview/PlainTextReader.kt`: progressive `BufferedReader` `Flow` streamer for
  text and code formats.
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
- `ui/screens/CameraCaptureScreen.kt`: CameraX live capture screen with lazy
  OpenCV warm-up, flash toggle, framing guides, photo shortcut, and multi-page
  capture queue.
- `ui/screens/ScanEditorScreen.kt`: interactive 4-point line crop Compose
  `Canvas` editor with mandatory auto-corner detection, circular magnifying
  loupe, convex drag clamping, 90-degree rotate, filters, and multi-page review.
- `ui/screens/DocumentPreviewRenderers.kt`: zero-WebView native renderers for
  Images (Coil 3 + rubber-band zoom), PDF (`PdfPageCache` + page pill), DOCX
  (streaming `DocxParser`), Plain Text (monospace toggle), and unsupported files.
- `ui/screens/AddDocumentSheet.kt`: modal sheet launching live scan, photo
  picker, or multi-format file import, offline OCR/text extraction, title field,
  and category picker.
- `ui/screens/ViewerScreen.kt`: unified multi-format Quick Look-style viewer
  shell with Share, Save to Downloads, Crop & Enhance (for images), Info, Edit,
  Open With, and delete confirmation alert.
- `ui/previews/InstantDocsPreviews.kt`: Light and Dark Mode `@Preview` suite at
  393x852 logical size.
- `app/src/test/java/com/instantdocs/app/SearchEngineTest.kt`: unit tests for
  `SearchEngine` and `Categories`.
- `app/src/test/java/com/instantdocs/app/ScanGeometryTest.kt`: unit tests for
  4-point quad ordering, convexity, bowtie clamping, and warp output sizing.
- `app/src/test/java/com/instantdocs/app/DocumentPreviewEnginesTest.kt`: unit
  tests for `DocumentFormatResolver`, streaming `DocxParser`, and
  `PlainTextReader`.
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
