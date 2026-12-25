#!/usr/bin/env bash
# Runs the client game tests: the real game with the mod, driven by the scenarios in
# src/gametest/java, under a virtual display. Prints the scenario log lines and the
# screenshots taken. See SKILL.md next to this file.
#
#   .claude/skills/game-test/run.sh [scenario[,scenario...]|all] [--sodium] [--shaders <pack>]
#       [--with <project[,project...]>]... [--pack <project[,project...]>]
#
# --shaders loads Sodium and Iris and turns the shader pack on (its zip, as players have it, or unpacked).
# --with loads other mods, by their Modrinth project (immersive-aircraft), for this run only.
# --pack turns resource packs on, by their Modrinth project (fresh-animations), for this run only.
#
# Runs the active version, 1.21.11. LH_NODE=26.1.x runs another Fabric target (its name in
# stonecutter.properties.toml); the scenarios are the same on every one.
# LH_GRAPHICS=vulkan starts the game with Vulkan (26.2 and later; here Mesa's software lavapipe,
# apt-get install mesa-vulkan-drivers), LH_VK_VALIDATION=1 with Vulkan's validation layers too
# (apt-get install vulkan-validationlayers): their messages go to the game's log.
# LH_LOADER=0.19.5 runs another Fabric Loader than the node's, for a mod that asks for a newer one.
#
# Exit code: the game's (0 when every scenario ran without an assertion failing).
set -uo pipefail

ROOT="$(cd "$(dirname "$0")/../../.." && pwd)"
SCENARIO="${1:-all}"
shift || true
WITH_SODIUM=0
SHADERS=""
WITH=()
PACKS=()
SERVER=""
PROXY=""
EULA=0
while [ $# -gt 0 ]; do
    case "$1" in
        --sodium) WITH_SODIUM=1 ;;
        --shaders) WITH_SODIUM=1; [ -e "$2" ] || { echo "game-test: no shader pack $2"; exit 2; }
            SHADERS="$(cd "$(dirname "$2")" && pwd)/$(basename "$2")"; shift ;;
        --with) IFS=, read -ra list <<<"$2"; WITH+=("${list[@]}"); shift ;;
        --pack) IFS=, read -ra list <<<"$2"; PACKS+=("${list[@]}"); shift ;;
        # A server with the plugin (Paper, Spigot or Folia), for the pluginserver scenario; --eula
        # accepts the Minecraft EULA in its folder, only ever with the user's own consent.
        --paper) SERVER=paper ;;
        --spigot) SERVER=spigot ;;
        --folia) SERVER=folia ;;
        # The same server behind a proxy, which the client joins: velocity or bungeecord.
        --proxy) PROXY="$2"; shift ;;
        --eula) EULA=1 ;;
    esac
    shift
done

RUN_DIR="$ROOT/build/run/clientGameTest"
LOG="$ROOT/build/game-test.log"
mkdir -p "$ROOT/build"

# Cloud sessions reach the internet through a proxy that JAVA_TOOL_OPTIONS describes; the
# Gradle daemon does not always pick it up, so it is written where Gradle reads it. Its
# port changes from one session to the next: the lines are written anew every time.
if [[ "${JAVA_TOOL_OPTIONS:-}" =~ -Dhttps\.proxyHost=([^ ]+) ]]; then
    host="${BASH_REMATCH[1]}"
    port="$(sed -n 's/.*-Dhttps\.proxyPort=\([0-9]*\).*/\1/p' <<<"$JAVA_TOOL_OPTIONS")"
    props="$HOME/.gradle/gradle.properties"
    mkdir -p "$HOME/.gradle"
    touch "$props"
    sed -i '/^systemProp\.https\.proxy\(Host\|Port\)=/d; /^systemProp\.http\.nonProxyHosts=/d' "$props"
    {
        echo "systemProp.https.proxyHost=$host"
        echo "systemProp.https.proxyPort=$port"
        echo "systemProp.http.nonProxyHosts=localhost|127.0.0.1"
    } >>"$props"
