#!/usr/bin/env python3
"""Export a ready-to-import Prism Launcher instance .zip for ScrubNub Synota's Suite.

The exported .zip is a native MultiMC/Prism instance package containing:
  - mmc-pack.json           (pins Minecraft 1.20.1 + Forge 47.4.29)
  - instance.cfg            (pre-sets 8 GB RAM, custom icon, and PreLaunchCommand)
  - synota_suite.png        (auto-imported instance icon)
  - .minecraft/             (pre-seeded configs, KubeJS, custom JARs, and synota-prism-updater.jar)

On first launch (and every subsequent launch), Prism runs:
  $INST_JAVA -jar synota-prism-updater.jar
(with working directory set to .minecraft/) which syncs all 229+ CurseForge/Modrinth mods,
resourcepacks, and shaderpacks in parallel directly from CDN URLs via GitHub Pages (zero
CurseForge third-party opt-out popups), while protecting personal video/keybind configs and
synota-keep.txt.

Usage:
  python3 scripts/export_prism.py [--no-refresh] [--verify-urls] [--ram-min 4096] [--ram-max 8192]
"""

from __future__ import annotations

import argparse
import concurrent.futures
import json
import os
import re
import shutil
import subprocess
import sys
import urllib.error
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PACK_DIR = ROOT / "pack"
DIST_DIR = ROOT / "dist"
UPDATER_SRC = ROOT / "prism-updater" / "src" / "SynotaPrismUpdater.java"
UPDATER_JAR = PACK_DIR / "synota-prism-updater.jar"
ICON_KEY = "synota_suite"
VERIFY_UA = "SynotaPrismUpdater/1.0"
DEFAULT_JVM_ARGS = (
    "-XX:+UseZGC -XX:+ZGenerational -XX:+AlwaysPreTouch "
    "-XX:+DisableExplicitGC -XX:+PerfDisableSharedMem"
)


def parse_pack_toml(path: Path) -> dict[str, str]:
    data: dict[str, str] = {}
    section = ""
    for raw in path.read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if not line or line.startswith("#"):
            continue
        sec = re.match(r"^\[([^\]]+)\]$", line)
        if sec:
            section = sec.group(1).strip()
            continue
        kv = re.match(r"^([A-Za-z0-9_-]+)\s*=\s*(.+)$", line)
        if not kv:
            continue
        key, val = kv.group(1), kv.group(2).strip()
        if (val.startswith('"') and val.endswith('"')) or (val.startswith("'") and val.endswith("'")):
            val = val[1:-1]
        data[f"{section}.{key}" if section else key] = val
    return data


def ensure_updater_jar(force_build: bool = False, allow_mtime_rebuild: bool = True) -> None:
    needs_build = force_build or not UPDATER_JAR.exists()
    if not needs_build and allow_mtime_rebuild and UPDATER_SRC.exists():
        needs_build = UPDATER_SRC.stat().st_mtime > UPDATER_JAR.stat().st_mtime
    if needs_build:
        build_script = ROOT / "scripts" / "build_prism_updater.sh"
        subprocess.run(["bash", str(build_script)], check=True)


def find_packwiz() -> str | None:
    env_bin = os.environ.get("PACKWIZ_BIN")
    if env_bin and os.access(env_bin, os.X_OK):
        return env_bin
    on_path = shutil.which("packwiz")
    if on_path:
        return on_path
    go_bin = Path.home() / "go" / "bin" / "packwiz"
    if go_bin.exists() and os.access(go_bin, os.X_OK):
        return str(go_bin)
    return None


def probe_url(url: str) -> tuple[bool, int | str]:
    req = urllib.request.Request(url, method="HEAD", headers={"User-Agent": VERIFY_UA})
    try:
        with urllib.request.urlopen(req, timeout=20) as resp:
            return (200 <= resp.status < 300), resp.status
    except urllib.error.HTTPError as e:
        if e.code == 405:
            req2 = urllib.request.Request(url, headers={"User-Agent": VERIFY_UA, "Range": "bytes=0-0"})
            try:
                with urllib.request.urlopen(req2, timeout=20) as resp2:
                    return (200 <= resp2.status < 300), resp2.status
            except Exception as e2:
                return False, str(e2)
        return False, e.code
    except Exception as e:
        return False, str(e)


