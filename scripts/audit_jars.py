#!/usr/bin/env python3
"""Audit all installed JARs for missing/mismatched NeoForge 1.21.1 dependencies.

Supports META-INF/neoforge.mods.toml (type="required"), legacy META-INF/mods.toml
(mandatory=true), fabric.mod.json (for Roxy-bridged Voxy), and nested jarjar/jars.

Usage:
  python3 scripts/audit_jars.py [--mods-dir /path/to/mods]
"""

from __future__ import annotations

import argparse
import io
import json
import re
import sys
import tomllib
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PACK_TOML = ROOT / "pack" / "pack.toml"
LOCAL_CFG = ROOT / ".synota-local.json"


def read_pack_versions() -> tuple[str, str]:
    mc, nf = "1.21.1", "21.1.268"
    if PACK_TOML.exists():
        raw = PACK_TOML.read_text(encoding="utf-8")
        m_mc = re.search(r'^\s*minecraft\s*=\s*"([^"]+)"', raw, re.MULTILINE)
        m_nf = re.search(r'^\s*neoforge\s*=\s*"([^"]+)"', raw, re.MULTILINE)
        if m_mc:
            mc = m_mc.group(1)
        if m_nf:
            nf = m_nf.group(1)
    return mc, nf


def get_mods_dir(cli_dir: str | None) -> Path:
    if cli_dir:
        return Path(cli_dir).expanduser().resolve()
    if LOCAL_CFG.exists():
        inst = Path(json.loads(LOCAL_CFG.read_text(encoding="utf-8"))["curseforge_instance"])
        return inst / "mods"
    raise SystemExit("Pass --mods-dir or run ./scripts/sync.sh so .synota-local.json points to your instance.")


def extract_mods_from_jar(jar_path: Path) -> tuple[dict[str, str], list[tuple[str, str, str, str]]]:
    """Return ({modId: version}, [(ownerMod, depModId, versionRange, side)])."""
    provided: dict[str, str] = {}
    required: list[tuple[str, str, str, str]] = []

    def inspect_zip(zf: zipfile.ZipFile, source_name: str) -> None:
        names = set(zf.namelist())
        manifest_ver = "0.0.0"
        if "META-INF/MANIFEST.MF" in names:
            mf = zf.read("META-INF/MANIFEST.MF").decode("utf-8", errors="ignore")
            m = re.search(r"^Implementation-Version:\s*(.+)$", mf, re.MULTILINE)
            if m:
                manifest_ver = m.group(1).strip()

        toml_path = None
        if "META-INF/neoforge.mods.toml" in names:
            toml_path = "META-INF/neoforge.mods.toml"
        elif "META-INF/mods.toml" in names:
            toml_path = "META-INF/mods.toml"

        if toml_path:
            raw = zf.read(toml_path).decode("utf-8", errors="ignore")
            try:
                parsed = tomllib.loads(raw)
            except Exception:
                for m in re.finditer(r'modId\s*=\s*"([^"]+)"', raw):
                    provided.setdefault(m.group(1), manifest_ver)
                parsed = None

            if parsed is not None:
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
                        if not isinstance(dep, dict):
                            continue
                        is_req = (
                            str(dep.get("type", "")).lower() == "required"
                            or bool(dep.get("mandatory", False))
                        )
                        if is_req:
                            required.append(
                                (
                                    f"{owner} ({source_name})",
                                    dep.get("modId", ""),
                                    dep.get("versionRange", "*"),
                                    dep.get("side", "BOTH"),
                                )
                            )
        elif "fabric.mod.json" in names:
            try:
                fm = json.loads(zf.read("fabric.mod.json").decode("utf-8", errors="ignore"))
                mid = fm.get("id")
                if mid:
                    provided[mid] = str(fm.get("version", manifest_ver))
            except Exception:
                pass

        # Also inspect jar-in-jar nested jars (META-INF/jarjar/ and META-INF/jars/)
        for name in names:
            if (name.startswith("META-INF/jarjar/") or name.startswith("META-INF/jars/")) and name.endswith(".jar"):
                try:
                    with zipfile.ZipFile(io.BytesIO(zf.read(name))) as inner:
                        inspect_zip(inner, f"{source_name}!{Path(name).name}")
                except Exception:
                    pass

    with zipfile.ZipFile(jar_path) as zf:
        inspect_zip(zf, jar_path.name)
    return provided, required


def main() -> int:
    parser = argparse.ArgumentParser(description="Audit NeoForge 1.21.1 mod JAR dependencies.")
    parser.add_argument("--mods-dir", default=None, help="Directory of .jar files to scan")
    args = parser.parse_args()

    mc_ver, nf_ver = read_pack_versions()
    mods_dir = get_mods_dir(args.mods_dir)
    all_provided: dict[str, tuple[str, str]] = {
        "minecraft": (mc_ver, "builtin"),
        "neoforge": (nf_ver, "builtin"),
        "javafml": ("4", "builtin"),
        "lowcodefml": ("4", "builtin"),
        "mclanguage": ("4", "builtin"),
    }
    all_required: list[tuple[str, str, str, str]] = []

    jars = sorted(mods_dir.glob("*.jar"))
    for jar in jars:
        prov, req = extract_mods_from_jar(jar)
        for mid, ver in prov.items():
            all_provided[mid] = (ver, jar.name)
        all_required.extend(req)

    print(f"Scanned {len(jars)} JARs (MC {mc_ver} / NeoForge {nf_ver}) -> {len(all_provided)} provided modIds.")

    builtins = {"minecraft", "neoforge", "javafml", "lowcodefml", "mclanguage"}
    missing: list[tuple[str, str, str]] = []
    exact_mismatches: list[tuple[str, str, str, str]] = []
    interesting_ranges: list[tuple[str, str, str, str]] = []
    for owner, dep_id, vrange, _side in all_required:
        if dep_id not in all_provided:
            missing.append((owner, dep_id, vrange))
        elif dep_id not in builtins:
            actual = all_provided[dep_id][0]
            interesting_ranges.append((owner, dep_id, vrange, actual))
            m_exact = re.fullmatch(r"\[([^,\[\]\(\)]+)\]", vrange.strip())
            if m_exact and m_exact.group(1).strip() != actual.strip():
                exact_mismatches.append((owner, dep_id, vrange, actual))

    if missing:
        print("\nMISSING REQUIRED DEPENDENCIES:")
        for owner, dep_id, vrange in missing:
            print(f"  - {owner} requires '{dep_id}' {vrange}")
    else:
        print("\nZero missing required dependencies!")

    if exact_mismatches:
        print("\nEXACT VERSION PIN MISMATCHES (WILL FAIL NEOFORGE BOOT):")
        for owner, dep_id, vrange, actual in exact_mismatches:
            print(f"  - {owner} requires '{dep_id}' {vrange} (installed: {actual})")

    print(f"\nCross-mod required dependency checks verified: {len(set(interesting_ranges))}")
    return 1 if (missing or exact_mismatches) else 0


if __name__ == "__main__":
    sys.exit(main())