fi

# The game version the node runs: the last of its mod.mc_releases, 1.21.11 for the active one.
GAME_VERSION="$(python3 - "$ROOT/stonecutter.properties.toml" "${LH_NODE:-1.21.11}" <<'PY'
import sys, tomllib
with open(sys.argv[1], "rb") as f:
    print(tomllib.load(f)[sys.argv[2]]["mod"]["mc_releases"][-1])
PY
)" || { echo "game-test: no node ${LH_NODE:-1.21.11} in stonecutter.properties.toml"; exit 2; }

# The latest release, or beta when there is none, of a Modrinth project for this version:
# a mod for Fabric into $MODS, or a resource pack (loader "minecraft") into $PACKS_DIR.
download() {
    local project="$1" loader="${2:-fabric}" file url
    if [ "$loader" = minecraft ]; then file="$PACKS_DIR/$project.zip"; else file="$MODS/$project.jar"; fi
    [ -s "$file" ] && return 0
    url="$(curl -sS "https://api.modrinth.com/v2/project/$project/version?game_versions=%5B%22$GAME_VERSION%22%5D&loaders=%5B%22$loader%22%5D" \
        | python3 -c 'import json,sys
versions = json.load(sys.stdin)
chosen = next((v for v in versions if v["version_type"] == "release"), versions[0] if versions else None)
print([f["url"] for f in chosen["files"] if f["primary"]][0] if chosen else "")')"
    [ -n "$url" ] && curl -sSfL -o "$file" "$url" || { echo "game-test: could not download $project"; exit 2; }
}

MOD_ARGS=()
MOD_DIRS=()
if [ "$WITH_SODIUM" = 1 ]; then
    MODS="$ROOT/build/game-test-mods/$GAME_VERSION"
    mkdir -p "$MODS"
    download sodium
    if [ -n "$SHADERS" ]; then
        download iris
        MOD_ARGS+=("-Plh.shaderpack=$SHADERS")
    else
        rm -f "$MODS/iris.jar"
    fi
    MOD_DIRS+=("$MODS")
fi
# Each other mod in a folder of its own, so that it is loaded only by the runs that ask for it.
for project in "${WITH[@]}"; do
    MODS="$ROOT/build/game-test-mods/$GAME_VERSION-with/$project"
    mkdir -p "$MODS"
    download "$project"
    MOD_DIRS+=("$MODS")
