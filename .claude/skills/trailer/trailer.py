"""Films the trailer: starts the real game with the director mod, asks it for the shots, one by one.

    python trailer.py fetch                brings the mods and shader packs of setup.json the launcher's profile has not
    python trailer.py prepare              the game's folder: mods, settings, a copy of the world
    python trailer.py game                 starts the game on a desktop of its own and stays with it
    python trailer.py world                makes the film's world from its seed, where there was none to copy
    python trailer.py land [dimension]     makes the land the cameras see, and surveys it (in `game --far land`)
    python trailer.py stage [dimension]    puts the cast in the world, once for all its shots (scenes.py)
    python trailer.py film <take> ...      films takes of the storyboard (places.py says where they go)
    python trailer.py run <Script> [k=v]   compiles the shots and runs one of them in that game
    python trailer.py check                compiles the director and the shots, without a game
    python trailer.py stop                 closes the game

The game is the one the launcher installed, started as the launcher does: production jars, the real
Voxy, Iris and shader pack. The user's world is copied, never opened. See SKILL.md.
"""
from __future__ import annotations

import argparse
import ctypes
import hashlib
import json
import os
import re
import shutil
import socket
import subprocess
import sys
import time
import zipfile
from ctypes import wintypes
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE), str(HERE.parent / "shader-bench")]
from places import ROOT, TAKES, WORK, need, room

# What the film is made with: the versions, each file and where it comes from, the world's seed.
SETUP = json.loads((HERE / "setup.json").read_text(encoding="utf-8"))
MINECRAFT = SETUP["minecraft"]
LOADER = f"{MINECRAFT}-{SETUP['loader']}"
PORT = 25871
APPDATA = Path(os.environ.get("APPDATA", ""))
META = APPDATA / "ModrinthApp" / "meta"
# The user's own folder of the game, only ever read: a mod, a shader pack or the world it has is taken from there.
PROFILE = Path(os.environ.get("LH_PROFILE", APPDATA / "ModrinthApp" / "profiles" / "Fabric 26.3"))
WORLD = SETUP["world"]["name"]
JDK = Path(os.environ.get("LH_JDK", r"C:\Program Files\Eclipse Adoptium\jdk-25.0.4.101-hotspot"))
GAME_JAR = (Path.home() / ".gradle/caches/fabric-loom/minecraftMaven/net/minecraft/minecraft-merged-deobf"
            / MINECRAFT / f"minecraft-merged-deobf-{MINECRAFT}.jar")
RUN = WORK / "game"
FETCHED = WORK / "files"
CLASSES = WORK / "classes"
# How the takes are kept: nothing the eye could tell from the game's own picture, about 100 Mb a second of film.
CODEC = "-c:v hevc_nvenc -preset p4 -rc constqp -qp 12"
# The same by the processor, slower and larger, for when the game leaves the graphics card no memory to encode with.
CODEC_CPU = "-c:v libx264 -preset superfast -qp 11"
# Memory, in GB: the most this game may take, what must be left to start it beside its heap (it takes seven of
# them, in 1440p under a shader pack), and what it always leaves the others.
MOST, START_BESIDE, LEAVE_BELOW = 13, 11, 3
# The disk the game is on, in GB: what must be left to start it, and what it leaves.
DISK_START, DISK_LEAVE = 2.5, 1

# The mods of setup.json by the game they are for: Voxy films, and for a look at it Distant Horizons takes its
# place, or nothing does: the render distance as anyone has it, its fog too. Voxygen only makes the land: it
# sends every mob as far as its land goes, and the game draws them there itself, beside the mod's copies.
FAR = ("distanthorizons",)
FOLDERS = ("mods", "shaderpacks", "resourcepacks")
VOXY, MAKER = "voxy", "voxyworldgenv3"
GAMES = {"mods": (*FAR, MAKER), "mods-land": FAR, "mods-none": (VOXY, MAKER, *FAR), **{f"mods-{far}": (VOXY, MAKER, *(other for other in FAR if other != far)) for far in FAR}}
# Where Voxygen makes the land the cameras see: x, y, z, and how far round, in chunks.
LAND = {"overworld": [(-1500, 200, 200, 112), (-2300, 220, 0, 80), (1400, 200, 450, 85)], "the_nether": [(0, 100, 100, 30)], "the_end": [(1100, 160, 0, 56), (0, 160, 0, 30)]}
OPTIONS = {
    "pauseOnLostFocus": "false", "soundCategory_master": "0.0", "lang": "en_us", "maxFps": "260", "enableVsync": "false",
    "renderDistance": "2", "simulationDistance": "5", "entityDistanceScaling": "1.0", "bobView": "false", "narrator": "0",
    "tutorialStep": "none", "skipMultiplayerWarning": "true", "fullscreen": "false", "particles": "0", "mipmapLevels": "4",
    "inactivityFpsLimit": "\"minimized\"", "musicToast": "\"never\"", "entityShadows": "true", "chunkSectionFadeInTime": "0.0",
    "preferredGraphicsBackend": "\"opengl\"",
    # What a picture depends on, so that it is the same from one computer to another.
    "version": "5023", "onboardAccessibility": "false", "joinedFirstServer": "true", "graphicsPreset": "\"custom\"", "ao": "true", "biomeBlendRadius": "2",
    "cutoutLeaves": "true", "improvedTransparency": "false", "textureFiltering": "0", "maxAnisotropyBit": "2", "renderClouds": "\"false\"", "cloudRange": "128",
    "weatherRadius": "10", "vignette": "true", "gamma": "0.5", "fov": "0.0", "fovEffectScale": "1.0", "screenEffectScale": "1.0", "darknessEffectScale": "1.0",
    "glintSpeed": "0.5", "glintStrength": "0.75", "guiScale": "2", "showAutosaveIndicator": "false",
}


