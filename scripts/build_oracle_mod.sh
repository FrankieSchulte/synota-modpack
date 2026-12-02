#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
MOD_DIR="$ROOT_DIR/oracle-mod"
PACK_MODS="$ROOT_DIR/pack/mods"

is_jdk_major() {
  local home="$1"
  local wanted="$2"
  [[ -n "$home" && -x "$home/bin/javac" ]] || return 1
  local ver
  ver="$("$home/bin/javac" -version 2>&1 | awk '{print $2}')"
  [[ "$ver" == "${wanted}."* || "$ver" == "${wanted}" ]]
}

# 1. Auto-detect JDK 21 (required by NeoForge 1.21.1 + ModDevGradle)
JDK21_HOME=""
if is_jdk_major "${JAVA_HOME:-}" 21; then
  JDK21_HOME="$JAVA_HOME"
fi

if [[ -z "$JDK21_HOME" && -x /usr/libexec/java_home ]]; then
  candidate="$(/usr/libexec/java_home -v 21 2>/dev/null || true)"
  if is_jdk_major "$candidate" 21; then
    JDK21_HOME="$candidate"
  fi
fi

if [[ -z "$JDK21_HOME" ]]; then
  shopt -s nullglob
  for candidate in \
    "/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home" \
    "/usr/local/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home" \
    "$HOME/Library/Java/JavaVirtualMachines/"*21*"/Contents/Home" \
    "/Library/Java/JavaVirtualMachines/"*21*"/Contents/Home" \
    "$HOME/.gradle/jdks/"*21*"/Contents/Home" \
    "$HOME/.gradle/jdks/"*21*"/jdk-"*"/Contents/Home" \
    "$HOME/.gradle/jdks/"*21* \
    "$HOME/Documents/curseforge/minecraft/Install/runtime/java-runtime-delta/mac-os-arm64/java-runtime-delta/jre.bundle/Contents/Home" \
    "$HOME/Documents/curseforge/minecraft/Install/runtime/java-runtime-delta/mac-os/java-runtime-delta/jre.bundle/Contents/Home" \
    "$HOME/Library/Application Support/PrismLauncher/java/"*21*"/Contents/Home"; do
    if is_jdk_major "$candidate" 21; then
      JDK21_HOME="$candidate"
      break
    fi
  done
  shopt -u nullglob
fi

if [[ -n "$JDK21_HOME" ]]; then
  export JAVA_HOME="$JDK21_HOME"
else
  # Fallback bootstrap: run Gradle 8.11 on JDK 17 so foojay-resolver-convention can auto-provision JDK 21
  BOOTSTRAP_JDK=""
  shopt -s nullglob
  for candidate in \
    "$HOME/.gradle/jdks/"*17*"/Contents/Home" \
    "$HOME/.gradle/jdks/"*17*"/jdk-"*"/Contents/Home" \
    "$HOME/.gradle/jdks/"*17* \
    "/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home" \
    "/usr/local/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home" \
    "$HOME/Documents/curseforge/minecraft/Install/runtime/java-runtime-gamma/mac-os-arm64/java-runtime-gamma/jre.bundle/Contents/Home" \
    "$HOME/Documents/curseforge/minecraft/Install/runtime/java-runtime-gamma/mac-os/java-runtime-gamma/jre.bundle/Contents/Home"; do
    if is_jdk_major "$candidate" 17; then
      BOOTSTRAP_JDK="$candidate"
      break
    fi
  done
  shopt -u nullglob

  if [[ -z "$BOOTSTRAP_JDK" ]]; then
    echo "Error: Could not find a JDK 21 installation (javac 21 required for NeoForge 1.21.1)." >&2
    echo "Install via: brew install openjdk@21" >&2
    exit 1
  fi
  export JAVA_HOME="$BOOTSTRAP_JDK"
  echo "Note: No local JDK 21 found yet — bootstrapping Gradle via JDK 17 so Gradle toolchains can provision JDK 21..."
fi

export PATH="$JAVA_HOME/bin:$PATH"
echo "Using JDK: $JAVA_HOME ($("$JAVA_HOME/bin/javac" -version 2>&1))"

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