done
# Fabric Loader reads several folders, separated as in a class path.
[ ${#MOD_DIRS[@]} -gt 0 ] && MOD_ARGS+=("-Plh.mods=$(IFS=:; echo "${MOD_DIRS[*]}")")
if [ ${#PACKS[@]} -gt 0 ]; then
    # Its own folder per run: every pack in it is turned on.
    PACKS_DIR="$ROOT/build/game-test-packs/$GAME_VERSION"
    rm -rf "$PACKS_DIR/on"
    mkdir -p "$PACKS_DIR/on"
    for project in "${PACKS[@]}"; do
        download "$project" minecraft
        cp "$PACKS_DIR/$project.zip" "$PACKS_DIR/on/"
    done
    MOD_ARGS+=("-Plh.resourcepacks=$PACKS_DIR/on")
fi

if [ -n "$SERVER" ]; then
    # A server of that platform for the node's game version, the plugin built from plugins/, and
    # the server's settings: a flat world, offline, its console open to the scenario (RCON).
    # Paper, Folia: their latest stable build. Spigot: built once by BuildTools (several minutes).
    SERVER_DIR="$ROOT/build/game-test-server/$SERVER/$GAME_VERSION"
    mkdir -p "$SERVER_DIR/plugins"
    if [ ! -s "$SERVER_DIR/server.jar" ]; then
        case "$SERVER" in
            paper | folia)
                url="$(curl -sS "https://fill.papermc.io/v3/projects/$SERVER/versions/$GAME_VERSION/builds" | python3 -c 'import json,sys
builds = [b for b in json.load(sys.stdin) if b["channel"] == "STABLE"]
print(builds[0]["downloads"]["server:default"]["url"] if builds else "")')"
                [ -n "$url" ] && curl -sSfL -o "$SERVER_DIR/server.jar" "$url" || { echo "game-test: no $SERVER build for $GAME_VERSION"; exit 2; }
                ;;
            spigot)
                TOOLS="$ROOT/build/game-test-server/buildtools"
                mkdir -p "$TOOLS"
                [ -s "$TOOLS/BuildTools.jar" ] || curl -sSfL -o "$TOOLS/BuildTools.jar" \
                    https://hub.spigotmc.org/jenkins/job/BuildTools/lastSuccessfulBuild/artifact/target/BuildTools.jar
                echo "game-test: building Spigot $GAME_VERSION with BuildTools ($TOOLS/buildtools.log)"
                (cd "$TOOLS" && java -jar BuildTools.jar --rev "$GAME_VERSION" --output-dir "$TOOLS" >"$TOOLS/buildtools.log" 2>&1) \
                    && cp "$TOOLS/spigot-$GAME_VERSION.jar" "$SERVER_DIR/server.jar" || { echo "game-test: BuildTools failed"; exit 2; }
                ;;
            *) echo "game-test: no server platform $SERVER"; exit 2 ;;
        esac
    fi
    rm -f "$ROOT"/plugins/paper/build/libs/livinghorizon-plugin-*.jar
    (cd "$ROOT" && ./gradlew -p plugins jar --console=plain -q --init-script "$ROOT/.github/scripts/central-mirror.gradle") || { echo "game-test: the plugin does not build"; exit 2; }
    rm -f "$SERVER_DIR"/plugins/livinghorizon-plugin-*.jar
    cp "$ROOT"/plugins/paper/build/libs/livinghorizon-plugin-*[0-9].jar "$SERVER_DIR/plugins/"
    # A new world every run: the scenario writes the world's file before the server starts.
    rm -rf "$SERVER_DIR/world" "$SERVER_DIR/world_nether" "$SERVER_DIR/world_the_end" "$SERVER_DIR/server.log"
    cat >"$SERVER_DIR/server.properties" <<'PROPS'
server-port=25590
online-mode=false
white-list=false
enable-rcon=true
rcon.port=25591
rcon.password=livinghorizon
level-type=minecraft\:flat
generate-structures=false
spawn-protection=0
difficulty=peaceful
view-distance=4
simulation-distance=4
PROPS
    if [ "$EULA" = 1 ]; then echo "eula=true" >"$SERVER_DIR/eula.txt"; fi
    MOD_ARGS+=("-Plh.server=$SERVER_DIR" "-Plh.serverPlatform=$SERVER")
fi

if [ -n "$PROXY" ]; then
    # The proxy's latest build and its settings: offline, no forwarding, one backend, the server above.
    PROXY_DIR="$ROOT/build/game-test-server/$PROXY"
    mkdir -p "$PROXY_DIR"
    if [ ! -s "$PROXY_DIR/proxy.jar" ]; then
        case "$PROXY" in
            velocity)
                url="$(curl -sS https://fill.papermc.io/v3/projects/velocity | python3 -c 'import json,sys,urllib.request
versions = json.load(sys.stdin)["versions"]
latest = [v for group in versions.values() for v in group if "SNAPSHOT" not in v][0]
builds = json.load(urllib.request.urlopen("https://fill.papermc.io/v3/projects/velocity/versions/" + latest + "/builds"))
print(builds[0]["downloads"]["server:default"]["url"])')"
                [ -n "$url" ] && curl -sSfL -o "$PROXY_DIR/proxy.jar" "$url" || { echo "game-test: no Velocity build"; exit 2; }
                ;;
            bungeecord)
                curl -sSfL -o "$PROXY_DIR/proxy.jar" \
                    https://ci.md-5.net/job/BungeeCord/lastSuccessfulBuild/artifact/bootstrap/target/BungeeCord.jar \
                    || { echo "game-test: no BungeeCord build"; exit 2; }
                ;;
            *) echo "game-test: no proxy $PROXY"; exit 2 ;;
        esac
    fi
    rm -f "$PROXY_DIR/proxy.log"
    case "$PROXY" in
        velocity) cat >"$PROXY_DIR/velocity.toml" <<'TOML'