def say(text: str) -> None:
    print(text, flush=True)


def libraries() -> list[Path]:
    """What the launcher puts on the game's class path on Windows."""
    version = json.loads((META / "versions" / LOADER / f"{LOADER}.json").read_text(encoding="utf-8"))
    found = []
    for library in version["libraries"]:
        if not library.get("include_in_classpath", True) or not allowed(library.get("rules")):
            continue
        artifact = library.get("downloads", {}).get("artifact") or {}
        path = artifact.get("path")
        if not path:
            group, name, number, *classifier = library["name"].split(":")
            path = f"{group.replace('.', '/')}/{name}/{number}/{name}-{number}{'-' + classifier[0] if classifier else ''}.jar"
        found.append(META / "libraries" / path)
    # Mojang changes the list of a version already out, and the launcher brings the new files only as that version is
    # played: until then, those the game was last started with.
    kept = WORK / "libraries.txt"
    missing = [str(path) for path in found if not path.exists()]
    if missing and kept.exists():
        found = [Path(line) for line in kept.read_text(encoding="utf-8").splitlines()]
        missing = [str(path) for path in found if not path.exists()]
    if missing:
        raise SystemExit("not installed by the launcher, play the version once with it: " + ", ".join(missing))
    kept.write_text("\n".join(map(str, found)), encoding="utf-8")
    return found


def allowed(rules: list | None) -> bool:
    if not rules:
        return True
    verdict = False
    for rule in rules:
        system = rule.get("os", {})
        if system.get("name", "windows") == "windows" and system.get("arch", "x86_64") in ("x86_64", "amd64"):
            verdict = rule["action"] == "allow"
    return verdict


def asset_index() -> str:
    return json.loads((META / "versions" / LOADER / f"{LOADER}.json").read_text(encoding="utf-8"))["assetIndex"]["id"]


def mod_jar() -> Path:
    built = sorted((ROOT / "versions" / f"{MINECRAFT}.x" / "build" / "libs").glob(f"livinghorizon-*+mc{MINECRAFT}.jar"),
                   key=lambda jar: jar.stat().st_mtime)
    if not built:
        raise SystemExit(f"build the mod first: ./gradlew :{MINECRAFT}.x:jar --configure-on-demand")
    return built[-1]


def nested(jar: Path, into: Path) -> list[Path]:
    """The jars a jar carries: the Fabric API is a bundle of them, and the compiler does not look inside."""
    import zipfile
    into.mkdir(parents=True, exist_ok=True)
    out = []
    with zipfile.ZipFile(jar) as bundle:
        for name in bundle.namelist():
            if name.startswith("META-INF/jars/") and name.endswith(".jar"):
                target = into / Path(name).name
                if not target.exists():
                    target.write_bytes(bundle.read(name))
                out.append(target)
    return out


def class_path() -> str:
    mods = sorted((RUN / "mods").glob("*.jar"))
    bundles = [jar for mod in mods if mod.name.startswith("fabric-api") for jar in nested(mod, WORK / "fabric-api")]
    jars = [GAME_JAR, *libraries(), *bundles, *[m for m in mods if not m.name.startswith("lhdirector")]]
    return os.pathsep.join(map(str, jars))


