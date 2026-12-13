#!/usr/bin/env python3
"""The shader bench: one game, the best known shader packs turned on one after the other, and what
Living Horizon draws under each: the mobs against the game's own drawing of the same mobs, the
simplified images, the depth view, what hides behind a hill, the frame rate with and without the mod.

It stands on the regression bench's engine (jars.py: the install, the scene, the window, the agent)
and on its home folder, LH_BENCH_HOME. See SKILL.md; pictures.py reads what this takes.

    python shader_bench.py run [--tag v0.21.0-dev.1147 | --jar some.jar] [--packs a,b] [--fps 5] [--far voxy]
    python shader_bench.py report <run>    # the numbers and sheets worked out again from the pictures
"""
from __future__ import annotations

import argparse
import datetime as dt
import json
import os
import re
import shutil
import sys
import time
import tomllib
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / "regression-bench"))
import bench  # noqa: E402
import desktop  # noqa: E402
import jars  # noqa: E402
import pictures  # noqa: E402
from scene import PLAIN, PLAYER_X, RENDER_DISTANCE, STATES, STUDIO, STUDIO_STEP, STUDIO_X, STUDIO_Z, VIEWS, HEIGHT, WIDTH  # noqa: E402

say, HOME = bench.say, bench.HOME
RESULTS = HOME / "shader-results"

MOD = "fr.clixmods.livinghorizon"
# Read in the game at each picture; after a "|", the name an older build knows it by.
READ = ";".join(f"{k}={v}" for k, v in {
    "models": f"{MOD}.render.impostor.PolygonStats#models", "pictures": f"{MOD}.render.impostor.PolygonStats#impostors",
    "waiting": f"{MOD}.render.impostor.ImpostorAtlas#waiting", "sheets": f"{MOD}.render.impostor.ImpostorAtlas#sheets",
    "failed": f"{MOD}.render.impostor.ImpostorAtlas#failed", "shown": f"{MOD}.track.FarPlayerTracker#get.mobs.size",
    "depth": f"{MOD}.compat.terrain.depth.FarDepth#state|{MOD}.compat.FarDepth#state",
    "order": f"{MOD}.compat.terrain.depth.FarDepth#outOfOrder|{MOD}.compat.FarDepth#outOfOrder",
    "pack": "net.irisshaders.iris.Iris#getCurrentPackName",
    "shaders": f"{MOD}.compat.shader.ShaderPacks#packOn|{MOD}.compat.ShaderPacks#packOn|{MOD}.compat.FarDepth#shaderPack",
    "yaw": "net.minecraft.client.Minecraft#getInstance.player.getYRot",
    "pitch": "net.minecraft.client.Minecraft#getInstance.player.getXRot"}.items())


def settings() -> dict:
    with open(HERE / "packs.toml", "rb") as f:
        return tomllib.load(f)


def studio(world: Path, home: Path, game: str) -> None:
    """The studio's row of mobs, as a function of a datapack in the world's copy: too long for the chat."""
    with zipfile.ZipFile(jars.minecraft_dir(home) / "versions" / game / f"{game}.jar") as archive:
        major = json.loads(archive.read("version.json"))["pack_version"]["data_major"]
    folder = world / "datapacks" / "lh-shader-bench"
    functions = folder / "data" / "lhshader" / "function"
    functions.mkdir(parents=True)
    (folder / "pack.mcmeta").write_text(json.dumps({"pack": {
        "description": "Living Horizon's shader bench", "min_format": [major, 0], "max_format": [major, 999]}}), "utf-8")
    lines = []
    for n, (kind, extra) in enumerate(STUDIO):
        lines.append(f"summon minecraft:{kind} {STUDIO_X + n * STUDIO_STEP}.5 {jars.FEET} {STUDIO_Z}.5 "
                     f'{{NoAI:1b,Silent:1b,PersistenceRequired:1b,Tags:["lh-shader"],Rotation:[180f,0f],'
                     f"UUID:[I;1818650722,1701015656,9,{n + 1}]{',' + extra if extra else ''}}}")
    (functions / "studio.mcfunction").write_text("\n".join(lines) + "\n", "utf-8")


