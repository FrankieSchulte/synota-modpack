#!/usr/bin/env bash
set -euo pipefail

INSTANCE_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

if ! command -v python3 >/dev/null 2>&1; then
  echo "Error: python3 is required to run the macOS updater."
  echo "Install it via 'xcode-select --install' or https://www.python.org/downloads/."
  read -r -p "Press Enter to close..."
  exit 1
fi

python3 - "$INSTANCE_DIR" "$@" <<'PYEOF'
import fnmatch
import hashlib
import json
import os
import re
import shutil
import sys
import tempfile
import urllib.parse
import urllib.request
from datetime import datetime, timezone
from pathlib import Path

instance_dir = Path(sys.argv[1]).resolve()
cli_args = sys.argv[2:]
reset_configs = "--reset-configs" in cli_args
dry_run = "--dry-run" in cli_args
base_url = os.environ.get(
    "SYNOTA_BASE_URL",
    "https://frankieschulte.github.io/synota-modpack",
).rstrip("/")
for i, arg in enumerate(cli_args):
    if arg == "--base-url" and i + 1 < len(cli_args):
        base_url = cli_args[i + 1].rstrip("/")

gh_token = os.environ.get("SYNOTA_GITHUB_TOKEN", "")
UA = "SynotaCurseForgeUpdater/1.0"


def norm_rel(p: str) -> str:
    return p.replace("\\", "/").lstrip("/")


def pattern_to_regex(pat: str) -> re.Pattern[str]:
    norm = norm_rel(pat.strip())
    escaped = re.escape(norm)
    escaped = escaped.replace(r"\*\*", ".*").replace(r"\*", "[^/]*").replace(r"\?", "[^/]")
    return re.compile("^" + escaped + "$", re.IGNORECASE)


def is_protected(rel: str, regexes: list[re.Pattern[str]]) -> bool:
    n = norm_rel(rel)
    return any(rx.match(n) for rx in regexes)


def file_hash(path: Path, algo: str) -> str:
    h = hashlib.new(algo.lower() if algo else "sha256")
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest().lower()


def open_url(url: str):
    if url.startswith("file://"):
        local_path = urllib.parse.unquote(urllib.parse.urlparse(url).path)
        return open(local_path, "rb")
    headers = {"User-Agent": UA}
    if gh_token and ("githubusercontent.com" in url or "github.com" in url):
        headers["Authorization"] = f"Bearer {gh_token}"
    req = urllib.request.Request(url, headers=headers)
    return urllib.request.urlopen(req, timeout=60)


def download_verified(urls: list[str], dest: Path, expected_hash: str, algo: str) -> None:
    dest.parent.mkdir(parents=True, exist_ok=True)
    last_err = "No URLs provided"
    for url in urls:
        tmp_path: Path | None = None
        try:
            with open_url(url) as resp:
                with tempfile.NamedTemporaryFile(dir=dest.parent, prefix=".synota_dl_", delete=False) as tmp:
                    tmp_path = Path(tmp.name)
                    shutil.copyfileobj(resp, tmp)
            if expected_hash:
                actual = file_hash(tmp_path, algo)
                if actual != expected_hash.lower():
                    tmp_path.unlink(missing_ok=True)
                    last_err = f"Hash mismatch from {url} (expected {expected_hash[:8]}, got {actual[:8]})"
                    continue
            shutil.move(str(tmp_path), str(dest))
            return
        except Exception as exc:
            if tmp_path:
                tmp_path.unlink(missing_ok=True)
            last_err = f"{url} -> {exc}"
    raise RuntimeError(last_err)


print("============================================================")
print("  ScrubNub Synota Modpack — 1-Click GitHub Updater (macOS)")
print("============================================================")
print(f"Instance: {instance_dir}")
if dry_run:
    print("Mode:     DRY RUN (no files will be modified)")
if reset_configs:
    print("Mode:     RESET CONFIGS (protected configs will be reset)")

manifest_url = f"{base_url}/synota-manifest.json"
print("\nFetching latest pack manifest...")
try:
    with open_url(manifest_url) as resp:
        manifest = json.loads(resp.read().decode("utf-8"))
except Exception as exc:
    print(f"\n[ERROR] Could not fetch manifest from {manifest_url}\n        {exc}")
    sys.exit(1)

state_path = instance_dir / ".synota-updater-state.json"
prev_version = "(first run)"
prev_managed: set[str] = set()
if state_path.exists():
    try:
        st = json.loads(state_path.read_text(encoding="utf-8"))
        prev_version = str(st.get("version", prev_version))
        prev_managed = {norm_rel(p) for p in st.get("managed_files", [])}
    except Exception:
        print("[WARN] Previous updater state unreadable; rebuilding cleanly.")

print(f"Installed version: {prev_version}")
print(f"Latest version:    {manifest['version']} (MC {manifest['minecraft']} / Forge {manifest['forge']})")