def compile_java(sources: list[Path], into: Path, path: str) -> None:
    if into.exists():
        shutil.rmtree(into)
    into.mkdir(parents=True)
    # The list of files goes through a file: Windows caps a command's length.
    arguments = into.parent / (into.name + ".args")
    quoted = [str(p).replace("\\", "/") for p in sources]
    arguments.write_text("\n".join([
        "-proc:none", "-nowarn", "-encoding UTF-8", "--release 25", f'-d "{into.as_posix()}"',
        f'-cp "{path.replace(chr(92), "/")}"', *[f'"{p}"' for p in quoted]]), encoding="utf-8")
    done = subprocess.run([str(JDK / "bin" / "javac.exe"), f"@{arguments}"], capture_output=True, text=True, encoding="utf-8", errors="replace")
    if done.returncode:
        raise SystemExit(done.stdout + done.stderr)


def build_director() -> Path:
    """The director's jar, compiled against the game itself: 26.3 is not obfuscated, nothing to remap."""
    import zipfile
    source = HERE / "director"
    compile_java(sorted((source / "src").rglob("*.java")), CLASSES / "director", class_path())
    jar = RUN / "mods" / "lhdirector.jar"
    with zipfile.ZipFile(jar, "w", zipfile.ZIP_DEFLATED) as bundle:
        for name in ("fabric.mod.json", "lhdirector.mixins.json"):
            bundle.write(source / name, name)
        for file in sorted((CLASSES / "director").rglob("*.class")):
            bundle.write(file, file.relative_to(CLASSES / "director").as_posix())
    return jar


def brought(wanted: dict, folder: str) -> Path | None:
    """A file of setup.json, the very same: from the user's profile, turned off there or not, from the game's own launcher, or from what fetch brought."""
    for file in (PROFILE / folder / wanted["file"], PROFILE / folder / (wanted["file"] + ".disabled"), APPDATA / ".minecraft" / folder / wanted["file"], FETCHED / wanted["file"]):
        if file.exists() and hashlib.sha512(file.read_bytes()).hexdigest() == wanted["sha512"]:
            return file
    return None


def worn(pack: dict) -> str:
    """The name of a resource pack once fitted to the film's game."""
    return f"{Path(pack['file']).stem} on {MINECRAFT}.zip"


def retouch(pack: Path, out: Path, changes: list[dict]) -> None:
    """The film's own copy of a shader pack, a few words of it changed: setup.json says which, and why. Its licence allows it for
    oneself: the copy stays on this computer, and a shot that names the pack is filmed with the pack itself."""
    with zipfile.ZipFile(pack) as source, zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as made:
        for entry in source.infolist():
            data = source.read(entry)
            for change in (c for c in changes if c["in"] == entry.filename):
                if data.count(change["from"].encode()) != 1:
                    raise SystemExit(f"{pack.name} is not the version this was written for: {change['from']!r} in {entry.filename}")
                data = data.replace(change["from"].encode(), change["to"].encode())
            made.writestr(entry, data)


def fetch(args: argparse.Namespace) -> None:
    """The mods and packs that are not on this computer yet, from their authors' own pages."""
    import urllib.request
    FETCHED.mkdir(parents=True, exist_ok=True)
    for folder in FOLDERS:
        for wanted in SETUP[folder]:
            if brought(wanted, folder):
                continue
            say(f"{wanted['file']}  {wanted['page']}")
            if args.list:
                continue
            with urllib.request.urlopen(urllib.request.Request(wanted["url"], headers={"User-Agent": "trailer-setup"}), timeout=60) as answer:
                data = answer.read()
            if hashlib.sha512(data).hexdigest() != wanted["sha512"]:
                raise SystemExit(f"{wanted['url']} is not the file the film was made with")
            (FETCHED / wanted["file"]).write_bytes(data)


