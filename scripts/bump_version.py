#!/usr/bin/env python3
"""Bump DocWallet version by one step: patch+1, rolling 9 -> minor, 99 -> major.

Examples: 0.0.1 -> 0.0.2, 0.0.9 -> 0.1.0, 0.9.9 -> 0.10.0, 0.99.9 -> 1.0.0
"""

from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def _parse(version: str) -> tuple[int, int, int]:
    parts = version.strip().split(".")
    if len(parts) != 3 or not all(p.isdigit() for p in parts):
        raise ValueError(f"invalid version (expected X.Y.Z): {version!r}")
    return int(parts[0]), int(parts[1]), int(parts[2])


def bump(version: str) -> str:
    major, minor, patch = _parse(version)
    patch += 1
    if patch > 9:
        patch = 0
        minor += 1
        if minor > 99:
            minor = 0
            major += 1
    return f"{major}.{minor}.{patch}"


def version_code(version: str) -> int:
    major, minor, patch = _parse(version)
    return major * 1000 + minor * 10 + patch


def _sync(path: Path, pattern: str, repl: str) -> bool:
    if not path.is_file():
        return False
    text = path.read_text(encoding="utf-8")
    new, n = re.subn(pattern, repl, text, count=1)
    if n and new != text:
        path.write_text(new, encoding="utf-8")
        return True
    return False


def sync_version(root: Path, version: str) -> None:
    gradle_file = root / "app" / "build.gradle.kts"
    code = version_code(version)
    _sync(gradle_file, r"(?m)^(\s*versionCode\s*=\s*)\d+", rf"\g<1>{code}")
    _sync(gradle_file, r'(?m)^(\s*versionName\s*=\s*)"[^"]*"', rf'\g<1>"{version}"')


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(
        description="Bump version (patch+1, 9->minor, 99->major)"
    )
    ap.add_argument("--file", default=str(ROOT / "VERSION"))
    ap.add_argument("--no-sync", action="store_true")
    ap.add_argument(
        "--check", action="store_true", help="print version without bumping"
    )
    args = ap.parse_args(argv)
    f = Path(args.file)
    current = f.read_text(encoding="utf-8").strip() if f.is_file() else "0.0.0"
    if args.check:
        print(current)
        return 0
    new = bump(current)
    f.parent.mkdir(parents=True, exist_ok=True)
    f.write_text(new + "\n", encoding="utf-8")
    if not args.no_sync:
        sync_version(ROOT, new)
    print(new)
    return 0


if __name__ == "__main__":
    sys.exit(main())
