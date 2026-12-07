#!/usr/bin/env bash
#
# Starts the Minecraft 1.7.10 port (legacy/1.7.10) in Forge's production game, headless, with
# the reobfuscated jar in its mods folder, and checks that the mod loaded:
#
#   .claude/skills/game-test/legacy-1.7.10.sh            # the client: title screen screenshot
#   .claude/skills/game-test/legacy-1.7.10.sh server     # the dedicated server
#
# The client runs on Xvfb with Mesa's software OpenGL (LWJGL 2 needs `xrandr`: package
# x11-xserver-utils). Gradle runs on Java 25 (RetroFuturaGradle 2), the game on Java 8.
# The server needs legacy/1.7.10/run/obfuscated/eula.txt: accepting Mojang's EULA is the
# user's decision, so this script never writes it.
set -uo pipefail

side=${1:-client}
root=$(cd "$(dirname "$0")/../../.." && pwd)
project="$root/legacy/1.7.10"
out="$project/build/game-test"
log="$out/$side.log"
mkdir -p "$out"
export JAVA_HOME=${LEGACY_GRADLE_JAVA:-/usr/lib/jvm/java-25-openjdk-amd64}
gradle=("$project/gradlew" -p "$project" --no-daemon -I "$root/.github/scripts/central-mirror.gradle")

wait_for() { # pattern, seconds
    local i
    for ((i = 0; i < $2; i += 5)); do
        grep -qE "$1|BUILD FAILED|Exception in thread \"main\"" "$log" 2>/dev/null && return 0
        sleep 5
    done
    return 1
}

if [ "$side" = server ]; then
    if [ ! -f "$project/run/obfuscated/eula.txt" ]; then
        echo "No run/obfuscated/eula.txt: accept Mojang's EULA there first (eula=true)." >&2
        exit 2
    fi
    (sleep 900 | timeout 900 "${gradle[@]}" runObfServer > "$log" 2>&1) &
    wait_for 'Done \(' 600
    grep -E "Living Horizon|Done \(|FAILED|Exception" "$log" | head -20
    pkill -f 'runObfServer|GradleStartServer|minecraft_server' || true
else
    display=:77
    Xvfb "$display" -screen 0 1280x720x24 >/dev/null 2>&1 &
    xvfb=$!
    sleep 1
    (DISPLAY=$display timeout 900 "${gradle[@]}" runObfClient > "$log" 2>&1) &
    wait_for 'Sound engine started' 600
    sleep 20
    DISPLAY=$display import -window root "$out/title.png"
    grep -E "Living Horizon|GL info|FAILED|Exception in" "$log" | head -20
    echo "Screenshot: $out/title.png"
    pkill -f 'runObfClient|GradleStart|launchwrapper' || true
    kill "$xvfb" 2>/dev/null
fi
grep -q "Living Horizon .* loaded" "$log"
