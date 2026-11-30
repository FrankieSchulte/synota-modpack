#!/usr/bin/env python3
"""Option A Dev Loop: Live-symlink repo pack assets + fast incremental mod sync into a CurseForge instance.

Usage:
  ./scripts/sync.sh [--instance "/path/to/CurseForge/Instance"] [--links-only] [--mods-only] [--strict-mods]
"""

from __future__ import annotations

import argparse
import concurrent.futures
import hashlib
import json
import os
import re
import shutil
import sys
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PACK_DIR = ROOT / "pack"
MODS_MANIFEST_DIR = PACK_DIR / "mods"
LOCAL_CFG = ROOT / ".synota-local.json"

DEFAULT_INSTANCE_CANDIDATES = [
    Path.home()
    / "Documents"
    / "curseforge"
    / "minecraft"
    / "Instances"
    / "ScrubNub Synota's Super Slimy Scientifically Sanctimonious Suite of Mods",
    Path.home()
    / "curseforge"
    / "minecraft"
    / "Instances"
    / "ScrubNub Synota's Super Slimy Scientifically Sanctimonious Suite of Mods",
]

USER_AGENT = "SynotaModpackSync/1.0 (+https://github.com/synota-modpack)"


def parse_pw_toml(path: Path) -> dict[str, str]:
    """Minimal zero-dependency parser for packwiz .pw.toml files."""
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
        kv_match = re.match(r'^([A-Za-z0-9_-]+)\s*=\s*(.+)$', line)
        if not kv_match:
            continue
        key, val = kv_match.group(1), kv_match.group(2).strip()
        if (val.startswith('"') and val.endswith('"')) or (val.startswith("'") and val.endswith("'")):
            val = val[1:-1]
        full_key = f"{section}.{key}" if section else key
        data[full_key] = val
    return data


def resolve_instance_dir(cli_arg: str | None) -> Path:
    if cli_arg:
        p = Path(cli_arg).expanduser().resolve()
        LOCAL_CFG.write_text(json.dumps({"curseforge_instance": str(p)}, indent=2) + "\n", encoding="utf-8")
        return p

    env_val = os.environ.get("SYNOTA_CF_INSTANCE")
    if env_val:
        return Path(env_val).expanduser().resolve()

    if LOCAL_CFG.exists():
        try:
            saved = json.loads(LOCAL_CFG.read_text(encoding="utf-8")).get("curseforge_instance")
            if saved and Path(saved).exists():
                return Path(saved)
        except Exception:
            pass

    for candidate in DEFAULT_INSTANCE_CANDIDATES:
        if candidate.exists():
            LOCAL_CFG.write_text(json.dumps({"curseforge_instance": str(candidate)}, indent=2) + "\n", encoding="utf-8")
            return candidate

    print(
        "Error: Could not find your CurseForge instance automatically.\n"
        "Pass it once via:\n"
        '  ./scripts/sync.sh --instance "/path/to/your/CurseForge/Instance"',
        file=sys.stderr,
    )
    sys.exit(2)


def ensure_symlink(target_in_repo: Path, link_in_instance: Path, backup_root: Path) -> str:
    """Point link_in_instance -> target_in_repo safely, backing up any existing real file/dir."""
    target_resolved = target_in_repo.resolve()
    link_in_instance.parent.mkdir(parents=True, exist_ok=True)

    if link_in_instance.is_symlink():
        current = Path(os.readlink(link_in_instance))
        if not current.is_absolute():
            current = (link_in_instance.parent / current).resolve()
        if current == target_resolved:
            return "ok"
        link_in_instance.unlink()
    elif link_in_instance.exists():
        rel = link_in_instance.name
        try:
            rel_path = link_in_instance.relative_to(backup_root.parent.parent)
        except ValueError:
            rel_path = Path(rel)
        dest_backup = backup_root / rel_path
        dest_backup.parent.mkdir(parents=True, exist_ok=True)
        shutil.move(str(link_in_instance), str(dest_backup))

    os.symlink(str(target_resolved), str(link_in_instance))
    return "linked"