patterns: list[str] = list(manifest.get("protected_paths", []))
keep_file = instance_dir / "synota-keep.txt"
user_keep = 0
if keep_file.exists():
    for raw in keep_file.read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if not line or line.startswith("#"):
            continue
        patterns.append(line)
        user_keep += 1
if user_keep:
    print(f"Loaded {user_keep} custom keep rule(s) from synota-keep.txt")

regexes = [pattern_to_regex(p) for p in patterns]

current_managed: set[str] = set()
updated_files = 0
updated_mods = 0
kept_configs = 0
cached = 0
removed = 0
failures: list[str] = []

print("\n=== Step 1/3: Syncing pack files & configs ===")
for entry in manifest.get("files", []):
    rel = norm_rel(entry["path"])
    current_managed.add(rel)
    dest = instance_dir / rel
    exists = dest.exists()
    if exists and is_protected(rel, regexes) and not reset_configs:
        kept_configs += 1
        continue
    expected = entry.get("sha256", "").lower()
    if exists and expected and file_hash(dest, "sha256") == expected:
        cached += 1
        continue
    tag = "[UPDATE]" if exists else "[NEW]   "
    print(f"  {tag} {rel}")
    if not dry_run:
        encoded = "/".join(urllib.parse.quote(seg) for seg in rel.split("/"))
        try:
            download_verified([f"{base_url}/{encoded}"], dest, expected, "sha256")
            if rel.endswith(".command"):
                dest.chmod(dest.stat().st_mode | 0o111)
            updated_files += 1
        except Exception as exc:
            print(f"  [FAIL]   {rel} : {exc}")
            failures.append(f"{rel} : {exc}")
    else:
        updated_files += 1

print("\n=== Step 2/3: Syncing mods, resourcepacks & shaders ===")
for dl in manifest.get("downloads", []):
    rel = norm_rel(dl["target"])
    current_managed.add(rel)
    dest = instance_dir / rel
    exists = dest.exists()
    if exists and is_protected(rel, regexes) and not reset_configs:
        kept_configs += 1
        continue
    expected = dl.get("hash", "").lower()
    algo = dl.get("algo", "sha1").lower()
    if exists and expected and file_hash(dest, algo) == expected:
        cached += 1
        continue
    print(f"  [MOD]    {dl.get('name', rel)} ({rel})")
    if not dry_run:
        try:
            download_verified(list(dl.get("urls", [])), dest, expected, algo)
            updated_mods += 1
        except Exception as exc:
            print(f"  [FAIL]   {rel} : {exc}")
            failures.append(f"{rel} : {exc}")
    else:
        updated_mods += 1

print("\n=== Step 3/3: Cleaning up retired pack files ===")
for old_rel in sorted(prev_managed - current_managed):
    if is_protected(old_rel, regexes):
        continue
    old_path = instance_dir / old_rel
    if old_path.exists():
        print(f"  [REMOVE] {old_rel}")
        if not dry_run:
            old_path.unlink(missing_ok=True)
        removed += 1
if removed == 0:
    print("  No retired files to remove.")

if not dry_run and not failures:
    state_path.write_text(
        json.dumps(
            {
                "version": manifest["version"],
                "updated_at": datetime.now(timezone.utc).isoformat(),
                "managed_files": sorted(current_managed),
            },
            indent=2,
        )
        + "\n",
        encoding="utf-8",
    )

    icon_path = instance_dir / "icon.png"
    cf_json_path = instance_dir / "minecraftinstance.json"
    if cf_json_path.exists():
        try:
            cf_obj = json.loads(cf_json_path.read_text(encoding="utf-8"))
            cf_changed = False
            if icon_path.exists() and not (cf_obj.get("profileImagePath") or "").strip():
                cf_obj["profileImagePath"] = str(icon_path.resolve())
                cf_changed = True
            cf_manifest = cf_obj.get("manifest")
            if isinstance(cf_manifest, dict) and cf_manifest.get("version") != str(manifest["version"]):
                cf_manifest["version"] = str(manifest["version"])
                cf_changed = True
            if cf_changed:
                cf_json_path.write_text(json.dumps(cf_obj), encoding="utf-8")
        except Exception:
            pass

print("\n============================================================")
print(f"  Summary (v{manifest['version']})")
print("============================================================")
print(f"  Mods/packs downloaded:    {updated_mods}")
print(f"  Pack files updated:       {updated_files}")
print(f"  Already up to date:       {cached}")
print(f"  Personal configs kept:    {kept_configs}")
print(f"  Retired files removed:    {removed}")
if failures:
    print(f"  Failures:                 {len(failures)}")
    sys.exit(1)

print("\nAll set! You can now launch the modpack from CurseForge.")
PYEOF

STATUS=$?
echo ""
if [[ -t 0 ]]; then
  read -r -p "Press Enter to close..."
fi
exit "$STATUS"