class Driver:
    """The one game: every picture without shaders, then with each pack in turn."""

    def __init__(self, game_dir: Path, out: Path, packs: list[str], fps: int, done: dict):
        self.game_dir, self.out, self.packs, self.fps, self.done = game_dir, out, packs, fps, done
        self.night = False
        self.state: dict[str, str] = {}

    def __call__(self, process, hwnd, log, shots, result) -> None:
        self.process, self.hwnd, self.log, self.shots = process, hwnd, log, shots
        jars.press(hwnd, "F1")
        self.build_studio()
        for pack in self.packs:
            self.current = record = {"started": self.log_size(), "states": {}}
            self.done[pack] = record
            started = time.time()
            try:
                if pack != PLAIN:
                    self.turn_on(pack)
                record["compiled"] = round(time.time() - started)
                self.take(pack, record)
            except RuntimeError as e:
                record["failed"] = str(e)
            record["seconds"] = round(time.time() - started)
            self.keep(pack)
            say(f"{pack}: {record.get('failed') or 'ok'} in {record['seconds']} s")
            if process.poll() is not None:
                result["stopped"] = f"the game ended during {pack}"
                return
        result["ok"] = True

    def turn_on(self, pack: str) -> None:
        self.go("spot")
        if not jars.shaders_on(self.hwnd, self.log, self.game_dir, f"{pack}.zip"):
            raise RuntimeError("the pack never loaded, or Iris gave it up")
        time.sleep(3)
        # Its programs compile and its frames settle.
        known = set(self.shots.glob("*.png")) if self.shots.is_dir() else set()
        jars.settled_pair(self.hwnd, self.shots, known, most=40, still=jars.SHADED_STILL, first=120)

    def keep(self, pack: str) -> None:
        """What the game's log said while this pack was on, and the record so far."""
        text = self.log.read_bytes()[self.current.pop("started"):]
        (self.out / f"{pack}.log").write_bytes(text)
        (self.out / "run.json").write_text(json.dumps(self.done, indent=2), "utf-8")

    def log_size(self) -> int:
        return self.log.stat().st_size if self.log.is_file() else 0

    def command(self, text: str) -> None:
        jars.command(self.hwnd, text)
        time.sleep(0.5)

    def tell(self, *lines: str) -> None:
        jars.tell_agent(self.hwnd, list(lines))
        time.sleep(0.15)

    def read(self) -> dict[str, str]:
        answer = self.game_dir / "lh-bench-read.txt"
        answer.unlink(missing_ok=True)
        jars.tell_agent(self.hwnd, [f"read {answer} {READ}"])
        deadline = time.time() + 5
        while not answer.is_file() and time.time() < deadline:
            time.sleep(0.05)
        if not answer.is_file():
            return {}
        return dict(line.split("=", 1) for line in answer.read_text("utf-8").splitlines() if "=" in line)

    def build_studio(self) -> None:
        # Where the player who logged off is to rest: the test player is placed where the camera stands.
        if not jars.teleport(self.hwnd, self.log, PLAYER_X + 0.5, jars.FEET, STUDIO_Z + 0.5, 180, 0):
            raise RuntimeError("the first teleport never ran")
        time.sleep(4)
        self.command("/function lhshader:studio")
        self.command("/livinghorizon debug offline test spawn Tester 5")
        time.sleep(2)

    def go(self, view: str) -> None:
        x, y, z, yaw, pitch = VIEWS[view]["at"]
        night = bool(VIEWS[view].get("night"))
        if night != self.night:
            self.command(f"/time set {18000 if night else 6000}")
            self.night = night
            time.sleep(3)  # a pack's exposure follows
        self.tell(f"option fov {VIEWS[view]['fov']}")
        if not jars.teleport(self.hwnd, self.log, x, y, z, yaw, pitch):
            raise RuntimeError(f"{view}: the teleport never ran")
        time.sleep(1)
        jars.terrain_ready(self.hwnd, self.game_dir)

    def aimed(self, view: str) -> bool:
        """Whether the camera still looks where it was put: the user's mouse may have turned it."""
        told = self.read()
        yaw, pitch = VIEWS[view]["at"][3:]
        try:
            turned = (float(told["yaw"]) - yaw + 180) % 360 - 180
            return abs(turned) < 0.05 and abs(float(told["pitch"]) - pitch) < 0.05
        except (KeyError, ValueError):
            return False

    def set(self, state: str) -> None:
        wanted = {"depth": "0"} | STATES[state]
        lines = []
        for key, value in wanted.items():
            if self.state.get(key) == value:
                continue
            self.state[key] = value
            lines.append(f"option entityDistanceScaling {value}" if key == "distance"
                         else f"setting {'debugDepthView' if key == 'depth' else key} {value}")
        if lines:
            self.tell(*lines)
        # The copies are chosen once a second; the simplified images are baked as they are asked for.
        time.sleep(2)
        if wanted["enabled"] == "true":
            deadline = time.time() + 30
            before = None
            while time.time() < deadline:
                told = self.read()
                now = told.get("shown"), told.get("waiting")
                if now == before and now[1] == "0" and now[0] != "0":
                    break
                before = now
                time.sleep(1.2)

    def take(self, pack: str, record: dict) -> None:
        to = self.out / pack
        to.mkdir(exist_ok=True)
        for view, plan in VIEWS.items():
            self.go(view)
            for state in plan["states"]:
                if self.process.poll() is not None:
                    raise RuntimeError(f"the game ended at {view} {state}")
                self.set(state)
                for attempt in range(4):
                    before = set(self.shots.glob("*.png")) if self.shots.is_dir() else set()
                    pair, waited = jars.settled_pair(self.hwnd, self.shots, before, most=8, first=30,
                                                     still=jars.PLAIN_STILL if pack == PLAIN else 0.01)
                    if not pair:
                        raise RuntimeError(f"{view} {state}: no screenshot came")
                    if self.aimed(view):
                        break
                    say(f"{pack} {view} {state}: the camera turned, taken again")
                    record["retaken"] = record.get("retaken", 0) + 1
                    self.go(view)
                else:
                    raise RuntimeError(f"{view} {state}: the camera never stood still")
                for shot, letter in zip(pair, "ab"):
                    shutil.move(shot, to / f"{view}-{state}-{letter}.png")
                record["states"][f"{view}-{state}"] = self.read() | {"waited": waited}
                if self.fps and view == "spot" and state in ("off", "simplified"):
                    record.setdefault("fps", {})[state] = jars.measure_fps(self.hwnd, self.game_dir, self.fps)