def prepare(args: argparse.Namespace) -> None:
    """The game's folder. What it takes from the user's profile is copied, never written there."""
    for folder in (*FOLDERS, "config", "saves"):
        (RUN / folder).mkdir(parents=True, exist_ok=True)
    found = {wanted["file"]: brought(wanted, folder) for folder in FOLDERS for wanted in SETUP[folder]}
    missing = [wanted for folder in FOLDERS for wanted in SETUP[folder] if not found[wanted["file"]]]
    if missing:
        raise SystemExit("not on this computer, `python trailer.py fetch` brings them:\n" + "\n".join(f"  {wanted['file']}  {wanted['page']}" for wanted in missing))
    for kind in GAMES:
        (RUN / kind).mkdir(exist_ok=True)
        for old in (RUN / kind).glob("*.jar"):
            old.unlink()
    for mod in SETUP["mods"]:
        if mod["id"] not in GAMES["mods"]:
            shutil.copy2(found[mod["file"]], RUN / "mods" / mod["file"])
    shutil.copy2(mod_jar(), RUN / "mods")
    for pack in SETUP["shaderpacks"]:
        shutil.copy2(found[pack["file"]], RUN / "shaderpacks" / pack["file"])
        if "retouched" in pack:
            retouch(found[pack["file"]], RUN / "shaderpacks" / pack["retouched"]["file"], pack["retouched"]["changes"])
    for name, values in SETUP["config"].items():
        file = RUN / "config" / name
        if args.reset or not file.exists():
            file.write_text(toml(values) if name.endswith(".toml") else json.dumps(values, indent=2), encoding="utf-8")
    import scenes
    for pack in scenes.OPTIONS:
        tune(pack)
    import textures
    for pack in SETUP["resourcepacks"]:
        textures.fit(found[pack["file"]], RUN / "resourcepacks" / worn(pack), pack["minecraft"], MINECRAFT)
    options = {**OPTIONS, "resourcePacks": json.dumps(["vanilla", *(f"file/{worn(pack)}" for pack in SETUP["resourcepacks"])], separators=(",", ":"))}
    (RUN / "options.txt").write_text("".join(f"{key}:{value}\n" for key, value in options.items()), encoding="utf-8")
    copy_world(args.reset)
    say(f"director: {build_director()}")
    for kind, without in GAMES.items():
        for mod in SETUP["mods"]:
            here = RUN / "mods" / mod["file"]
            if kind != "mods" and mod["id"] not in without:
                os.link(here, RUN / kind / mod["file"]) if here.exists() else shutil.copy2(found[mod["file"]], RUN / kind / mod["file"])
        for name in ("lhdirector.jar", mod_jar().name) if kind != "mods" else ():
            os.link(RUN / "mods" / name, RUN / kind / name)
    say("mods: " + ", ".join(sorted(p.name for p in (RUN / "mods").glob("*.jar"))))


def toml(tables: dict) -> str:
    """Settings by table, the first ones in none."""
    return "".join((f"[{table}]\n" if table else "") + "".join(f"{key} = {json.dumps(value)}\n" for key, value in values.items()) for table, values in tables.items())


def copy_world(afresh: bool) -> None:
    """The world as the profile has it, and what the mod remembers of it."""
    world, kept = RUN / "saves" / WORLD, PROFILE / "saves" / WORLD
    if not kept.exists():
        if not world.exists():
            say(f"no world {WORLD} to copy: once the game is open, `python trailer.py world` makes it from its seed, then `python trailer.py land` its land")
        return
    if afresh and world.exists():
        shutil.rmtree(world)
    if world.exists():
        return
    say(f"copying the world {WORLD}")
    # robocopy: eight files at once; below 8 it says how it went, not that it failed. Distant Horizons makes its
    # own database again: one version does not read a later one's.
    code = subprocess.run(["robocopy", str(kept), str(world), "/E", "/MT:8", "/NFL", "/NDL", "/NJH", "/NP", "/XF", "session.lock", "DistantHorizons.sqlite*"], stdout=subprocess.DEVNULL).returncode
    if code >= 8:
        raise SystemExit(f"robocopy failed: {code}")
    memory = PROFILE / "config" / "livinghorizon"
    for kind in ("mobs", "foreseen", "ground", "calendar"):
        for item in (memory / kind).glob(f"local-{WORLD.lower()}*"):
            target = RUN / "config" / "livinghorizon" / kind / item.name
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copytree(item, target, dirs_exist_ok=True) if item.is_dir() else shutil.copy2(item, target)


