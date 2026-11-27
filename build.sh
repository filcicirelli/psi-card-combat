#!/usr/bin/env bash
# Presented by: Filippo
# Compiles the game into build/psi-card-game.jar (macOS / Linux). Needs Java 17+.
# If the Kotlin compiler is missing, it is downloaded once into ../tools.
set -euo pipefail
cd "$(dirname "$0")"

if ! command -v java >/dev/null 2>&1; then
  echo "Java not found. Install a JDK 17 or newer, e.g. https://adoptium.net"
  exit 1
fi

if command -v kotlinc >/dev/null 2>&1; then
  KOTLINC=kotlinc
else
  KOTLINC=../tools/kotlinc/bin/kotlinc
  if [ ! -x "$KOTLINC" ]; then
    echo "Kotlin compiler not found: downloading Kotlin 2.2.0 into ../tools ..."
    mkdir -p ../tools
    curl -fsSL -o ../tools/kotlin-compiler.zip \
      https://github.com/JetBrains/kotlin/releases/download/v2.2.0/kotlin-compiler-2.2.0.zip
    unzip -q -o ../tools/kotlin-compiler.zip -d ../tools
    rm ../tools/kotlin-compiler.zip
    chmod +x ../tools/kotlinc/bin/*
  fi
fi

mkdir -p build
echo "Compiling with $KOTLINC ..."
"$KOTLINC" src -include-runtime -d build/psi-card-game.jar
echo "Built build/psi-card-game.jar"
