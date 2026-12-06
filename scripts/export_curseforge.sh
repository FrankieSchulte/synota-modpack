#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PACKWIZ_BIN="${PACKWIZ_BIN:-$(command -v packwiz || echo "$HOME/go/bin/packwiz")}"

if [[ ! -x "$PACKWIZ_BIN" ]]; then
  echo "Error: packwiz not found on PATH or at \$HOME/go/bin/packwiz." >&2
  exit 1
fi

python3 "$ROOT_DIR/scripts/validate_pack.py"

PACK_NAME="$(python3 -c 'import re; from pathlib import Path; m = re.search(r"^name\s*=\s*\"([^\"]+)\"", Path("'"$ROOT_DIR"'/pack/pack.toml").read_text(), re.M); print(re.sub(r"[<>:\"/\\\\|?*]+", "", m.group(1)).strip() if m else "ScrubNub Synota'\''s Super Slimy Scientifically Sanctimonious Suite of Mods")')"
PACK_VERSION="$(python3 -c 'import re; from pathlib import Path; m = re.search(r"^version\s*=\s*\"([^\"]+)\"", Path("'"$ROOT_DIR"'/pack/pack.toml").read_text(), re.M); print(m.group(1) if m else "dev")')"
OUT_ZIP="$ROOT_DIR/dist/${PACK_NAME} CurseForge v${PACK_VERSION}.zip"

mkdir -p "$ROOT_DIR/dist"
cd "$ROOT_DIR/pack"
"$PACKWIZ_BIN" refresh
python3 "$ROOT_DIR/scripts/build_updater_manifest.py"
"$PACKWIZ_BIN" cf export -o "$OUT_ZIP"

# Preserve Unix +x permission on Update-Synota.command inside the zip for macOS users
python3 - "$OUT_ZIP" <<'PYEOF'
import shutil, sys, tempfile, zipfile
from pathlib import Path

zip_path = Path(sys.argv[1])
with tempfile.NamedTemporaryFile(dir=zip_path.parent, suffix=".zip", delete=False) as tmp:
    tmp_path = Path(tmp.name)

with zipfile.ZipFile(zip_path, "r") as zin, zipfile.ZipFile(tmp_path, "w", compression=zipfile.ZIP_DEFLATED) as zout:
    for item in zin.infolist():
        data = zin.read(item.filename)
        if item.filename.endswith(".command"):
            item.create_system = 3
            item.external_attr = 0o100755 << 16
        zout.writestr(item, data)

shutil.move(str(tmp_path), str(zip_path))
PYEOF

echo "Exported CurseForge pack to: $OUT_ZIP"