def shader_packs(game: str, wanted: dict, names: list[str], update: bool) -> dict[str, tuple[Path, str]]:
    """The packs' files, pinned apart from the regression bench's: its references hold its own versions."""
    file = HOME / "shader-pins.json"
    pins = json.loads(file.read_text("utf-8")) if file.is_file() else {}
    found = {}
    for name in names:
        pin = bench.resolve(name, game, "iris", pins, update)
        if not pin and wanted[name].get("untested"):
            newest = bench.modrinth(f"project/{name}/version?loaders=%5B%22iris%22%5D")[0]
            asset = next((f for f in newest["files"] if f["primary"]), newest["files"][0])
            pin = {"version": newest["version_number"], "file": asset["filename"], "url": asset["url"]}
            pins[game][f"{name}@iris"] = pin
        if not pin:
            say(f"no {name} for {game}, left out")
            continue
        # One plain file name for each: some carry colour codes or spaces, and the log is searched for it.
        plain = HOME / "shader-packs" / re.sub(r"[^A-Za-z0-9._-]", "_", pin["version"]) / f"{name}.zip"
        if not plain.is_file():
            say(f"downloading {name} {pin['version']}")
            bench.download(pin["url"], plain)
        found[name] = (plain, pin["version"])
    file.write_text(json.dumps(pins, indent=2), "utf-8")
    return found


