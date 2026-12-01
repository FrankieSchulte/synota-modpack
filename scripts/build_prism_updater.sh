#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SRC_FILE="$ROOT_DIR/prism-updater/src/SynotaPrismUpdater.java"
OUT_JAR="$ROOT_DIR/pack/synota-prism-updater.jar"

if ! command -v javac >/dev/null 2>&1 || ! command -v jar >/dev/null 2>&1; then
  echo "Error: javac and jar (JDK 17+) are required to build synota-prism-updater.jar." >&2
  exit 1
fi

TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT

javac --release 17 -encoding UTF-8 -d "$TMP_DIR/classes" "$SRC_FILE"
jar --create --file "$OUT_JAR" --main-class SynotaPrismUpdater -C "$TMP_DIR/classes" .

SIZE_BYTES="$(wc -c < "$OUT_JAR" | tr -d ' ')"
echo "Built $OUT_JAR (${SIZE_BYTES} bytes, Java 17+ compatible)"
