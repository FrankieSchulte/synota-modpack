#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
MOD_DIR="$ROOT_DIR/companion-mod"
PACK_MODS="$ROOT_DIR/pack/mods"

# Auto-detect JDK 21 (required by NeoForge ModDevGradle + MC 1.21.1)
if [[ -z "${JAVA_HOME:-}" || ! -x "${JAVA_HOME}/bin/javac" ]]; then
  if command -v /usr/libexec/java_home >/dev/null 2>&1; then
    JH21="$(/usr/libexec/java_home -v 21 2>/dev/null || true)"
    if [[ -n "$JH21" && -x "$JH21/bin/javac" ]]; then
      export JAVA_HOME="$JH21"
    fi
  fi
fi

if [[ -z "${JAVA_HOME:-}" || ! -x "${JAVA_HOME}/bin/javac" ]]; then
  for candidate in \
    "/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home" \
    "/usr/local/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home" \
    "$HOME"/.gradle/jdks/*-21-*/Contents/Home \
    "$HOME"/.gradle/jdks/*-21-*/*/Contents/Home \
    "$HOME/Documents/curseforge/minecraft/Install/runtime/java-runtime-delta/mac-os-arm64/java-runtime-delta/jre.bundle/Contents/Home" \
    "$HOME/Documents/curseforge/minecraft/Install/runtime/java-runtime-delta/mac-os/java-runtime-delta/jre.bundle/Contents/Home" \
    "$HOME/Documents/curseforge/minecraft/Install/runtime/java-runtime-gamma/mac-os-arm64/java-runtime-gamma/jre.bundle/Contents/Home"; do
    if [[ -x "$candidate/bin/javac" ]]; then
      export JAVA_HOME="$candidate"
      break
    fi
  done
fi

if [[ -z "${JAVA_HOME:-}" || ! -x "${JAVA_HOME}/bin/javac" ]]; then
  echo "Error: Could not find a JDK 21 installation (javac required)." >&2
  exit 1
fi

export PATH="$JAVA_HOME/bin:$PATH"
echo "Using JDK: $JAVA_HOME"

cd "$MOD_DIR"
./gradlew --no-daemon build

JAR_PATH="$(ls -t "$MOD_DIR"/build/libs/synota_core-*.jar | grep -vE 'sources|javadoc' | head -n 1)"
if [[ ! -f "$JAR_PATH" ]]; then
  echo "Error: Built synota_core JAR not found in $MOD_DIR/build/libs" >&2
  exit 1
fi

# Clean old synota_core jars in pack/mods and install the newly built jar
rm -f "$PACK_MODS"/synota_core-*.jar
cp "$JAR_PATH" "$PACK_MODS/"
echo "Installed companion mod to: $PACK_MODS/$(basename "$JAR_PATH")"

EARLY_JAR="$(ls -t "$MOD_DIR"/build/libs/synota-early-keepalive-*.jar 2>/dev/null | head -n 1 || true)"
if [[ -n "$EARLY_JAR" && -f "$EARLY_JAR" ]]; then
  rm -f "$PACK_MODS"/synota-early-keepalive-*.jar
  cp "$EARLY_JAR" "$PACK_MODS/"
  echo "Installed early keepalive service to: $PACK_MODS/$(basename "$EARLY_JAR")"
fi
