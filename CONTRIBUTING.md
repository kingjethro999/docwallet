# Contributing to DocWallet

Thanks for contributing to DocWallet.

## Setup

```sh
git clone https://github.com/kingjethro999/docwallet.git
cd docwallet
./scripts/install-hooks.sh   # enables the every-commit version bump
```

## Commit and versioning rules

- Use atomic commits: one logical change per commit with conventional messages
  such as `feat(scope): summary`, `fix(scope): summary`, `refactor`, `test`,
  `docs`, `chore`, `build`, `assets`, or `ci`. See `AGENTS.md` / `CLAUDE.md`
  for the full policy.
- Version bumps are automatic. The pre-commit hook runs
  `scripts/bump_version.py` on every commit, incrementing `VERSION` by `0.0.1`
  (`0.0.9 -> 0.1.0`, `0.99.9 -> 1.0.0`) and syncing `versionCode` and
  `versionName` in `app/build.gradle.kts`.
- Never commit with `--no-verify` and never hand-edit `VERSION`, `versionCode`,
  or `versionName`.

## Checks before committing

```sh
python3 -m unittest scripts/test_bump_version.py -v
gradle --no-daemon testDebugUnitTest
```

Update `README.md` and `CHANGELOG.md` for user-visible changes.

## Privacy and local-only files

Never commit `idea.md`, `doc/`, `local.properties`, signing keystores, `.env*`
files, or real personal documents. Keep `android:allowBackup="false"` and
offline-first behavior intact.

## Pull requests

Open a PR against `main`, explain what changed and why, and include relevant
test output.