def game(args: argparse.Namespace) -> int:
    """The game, on a desktop of its own: it never takes the mouse, the focus or a corner of the screen."""
    import desktop
    desktop.NAME = "lh-trailer"
    if not desktop.inside():
        if user_games():
            raise SystemExit("a game is open: film once it is closed, there is not enough memory for both")
        heap, needed = args.memory.lower(), START_BESIDE
        needed += float(heap[:-1]) / (1024 if heap[-1] == "m" else 1)
        if free_memory() < needed:
            raise SystemExit(f"{free_memory():.1f} GB of memory left, {needed:.1f} needed: close something first")
        need(RUN, DISK_START)
        if args.pack:
            wear(args.pack)
        return desktop.run_again(int(MOST * 2**30))
    natives = WORK / "natives"
    for kind in ("java", "jna", "lwjgl", "netty"):
        (natives / kind).mkdir(parents=True, exist_ok=True)
    jar = META / "versions" / LOADER / f"{LOADER}.jar"
    line = [str(JDK / "bin" / "java.exe"), "-Xms1g", f"-Xmx{args.memory}", "-XX:+UseCompactObjectHeaders", "-XX:StackShadowPages=32",
            "--enable-native-access=ALL-UNNAMED", "--add-exports", "java.base/jdk.internal.misc=ALL-UNNAMED",
            f"-Djava.library.path={natives / 'java'}", f"-Djna.tmpdir={natives / 'jna'}",
            f"-Dorg.lwjgl.system.SharedLibraryExtractPath={natives / 'lwjgl'}", f"-Dio.netty.native.workdir={natives / 'netty'}",
            "-Dminecraft.launcher.brand=lh-trailer", "-Dminecraft.launcher.version=1", f"-Dlh.director.port={PORT}",
            # Voxy takes most of the graphics card for its terrain otherwise, and memory as much.
            "-Dvoxy.geometryBufferSizeOverrideMB=1024",
            f"-Dlh.director.ffmpeg={shutil.which('ffmpeg')}", *([f"-Dfabric.modsFolder={RUN / f'mods-{args.far}'}"] if args.far else []), *args.jvm,
            "-cp", os.pathsep.join(map(str, [*libraries(), jar])), "net.fabricmc.loader.impl.launch.knot.KnotClient",
            "--username", "Director", "--uuid", "00000000000000000000000000000001", "--accessToken", "0", "--version", LOADER,
            "--versionType", "release", "--gameDir", str(RUN), "--assetsDir", str(META / "assets"), "--assetIndex", asset_index(),
            "--width", "1280", "--height", "720", *(["--quickPlaySingleplayer", args.world] if (RUN / "saves" / args.world).exists() else [])]
    with open(WORK / "game.log", "w", encoding="utf-8") as log:
        # Below the normal priority: the user's own programs go first.
        process = subprocess.Popen(line, cwd=RUN, stdout=log, stderr=subprocess.STDOUT, creationflags=0x4000)
        say(f"game started: {process.pid}")
        code = watch(process)
    say(f"game ended: {code}")
    return code


def free_memory() -> float:
    """What Windows can still promise to programs, in GB: past it, any of them may be refused and crash."""
    class Status(ctypes.Structure):
        _fields_ = [("length", wintypes.DWORD), ("load", wintypes.DWORD),
                    *[(name, ctypes.c_uint64) for name in ("total", "available", "commit", "free", "virtual", "unused", "extended")]]
    status = Status(length=ctypes.sizeof(Status))
    ctypes.windll.kernel32.GlobalMemoryStatusEx(ctypes.byref(status))
    return status.free / 2**30


def user_games() -> list[int]:
    """The games the user plays: launchers start them with javaw, this script with java."""
    class Entry(ctypes.Structure):
        _fields_ = [("size", wintypes.DWORD), ("usage", wintypes.DWORD), ("pid", wintypes.DWORD), ("heap", ctypes.c_void_p),
                    ("module", wintypes.DWORD), ("threads", wintypes.DWORD), ("parent", wintypes.DWORD), ("priority", wintypes.LONG),
                    ("flags", wintypes.DWORD), ("file", wintypes.WCHAR * 260)]
    kernel32 = ctypes.windll.kernel32
    kernel32.CreateToolhelp32Snapshot.restype = wintypes.HANDLE
    snapshot = wintypes.HANDLE(kernel32.CreateToolhelp32Snapshot(2, 0))
    entry, found = Entry(size=ctypes.sizeof(Entry)), []
    more = kernel32.Process32FirstW(snapshot, ctypes.byref(entry))
    while more:
        if entry.file.lower() == "javaw.exe":
            found.append(entry.pid)
        more = kernel32.Process32NextW(snapshot, ctypes.byref(entry))
    kernel32.CloseHandle(snapshot)
    return found


def watch(process: subprocess.Popen) -> int:
    """Until the game ends. The computer is its user's: as soon as they open a game of their own, or
    memory runs short, this one leaves. Both at once took all of it, and theirs crashed."""
    while process.poll() is None:
        theirs, free, disk = user_games(), free_memory(), room(RUN)
        if theirs or free < LEAVE_BELOW or disk < DISK_LEAVE:
            say(f"leaving: {'another game was opened' if theirs else f'{free:.1f} GB of memory left, {disk:.1f} GB of disk'}")
            process.kill()
            break
        time.sleep(0.5)
    return process.wait()


def ask(request: dict, timeout: float | None = None) -> dict:
    with socket.create_connection(("127.0.0.1", PORT), timeout=10) as connection:
        connection.settimeout(timeout)
        connection.sendall((json.dumps(request) + "\n").encode())
        data = b""
        while not data.endswith(b"\n"):
            part = connection.recv(65536)
            if not part:
                raise SystemExit("the game closed the connection")
            data += part
    return json.loads(data)