def sync_live_links(instance_dir: Path) -> None:
    print("\n=== Step 1: Syncing Live Dev Symlinks ===")
    timestamp = datetime.now().strftime("%Y%m%d-%H%M%S")
    backup_root = instance_dir / ".synota-backup" / timestamp
    linked = 0
    already_ok = 0

    # 1. Core pack directories linked as a whole
    for rel_dir in ("kubejs", "defaultconfigs"):
        src = PACK_DIR / rel_dir
        src.mkdir(parents=True, exist_ok=True)
        dst = instance_dir / rel_dir
        status = ensure_symlink(src, dst, backup_root)
        if status == "linked":
            linked += 1
            print(f"  [LINKED] {rel_dir} -> {src}")
        else:
            already_ok += 1
            print(f"  [OK]     {rel_dir} (already live-linked)")

    # 2. Granular links for pack/config/* so unrelated client configs in CurseForge stay untouched
    repo_cfg = PACK_DIR / "config"
    inst_cfg = instance_dir / "config"
    repo_cfg.mkdir(parents=True, exist_ok=True)
    inst_cfg.mkdir(parents=True, exist_ok=True)

    for entry in sorted(repo_cfg.iterdir()):
        if entry.name.startswith("."):
            continue
        dst = inst_cfg / entry.name
        status = ensure_symlink(entry, dst, backup_root)
        if status == "linked":
            linked += 1
            print(f"  [LINKED] config/{entry.name} -> {entry}")
        else:
            already_ok += 1
            print(f"  [OK]     config/{entry.name} (already live-linked)")

    # 3. Granular links for non-manifest entries in pack/resourcepacks/*, shaderpacks/*, or diorama/*
    #    (*.pw.toml manifests are downloaded as actual archives in Step 2b! Granular diorama/* keeps per-world tile caches untouched.)
    for extra_dir in ("resourcepacks", "shaderpacks", "diorama"):
        repo_extra = PACK_DIR / extra_dir
        if not repo_extra.exists():
            continue
        for entry in sorted(repo_extra.iterdir()):
            if entry.name.startswith(".") or entry.name.endswith(".pw.toml"):
                continue
            dst = instance_dir / extra_dir / entry.name
            status = ensure_symlink(entry, dst, backup_root)
            if status == "linked":
                linked += 1
                print(f"  [LINKED] {extra_dir}/{entry.name} -> {entry}")
            else:
                already_ok += 1

    print(f"Symlink summary: {linked} newly linked, {already_ok} already active.")
    if backup_root.exists():
        print(f"Previous non-symlink originals safely backed up to: {backup_root}")


def file_hash(path: Path, algo: str) -> str:
    h = hashlib.new(algo)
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


def download_mod(meta: dict[str, str], mods_dir: Path) -> tuple[str, str, str]:
    filename = meta["filename"]
    expected_hash = meta.get("download.hash", "").lower()
    hash_algo = meta.get("download.hash-format", "sha1").lower()
    dest = mods_dir / filename

    if dest.exists() and expected_hash:
        if file_hash(dest, hash_algo) == expected_hash:
            return (filename, "cached", "")

    urls = build_candidate_urls(meta)
    last_err = "No download URL available"
    for url in urls:
        tmp_path: Path | None = None
        try:
            req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
            with urllib.request.urlopen(req, timeout=45) as resp:
                with tempfile.NamedTemporaryFile(dir=mods_dir, prefix=".synota_dl_", delete=False) as tmp:
                    tmp_path = Path(tmp.name)
                    shutil.copyfileobj(resp, tmp)
            if expected_hash:
                actual = file_hash(tmp_path, hash_algo)
                if actual != expected_hash:
                    tmp_path.unlink(missing_ok=True)
                    last_err = f"Hash mismatch from {url} (got {actual[:10]}, expected {expected_hash[:10]})"
                    continue
            shutil.move(str(tmp_path), str(dest))
            return (filename, "downloaded", url)
        except Exception as exc:
            if tmp_path:
                tmp_path.unlink(missing_ok=True)
            last_err = f"{url}: {exc}"

    return (filename, "failed", last_err)


