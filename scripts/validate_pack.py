#!/usr/bin/env python3
"""Sanity checks for ScrubNub Synota's Super Slimy Scientifically Sanctimonious Suite of Mods."""

from __future__ import annotations

import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PACK_DIR = ROOT / "pack"
MODS_DIR = PACK_DIR / "mods"
KUBEJS_DIR = PACK_DIR / "kubejs"
STAGES_DOC = ROOT / "docs" / "stages_and_tiers.md"

FORBIDDEN_MOD_PATTERNS = [
    re.compile(r"(^|[-_])create([-_.]|$)", re.IGNORECASE),
    re.compile(r"flywheel", re.IGNORECASE),
]


def load_canonical_stages() -> set[str]:
    text = STAGES_DOC.read_text(encoding="utf-8")
    return set(re.findall(r"^\|\s*`([a-z0-9_]+)`\s*\|", text, re.MULTILINE))


def check_forbidden_mods() -> list[str]:
    errors: list[str] = []
    if not MODS_DIR.exists():
        return errors
    for pw_file in sorted(MODS_DIR.glob("*.pw.toml")):
        name = pw_file.name
        content = pw_file.read_text(encoding="utf-8", errors="ignore")
        for pat in FORBIDDEN_MOD_PATTERNS:
            if pat.search(name):
                errors.append(f"Forbidden mod file detected (No Create rule): {pw_file.relative_to(ROOT)}")
                break
        if re.search(r'^\s*name\s*=\s*"Create(\b|:)', content, re.MULTILINE):
            errors.append(f"Forbidden Create mod metadata in: {pw_file.relative_to(ROOT)}")
    return errors


def check_pack_toml() -> list[str]:
    errors: list[str] = []
    pack_toml = PACK_DIR / "pack.toml"
    if not pack_toml.exists():
        errors.append("Missing pack/pack.toml (run packwiz init first).")
        return errors
    content = pack_toml.read_text(encoding="utf-8")
    if 'minecraft = "1.21.1"' not in content:
        errors.append("pack/pack.toml does not target Minecraft 1.21.1.")
    if "neoforge =" not in content:
        errors.append("pack/pack.toml does not configure NeoForge loader.")
    return errors


def check_json_files() -> list[str]:
    errors: list[str] = []
    for json_file in sorted(PACK_DIR.rglob("*.json")):
        try:
            json.loads(json_file.read_text(encoding="utf-8"))
        except json.JSONDecodeError as exc:
            errors.append(f"Invalid JSON in {json_file.relative_to(ROOT)}: {exc}")
    return errors


def check_kubejs_stages(canonical_stages: set[str]) -> list[str]:
    errors: list[str] = []
    if not KUBEJS_DIR.exists():
        return errors
    stage_ref_re = re.compile(r"['\"]((?:tier|tech|magic|magitech|boss|curios)_[a-z0-9_]+)['\"]")
    for js_file in sorted(KUBEJS_DIR.rglob("*.js")):
        text = js_file.read_text(encoding="utf-8", errors="ignore")
        for match in stage_ref_re.finditer(text):
            stage = match.group(1)
            if stage not in canonical_stages:
                errors.append(
                    f"Unknown stage ID '{stage}' in {js_file.relative_to(ROOT)} "
                    f"(not listed in docs/stages_and_tiers.md)"
                )
    return errors


def check_ftbquests_snbt() -> list[str]:
    errors: list[str] = []
    quests_dir = PACK_DIR / "config" / "ftbquests" / "quests"
    if not quests_dir.exists():
        return errors
    for snbt_file in sorted(quests_dir.rglob("*.snbt")):
        for lineno, line in enumerate(snbt_file.read_text(encoding="utf-8", errors="ignore").splitlines(), start=1):
            if "& " in line and "\\\\& " not in line:
                errors.append(
                    f"Unescaped '& ' in FTB Quests SNBT (use \\\\& in SNBT): "
                    f"{snbt_file.relative_to(ROOT)}:{lineno}"
                )
    return errors


def main() -> int:
    canonical = load_canonical_stages()
    errors: list[str] = []
    errors.extend(check_pack_toml())
    errors.extend(check_forbidden_mods())
    errors.extend(check_json_files())
    errors.extend(check_kubejs_stages(canonical))
    errors.extend(check_ftbquests_snbt())

    mod_count = len(list(MODS_DIR.glob("*.pw.toml"))) if MODS_DIR.exists() else 0
    local_jars = len(list(MODS_DIR.glob("*.jar"))) if MODS_DIR.exists() else 0
    print(f"Checked pack: {mod_count} CurseForge mods + {local_jars} local mod(s) tracked, {len(canonical)} canonical stage IDs registered.")

    if errors:
        print("\nValidation FAILED:")
        for err in errors:
            print(f"  - {err}")
        return 1

    print("Validation PASSED!")
    return 0


if __name__ == "__main__":
    sys.exit(main())
