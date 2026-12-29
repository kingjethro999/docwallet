# Search Architecture Audit (Phase 0)

Date: 2026-12-29
Commit baseline: `v0.10.7` (`dd5699b`)

## 1. Current Repository Findings

1. **UI toolkit**: 100% Jetpack Compose (Material 3 primitives wrapped in custom Apple HIG tokens and components). Zero XML View layouts; XML is used only for `AndroidManifest.xml`, `file_paths.xml`, drawables, strings, and launcher themes.
2. **SDKs, ABIs, and APK size**:
   - `minSdk = 26`, `targetSdk = 35`, `compileSdk = 35`.
   - ABIs: `arm64-v8a`, `armeabi-v7a`, `x86_64` (Play `.aab` ABI splits enabled; `-PsplitApks=true` generates per-ABI APKs plus a universal APK).
   - Debug APK size (universal, multi-ABI with OpenCV 4.12.0 + bundled ML Kit): `139 MB` (`app/build/outputs/apk/debug/app-debug.apk`). Release CI now publishes slim per-ABI APKs via `-PsplitApks=true`.
3. **OCR engine**:
   - Bundled `com.google.mlkit:text-recognition:16.0.1` (Latin script, fully offline after install, no Play Services model download wait).
   - Called from `app/src/main/java/com/instantdocs/app/ocr.kt` via `ocrText(bitmap)`.
   - Returns word/element bounding boxes (`Element.boundingBox`) and confidence values in ML Kit v2, although the current wrapper only returns `result.text`.
4. **Document import and storage**:
   - Files stored in internal private storage (`context.filesDir/docs/<uuid>.<ext>`), excluded from backup via `android:allowBackup="false"`.
   - Metadata and extracted text stored in `context.filesDir/docs_index.json` (truncated at `8,000` characters per document).
   - Supported formats: Images (`jpg`, `jpeg`, `png`, `webp`, `heic`, `bmp`), PDF (`pdf`), Word (`docx`), Plain Text/Code (`txt`, `md`, `csv`, `json`, `xml`, `yaml`, `log`), and fallback external launch via `FileProvider`.
5. **Database**:
   - No SQLite or Room database exists yet. All metadata lives in one JSON file loaded into memory on launch.
6. **Kotlin-to-Rust bridge**:
   - No Rust crate, Cargo config, NDK toolchain setup, or UniFFI/JNI bridge exists in this repository.
   - CI/CD workflows run JDK 17 + Gradle only.
   - **Architectural decision**: Rather than introducing a Rust + Cargo + NDK cross-compile toolchain and bundling `libpdfium` (which adds significant build complexity and exceeds the 20 MB download budget across ABIs), this implementation keeps the repository pure Kotlin and uses:
     - `androidx.sqlite:sqlite-bundled:2.5.0` (official bundled SQLite compiled with FTS5, `trigram`, `fts5vocab`, and WAL mode; `1.9 MB` on `arm64-v8a`),
     - `com.tom-roush:pdfbox-android:2.0.27.0` (pure JVM multi-page PDF text-layer extractor; `3.2 MB`, lazy-initialized off launch path),
     - `androidx.work:work-runtime-ktx:2.10.5` (persistent background indexing and backfill queue).
     - Derived search index stored in `context.noBackupFilesDir/search_index.db` so it is excluded from device backups and rebuildable from vault files.
7. **Current search behavior**:
   - `SearchEngine.search(docs, query)` scans in-memory `DocItem` objects linearly using simple tokenization, a small synonym map, Levenshtein fuzzy matching, and loose date hints.
   - Limitations:
     - Only Page 1 of PDFs is OCR-indexed on import (`previewBitmap(file, isPdf = true, 1600)`), completely missing pages 2..N.
     - Text is truncated to 8,000 characters.
     - No currency/number normalization (`30,000` vs `30000` vs `30k` vs `N30,000.00`).
     - No substring/trigram index (`dock` inside `promptdock`).
     - No contextual match snippet, no match highlighting, no OCR word bounding boxes, no page-jump on tap.
     - No background indexing queue or crash-resume backfill.
8. **App header and Settings icon**:
   - Defined in `app/src/main/java/com/instantdocs/app/ui/screens/HomeScreen.kt` and `app/src/main/java/com/instantdocs/app/ui/components/AppleComponents.kt`.
   - Defect: When unscrolled, the Settings icon sits orphaned in a separate `44dp` top bar above the Large Title `"Documents"`, misaligned vertically from the title and slightly misaligned from the `16dp` trailing edge of the search bar and grouped cards.

## 2. Local Fixture Findings (Gitignored in `testdata/private/`)

All three local developer files were copied into gitignored `testdata/private/` and raw text layer dumps written to `testdata/private/raw_extracts/`. No personal contents are committed.

| Fixture | Size / Pages | Text Layer? | Keyword Hits (raw text layer) |
|---|---|---|---|
| CV PDF (`King-Jethro-Jerry-CV-Updated.pdf`) | 57 KB / 2 pages | Yes (7,002 chars) | `witty`: 4 hits (Page 1); `rough`: 1 hit (Page 2); `experience`/`skills`/`education` present |
| Pitch Deck PDF (`Zelthia Pitch Deck v5.pdf`) | 7.7 MB / 18 pages | Yes (8,751 chars) | `revenue`: 1 hit (Page 8); `witty`: 1 hit (Page 17); `solution` (Page 5) |
| Thumbnail PNG (`promptdock_mini_youtube_thumbnail.png`) | 230 KB / 1 image | Image only (OCR needed) | Visually contains `"Prompt Dock Mini"`, `"ROUGH IDEA."`, `"BETTER PROMPT."` (high-contrast white/lime text on dark background) |

### Key Gaps Confirmed by Audit

- Existing Page-1-only PDF OCR completely misses `revenue` (Page 8) and `witty` (Page 17) in the 18-page pitch deck, and misses Page 2 of the CV.
- Stylized high-contrast dark-background thumbnails benefit from multi-pass OCR fallback (grayscale/contrast + inverted retry when pass 1 yields low text or low confidence).
- Amount searches require dedicated integer minor-unit extraction and canonical normalization so `30,000`, `30,000.00`, `30000`, `30k`, `N30,000`, and `₦30,000` match identically without fuzzy-matching `3,000` or `300,000`.
