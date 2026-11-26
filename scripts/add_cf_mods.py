#!/usr/bin/env python3
"""Batch-add exact CurseForge mod slugs via packwiz and report results."""

from __future__ import annotations

import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PACK_DIR = ROOT / "pack"
PACKWIZ = shutil.which("packwiz") or str(Path.home() / "go" / "bin" / "packwiz")


def main() -> int:
    if len(sys.argv) != 2:
        print("Usage: add_cf_mods.py <slugs-file>", file=sys.stderr)
        return 2

    slug_file = Path(sys.argv[1])
    slugs = [
        line.strip()
        for line in slug_file.read_text(encoding="utf-8").splitlines()
        if line.strip() and not line.strip().startswith("#")
    ]

    succeeded: list[str] = []
    failed: list[tuple[str, str]] = []

    for slug in slugs:
        url = slug if slug.startswith("http") else f"https://www.curseforge.com/minecraft/mc-mods/{slug}"
        print(f"==> Adding {slug} ...", flush=True)
        proc = subprocess.run(
            [PACKWIZ, "cf", "add", "-y", url],
            cwd=PACK_DIR,
            capture_output=True,
            text=True,
        )
        if proc.returncode == 0:
            succeeded.append(slug)
            last_lines = [l for l in proc.stdout.splitlines() if l.strip()][-2:]
            for line in last_lines:
                print(f"    {line}")
        else:
            msg = (proc.stderr or proc.stdout).strip().splitlines()[-1:] or ["unknown error"]
            failed.append((slug, msg[0]))
            print(f"    FAILED: {msg[0]}")

    print(f"\nSummary: {len(succeeded)} succeeded, {len(failed)} failed.")
    if failed:
        print("Failed slugs:")
        for slug, reason in failed:
            print(f"  - {slug}: {reason}")
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
