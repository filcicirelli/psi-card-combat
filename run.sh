#!/usr/bin/env bash
# Presented by: Filippo
# Runs the game, rebuilding first if any source file changed. Examples:
#   ./run.sh                     the menu
#   ./run.sh play hard           play against the computer (easy, normal or hard)
#   ./run.sh sim heuristic random 2000
#   ./run.sh test
set -euo pipefail
cd "$(dirname "$0")"

JAR=build/psi-card-game.jar
if [ ! -f "$JAR" ] || [ -n "$(find src -name '*.kt' -newer "$JAR" | head -1)" ]; then
  ./build.sh
fi
exec java -jar "$JAR" "$@"
