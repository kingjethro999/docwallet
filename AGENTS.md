# DocWallet — agent instructions (Claude / OpenCode / Codex: read this first)

DocWallet is a fast, offline-first Android document wallet built with Kotlin,
Jetpack Compose, Material 3, and bundled Google ML Kit Text Recognition. It
lets users scan or upload important documents (admission letters, ID cards, NIN
slips, receipts), index their text on-device, find them using natural-language
queries, and display them full-screen in seconds.

## Versioning — EVERY commit bumps by 0.0.1 (non-negotiable)

- `VERSION` is the source of truth, starting at `0.0.1` for the first commit.
- A pre-commit hook (`.githooks/pre-commit` -> `scripts/bump_version.py`, enabled
  via `git config core.hooksPath .githooks`; run `./scripts/install-hooks.sh`)
  auto-bumps on **every** commit and re-stages `VERSION` and
  `app/build.gradle.kts` (once tracked) so they always agree.
- Bump rule: patch + 1; `x.x.9 -> x.(x+1).0`; `x.99.9 -> (x+1).0.0`.
  Examples: `0.0.1 -> 0.0.2`, `0.0.9 -> 0.1.0`, `0.9.9 -> 0.10.0`,
  `0.99.9 -> 1.0.0`.
  Android `versionCode` stays strictly monotonic via
  `major * 1000 + minor * 10 + patch` (e.g. `0.0.1 -> 1`, `0.1.0 -> 10`,
  `1.0.0 -> 1000`).
  So 10 commits from `0.0.0` == `v0.1.0`. Verify with `cat VERSION` and
  `git log --oneline | wc -l`.
- NEVER commit with `--no-verify`, never amend/rebase published history, and
  never hand-edit `VERSION`, `versionCode`, or `versionName` (the hook owns
  them; if the hook is missing, run `./scripts/install-hooks.sh`).
- If `app/build.gradle.kts` is not tracked or staged yet, the hook skips
  staging it so bootstrap commits stay clean.

## Commit granularity — atomic commits, one logical change per commit

- Commit EVERY feature, fix, revision, refactor, deletion, removal, test, doc,
  or build edit separately using conventional messages:
  `type(scope): summary` (`feat`, `fix`, `refactor`, `test`, `docs`, `chore`,
  `build`, `assets`, `ci`).
- The goal is a readable, revertable history where `git revert <sha>` undoes
  exactly one logical change. Do not squash and do not batch unrelated edits.
- Run the relevant tests before committing so each commit keeps the tree
  working (or clearly serves as a scaffold step toward the next commit).

## Workflow

1. Inspect the relevant files before making changes; follow existing patterns.
2. Make the smallest complete logical change and add or update tests.
3. Update docs in their own commit when user-visible behavior changes.
4. Commit (the hook bumps `VERSION` and syncs `app/build.gradle.kts`). Push
   `main` when ready.

## Test / build commands

```sh
python3 -m unittest scripts/test_bump_version.py -v
python3 scripts/bump_version.py --check
gradle --no-daemon testDebugUnitTest
gradle --no-daemon assembleDebug
```

## Architecture map

All app sources live under `app/src/main/java/com/docwallet/app/`:

- `model.kt` — `DocItem` data model (plain Kotlin, no Android imports) and `Categories` heuristic classifier
- `store.kt` — `DocStore` local-first internal file vault + JSON metadata index
- `search.kt` — `SearchEngine` on-device natural-language search (stop words, synonyms, fuzzy matching, OCR content, date hints, ready-to-show ranking)
- `ocr.kt` — sampled bitmap decoding, PDF first-page rendering, bundled offline ML Kit OCR, title suggestion
- `theme.kt` — Material 3 light and dark color schemes
- `screens.kt` — `HomeScreen`, `AddScreen`, `ViewerScreen`, and `DocThumbnail`
- `MainActivity.kt` — entry point and in-memory screen navigation
- `app/src/test/java/com/docwallet/app/SearchEngineTest.kt` — unit tests for `SearchEngine` and `Categories`

## Privacy & offline-first rules

- Keep `android:allowBackup="false"` and store documents strictly in internal
  app storage (`context.filesDir`).
- NEVER commit `idea.md`, `doc/`, `local.properties`, keystores (`*.jks`,
  `*.keystore`), `.env*`, or real user documents/data.
- Keep OCR bundled (`com.google.mlkit:text-recognition:16.0.1`) so capture,
  indexing, and search continue to work completely offline after install.
