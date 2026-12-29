# Contributing to Instant Docs

Thanks for contributing.

## Setup

```sh
git clone https://github.com/kingjethro999/docwallet.git
cd docwallet
./scripts/install-hooks.sh
```

## Commits and versioning

- Make atomic commits, one logical change per commit, using conventional
  messages such as `feat(scope): summary`, `fix(scope): summary`, `refactor`,
  `test`, `docs`, `chore`, `build`, `assets`, or `ci`. See `AGENTS.md` for
  details.
- The pre-commit hook runs `scripts/bump_version.py` on every commit, bumping
  `VERSION` by `0.0.1` (`0.0.9 -> 0.1.0`, `0.99.9 -> 1.0.0`) and syncing
  `versionCode` and `versionName` in `app/build.gradle.kts`.
- Never commit with `--no-verify` and never hand-edit `VERSION`, `versionCode`,
  or `versionName`.

## Checks before committing

```sh
python3 -m unittest scripts/test_bump_version.py -v
./gradlew ktlintCheck testDebugUnitTest lintDebug
```

Update `README.md` and `CHANGELOG.md` for user-visible changes.

## Privacy and local-only files

Never commit `idea.md`, `doc/`, `local.properties`, signing keystores, `.env*`
files, or real personal documents. Keep `android:allowBackup="false"` and
offline-first behavior intact.

## Pull requests

Open a PR against `main`, describe what changed and why, and paste relevant
test output.
