#!/usr/bin/env python3
"""Audit all installed JARs in the CurseForge instance for missing/mismatched Forge dependencies
and optionally dump KubeJS/datapack/mod schemas for verified pack authoring."""

from __future__ import annotations

import json
import re
import sys
import tomllib
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LOCAL_CFG = ROOT / ".synota-local.json"


def get_mods_dir() -> Path:
    if LOCAL_CFG.exists():
        inst = Path(json.loads(LOCAL_CFG.read_text(encoding="utf-8"))["curseforge_instance"])
        return inst / "mods"
    raise SystemExit("Run ./scripts/sync.sh first so .synota-local.json points to your CurseForge instance.")


def extract_mods_from_jar(jar_path: Path) -> tuple[dict[str, str], list[tuple[str, str, str, str]]]:
    """Return ({modId: version}, [(ownerMod, depModId, versionRange, side)])."""
    provided: dict[str, str] = {}
    required: list[tuple[str, str, str, str]] = []

    def inspect_zip(zf: zipfile.ZipFile, source_name: str) -> None:
        manifest_ver = "0.0.0"
        if "META-INF/MANIFEST.MF" in zf.namelist():
            mf = zf.read("META-INF/MANIFEST.MF").decode("utf-8", errors="ignore")
            m = re.search(r"^Implementation-Version:\s*(.+)$", mf, re.MULTILINE)
            if m:
                manifest_ver = m.group(1).strip()

        if "META-INF/mods.toml" in zf.namelist():
            raw = zf.read("META-INF/mods.toml").decode("utf-8", errors="ignore")
            try:
                parsed = tomllib.loads(raw)
            except Exception:
                # Fallback regex parse if non-strict TOML
                for m in re.finditer(r'modId\s*=\s*"([^"]+)"', raw):
                    provided.setdefault(m.group(1), manifest_ver)
                return

            for mod in parsed.get("mods", []):
                mid = mod.get("modId")
                ver = mod.get("version", manifest_ver)
                if ver == "${file.jarVersion}":
                    ver = manifest_ver
                if mid:
                    provided[mid] = str(ver)

            deps_map = parsed.get("dependencies", {})
            if isinstance(deps_map, dict):
                dep_items = deps_map.items()
            elif isinstance(deps_map, list):
                dep_items = [("mod", deps_map)]
            else:
                dep_items = []
            for owner, dep_list in dep_items:
                if not isinstance(dep_list, list):
                    continue
                for dep in dep_list:
                    if isinstance(dep, dict) and dep.get("mandatory", False):
                        required.append(
                            (
                                f"{owner} ({source_name})",
                                dep.get("modId", ""),
                                dep.get("versionRange", "*"),
                                dep.get("side", "BOTH"),
                            )
                        )

        # Also inspect jar-in-jar nested jars (both META-INF/jarjar/ and META-INF/jars/)!
        for name in zf.namelist():
            if (name.startswith("META-INF/jarjar/") or name.startswith("META-INF/jars/")) and name.endswith(".jar"):
                import io

                try:
                    with zipfile.ZipFile(io.BytesIO(zf.read(name))) as inner:
                        inspect_zip(inner, f"{source_name}!{Path(name).name}")
                except Exception:
                    pass

    with zipfile.ZipFile(jar_path) as zf:
        inspect_zip(zf, jar_path.name)
    return provided, required


def main() -> int:
    mods_dir = get_mods_dir()
    all_provided: dict[str, tuple[str, str]] = {
        "minecraft": ("1.20.1", "builtin"),
        "forge": ("47.4.29", "builtin"),
        "javafml": ("47", "builtin"),
    }
    all_required: list[tuple[str, str, str, str]] = []

    jars = sorted(mods_dir.glob("*.jar"))
    for jar in jars:
        prov, req = extract_mods_from_jar(jar)
        for mid, ver in prov.items():
            all_provided[mid] = (ver, jar.name)
        all_required.extend(req)

    print(f"Scanned {len(jars)} JARs -> {len(all_provided)} provided modIds.")

    missing: list[tuple[str, str, str]] = []
    exact_mismatches: list[tuple[str, str, str, str]] = []
    interesting_ranges: list[tuple[str, str, str, str]] = []
    for owner, dep_id, vrange, _side in all_required:
        if dep_id not in all_provided:
            missing.append((owner, dep_id, vrange))
        elif dep_id not in ("minecraft", "forge", "javafml"):
            actual = all_provided[dep_id][0]
            interesting_ranges.append((owner, dep_id, vrange, actual))
            m_exact = re.fullmatch(r"\[([^,\[\]\(\)]+)\]", vrange.strip())
            if m_exact and m_exact.group(1).strip() != actual.strip():
                exact_mismatches.append((owner, dep_id, vrange, actual))

    if missing:
        print("\nMISSING MANDATORY DEPENDENCIES:")
        for owner, dep_id, vrange in missing:
            print(f"  - {owner} requires '{dep_id}' {vrange}")
    else:
        print("\nZero missing mandatory dependencies!")

    if exact_mismatches:
        print("\nEXACT VERSION PIN MISMATCHES (WILL FAIL FORGE BOOT):")
        for owner, dep_id, vrange, actual in exact_mismatches:
            print(f"  - {owner} requires '{dep_id}' {vrange} (installed: {actual})")

    print("\nCross-mod mandatory dependency versions:")
    for owner, dep_id, vrange, actual in sorted(set(interesting_ranges)):
        print(f"  - {owner} -> {dep_id} needs {vrange} (installed: {actual})")

    return 1 if (missing or exact_mismatches) else 0


if __name__ == "__main__":
    sys.exit(main())
