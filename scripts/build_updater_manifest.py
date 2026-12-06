#!/usr/bin/env python3
"""Generate pack/synota-manifest.json for the 1-click CurseForge GitHub updater.

Reads pack/pack.toml, pack/index.toml, and all client/both *.pw.toml manifests to
produce a single compact JSON manifest (~70 KB) that Windows PowerShell and macOS
updaters can fetch in one HTTP request without needing TOML parsers or CurseForge API keys.

Usage:
  python3 scripts/build_updater_manifest.py
"""

from __future__ import annotations

import hashlib
import json
import re
import sys
import urllib.parse
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PACK_DIR = ROOT / "pack"
OUT_PATH = PACK_DIR / "synota-manifest.json"

# Default personal/client config paths that are seeded if missing,
# and NEVER overwritten once a player already has them.
DEFAULT_PROTECTED_PATHS = [
    "synota-keep.txt",
    "options.txt",
    "servers.dat",
    "config/voxy-config.json",
    "config/roxy-compat.json",
    "config/roxy-fog.json",
    "config/sodium-options.json",
    "config/sodium-extra-options.json",
    "config/iris.properties",
    "config/epicfight-client.toml",
    "config/moreculling.toml",
    "config/lambdynamiclights.toml",
    "config/dynamic_fps.json",
    "config/sound_physics_remastered/**",
    "config/presencefootsteps/**",
    "config/blur-client.toml",
    "config/aether-client.toml",
    "config/cumulus_menus-client.toml",
    "config/supplementaries-client.toml",
    "config/streamsreflowing-client.properties",
    "config/lightmanscurrency-client.txt",
    "config/particular-common.toml",
    "config/weatherglass.properties",
    "config/ambientfog/**",
    "config/absoluteafkcinema-client.json",
    "diorama/config.json",
]


def parse_simple_toml(path: Path) -> dict[str, str]:
    """Minimal zero-dependency parser for flat/sectioned packwiz TOML files."""
    data: dict[str, str] = {}
    section = ""
    for raw_line in path.read_text(encoding="utf-8").splitlines():
        line = raw_line.strip()
        if not line or line.startswith("#"):
            continue
        sec_match = re.match(r"^\[([^\]]+)\]$", line)
        if sec_match:
            section = sec_match.group(1).strip()
            continue
        kv_match = re.match(r"^([A-Za-z0-9_-]+)\s*=\s*(.+)$", line)
        if not kv_match:
            continue
        key, val = kv_match.group(1), kv_match.group(2).strip()
        if (val.startswith('"') and val.endswith('"')) or (val.startswith("'") and val.endswith("'")):
            val = val[1:-1]
        full_key = f"{section}.{key}" if section else key
        data[full_key] = val
    return data


def parse_index_toml(path: Path) -> list[dict[str, object]]:
    """Parse pack/index.toml [[files]] entries."""
    entries: list[dict[str, object]] = []
    current: dict[str, object] | None = None
    for raw_line in path.read_text(encoding="utf-8").splitlines():
        line = raw_line.strip()
        if not line or line.startswith("#"):
            continue
        if line == "[[files]]":
            if current:
                entries.append(current)
            current = {"metafile": False}
            continue
        if current is None:
            continue
        kv_match = re.match(r"^([A-Za-z0-9_-]+)\s*=\s*(.+)$", line)
        if not kv_match:
            continue
        key, val = kv_match.group(1), kv_match.group(2).strip()
        if val == "true":
            current[key] = True
        elif val == "false":
            current[key] = False
        elif (val.startswith('"') and val.endswith('"')) or (val.startswith("'") and val.endswith("'")):
            current[key] = val[1:-1]
        else:
            current[key] = val
    if current:
        entries.append(current)
    return entries


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest().lower()


def build_candidate_urls(meta: dict[str, str]) -> list[str]:
    urls: list[str] = []
    direct = meta.get("download.url")
    if direct:
        urls.append(direct)

    file_id_str = meta.get("update.curseforge.file-id")
    filename = meta.get("filename")
    if file_id_str and filename:
        file_id = int(file_id_str)
        major = file_id // 1000
        minor = file_id % 1000
        quoted = urllib.parse.quote(filename)
        urls.append(f"https://mediafilez.forgecdn.net/files/{major}/{minor}/{quoted}")
        urls.append(f"https://edge.forgecdn.net/files/{major}/{minor}/{quoted}")
    return urls


def main() -> int:
    pack_toml_path = PACK_DIR / "pack.toml"
    index_toml_path = PACK_DIR / "index.toml"
    if not pack_toml_path.exists() or not index_toml_path.exists():
        print("Error: pack/pack.toml or pack/index.toml missing.", file=sys.stderr)
        return 1

    pack_meta = parse_simple_toml(pack_toml_path)
    index_entries = parse_index_toml(index_toml_path)

    files_list: list[dict[str, str]] = []
    downloads_list: list[dict[str, object]] = []

    for entry in index_entries:
        rel_file = str(entry.get("file", "")).replace("\\", "/")
        if not rel_file or rel_file == "synota-manifest.json":
            continue
        is_meta = bool(entry.get("metafile", False)) or rel_file.endswith(".pw.toml")
        full_path = PACK_DIR / rel_file
        if not full_path.exists():
            print(f"Warning: index entry missing on disk: {rel_file}", file=sys.stderr)
            continue

        if is_meta:
            meta = parse_simple_toml(full_path)
            side = meta.get("side", "both").lower()
            if side == "server":
                continue
            filename = meta.get("filename")
            if not filename:
                continue
            urls = build_candidate_urls(meta)
            if not urls:
                print(f"Warning: no download URLs for {rel_file}", file=sys.stderr)
                continue
            parent_dir = str(Path(rel_file).parent).replace("\\", "/")
            target_path = f"{parent_dir}/{filename}" if parent_dir and parent_dir != "." else filename
            downloads_list.append(
                {
                    "name": meta.get("name", filename),
                    "target": target_path,
                    "hash": meta.get("download.hash", "").lower(),
                    "algo": meta.get("download.hash-format", "sha1").lower(),
                    "urls": urls,
                }
            )
        else:
            file_hash = str(entry.get("hash", "")).lower() or sha256_file(full_path)
            files_list.append(
                {
                    "path": rel_file,
                    "sha256": file_hash,
                }
            )

    files_list.sort(key=lambda x: x["path"])
    downloads_list.sort(key=lambda x: str(x["target"]))

    loader_ver = pack_meta.get("versions.neoforge") or pack_meta.get("versions.forge", "21.1.268")
    loader_name = "neoforge" if "versions.neoforge" in pack_meta else "forge"

    manifest = {
        "schema_version": 1,
        "pack_name": pack_meta.get("name", "Synota Modpack"),
        "version": pack_meta.get("version", "0.0.0"),
        "minecraft": pack_meta.get("versions.minecraft", "1.21.1"),
        "loader": loader_name,
        "neoforge": loader_ver,
        "forge": loader_ver,
        "protected_paths": DEFAULT_PROTECTED_PATHS,
        "files": files_list,
        "downloads": downloads_list,
    }

    OUT_PATH.write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    print(
        f"Built {OUT_PATH.relative_to(ROOT)} (v{manifest['version']}): "
        f"{len(files_list)} pack files, {len(downloads_list)} client downloads, "
        f"{len(DEFAULT_PROTECTED_PATHS)} protected config rules."
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