def wait_world(seconds: float) -> None:
    """Until the world is open and nothing covers it."""
    until, last = time.time() + seconds, None
    while time.time() < until:
        try:
            last = ask({}, 10)
            if last.get("world"):
                return
        except OSError as error:
            last = str(error)
        time.sleep(1)
    raise SystemExit(f"no world after {seconds:.0f} s: {last}")


def wait_title(seconds: float) -> None:
    """Until the game stands at its title screen."""
    until, last = time.time() + seconds, None
    while time.time() < until:
        try:
            last = ask({}, 10)
            if last.get("screen") == "TitleScreen":
                return
        except OSError as error:
            last = str(error)
        time.sleep(1)
    raise SystemExit(f"no title screen after {seconds:.0f} s: {last}")


def new_world(args: argparse.Namespace) -> None:
    """The film's world, made by the game from its seed."""
    shots()
    wait_title(args.wait)
    say(json.dumps(play("NewWorld", {"name": WORLD, "seed": SETUP["world"]["seed"]})))


def make_land(args: argparse.Namespace) -> None:
    """Sends Voxygen over the land the cameras see, then surveys it. A dimension is entered with Voxygen held; nobody walks off meanwhile."""
    shots()
    wait_world(args.wait)
    for world in args.worlds or LAND:
        for x, y, z, radius in LAND[world]:
            play("Scout", {"do": "gamemode spectator;gamerule advance_time false;weather clear 1000000;tick freeze;voxygen pause", "dim": world, "x": x, "y": y, "z": z, "wait": 5})
            play("Scout", {"do": f"voxygen radius {radius};voxygen resume", "wait": 10})
            calm = 0
            while calm < 3:
                said = play("Scout", {"do": "voxygen status"})["voxygen status"]
                calm = calm + 1 if re.search(r"\b0 in flight, 0 left", said) else 0
                say(f"{world} {x} {z}: {said}")
                time.sleep(5)
        play("Scout", {"do": "voxygen pause;tick unfreeze"})
        if world != "the_nether":
            say(f"{world}: " + json.dumps(play("Survey", {"dim": world, "out": str(WORK / "survey" / world)})))


def shots() -> Path:
    """The scripts, compiled as they are now; the game loads them from there each time."""
    sources = sorted((HERE / "shots").rglob("*.java"))
    known = hashlib.sha256(mod_jar().read_bytes())
    for source in sources + sorted((HERE / "director" / "src").rglob("*.java")):
        known.update(source.read_bytes())
    into = CLASSES / f"shots-{known.hexdigest()[:12]}"
    if not (into / "whole").exists():
        for old in CLASSES.glob("shots-*"):
            shutil.rmtree(old, ignore_errors=True) if old.is_dir() else old.unlink(missing_ok=True)
        compile_java(sources, into, os.pathsep.join([str(CLASSES / "director"), class_path()]))
        (into / "whole").touch()
    return into


def play(script: str, values: dict):
    """Runs one of the scripts in the game; what it answered."""
    answer = ask({"classes": str(shots()), "script": f"fr.clixmods.trailer.shots.{script}", "args": values})
    if not answer["ok"]:
        raise SystemExit(answer["error"])
    return answer.get("result")


def run(args: argparse.Namespace) -> None:
    shots()
    wait_world(args.wait)
    values = {key: typed(value) for key, value in (pair.split("=", 1) for pair in args.values)}
    started = time.time()
    result = play(args.script, values)
    say(result if isinstance(result, str) else json.dumps(result, indent=1, ensure_ascii=False))
    say(f"({time.time() - started:.1f} s)")


def typed(value: str):
    """Lists and objects as JSON; the rest as the words they are, which the scripts read as numbers where they want one."""
    return json.loads(value) if value[:1] in "[{" else value


def stage(args: argparse.Namespace) -> None:
    """The cast in its places: worked out on the land surveyed, the same every time."""
    import scenes
    shots()
    wait_world(args.wait)
    for world in args.worlds or [world for world, groups in scenes.CAST.items() if groups]:
        where, groups = cast(world), []
        for group in scenes.CAST[world]:
            places = where[group.tag]
            if args.only and group.tag not in args.only.split(","):
                continue
            groups.append({"tag": group.tag, "type": group.type, "at": places, "ai": group.ai, "count": group.count,
                           **({"each": group.each} if group.each else {}), **({"nbt": group.nbt} if group.nbt else {}),
                           **({"yaw": group.yaw} if group.yaw is not None else {}), **({"floor": group.floor} if group.floor else {})})
        built = [] if args.only else scenes.BUILT.get(world, [])
        say(f"{world}: " + json.dumps(play("Populate", {"dimension": world, "groups": groups, "commands": built,
                                                         **({"load": scenes.loaded(built)} if built else {})})))


