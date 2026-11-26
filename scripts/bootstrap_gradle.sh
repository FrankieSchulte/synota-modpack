#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
MOD_DIR="$ROOT_DIR/companion-mod"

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

export PATH="$JAVA_HOME/bin:$PATH"

if [[ ! -x "$MOD_DIR/gradlew" || ! -f "$MOD_DIR/gradle/wrapper/gradle-wrapper.jar" ]]; then
  GRADLE_ZIP="/tmp/gradle-8.8-bin.zip"
  GRADLE_DIR="/tmp/gradle-8.8"
  if [[ ! -d "$GRADLE_DIR" ]]; then
    echo "Downloading Gradle 8.8..."
    curl -fsSL "https://services.gradle.org/distributions/gradle-8.8-bin.zip" -o "$GRADLE_ZIP"
    unzip -q -o "$GRADLE_ZIP" -d /tmp
  fi
  echo "Generating Gradle 8.8 wrapper in companion-mod/..."
  cd "$MOD_DIR"
  "$GRADLE_DIR/bin/gradle" --no-daemon wrapper --gradle-version 8.8
fi

echo "Gradle wrapper ready in $MOD_DIR"
