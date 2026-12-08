#!/usr/bin/env bash
# Safe, non-destructive helper for editing Verity Oracle Sidecar keys & TTS settings.
# Never overwrites an existing .env with .env.example!
#
# Usage:
#   verity-env                                   # Safely edit .env in nano, then apply & verify
#   verity-env set KEY=VALUE [KEY2=VALUE2 ...]   # Update key(s) in-place, then apply & verify
#   verity-env status                            # Show redacted key status + live /health JSON
#   verity-env reload                            # Hot-reload .env into running sidecar
set -euo pipefail

SERVICE_DIR="${VERITY_SERVICE_DIR:-/opt/synota-oracle-service}"
ENV_FILE="$SERVICE_DIR/.env"
EXAMPLE_FILE="$SERVICE_DIR/repo/oracle-service/.env.example"
PORT="${ORACLE_PORT:-8787}"

secure_env_perms() {
  # Readable by root (host) and UID 10001 (oracle user inside container), never world-readable
  chown root:10001 "$ENV_FILE" 2>/dev/null || true
  chmod 640 "$ENV_FILE"
}

ensure_env_exists() {
  if [[ ! -f "$ENV_FILE" ]]; then
    if [[ -f "$EXAMPLE_FILE" ]]; then
      cp "$EXAMPLE_FILE" "$ENV_FILE"
      echo "Seeded new $ENV_FILE from .env.example"
    else
      touch "$ENV_FILE"
    fi
  fi
  secure_env_perms
}

show_status() {
  python3 - "$ENV_FILE" <<'PYEOF'
import os, sys
p = sys.argv[1]
print(f"=== {p} ===")
if not os.path.isfile(p):
    print("  (missing)")
    sys.exit(0)
for raw in open(p, encoding="utf-8", errors="replace"):
    s = raw.strip()
    if not s or s.startswith("#") or "=" not in s:
        continue
    k, v = s.split("=", 1)
    k = k.strip()
    v = v.strip().strip('"').strip("'")
    if any(w in k.upper() for w in ("KEY", "TOKEN", "SECRET", "PASS")):
        disp = f"<SET len={len(v)} prefix={v[:4]}...>" if v else "<EMPTY>"
    else:
        disp = v or "<EMPTY>"
    if k in ("UPSTREAM_BASE_URL", "UPSTREAM_MODEL", "UPSTREAM_API_KEY", "TTS_PROVIDER", "TTS_MODEL", "TTS_VOICE", "TTS_API_KEY", "STT_ENABLED", "STT_PROVIDER", "STT_API_KEY"):
        print(f"  {k} = {disp}")
PYEOF
  echo "=== Live Verity Sidecar /health ==="
  curl -sS "http://127.0.0.1:${PORT}/health" | python3 -m json.tool || true
}

apply_reload() {
  secure_env_perms
  # Recreate container if .env changed so both Docker env_file and mounted /data/runtime.env stay in sync
  (cd "$SERVICE_DIR" && docker compose up -d >/dev/null 2>&1) || true
  sleep 2
  curl -sSf -X POST "http://127.0.0.1:${PORT}/v1/reindex" >/dev/null 2>&1 || true
  show_status
}

cmd="${1:-edit}"
case "$cmd" in
  status)
    show_status
    ;;
  reload)
    ensure_env_exists
    apply_reload
    ;;
  set)
    shift
    if [[ $# -eq 0 ]]; then
      echo "Usage: verity-env set KEY=VALUE [KEY2=VALUE2 ...]" >&2
      exit 1
    fi
    ensure_env_exists
    cp -f "$ENV_FILE" "${ENV_FILE}.bak"
    chmod 600 "${ENV_FILE}.bak"
    python3 - "$ENV_FILE" "$@" <<'PYEOF'
import sys
from pathlib import Path

env_path = Path(sys.argv[1])
updates = {}
for arg in sys.argv[2:]:
    if "=" not in arg:
        print(f"Skipping invalid argument (expected KEY=VALUE): {arg}", file=sys.stderr)
        sys.exit(1)
    k, v = arg.split("=", 1)
    updates[k.strip()] = v.strip()

lines = env_path.read_text(encoding="utf-8", errors="replace").splitlines()
seen = set()
out = []
for line in lines:
    stripped = line.strip()
    if stripped and not stripped.startswith("#") and "=" in stripped:
        k = stripped.split("=", 1)[0].strip()
        if k in updates:
            out.append(f"{k}={updates[k]}")
            seen.add(k)
            continue
    out.append(line)

for k, v in updates.items():
    if k not in seen:
        out.append(f"{k}={v}")

env_path.write_text("\n".join(out) + "\n", encoding="utf-8")
PYEOF
    apply_reload
    ;;
  edit)
    ensure_env_exists
    cp -f "$ENV_FILE" "${ENV_FILE}.bak"
    chmod 600 "${ENV_FILE}.bak"
    "${EDITOR:-nano}" "$ENV_FILE"
    apply_reload
    ;;
  *)
    echo "Usage: verity-env [edit|set KEY=VALUE...|reload|status]" >&2
    exit 1
    ;;
esac