def sync_mods(instance_dir: Path, strict_mods: bool) -> int:
    print("\n=== Step 2: Syncing Mods to CurseForge Instance ===")
    mods_dir = instance_dir / "mods"
    mods_dir.mkdir(parents=True, exist_ok=True)
    state_file = instance_dir / ".synota-managed-mods.json"

    desired_mods: list[dict[str, str]] = []
    for pw_file in sorted(MODS_MANIFEST_DIR.glob("*.pw.toml")):
        meta = parse_pw_toml(pw_file)
        side = meta.get("side", "both").lower()
        if side == "server":
            continue
        if "filename" not in meta:
            continue
        desired_mods.append(meta)

    desired_filenames = {m["filename"] for m in desired_mods}

    # Also support local companion/custom JARs placed directly in pack/mods/*.jar (e.g. synota_core)
    local_jars = sorted(MODS_MANIFEST_DIR.glob("*.jar"))
    for lj in local_jars:
        desired_filenames.add(lj.name)

    previously_managed: set[str] = set()
    if state_file.exists():
        try:
            previously_managed = set(json.loads(state_file.read_text(encoding="utf-8")).get("mods", []))
        except Exception:
            previously_managed = set()

    start = time.time()
    cached = 0
    downloaded: list[str] = []
    failed: list[tuple[str, str]] = []

    for lj in local_jars:
        dest = mods_dir / lj.name
        if dest.exists() and file_hash(dest, "sha256") == file_hash(lj, "sha256"):
            cached += 1
        else:
            shutil.copy2(lj, dest)
            downloaded.append(lj.name)
            print(f"  [LOCAL]  {lj.name}")

    with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:
        futures = [pool.submit(download_mod, meta, mods_dir) for meta in desired_mods]
        for fut in concurrent.futures.as_completed(futures):
            fname, status, info = fut.result()
            if status == "cached":
                cached += 1
            elif status == "downloaded":
                downloaded.append(fname)
                print(f"  [GET]    {fname}")
            else:
                failed.append((fname, info))
                print(f"  [FAILED] {fname}: {info}", file=sys.stderr)

    # Remove stale mods that were previously managed by Synota (or all unmanaged jars if --strict-mods)
    removed: list[str] = []
    unmanaged_extras: list[str] = []
    for jar in sorted(mods_dir.glob("*.jar")):
        if jar.name in desired_filenames:
            continue
        if strict_mods or jar.name in previously_managed:
            jar.unlink()
            removed.append(jar.name)
            print(f"  [DEL]    {jar.name}")
        else:
            unmanaged_extras.append(jar.name)

    state_file.write_text(
        json.dumps({"mods": sorted(desired_filenames), "updated_at": datetime.now().isoformat()}, indent=2) + "\n",
        encoding="utf-8",
    )

    elapsed = time.time() - start
    print(
        f"Mod sync finished in {elapsed:.1f}s: "
        f"{len(downloaded)} downloaded, {cached} unchanged, {len(removed)} removed, {len(failed)} failed."
    )
    if unmanaged_extras:
        print(
            f"Note: {len(unmanaged_extras)} extra non-manifest .jar(s) kept in mods/ "
            f"(pass --strict-mods to prune them): {', '.join(unmanaged_extras)}"
        )

    if failed:
        print("\nSome mods could not be downloaded automatically:", file=sys.stderr)
        for fname, err in failed:
            print(f"  - {fname}: {err}", file=sys.stderr)
        return 1
    return 0


def sync_pw_packs(instance_dir: Path) -> int:
    """Download CurseForge .pw.toml manifests under pack/resourcepacks/ and pack/shaderpacks/."""
    state_file = instance_dir / ".synota-managed-packs.json"
    prev_state: dict[str, list[str]] = {}
    if state_file.exists():
        try:
            prev_state = json.loads(state_file.read_text(encoding="utf-8"))
        except Exception:
            prev_state = {}

    new_state: dict[str, list[str]] = {}
    any_manifests = False
    failed: list[tuple[str, str]] = []

    for subdir in ("resourcepacks", "shaderpacks"):
        manifest_dir = PACK_DIR / subdir
        if not manifest_dir.exists():
            continue
        pw_files = sorted(manifest_dir.glob("*.pw.toml"))
        if not pw_files:
            continue
        if not any_manifests:
            print("\n=== Step 2b: Syncing Resourcepacks & Shaderpacks (.pw.toml) ===")
            any_manifests = True

        target_dir = instance_dir / subdir
        target_dir.mkdir(parents=True, exist_ok=True)

        # Clean up any legacy symlinked .pw.toml files if an older sync created them
        for stale_pw in target_dir.glob("*.pw.toml"):
            if stale_pw.is_symlink():
                stale_pw.unlink()

        desired: list[dict[str, str]] = []
        for pw_file in pw_files:
            meta = parse_pw_toml(pw_file)
            if meta.get("side", "both").lower() == "server":
                continue
            if "filename" in meta:
                desired.append(meta)

        desired_names = {m["filename"] for m in desired}
        cached = 0
        downloaded = 0

        with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:
            futures = [pool.submit(download_mod, meta, target_dir) for meta in desired]
            for fut in concurrent.futures.as_completed(futures):
                fname, status, info = fut.result()
                if status == "cached":
                    cached += 1
                elif status == "downloaded":
                    downloaded += 1
                    print(f"  [GET]    {subdir}/{fname}")
                else:
                    failed.append((f"{subdir}/{fname}", info))
                    print(f"  [FAILED] {subdir}/{fname}: {info}", file=sys.stderr)

        prev_names = set(prev_state.get(subdir, []))
        removed = 0
        for old_name in sorted(prev_names - desired_names):
            old_path = target_dir / old_name
            if old_path.exists() and not old_path.is_symlink():
                old_path.unlink()
                removed += 1
                print(f"  [DEL]    {subdir}/{old_name}")

        new_state[subdir] = sorted(desired_names)
        print(f"  {subdir}: {downloaded} downloaded, {cached} unchanged, {removed} removed.")

    if any_manifests:
        state_file.write_text(
            json.dumps(new_state, indent=2) + "\n",
            encoding="utf-8",
        )

    return 1 if failed else 0


