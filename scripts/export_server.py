#!/usr/bin/env python3
"""Build a Proxmox / Pelican ready dedicated Forge 1.20.1 (47.4.29) server pack.

Reads pack/mods/*.pw.toml, strips all `side = "client"` mods, copies server-safe
mods, kubejs/, defaultconfigs/, and server-safe config/, and generates tuned
server.properties, start.sh (Java 17 G1GC), and SERVER_SETUP.md (with Chunky
pre-generation and Verity Oracle env var instructions).

Usage:
  python3 scripts/export_server.py [--out dist/server-pack] [--zip] [--dry-run] [--no-retro64]
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import shutil
import sys
import urllib.parse
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PACK_DIR = ROOT / "pack"
MODS_DIR = PACK_DIR / "mods"
LOCAL_CFG = ROOT / ".synota-local.json"

CLIENT_ONLY_CONFIG_PREFIXES = (
    "aether-client",
    "ambientfog",
    "auroras",
    "badoptimizations",
    "blur-client",
    "cumulus_menus-client",
    "defaultoptions",
    "diorama",
    "DistantHorizons",
    "dynamic_fps",
    "embeddium",
    "entityculling",
    "epicfight-client",
    "immediatelyfast",
    "lightmanscurrency-client",
    "oculus",
    "particular-common",
    "sound_physics_remastered",
    "streamsreflowing-client",
    "supplementaries-client",
    "weatherglass",
)

SERVER_PROPERTIES = """# ScrubNub Synota's Suite — Pre-tuned Co-op Server Properties (4-6 Players)
motd=ScrubNub Synota's Frontier Guild (1.20.1 Forge)
difficulty=normal
gamemode=survival
hardcore=false
pvp=true
max-players=12
# Required for SM64 jumps/cannons, Aether clouds, Hexerei Brooms, MekaSuit & Wing Cap
allow-flight=true
enable-command-block=true
spawn-protection=0
# Prevents watchdog kills during initial modded worldgen or dimension loads
max-tick-time=-1
view-distance=10
simulation-distance=8
sync-chunk-writes=true
entity-broadcast-range-percentage=100
allow-nether=true
online-mode=true
enforce-secure-profile=false
"""

START_SH = """#!/usr/bin/env bash
set -euo pipefail

RAM_MIN="${RAM_MIN:-6G}"
RAM_MAX="${RAM_MAX:-8G}"

# Optional: Set Verity AI companion credentials via environment variables (never commit keys!)
# export SYNOTA_ORACLE_API_KEY="your-gemini-key"
# export SYNOTA_ORACLE_TTS_API_KEY="your-groq-key"

JVM_ARGS=(
  "-Xms${RAM_MIN}"
  "-Xmx${RAM_MAX}"
  "-XX:+UseG1GC"
  "-XX:+ParallelRefProcEnabled"
  "-XX:MaxGCPauseMillis=200"
  "-XX:+UnlockExperimentalVMOptions"
  "-XX:+DisableExplicitGC"
  "-XX:+AlwaysPreTouch"
  "-XX:G1NewSizePercent=30"
  "-XX:G1MaxNewSizePercent=40"
  "-XX:G1HeapRegionSize=8M"
  "-XX:G1ReservePercent=20"
  "-XX:G1HeapWastePercent=5"
  "-XX:G1MixedGCCountTarget=4"
  "-XX:InitiatingHeapOccupancyPercent=15"
  "-XX:G1MixedGCLiveThresholdPercent=90"
  "-XX:G1RSetUpdatingPauseTimePercent=5"
  "-XX:SurvivorRatio=32"
  "-XX:+PerfDisableSharedMem"
  "-XX:MaxTenuringThreshold=1"
)

if [[ ! -f "libraries/net/minecraftforge/forge/1.20.1-47.4.29/unix_args.txt" ]]; then
  echo "Forge 1.20.1-47.4.29 server libraries not found yet."
  echo "Install Forge 47.4.29 server into this directory first (java -jar forge-1.20.1-47.4.29-installer.jar --installServer)."
  exit 1
fi

exec java "${JVM_ARGS[@]}" @libraries/net/minecraftforge/forge/1.20.1-47.4.29/unix_args.txt nogui "$@"
"""

SERVER_SETUP_MD = """# Dedicated Co-op Server Setup (Proxmox / Pelican)

## 1. Forge Version & Java
- **Minecraft:** `1.20.1`
- **Forge:** `47.4.29`
- **Java:** OpenJDK **17** (`6-8 GB` RAM recommended for 4-6 players)

## 2. First Boot & Chunky World Pre-Generation (Highly Recommended)
Because this pack combines **Tectonic + Terralith + Oh The Biomes We've Gone + Streams Reflowing + YUNG's + Dungeons & Taverns + CTOV**, pre-generating spawn before launch night eliminates Day 1 exploration lag and lets **Distant Horizons** players cache clean terrain:

```text
/chunky world minecraft:overworld
/chunky center 0 0
/chunky radius 3000
/chunky start
```

Optional secondary pre-gens once Overworld finishes:
```text
/chunky world minecraft:the_nether
/chunky radius 1200
/chunky start

/chunky world aether:the_aether
/chunky radius 1500
/chunky start
```

Check progress anytime with `/chunky progress` (and `/chunky pause` if players join early).

## 3. Verity AI Companion (Optional)
Set these environment variables in your Pelican Startup panel (never commit keys into git):
- `SYNOTA_ORACLE_API_KEY` — Gemini API key (`gemini-3.5-flash-lite`, 15 RPM default)
- `SYNOTA_ORACLE_TTS_API_KEY` — Groq API key (`canopylabs/orpheus-v1-english`, voice `daniel`)
- Or switch to single-key Gemini voice in-game with `/oracle setvoice gemini Charon`.

## 4. Super Mario 64 Dimension (`mario64_dimension` + `retro64`)
- Both `mario64_dimension-1.0.0.jar` and `retro64-1.2.4-forge-1.20.1.jar` are server-side safe (`allow-flight=true` is pre-enabled in `server.properties`).
- Each player who wants authentic 1996 Mario physics & N64 ROM textures drops their own legally owned US ROM at `mods/baserom.us.z64` on their client (zero ROM data is needed on the server!).
"""


def parse_pw_toml(path: Path) -> dict[str, str]:
    data: dict[str, str] = {}
    section = ""
    for raw in path.read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if not line or line.startswith("#"):
            continue
        sm = re.match(r"^\[([^\]]+)\]$", line)
        if sm:
            section = sm.group(1).strip()
            continue
        km = re.match(r'^([A-Za-z0-9_-]+)\s*=\s*(.+)$', line)
        if not km:
            continue
        k, v = km.group(1), km.group(2).strip()
        if (v.startswith('"') and v.endswith('"')) or (v.startswith("'") and v.endswith("'")):
            v = v[1:-1]
        data[f"{section}.{k}" if section else k] = v
    return data


def resolve_cf_mods_dir(cli_arg: str | None) -> Path | None:
    if cli_arg:
        p = Path(cli_arg).expanduser().resolve()
        return p / "mods" if (p / "mods").is_dir() else p
    if LOCAL_CFG.exists():
        try:
            inst = json.loads(LOCAL_CFG.read_text(encoding="utf-8")).get("curseforge_instance")
            if inst and (Path(inst) / "mods").is_dir():
                return Path(inst) / "mods"
        except Exception:
            pass
    default = (
        Path.home()
        / "Documents"
        / "curseforge"
        / "minecraft"
        / "Instances"
        / "ScrubNub Synota's Super Slimy Scientifically Sanctimonious Suite of Mods"
        / "mods"
    )
    return default if default.is_dir() else None


def is_client_only_config(name: str) -> bool:
    return any(name.startswith(pref) for pref in CLIENT_ONLY_CONFIG_PREFIXES)


def download_cf_jar(meta: dict[str, str], dest: Path) -> bool:
    fid_str = meta.get("update.curseforge.file-id", "")
    filename = meta.get("filename", "")
    if not fid_str.isdigit() or not filename:
        return False
    fid = int(fid_str)
    major = fid // 1000
    minor = fid % 1000
    url = f"https://edge.forgecdn.net/files/{major}/{minor}/{urllib.parse.quote(filename)}"
    dest.parent.mkdir(parents=True, exist_ok=True)
    req = urllib.request.Request(url, headers={"User-Agent": "SynotaServerExporter/1.0"})
    try:
        with urllib.request.urlopen(req, timeout=30) as resp:
            dest.write_bytes(resp.read())
        return dest.is_file() and dest.stat().st_size > 0
    except Exception as exc:
        print(f"  [FAIL] Could not download {filename} from {url}: {exc}", file=sys.stderr)
        return False


def main() -> int:
    parser = argparse.ArgumentParser(description="Export dedicated Forge 1.20.1 server pack")
    parser.add_argument("--out", default=str(ROOT / "dist" / "server-pack"), help="Output directory")
    parser.add_argument("--cf-instance", default=None, help="CurseForge instance dir for local JAR cache")
    parser.add_argument("--zip", action="store_true", help="Also package dist/scrubnub-synota-server.zip")
    parser.add_argument("--no-retro64", action="store_true", help="Skip bundling retro64-1.2.4-forge-1.20.1.jar")
    parser.add_argument("--dry-run", action="store_true", help="Print server mod/config inventory without writing")
    args = parser.parse_args()

    cf_mods_dir = resolve_cf_mods_dir(args.cf_instance)
    server_cache_dir = ROOT / "dist" / ".server-mod-cache"
    server_mods: list[tuple[str, str, Path | None, dict[str, str] | None]] = []
    skipped_client: list[str] = []
    server_only_fetch: list[str] = []
    missing_jars: list[str] = []

    for pw in sorted(MODS_DIR.glob("*.pw.toml")):
        meta = parse_pw_toml(pw)
        side = meta.get("side", "both").lower()
        filename = meta.get("filename", "")
        if side == "client":
            skipped_client.append(f"{pw.stem} ({filename})")
            continue
        src = None
        if cf_mods_dir and filename and (cf_mods_dir / filename).is_file():
            src = cf_mods_dir / filename
        elif filename and (server_cache_dir / filename).is_file():
            src = server_cache_dir / filename
        if src is None:
            if side == "server":
                server_only_fetch.append(f"{pw.stem} ({filename})")
            else:
                missing_jars.append(filename)
        server_mods.append((pw.stem, filename, src, meta))

    local_jars = sorted(MODS_DIR.glob("*.jar"))
    for lj in local_jars:
        server_mods.append((lj.stem, lj.name, lj, None))

    if not args.no_retro64 and cf_mods_dir:
        retro = cf_mods_dir / "retro64-1.2.4-forge-1.20.1.jar"
        if retro.is_file():
            server_mods.append(("retro64", retro.name, retro, None))

    print(f"Server mods selected : {len(server_mods)}")
    print(f"Client mods excluded : {len(skipped_client)}")
    if server_only_fetch:
        print(f"Server-only mods (auto-fetched on export): {len(server_only_fetch)}")
        for s in server_only_fetch:
            print(f"  - {s}")
    if missing_jars:
        print(f"WARNING: {len(missing_jars)} server JAR(s) missing from CurseForge cache (run ./scripts/sync.sh first):")
        for m in missing_jars[:10]:
            print(f"  - {m}")

    if args.dry_run:
        print("\nExcluded client-only mods:")
        for s in skipped_client:
            print(f"  - {s}")
        return 0 if not missing_jars else 1

    if missing_jars:
        print("Aborting export because server JARs are missing from cache.", file=sys.stderr)
        return 1

    out_dir = Path(args.out).resolve()
    if out_dir.exists():
        shutil.rmtree(out_dir)
    (out_dir / "mods").mkdir(parents=True, exist_ok=True)
    (out_dir / "config").mkdir(parents=True, exist_ok=True)

    # 1. Copy (or fetch server-only) JARs
    for _, filename, src, meta in server_mods:
        if src is None and meta is not None:
            cached = server_cache_dir / filename
            if not download_cf_jar(meta, cached):
                return 1
            src = cached
        assert src is not None
        shutil.copy2(src, out_dir / "mods" / filename)

    # 2. Copy kubejs & defaultconfigs
    shutil.copytree(PACK_DIR / "kubejs", out_dir / "kubejs")
    if (PACK_DIR / "defaultconfigs").is_dir():
        shutil.copytree(PACK_DIR / "defaultconfigs", out_dir / "defaultconfigs")

    # 3. Copy server-safe configs (never copy secrets like synota_oracle-server.toml)
    copied_cfgs = 0
    for entry in sorted((PACK_DIR / "config").iterdir()):
        if entry.name == "synota_oracle-server.toml" or is_client_only_config(entry.name):
            continue
        dst = out_dir / "config" / entry.name
        if entry.is_dir():
            shutil.copytree(entry, dst)
        else:
            shutil.copy2(entry, dst)
        copied_cfgs += 1

    # 4. Write server.properties, start.sh, SERVER_SETUP.md
    (out_dir / "server.properties").write_text(SERVER_PROPERTIES, encoding="utf-8")
    start_path = out_dir / "start.sh"
    start_path.write_text(START_SH, encoding="utf-8")
    start_path.chmod(0o755)
    (out_dir / "SERVER_SETUP.md").write_text(SERVER_SETUP_MD, encoding="utf-8")

    print(f"\nExported dedicated server pack to: {out_dir}")
    print(f"  - mods/          : {len(server_mods)} server JARs ({len(skipped_client)} client-only mods stripped)")
    print(f"  - config/        : {copied_cfgs} server-safe entries")
    print(f"  - kubejs/        : copied")
    print(f"  - defaultconfigs/: copied")
    print(f"  - server.properties, start.sh, SERVER_SETUP.md generated")

    if args.zip:
        zip_path = ROOT / "dist" / "scrubnub-synota-server.zip"
        if zip_path.exists():
            zip_path.unlink()
        with zipfile.ZipFile(zip_path, "w", compression=zipfile.ZIP_DEFLATED) as zf:
            for root_p, _, files in os.walk(out_dir):
                for fn in sorted(files):
                    fp = Path(root_p) / fn
                    zf.write(fp, fp.relative_to(out_dir))
        size_mb = zip_path.stat().st_size / (1024 * 1024)
        print(f"Packaged server archive: {zip_path} ({size_mb:.1f} MB)")

    return 0


if __name__ == "__main__":
    sys.exit(main())
