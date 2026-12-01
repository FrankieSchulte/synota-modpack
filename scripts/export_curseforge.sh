#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PACKWIZ_BIN="${PACKWIZ_BIN:-$(command -v packwiz || echo "$HOME/go/bin/packwiz")}"

if [[ ! -x "$PACKWIZ_BIN" ]]; then
  echo "Error: packwiz not found on PATH or at \$HOME/go/bin/packwiz." >&2
  exit 1
fi

python3 "$ROOT_DIR/scripts/validate_pack.py"

mkdir -p "$ROOT_DIR/dist"
cd "$ROOT_DIR/pack"
"$PACKWIZ_BIN" refresh
python3 "$ROOT_DIR/scripts/build_updater_manifest.py"
"$PACKWIZ_BIN" cf export -o "$ROOT_DIR/dist/scrubnub-synota-suite.zip"

echo "Exported CurseForge pack to: $ROOT_DIR/dist/scrubnub-synota-suite.zip"