def apply_default_keybinds(instance_dir: Path) -> None:
    """Patch curated zero-conflict keybinds from pack/config/defaultoptions/keybindings.txt into options.txt."""
    kb_file = PACK_DIR / "config" / "defaultoptions" / "keybindings.txt"
    opts_file = instance_dir / "options.txt"
    if not kb_file.exists():
        print("No pack/config/defaultoptions/keybindings.txt found; skipping keybind patch.")
        return
    if not opts_file.exists():
        print("No options.txt found in instance yet (Default Options will apply on first launch).")
        return

    overrides: dict[str, str] = {}
    for raw in kb_file.read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if not line or line.startswith("#") or ":" not in line:
            continue
        k, v = line.split(":", 1)
        overrides[k.strip()] = v.strip()

    backup = instance_dir / "options.txt.synota-bak"
    shutil.copy2(opts_file, backup)

    lines = opts_file.read_text(encoding="utf-8").splitlines()
    seen: set[str] = set()
    updated_lines: list[str] = []
    changed = 0
    for line in lines:
        if ":" in line:
            k, _ = line.split(":", 1)
            if k in overrides:
                new_line = f"{k}:{overrides[k]}"
                if new_line != line:
                    changed += 1
                updated_lines.append(new_line)
                seen.add(k)
                continue
        updated_lines.append(line)

    for k, v in overrides.items():
        if k not in seen:
            updated_lines.append(f"{k}:{v}")
            changed += 1

    opts_file.write_text("\n".join(updated_lines) + "\n", encoding="utf-8")
    print(f"\n=== Step 3: Applied Zero-Conflict Keybinds ===")
    print(f"  Updated {changed} keybind entries in options.txt (backup saved to {backup.name}).")


def main() -> int:
    parser = argparse.ArgumentParser(description="Live-link & sync synota-modpack into CurseForge.")
    parser.add_argument("--instance", help="Path to the CurseForge Minecraft instance directory.")
    parser.add_argument("--links-only", action="store_true", help="Only set up / refresh live symlinks.")
    parser.add_argument("--mods-only", action="store_true", help="Only sync mod JARs.")
    parser.add_argument("--strict-mods", action="store_true", help="Remove any .jar in mods/ not tracked in pack/mods/.")
    parser.add_argument("--apply-keybinds", action="store_true", help="Apply curated zero-conflict keybinds to instance options.txt.")
    args = parser.parse_args()

    instance_dir = resolve_instance_dir(args.instance)
    if not instance_dir.exists():
        print(f"Error: Instance directory does not exist: {instance_dir}", file=sys.stderr)
        return 1

    print(f"Target CurseForge instance:\n  {instance_dir}")

    if not args.mods_only:
        sync_live_links(instance_dir)

    rc = 0
    if not args.links_only:
        rc = sync_mods(instance_dir, strict_mods=args.strict_mods)
        rc_packs = sync_pw_packs(instance_dir)
        if rc == 0:
            rc = rc_packs

    if args.apply_keybinds:
        apply_default_keybinds(instance_dir)

    if rc == 0:
        print("\nOption A sync complete!")
        print("  - Script/quest/skill edits: live-linked -> just run /reload in-game!")
        print("  - Mod additions/updates:    re-run ./scripts/sync.sh and restart Minecraft.")
    return rc


if __name__ == "__main__":
    sys.exit(main())