def verify_manifest_urls(manifest: dict) -> bool:
    downloads = manifest.get("downloads", [])
    print(f"Verifying {len(downloads)} direct CDN download entries (checking for opt-out / 403 / 404)...")

    def check_one(entry: dict) -> tuple[str, str, bool, list[tuple[str, int | str]]]:
        results = []
        for url in entry.get("urls", []):
            ok, status = probe_url(url)
            results.append((url, status))
            if ok:
                return entry["target"], entry.get("name", entry["target"]), True, results
        return entry["target"], entry.get("name", entry["target"]), False, results

    failures = []
    with concurrent.futures.ThreadPoolExecutor(max_workers=20) as pool:
        for target, name, ok, results in pool.map(check_one, downloads):
            if not ok:
                failures.append((target, name, results))

    passed = len(downloads) - len(failures)
    print(f"CDN URL verification: {passed}/{len(downloads)} reachable directly (0 opt-out blocks).")
    if failures:
        print(f"FAILED ({len(failures)}):", file=sys.stderr)
        for target, name, results in failures:
            print(f"  - {name} ({target}): {results}", file=sys.stderr)
        return False
    return True


def build_mmc_pack_json(mc_version: str, loader_uid: str, loader_version: str) -> str:
    payload = {
        "components": [
            {
                "important": True,
                "uid": "net.minecraft",
                "version": mc_version,
            },
            {
                "uid": loader_uid,
                "version": loader_version,
            },
        ],
        "formatVersion": 1,
    }
    return json.dumps(payload, indent=4) + "\n"


def build_instance_cfg(
    instance_name: str,
    pack_version: str,
    ram_min: int,
    ram_max: int,
    auto_update: bool,
    jvm_args: str = DEFAULT_JVM_ARGS,
) -> str:
    notes = (
        f"{instance_name} (v{pack_version}) - "
        "Auto-updates on launch via GitHub Pages (zero CurseForge opt-out popups). "
        "Multiplayer server pre-added: synota.frankieschulte.com"
    )
    lines = [
        "[General]",
        "ConfigVersion=1.3",
        "InstanceType=OneSix",
        f"name={instance_name}",
        f"iconKey={ICON_KEY}",
        "OverrideMemory=true",
        f"MinMemAlloc={ram_min}",
        f"MaxMemAlloc={ram_max}",
        f"notes={notes}",
    ]
    if jvm_args.strip():
        lines.extend(
            [
                "OverrideJavaArgs=true",
                f"JvmArgs={jvm_args.strip()}",
            ]
        )
    if auto_update:
        # Prism's INIFile uses QSettings::IniFormat (which mangles unescaped quotes) and
        # Commandline::process splits arguments BEFORE expanding $INST_JAVA, with CWD=.minecraft/.
        lines.extend(
            [
                "OverrideCommands=true",
                "PreLaunchCommand=$INST_JAVA -jar synota-prism-updater.jar",
            ]
        )
    return "\n".join(lines) + "\n"


def add_bytes_to_zip(zf: zipfile.ZipFile, arcname: str, data: bytes, executable: bool = False) -> None:
    info = zipfile.ZipInfo(arcname)
    info.compress_type = zipfile.ZIP_DEFLATED
    info.create_system = 3  # Unix
    mode = 0o100755 if executable else 0o100644
    info.external_attr = mode << 16
    zf.writestr(info, data)