def cast(world: str) -> dict[str, list]:
    """Where each of a dimension's cast stands: worked out on the land surveyed, or as cast.json has it."""
    import scenes
    from land import Land
    folder, taken = WORK / "survey" / world, []
    if (folder / "index.json").exists():
        land = Land(folder)
        return {group.tag: scenes.spread(land, group, k, taken) for k, group in enumerate(scenes.CAST[world])}
    kept = json.loads((HERE / "cast.json").read_text(encoding="utf-8")).get(world, {})
    return {group.tag: group.at if group.at is not None else kept[group.tag] for group in scenes.CAST[world]}


def keep_cast(args: argparse.Namespace) -> None:
    """Writes cast.json again, after a change to the groups of scenes.py."""
    import scenes
    worlds = {}
    for world in scenes.CAST:
        spread = {group.tag for group in scenes.CAST[world] if group.at is None}
        if spread:
            worlds[world] = {tag: places for tag, places in cast(world).items() if tag in spread}
    lines = [f" {json.dumps(world)}: {{\n" + ",\n".join(f"  {json.dumps(tag)}: {json.dumps(places, separators=(',', ':'))}" for tag, places in groups.items()) + "\n }"
             for world, groups in worlds.items()]
    (HERE / "cast.json").write_text("{\n" + ",\n".join(lines) + "\n}\n", encoding="utf-8", newline="\n")


def filmed(name: str, height: int) -> dict:
    """What the film script is asked for a take: the camera at every frame, and the scene as it was thought out."""
    import scenes
    import storyboard as story
    take = story.TAKES[name]
    scene = scenes.SCENES[take.scene]
    lead, step = take.args.get("lead", scene.args.get("lead", 1)), 1 / story.FPS
    start = take.start / story.FPS
    asked = {**scene.args, **take.args}
    # A camera held where it is at a second of the scene, while the rest goes on.
    held = asked.pop("held", None)
    keys = [[t, *map(float, view[0]), *map(float, view[1]), float(view[2]), 0.0]
            for t in (start + step * k for k in range(-round(lead / step) - 1, take.frames + 1)) for view in (scene.path(t if held is None else held),)]
    settings = {**scene.args.get("settings", {}), **take.args.get("settings", {})}
    # The player apart from the camera, where the scene has them so.
    player = {"player": {"keys": [[k[0], *map(float, view[0]), *map(float, view[1]), 70.0, 0.0] for k in keys for view in (scene.player(k[0]),)], "in": True, "out": True}} if scene.player else {}
    asked["again"] = max(scenes.AGAIN, asked.get("again", 0))
    return {"dimension": scene.world, **({"time": scene.time} if scene.time is not None else {}), **asked, "settings": settings,
            "file": str(TAKES / "filming" / f"{name}.mp4"), "width": height * 16 // 9, "height": height, "fps": story.FPS, "codec": CODEC, "start": start, "frames": take.frames,
            "lead": lead, "track": {"keys": keys, "in": True, "out": True}, **player}


def tune(pack: str, scene=None) -> bool:
    """Writes the pack's options for the film beside it, as its own screen would; true when they changed."""
    import scenes
    if pack == "none":
        return False
    file = RUN / "shaderpacks" / (pack + ".txt")
    asked = file.with_suffix(".asked.json")
    # Iris writes the file again as it loads the pack, with the date on top and without what is as the pack has it:
    # hence what was asked for last, kept beside it.
    old = dict(line.split("=", 1) for line in file.read_text(encoding="utf-8").splitlines() if "=" in line and line[0] != "#") if file.exists() else {}
    last = json.loads(asked.read_text(encoding="utf-8")) if asked.exists() else {}
    new = {**scenes.OPTIONS.get(pack, {}), **(scene.options if scene else {})}
    if last == new and old.items() <= new.items():
        return False
    file.write_text("".join(f"{key}={value}\n" for key, value in new.items()), encoding="utf-8")
    asked.write_text(json.dumps(new), encoding="utf-8")
    return True


def wear(name: str) -> None:
    """The shader pack the game will start with: taken later, it costs over a GB that never comes back."""
    import scenes
    pack, file = scenes.PACKS[name], RUN / "config" / "iris.properties"
    lines = dict(line.split("=", 1) for line in file.read_text(encoding="utf-8").splitlines() if "=" in line and line[0] != "#") if file.exists() else {}
    lines["enableShaders"] = "false" if pack == "none" else "true"
    if pack != "none":
        lines["shaderPack"] = pack
        tune(pack)
    file.write_text("".join(f"{key}={value}\n" for key, value in lines.items()), encoding="utf-8")