bind = "0.0.0.0:25577"
online-mode = false
player-info-forwarding-mode = "none"

[servers]
backend = "127.0.0.1:25590"
try = ["backend"]

[forced-hosts]
TOML
            ;;
        bungeecord) cat >"$PROXY_DIR/config.yml" <<'YAML'
listeners:
- host: 0.0.0.0:25577
  motd: Living Horizon test
  max_players: 10
  force_default_server: true
  priorities:
  - backend
servers:
  backend:
    address: 127.0.0.1:25590
    restricted: false
online_mode: false
ip_forward: false
YAML
            ;;
    esac
    # Velocity 4 runs on Java 25, newer than the game's: the one Gradle keeps for the plugin's checks.
    PROXY_JAVA="$(ls -d "$HOME"/.gradle/jdks/*25*/bin/java 2>/dev/null | head -n1)"
    [ -z "$PROXY_JAVA" ] && (cd "$ROOT" && ./gradlew -p plugins checkNewestSpigot --console=plain -q \
        --init-script "$ROOT/.github/scripts/central-mirror.gradle") \
        && PROXY_JAVA="$(ls -d "$HOME"/.gradle/jdks/*25*/bin/java 2>/dev/null | head -n1)"
    MOD_ARGS+=("-Plh.proxy=$PROXY_DIR" ${PROXY_JAVA:+"-Plh.proxyJava=$PROXY_JAVA"})
fi

command -v xvfb-run >/dev/null || { echo "game-test: xvfb-run is missing (apt-get install xvfb)"; exit 2; }

# From 26.3 the game opens its window with SDL, which asks Xvfb for an sRGB GLX visual it
# does not have; through EGL it gets Mesa's OpenGL all the same (needs libegl1 and
# libegl-mesa0). Older versions open theirs with GLFW and never read this.
export SDL_VIDEO_FORCE_EGL=1

cd "$ROOT"
status=1
# Maven Central sometimes answers 429 (too many requests): a failed resolve is tried again. Never on
# a bare "429": the game's log has it in names (net/minecraft/class_429), and a failed scenario ran three times.
for attempt in 1 2 3; do
    xvfb-run -a -s "-screen 0 ${LH_XVFB_SCREEN:-1280x720x24}" \
        ./gradlew "${LH_NODE:+:$LH_NODE:}runClientGameTest" --no-daemon ${LH_NODE:+--configure-on-demand} "-Plh.scenario=$SCENARIO" ${LH_GRAPHICS:+-Plh.graphics=$LH_GRAPHICS} ${LH_VK_VALIDATION:+-Plh.vulkanValidation=true} ${LH_LOADER:+-Plh.loader=$LH_LOADER} "${MOD_ARGS[@]}" >"$LOG" 2>&1
    status=$?
    if [ $status -eq 0 ] || ! grep -q -E "Could not (resolve|GET|HEAD|download)|status code 429|Too Many Requests" "$LOG"; then break; fi
    echo "game-test: dependency download failed, trying again ($attempt)"
    sleep $((attempt * 20))
done

echo "game-test: exit $status, full log in $LOG"
grep -E "LHTEST |AssertionError|Exception in|Caused by|Impostors could not|: error:|What went wrong|FAILED" "$LOG" \
    | grep -v -E "OpenAL|Realms|ClassNotFoundException" | sed 's/^.*\[STDOUT\]: //' | head -100
if [ -d "$RUN_DIR/screenshots" ]; then
    echo "game-test: screenshots"
    ls -1 "$RUN_DIR/screenshots" | sed "s#^#  $RUN_DIR/screenshots/#"
fi
exit $status