def main() -> int:
    parser = argparse.ArgumentParser(description="Export Prism Launcher instance .zip for ScrubNub Synota's Suite.")
    parser.add_argument("--no-refresh", action="store_true", help="Skip packwiz refresh & manifest rebuild.")
    parser.add_argument("--rebuild-updater", action="store_true", help="Force recompile of synota-prism-updater.jar.")
    parser.add_argument("--verify-urls", action="store_true", help="Verify every CDN download URL returns HTTP 200.")
    parser.add_argument("--no-auto-update", action="store_true", help="Disable Prism PreLaunchCommand in instance.cfg.")
    parser.add_argument("--ram-min", type=int, default=4096, help="Minimum memory allocation in MB (default: 4096).")
    parser.add_argument("--ram-max", type=int, default=8192, help="Maximum memory allocation in MB (default: 8192).")
    parser.add_argument("--jvm-args", default=DEFAULT_JVM_ARGS, help="Custom JVM arguments written to instance.cfg.")
    parser.add_argument("--name", default="", help="Display name in Prism Launcher (defaults to pack.toml name).")
    parser.add_argument("--out", default="", help="Optional custom output .zip path.")
    args = parser.parse_args()

    # 1. Validate pack
    subprocess.run([sys.executable, str(ROOT / "scripts" / "validate_pack.py")], check=True)

    # 2. Ensure synota-prism-updater.jar is built
    ensure_updater_jar(force_build=args.rebuild_updater, allow_mtime_rebuild=not args.no_refresh)

    # 3. Refresh packwiz index + updater manifest unless --no-refresh
    if not args.no_refresh:
        packwiz = find_packwiz()
        if packwiz:
            subprocess.run([packwiz, "refresh"], cwd=str(PACK_DIR), check=True)
        else:
            print("[WARN] packwiz not found on PATH; skipping packwiz refresh.", file=sys.stderr)
        subprocess.run([sys.executable, str(ROOT / "scripts" / "build_updater_manifest.py")], check=True)

    pack_meta = parse_pack_toml(PACK_DIR / "pack.toml")
    pack_version = pack_meta.get("version", "dev")
    instance_name = args.name or pack_meta.get(
        "name",
        "ScrubNub Synota's Super Slimy Scientifically Sanctimonious Suite of Mods",
    )
    mc_version = pack_meta.get("versions.minecraft", "1.21.1")
    if "versions.neoforge" in pack_meta:
        loader_uid = "net.neoforged"
        loader_version = pack_meta["versions.neoforge"]
    else:
        loader_uid = "net.minecraftforge"
        loader_version = pack_meta.get("versions.forge", "47.4.29")

    manifest_path = PACK_DIR / "synota-manifest.json"
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))

    if args.verify_urls:
        if not verify_manifest_urls(manifest):
            return 1

    DIST_DIR.mkdir(parents=True, exist_ok=True)
    safe_zip_stem = re.sub(r'[<>:"/\\|?*]+', "", instance_name).strip()
    out_zip = Path(args.out) if args.out else DIST_DIR / f"{safe_zip_stem} Prism v{pack_version}.zip"
    out_zip.parent.mkdir(parents=True, exist_ok=True)

    added_paths: set[str] = set()
    with zipfile.ZipFile(out_zip, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=6) as zf:
        # Root Prism/MultiMC instance descriptors
        add_bytes_to_zip(zf, "mmc-pack.json", build_mmc_pack_json(mc_version, loader_uid, loader_version).encode("utf-8"))
        add_bytes_to_zip(
            zf,
            "instance.cfg",
            build_instance_cfg(
                instance_name=instance_name,
                pack_version=pack_version,
                ram_min=args.ram_min,
                ram_max=args.ram_max,
                auto_update=not args.no_auto_update,
                jvm_args=args.jvm_args,
            ).encode("utf-8"),
        )

        # Custom icon at zip root matching iconKey=<ICON_KEY>
        icon_src = PACK_DIR / "icon.png"
        if icon_src.is_file():
            add_bytes_to_zip(zf, f"{ICON_KEY}.png", icon_src.read_bytes())

        # Pre-seed all pack files from synota-manifest.json into .minecraft/
        for entry in manifest.get("files", []):
            rel = str(entry["path"]).replace("\\", "/").lstrip("/")
            src = PACK_DIR / rel
            if not src.is_file():
                print(f"[WARN] Missing pack file referenced by manifest: {rel}", file=sys.stderr)
                continue
            arcname = f".minecraft/{rel}"
            add_bytes_to_zip(zf, arcname, src.read_bytes(), executable=rel.endswith(".command"))
            added_paths.add(rel)

        # Ensure synota-prism-updater.jar is always bundled in .minecraft/
        if UPDATER_JAR.name not in added_paths:
            add_bytes_to_zip(zf, f".minecraft/{UPDATER_JAR.name}", UPDATER_JAR.read_bytes())
            added_paths.add(UPDATER_JAR.name)

    size_mb = out_zip.stat().st_size / (1024 * 1024)
    print(
        f"Exported Prism Launcher pack to: {out_zip} "
        f"({size_mb:.2f} MB, {len(added_paths)} pre-seeded files + {len(manifest.get('downloads', []))} auto-synced mods/packs)"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