def check(args: argparse.Namespace) -> None:
    """Compiles everything there is to compile, as the game would get it."""
    compile_java(sorted((HERE / "director" / "src").rglob("*.java")), CLASSES / "director", class_path())
    compile_java(sorted((HERE / "shots").rglob("*.java")), CLASSES / "check", os.pathsep.join([str(CLASSES / "director"), class_path()]))
    say("the director and the shots compile")


def pack_now() -> str:
    """The shader pack the game has on, as Iris wrote it down."""
    lines = dict(line.split("=", 1) for line in (RUN / "config" / "iris.properties").read_text(encoding="utf-8").splitlines() if "=" in line)
    return lines.get("shaderPack", "") if lines.get("enableShaders") == "true" else "none"


def dress(pack: str, scene) -> None:
    """The shader pack a scene is filmed under, and its options: loaded again only when one of them changed."""
    if tune(pack, scene) or pack_now() != pack:
        say(f"{pack}: " + str(play("Shaders", {"on": "false"} if pack == "none" else {"on": "true", "pack": pack})))


def film(args: argparse.Namespace) -> None:
    import scenes
    import storyboard as story
    need(TAKES, 3)
    (TAKES / "filming").mkdir(parents=True, exist_ok=True)
    shots()
    wait_world(args.wait)
    for name in args.takes:
        take = story.TAKES[name]
        dress(scenes.PACKS[take.pack or scenes.SCENES[take.scene].pack], scenes.SCENES[take.scene])
        wanted = {**filmed(name, args.height), **({"doubles": args.doubles} if args.doubles else {})}
        for codec in (CODEC, CODEC, CODEC_CPU):
            try:
                report = play("Film", {**wanted, "codec": codec})
                # Only now: a take cut short, its game closed, never takes the place of a good one.
                for made in (TAKES / "filming").glob(f"{name}.mp4*"):
                    kept = TAKES / made.name
                    if kept.is_dir():  # its distances: a folder never takes a full one's place
                        shutil.rmtree(kept)
                    made.replace(kept)
                say(f"{name}: " + json.dumps({**report, "file": str(TAKES / f"{name}.mp4")}, ensure_ascii=False))
                break
            except SystemExit as failed:
                if "could not be written" not in str(failed) or codec == CODEC_CPU:
                    raise
                say(f"{name}: no video memory left to encode with, once more")
                time.sleep(4)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    commands = parser.add_subparsers(dest="command", required=True)
    one = commands.add_parser("fetch")
    one.add_argument("--list", action="store_true", help="says what is missing, brings nothing")
    one.set_defaults(call=fetch)
    one = commands.add_parser("prepare")
    one.add_argument("--reset", action="store_true", help="copies the world and the settings afresh")
    one.set_defaults(call=prepare)
    one = commands.add_parser("game")
    one.add_argument("--memory", default="3g")
    one.add_argument("--world", default=WORLD)
    one.add_argument("--far", default="", choices=["", "land", "none", *FAR], help="another mod than Voxy for the far terrain, or none; land: with Voxygen, to make it")
    one.add_argument("--pack", default="", help="the shader pack to start with, by its short name in scenes.py")
    one.add_argument("--jvm", action="append", default=[])
    one.set_defaults(call=game)
    one = commands.add_parser("world")
    one.add_argument("--wait", type=float, default=180)
    one.set_defaults(call=new_world)
    one = commands.add_parser("land")
    one.add_argument("worlds", nargs="*")
    one.add_argument("--wait", type=float, default=100)
    one.set_defaults(call=make_land)
    one = commands.add_parser("cast", help="writes cast.json again, after a change to the groups")
    one.set_defaults(call=keep_cast)
    one = commands.add_parser("check")
    one.set_defaults(call=check)
    one = commands.add_parser("run")
    one.add_argument("script")
    one.add_argument("values", nargs="*")
    one.add_argument("--wait", type=float, default=100)
    one.set_defaults(call=run)
    one = commands.add_parser("stage")
    one.add_argument("worlds", nargs="*")
    one.add_argument("--only", default="", help="these groups only, commas between them")
    one.add_argument("--wait", type=float, default=100)
    one.set_defaults(call=stage)
    one = commands.add_parser("film")
    one.add_argument("takes", nargs="+")
    one.add_argument("--height", type=int, default=1440)
    one.add_argument("--doubles", default="", help="a kind of mob: lists every figure of it halfway through")
    one.add_argument("--wait", type=float, default=100)
    one.set_defaults(call=film)
    one = commands.add_parser("stop")
    one.set_defaults(call=lambda args: say(str(ask({"stop": True}, 10))))
    args = parser.parse_args()
    return args.call(args) or 0


if __name__ == "__main__":
    sys.exit(main())
