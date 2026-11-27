#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
MOD_DIR="$ROOT_DIR/oracle-mod"
PACK_MODS="$ROOT_DIR/pack/mods"

# Auto-detect JDK 17 (required by ForgeGradle 6 + MC 1.20.1)
if [[ -z "${JAVA_HOME:-}" || ! -x "${JAVA_HOME}/bin/javac" ]]; then
  for candidate in \
    "/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home" \
    "/usr/local/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home" \
    "$HOME/Documents/curseforge/minecraft/Install/runtime/java-runtime-gamma/mac-os-arm64/java-runtime-gamma/jre.bundle/Contents/Home" \
    "$HOME/Documents/curseforge/minecraft/Install/runtime/java-runtime-gamma/mac-os/java-runtime-gamma/jre.bundle/Contents/Home"; do
    if [[ -x "$candidate/bin/javac" ]]; then
      export JAVA_HOME="$candidate"
      break
    fi
  done
fi

if [[ -z "${JAVA_HOME:-}" || ! -x "${JAVA_HOME}/bin/javac" ]]; then
  echo "Error: Could not find a JDK 17 installation (javac required)." >&2
  exit 1
fi

export PATH="$JAVA_HOME/bin:$PATH"
echo "Using JDK: $JAVA_HOME"

cd "$MOD_DIR"
./gradlew --no-daemon build

JAR_PATH="$(ls -t "$MOD_DIR"/build/libs/synota_oracle-*.jar | grep -vE 'sources|javadoc' | head -n 1)"
if [[ ! -f "$JAR_PATH" ]]; then
  echo "Error: Built synota_oracle JAR not found in $MOD_DIR/build/libs" >&2
  exit 1
fi

# Clean old synota_oracle jars in pack/mods and install the newly built jar
rm -f "$PACK_MODS"/synota_oracle-*.jar
cp "$JAR_PATH" "$PACK_MODS/"
echo "Installed Oracle mod to: $PACK_MODS/$(basename "$JAR_PATH")"