def command_run(args) -> None:
    config, regression = settings(), bench.settings()
    tables = bench.nodes_of(bench.REPO)
    node = args.node or config["node"]
    game, loader = jars.node_parts(node, tables)
    known = list(config["packs"])
    names = bench.pick(args.packs, known, "pack") if args.packs else known
    tag = args.tag or (Path(args.jar).stem if args.jar else bench.latest_dev(regression["repository"]))
    jar = Path(args.jar).resolve() if args.jar else jars.release_jar(tag, node, regression["repository"], HOME, bench.github)
    pins = bench.load_pins()
    loader_pin = jars.loader_version(game, loader, pins, False)
    projects = list(config["mods"]) + ([{"dh": "distanthorizons"}.get(args.far, args.far)] if args.far else [])
    mods = bench.with_speed(projects, regression.get("speed_mods", []), game, loader, pins, False)
    if isinstance(mods, str):
        sys.exit(f"bench: {mods}")
    bench.save_pins(pins)
    packs = shader_packs(game, config["packs"], names, args.update)
    # With a far terrain mod, the game's own terrain ends early, as in the regression bench.
    jars.WIDTH, jars.HEIGHT, jars.RENDER_DISTANCE = WIDTH, HEIGHT, 4 if args.far else RENDER_DISTANCE
    # Nothing on the move: every kind of the scene and of the studio stands still far away.
    kinds = jars.KINDS + [kind for kind, _ in STUDIO]
    os.environ["LH_BENCH_SETTINGS"] = json.dumps(
        {"stillMobTypes": sorted({f"minecraft:{k}" for k in kinds})} | json.loads(os.environ.get("LH_BENCH_SETTINGS") or "{}"))
    version = jars.install(game, loader, HOME, loader_pin)
    world = jars.scene(HOME, game)
    run = RESULTS / f"{tag}_{node}{'-' + args.far if args.far else ''}_{dt.datetime.now():%Y%m%d-%H%M}"
    run.mkdir(parents=True)
    (run / "_run.json").write_text(json.dumps(
        {"tag": tag, "node": node, "mods": [m.name for m in mods], "versions": {n: v for n, (_, v) in packs.items()}},
        indent=2), "utf-8")
    left, done = [PLAIN, *packs], {}
    # One game for all of them; a pack that ends it is set down as such, and the rest go on in a new one.
    while left:
        game_dir = HOME / "instances-jar" / f"{node}-shader-bench"
        jars.prepare(game_dir, [jar, *mods], world, [p for p, _ in packs.values()], jars.data_version(HOME, game), uncapped=True)
        studio(game_dir / "saves" / "lh-scene", HOME, game)
        key = jars.lod_key(mods)
        if key and jars.lod_cache(HOME, game, key).is_dir():
            jars.restore_lod(game_dir, jars.lod_cache(HOME, game, key))
        before = len(done)
        result = jars.launch(HOME, version, game, game_dir, args.settle, 0.5, run, memory="4G",
                             drive=Driver(game_dir, run, left, args.fps, done))
        (run / "game.log").replace(run / f"game-{before}.log")
        if result["ok"]:
            break
        say(f"stopped: {result['stopped']}")
        if len(done) == before:
            sys.exit("bench: the game never got to its first picture")
        last = done[list(done)[-1]]
        last.setdefault("failed", result["stopped"])
        last.pop("started", None)
        (run / "run.json").write_text(json.dumps(done, indent=2), "utf-8")
        left = [p for p in left if p not in done]
    say(f"report: {pictures.report(run)}")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    commands = parser.add_subparsers(dest="command", required=True)
    run = commands.add_parser("run")
    run.add_argument("--tag", help="a release or pre-release; the newest develop pre-release by default")
    run.add_argument("--jar", help="a jar built here instead")
    run.add_argument("--node", help="the Fabric node, from 26.1 (packs.toml's by default)")
    run.add_argument("--packs", help="some of packs.toml's, separated by commas")
    run.add_argument("--far", choices=["voxy", "dh"], help="a far terrain mod too, its terrain built by the regression bench")
    run.add_argument("--fps", type=int, default=5, help="seconds the frame rate is read for, mod off then on; 0 for none")
    run.add_argument("--settle", type=int, default=20)
    run.add_argument("--update", action="store_true", help="the packs' newest versions")
    again = commands.add_parser("report")
    again.add_argument("run")
    args = parser.parse_args()
    if args.command == "run":
        # On a desktop of its own, out of the user's reach.
        if not desktop.inside():
            sys.exit(desktop.run_again())
        command_run(args)
    else:
        say(f"report: {pictures.report(Path(args.run) if Path(args.run).is_dir() else RESULTS / args.run)}")


if __name__ == "__main__":
    main()
