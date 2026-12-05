#!/usr/bin/env bash
#
# Runs locally what a pull request's CI runs by default: `check` (the unit tests, and the
# client game tests compiled where they exist) on the Fabric node of every Minecraft
# version of stonecutter.properties.toml, one Gradle run. Green, the pull request may carry
# the `verified-locally` label, and the runners skip the same work.
#
#   .github/scripts/check-all.sh              # every version
#   .github/scripts/check-all.sh 1.20.1 26.3.x # only these nodes
#
# The first run downloads every version's game: count tens of minutes and a few GB.
set -euo pipefail

root=$(git rev-parse --show-toplevel)
cd "$root"

if [ $# -gt 0 ]; then
    nodes=("$@")
else
    mapfile -t nodes < <(python3 .github/scripts/release-targets.py | python3 -c '
import json, sys
for t in json.load(sys.stdin):
    if t["loader"] == "fabric":
        print(t["node"])')
fi

tasks=()
for node in "${nodes[@]}"; do tasks+=(":${node}:check"); done
echo "check-all: ${nodes[*]}"
./gradlew --configure-on-demand --continue "${tasks[@]}"
echo "check-all: every node passed (${#nodes[@]})"
