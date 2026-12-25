#!/usr/bin/env python3
"""The regression bench: plays the `regression` game test scenario on every game version, once
per set of mods (a profile: Sodium, Voxy, Distant Horizons, Iris with a shader pack...), and
compares the pictures and numbers with the reference the user validated and between versions.

Each game version is installed once (the node's Gradle run); a profile is only a folder of mods
Fabric Loader is pointed at (-Plh.mods, fabric.addMods). See SKILL.md next to this file.

    python bench.py run [--ref latest-dev|develop|<tag or commit>|local] [--nodes a,b] [--profiles x,y] [--perf]
    python bench.py compare <run>
    python bench.py approve <run> [--nodes a,b] [--profiles x,y]
    python bench.py watch            # runs the newest develop pre-release, if not done yet
    python bench.py mods [--update]  # the pinned mod versions
    python bench.py runs             # the runs kept

Everything lives in LH_BENCH_HOME (default: ~/living-horizon-bench): the clone that is built,
the mods, the instances, the results and the baselines.
"""
from __future__ import annotations

import argparse
import datetime as dt
import html
import json
import os
import re
import shutil
import signal
import subprocess
import urllib.error
import sys
import threading
import time
import tomllib
import urllib.request
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[2]
HOME = Path(os.environ.get("LH_BENCH_HOME", Path.home() / "living-horizon-bench")).resolve()
WINDOWS = os.name == "nt"
SCENARIO = "regression"
# Played right after it in the same game: mobs that vanish and come back, which no still picture shows.
MOTION = "blinks"
SCENARIOS = Path("src/gametest/java/fr/clixmods/livinghorizon/gametest/scenario")
USER_AGENT = "living-horizon-regression-bench"


# --- Settings ----------------------------------------------------------------------------------

def settings() -> dict:
    with open(HERE / "bench.toml", "rb") as f:
        config = tomllib.load(f)
    own = HOME / "bench.toml"
    if own.is_file():
        with open(own, "rb") as f:
            for key, value in tomllib.load(f).items():
                if isinstance(value, dict) and isinstance(config.get(key), dict):
                    for inner, v in value.items():
                        if isinstance(v, dict) and isinstance(config[key].get(inner), dict):
                            config[key][inner].update(v)
                        else:
                            config[key][inner] = v
                else:
                    config[key] = value
    return config


def say(line: str) -> None:
    print(f"bench: {line}", flush=True)


def pick(wanted: str | None, known: list[str], what: str) -> list[str]:
    if not wanted:
        return known
    chosen = [name.strip() for name in wanted.split(",") if name.strip()]
    for name in chosen:
        if name not in known:
            sys.exit(f"bench: no {what} {name}; known: {', '.join(known)}")
    return chosen


# --- The source that is built ------------------------------------------------------------------

def git(*args: str, cwd: Path) -> str:
    return subprocess.run(["git", *args], cwd=cwd, check=True, capture_output=True, text=True).stdout.strip()


def github(path: str, repository: str):
    request = urllib.request.Request(f"https://api.github.com/repos/{repository}/{path}",
                                     headers={"User-Agent": USER_AGENT, "Accept": "application/vnd.github+json"})
    token = os.environ.get("GITHUB_TOKEN") or os.environ.get("GH_TOKEN")
    if token:
        request.add_header("Authorization", f"Bearer {token}")
    with urllib.request.urlopen(request, timeout=30) as response:
        return json.load(response)


def latest_dev(repository: str) -> str:
    """The tag of the newest develop pre-release (vX.Y.Z-dev.N)."""
    for release in github("releases?per_page=30", repository):
        if release.get("prerelease") and "-dev." in release.get("tag_name", ""):
            return release["tag_name"]
    sys.exit("bench: no develop pre-release found")


def references(stale: bool = False) -> dict[tuple[str, str], dict]:
    """The approved references on this machine, by node and profile: the release and when. One of
    another scene (`SCENE_VERSION`) is no reference any more; `stale` lists those instead."""
    import jars
    found = {}
    for approved in sorted((HOME / "baselines").glob("*/*/approved.json")):
        data = json.loads(approved.read_text("utf-8"))
        if (data.get("scene") == jars.SCENE_VERSION) != stale:
            found[(approved.parent.parent.name, approved.parent.name)] = data
    return found


def checkout(ref: str, config: dict) -> tuple[Path, str]:
    """The source to build and a label for the run. `local` builds the repository this script is in, as it is."""
    if ref == "local":
        sha = git("rev-parse", "--short", "HEAD", cwd=REPO)
        dirty = "-dirty" if git("status", "--porcelain", cwd=REPO) else ""
        return REPO, f"local-{git('rev-parse', '--abbrev-ref', 'HEAD', cwd=REPO).replace('/', '_')}-{sha}{dirty}"
    src = HOME / "src"
    if not (src / ".git").is_dir():
        say(f"cloning into {src}")
        subprocess.run(["git", "clone", f"https://github.com/{config['repository']}.git", str(src)], check=True)
    git("fetch", "--tags", "--force", "origin", cwd=src)
    if ref == "latest-dev":
        ref = latest_dev(config["repository"])
    target = f"origin/{ref}" if ref in ("develop", "main") else ref
    git("checkout", "--force", "--detach", target, cwd=src)
    git("clean", "-fdq", "-e", "build", "-e", ".gradle", cwd=src)
    sha = git("rev-parse", "--short", "HEAD", cwd=src)
    label = ref if ref.startswith("v") else f"{ref.replace('/', '_')}-{sha}"
    return src, label


def nodes_of(src: Path) -> dict:
    with open(src / "stonecutter.properties.toml", "rb") as f:
        return tomllib.load(f)


# --- Mods: Modrinth, pinned per game version ----------------------------------------------------

def modrinth(path: str):
    request = urllib.request.Request(f"https://api.modrinth.com/v2/{path}", headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(request, timeout=60) as response:
        return json.load(response)


def download(url: str, to: Path) -> None:
    to.parent.mkdir(parents=True, exist_ok=True)
    partial = to.with_suffix(to.suffix + ".part")
    request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(request, timeout=300) as response, open(partial, "wb") as out:
        shutil.copyfileobj(response, out)
    partial.replace(to)


def pins_file() -> Path:
    return HOME / "pins.json"


def load_pins() -> dict:
    return json.loads(pins_file().read_text("utf-8")) if pins_file().is_file() else {}


def save_pins(pins: dict) -> None:
    pins_file().write_text(json.dumps(pins, indent=2, sort_keys=True), "utf-8")


def named(mod: str) -> tuple[str, str]:
    """A profile's mod, `project` or `project@line`: its Modrinth project, and the line of its versions
    kept to ("2.4": the newest 2.4.x), "" for any."""
    project, _, line = mod.partition("@")
    return project, line


def published(mod: str, game: str, loader: str) -> list[dict]:
    """A mod's versions for a game version and loader, the newest first, of its line only (Sodium
    names its own "mc26.3-0.9.2-fabric")."""
    project, line = named(mod)
    query = f'project/{project}/version?game_versions=["{game}"]&loaders=["{loader}"]'
    versions = modrinth(query.replace('"', "%22").replace("[", "%5B").replace("]", "%5D"))
    return [v for v in versions if not line or re.match(r"(mc[\w.]+-)?" + re.escape(line) + r"(?![0-9])", v["version_number"])]


def resolve(project: str, game: str, loader: str, pins: dict, update: bool) -> dict | None:
    """The pinned version of a project (or of a line of it, `project@2.4`) for a game version: the
    newest release, else beta, else alpha when first asked (or with --update). None when the project
    has none for that version."""
    key = f"{project}@{loader}"
    if key in pins.setdefault(game, {}) and not update:
        return pins[game][key] or None
    try:
        versions = published(project, game, loader)
    except urllib.error.HTTPError as e:
        if e.code != 404:
            raise
        versions = []  # no such project: a library's id, asked for as a dependency
    chosen = None
    for kind in ("release", "beta", "alpha"):
        chosen = next((v for v in versions if v["version_type"] == kind), None)
        if chosen:
            break
    if not chosen:
        pins[game][key] = {}
        return None
    file = next((f for f in chosen["files"] if f["primary"]), chosen["files"][0])
    pins[game][key] = {"version": chosen["version_number"], "file": file["filename"], "url": file["url"]}
    return pins[game][key]


def pin_key(project: str, projects: list[str], loader: str) -> str:
    """Where the version of a project is pinned when another one makes it give way: with an old line of
    a mod among them (`voxy@0.2.13`, which takes one or two versions of Sodium), apart, or the plain
    profiles would play that old Sodium from then on."""
    lines = sorted(p for p in projects if named(p)[1])
    return f"{project}@{loader}" + (f" with {', '.join(lines)}" if lines and not named(project)[1] else "")


def fetched(project: str, pin: dict) -> Path:
    path = HOME / "downloads" / named(project)[0] / pin["file"]
    if not path.is_file():
        say(f"downloading {project} {pin['version']}")
        download(pin["url"], path)
    return path


def loader_needed(jar: Path) -> str | None:
    """The lowest Fabric Loader a jar asks for (`depends.fabricloader`), when it says one."""
    try:
        with zipfile.ZipFile(jar) as archive:
            meta = json.loads(archive.read("fabric.mod.json").decode("utf-8", "replace"))
    except (KeyError, zipfile.BadZipFile, json.JSONDecodeError):
        return None
    wanted = meta.get("depends", {}).get("fabricloader")
    ranges = wanted if isinstance(wanted, list) else [wanted] if wanted else []
    found = [m.group(1) for r in ranges for m in re.finditer(r">=\s*(\d+\.\d+\.\d+)", str(r))]
    return max(found, key=version_key) if found else None


def version_key(version: str) -> tuple:
    return tuple(int(part) for part in re.findall(r"\d+", version)[:3])


# --- Mods that fit together --------------------------------------------------------------------

def mod_meta(jar: Path) -> dict:
    """A Fabric or Quilt jar's id, version, dependencies and incompatibilities; {} for another loader's."""
    try:
        with zipfile.ZipFile(jar) as archive:
            names = archive.namelist()
            if "fabric.mod.json" in names:
                meta = json.loads(archive.read("fabric.mod.json").decode("utf-8", "replace"), strict=False)
                return {"id": meta.get("id"), "version": str(meta.get("version", "")),
                        "depends": meta.get("depends", {}), "breaks": meta.get("breaks", {})}
    except (zipfile.BadZipFile, json.JSONDecodeError, OSError):
        pass
    return {}


def version_parts(version: str) -> tuple:
    """Comparable parts of a version: its numbers, then 1 for a release or 0 for a pre-release ("0.9.4-",
    in a predicate, stands for the first of them)."""
    core = version.split("+", 1)[0]
    main, dash, _ = core.partition("-")
    numbers = [int(n) for n in re.findall(r"\d+", main)][:4]
    return tuple(numbers + [0] * (4 - len(numbers))) + ((0,) if dash else (1,))


def satisfies(version: str, predicate) -> bool:
    """Fabric's version predicates: a list is any of them; a string is all of its space-separated
    parts: *, =X, X, >=X, <=X, >X, <X, ~X (same minor), ^X (same major), X.x (wildcard). A beta of
    X is not X: the game would not start with Voxy, which names its Sodium exactly."""
    if isinstance(predicate, list):
        return any(satisfies(version, p) for p in predicate)
    have = version_parts(version)
    for part in str(predicate).split():
        if part == "*":
            continue
        match = re.match(r"(>=|<=|>|<|=|~|\^)?(.+)", part)
        op, want = match.group(1) or "=", match.group(2)
        if re.search(r"\.[xX*]$", want) or want.endswith(".x"):
            prefix = [int(n) for n in re.findall(r"\d+", want)]
            if list(have[:len(prefix)]) != prefix:
                return False
            continue
        target = version_parts(want)
        ok = {"=": have == target, ">=": have >= target, "<=": have[:4] <= target[:4],
              ">": have > target, "<": have < target,
              "~": have[:2] == target[:2] and have >= target, "^": have[:1] == target[:1] and have >= target}[op]
        if not ok:
            return False
    return True


def conflicts(metas: dict[str, dict]) -> list[tuple[str, str, str]]:
    """(the mod whose version does not fit, why, the mod that says so) for every dependency or
    incompatibility not met among these mods, by Modrinth project."""
    by_id = {m["id"]: (project, m) for project, m in metas.items() if m.get("id")}
    found = []
    for project, meta in metas.items():
        for other, predicate in meta.get("depends", {}).items():
            if other in by_id and not satisfies(by_id[other][1]["version"], predicate):
                found.append((by_id[other][0], f"{meta['id']} asks for {other} {predicate}", project))
        for other, predicate in meta.get("breaks", {}).items():
            if other in by_id and satisfies(by_id[other][1]["version"], predicate):
                found.append((by_id[other][0], f"{meta['id']} breaks with {other} {predicate}", project))
    return found


# The mods a profile is about: kept at their newest for the game version, whatever else gives way.
FAR_TERRAIN = ("distanthorizons", "voxy")


def fitting(projects: list[str], game: str, loader: str, pins: dict, update: bool) -> list[Path] | str:
    """The jars of these Modrinth projects for a game version, in versions that fit together: when
    one asks for another's version, the other goes down its list until all fit, and is pinned so.
    A message instead when a project has no version, or none fits."""
    modrinth_loader = "fabric" if loader == "quilt" else loader
    jars: dict[str, Path] = {}
    for project in projects:
        pin = None if update else pins.get(game, {}).get(pin_key(project, projects, modrinth_loader))
        pin = pin or resolve(project, game, modrinth_loader, pins, update)
        if not pin:
            return f"no {project} for {game} on {loader}"
        jars[project] = fetched(project, pin)
    if loader not in ("fabric", "quilt"):
        return list(jars.values())
    # A mod another one needs and none of these is, published on Modrinth under its own id (Cloth
    # Config for the Voxy of 1.20.4): added. An id Modrinth does not know (a library inside a jar)
    # is left to the loader.
    for _ in range(5):
        metas = {project: mod_meta(jar) for project, jar in jars.items()}
        have = {m.get("id") for m in metas.values()}
        wanted = sorted({dep for m in metas.values() for dep in m.get("depends", {})
                         if dep not in have and dep not in ("minecraft", "java", "fabricloader", "fabric", "quilt_loader")
                         and not dep.startswith(("fabric-", "fabric_", "quilted_"))})
        added = [dep for dep in wanted if dep not in jars and resolve(dep, game, modrinth_loader, pins, update)]
        for dep in added:
            jars[dep] = fetched(dep, resolve(dep, game, modrinth_loader, pins, update))
            say(f"{dep} added: a mod here needs it")
        if not added:
            break
    tried: dict[str, set] = {}
    for _ in range(40):
        metas = {project: mod_meta(jar) for project, jar in jars.items()}
        found = conflicts(metas)
        if not found:
            return list(jars.values())
        target, why, asker = found[0]
        # The mod named goes down its list; when none of its versions fits, the one that named it
        # (the newest Sodium breaks with every Iris of 1.21.3: an older Sodium does not). Never a far
        # terrain mod: an alpha of Distant Horizons from before the mod supports it is no test, and
        # the profile is played without shaders instead (command_jars).
        for project in (target, asker) if named(asker)[0] not in FAR_TERRAIN else (target,):
            tried.setdefault(project, set()).add(jars[project].name)
            moved = False
            for candidate in published(project, game, modrinth_loader):
                file = next((f for f in candidate["files"] if f["primary"]), candidate["files"][0])
                if file["filename"] in tried[project]:
                    continue
                pin = {"version": candidate["version_number"], "file": file["filename"], "url": file["url"]}
                jar = fetched(project, pin)
                tried[project].add(file["filename"])
                if not any(project in (t, a) and {t, a} == {target, asker}
                           for t, _, a in conflicts({**metas, project: mod_meta(jar)})):
                    say(f"{project} {pin['version']} instead: {why}")
                    pins[game][pin_key(project, projects, modrinth_loader)] = pin
                    jars[project] = jar
                    moved = True
                    break
            if moved:
                break
        else:
            return f"no version of {target} fits: {why}"
    return "the mods never fit together"


def with_speed(projects: list[str], speed: list[str], game: str, loader: str, pins: dict,
               update: bool, optional: list[str] = ()) -> list[Path] | str:
    """The jars of a profile's mods, with every speed mod that exists for this game version and
    loader and fits with them: one that does not is left out, never the profile."""
    modrinth_loader = "fabric" if loader == "quilt" else loader
    # The profile's own mods first: when one is missing there is nothing to speed up.
    for project in projects:
        if not resolve(project, game, modrinth_loader, pins, update):
            return f"no {project} for {game} on {loader}"
    # Optional mods and speed mods alike are left out when they do not fit: never the profile.
    extra = [p for p in optional if p not in projects and resolve(p, game, modrinth_loader, pins, update)]
    extra += [p for p in speed if p not in projects + extra and resolve(p, game, modrinth_loader, pins, update)]
    while True:
        jars = fitting(projects + extra, game, loader, pins, update)
        if not isinstance(jars, str) or not extra:
            return jars
        # Whatever does not fit, the one it names goes first (Indium asking for an older Sodium),
        # else the last speed mod.
        named = [p for p in extra if p in jars]
        say(f"{(named or extra)[-1]} left out: {jars}")
        extra.remove((named or extra)[-1])


def instance(node: str, game: str, name: str, profile: dict, pins: dict, update: bool,
             speed: list[str] | None = None) -> dict | None:
    """The folder of mods (and shader pack) of a profile on a node; None when a mod is missing for it."""
    folder = HOME / "instances" / node / name
    jars = with_speed(list(profile.get("mods", [])), speed or [], game, "fabric", pins, update)
    if isinstance(jars, str):
        say(f"{node} {name}: {jars}, skipped")
        return None
    pack = None
    if packs_of(profile):
        # The client game tests turn one pack on from the start: the first.
        project = packs_of(profile)[0]
        pin = resolve(project, game, "iris", pins, update)
        if not pin:
            say(f"{node} {name}: no {project} for {game}, skipped")
            return None
        archive = fetched(project, pin)
        pack = HOME / "packs" / f"{project}-{pin['version']}" / Path(pin["file"]).stem
        if not pack.is_dir():
            with zipfile.ZipFile(archive) as z:
                z.extractall(pack)
    mods = folder / "mods"
    if mods.is_dir():
        shutil.rmtree(mods)
    mods.mkdir(parents=True)
    for jar in jars:
        try:
            os.link(jar, mods / jar.name)
        except OSError:
            shutil.copy2(jar, mods / jar.name)
    loaders = [v for v in (loader_needed(j) for j in jars) if v]

    def played(project: str) -> str:
        own = list(profile.get("mods", []))
        return (pins[game].get(pin_key(project, own, "fabric")) or pins[game][f"{project}@fabric"])["version"]

    return {"mods": mods if jars else None, "pack": pack, "loader": max(loaders, key=version_key) if loaders else None,
            "scenarios": list(profile.get("scenarios", [])),
            "versions": {p: played(p) for p in profile.get("mods", [])}
            | ({project: pins[game][f"{project}@iris"]["version"]} if pack else {})}


# --- Playing a node ----------------------------------------------------------------------------

def stop_tree(pid: int) -> None:
    try:
        import psutil
        root = psutil.Process(pid)
        for child in root.children(recursive=True):
            child.kill()
        root.kill()
    except Exception:
        if WINDOWS:
            subprocess.run(["taskkill", "/PID", str(pid), "/T", "/F"], capture_output=True)
        else:
            # Gradle's own process: its daemon then stops the game it started.
            os.kill(pid, signal.SIGTERM)


def stray_games() -> None:
    """A game a stopped run left behind (Distant Horizons may hang as the game closes)."""
    try:
        import psutil
    except ImportError:
        return
    for process in psutil.process_iter(["cmdline"]):
        line = " ".join(process.info.get("cmdline") or [])
        if "KnotClient" in line and "clientGameTest" in line:
            process.kill()


def scenarios_of(src: Path, more: list[str]) -> list[str]:
    """What one game plays: the still scene, the one in motion, then a profile's own scenarios. An
    older build that does not have one yet is played without it."""
    known = "\n".join(f.read_text("utf-8") for f in sorted((src / SCENARIOS).glob("*.java")))
    # Its name is what name() returns, or what a scenario several mods share is made with (HillScenario).
    return [SCENARIO] + [name for name in (MOTION, *more) if f'return "{name}";' in known or f'super("{name}",' in known]


# Seconds a game may take to close a world once its scenario gave its verdict: with Distant Horizons
# the game may hang there for good.
CLOSING = 180


class Progress:
    """What a game's log says of the scenarios it plays, line after line. The game plays them in an order of its own."""

    def __init__(self, scenarios: list[str]):
        self.scenarios = scenarios
        self.done: list[str] = []
        self.failed = False
        self.playing: str | None = None
        self.verdict: tuple[str, float] | None = None

    def read(self, line: str, now: float) -> None:
        said = re.search(r"LHTEST scenario (\S+) (starts|done|passed|failed)", line)
        if said and said[2] == "starts":
            self.playing = said[1]
        elif said and said[2] == "done":
            self.done.append(said[1])
            self.verdict = None
        elif said:
            self.verdict = (said[1], now)
            self.failed |= said[2] == "failed"
        elif "AssertionError" in line:
            self.failed = True

    def ended(self) -> bool:
        """Nothing more to wait for but the game closing; one whose scenario failed may never close."""
        return self.failed or self.all_done()

    def all_done(self) -> bool:
        return set(self.scenarios) <= set(self.done)

    def hung(self, now: float) -> bool:
        return self.verdict is not None and now - self.verdict[1] > CLOSING

    def left(self) -> list[str]:
        """The scenarios another game still has to play, once this one ended or was stopped: neither done nor the one it ended in."""
        return [name for name in self.scenarios if name not in (*self.done, self.playing)]


def play(src: Path, node: str, setup: dict, out: Path, perf: bool, base_loader: str, timeout: int) -> dict:
    """Every scenario of a profile, in one game, or in a new one after a scenario that failed or whose world never closed."""
    left, games = scenarios_of(src, setup["scenarios"]), []
    while left:
        result, left = play_game(src, node, setup, out, perf, base_loader, timeout, left, len(games))
        games.append(result)
    whole = {**games[-1], "ok": all(game["ok"] for game in games),
             "stopped": next((game["stopped"] for game in games if game["stopped"]), None),
             "failures": [failure for game in games for failure in game["failures"]][:20],
             "minutes": round(sum(game["minutes"] for game in games), 1),
             "scenarios": scenarios_of(src, setup["scenarios"]), "games": len(games)}
    (out / "run.json").write_text(json.dumps(whole, indent=2), "utf-8")
    return whole


def play_game(src: Path, node: str, setup: dict, out: Path, perf: bool, base_loader: str, timeout: int,
              scenarios: list[str], number: int) -> tuple[dict, list[str]]:
    """One game, and the scenarios it leaves to another."""
    out.mkdir(parents=True, exist_ok=True)
    gradlew = src / ("gradlew.bat" if WINDOWS else "gradlew")
    command = [str(gradlew), f":{node}:runClientGameTest", "--configure-on-demand", "--console=plain",
               "-Plh.scenario=" + ",".join(scenarios)]
    if setup["mods"]:
        command.append(f"-Plh.mods={setup['mods']}")
    if setup["pack"]:
        command.append(f"-Plh.shaderpack={setup['pack']}")
    if setup["loader"] and version_key(setup["loader"]) > version_key(base_loader):
        command.append(f"-Plh.loader={setup['loader']}")
    if perf:
        command.append("-Plh.perf=true")
    log_path = out / ("game.log" if number == 0 else f"game-{number + 1}.log")
    shots = src / "build" / "run" / "clientGameTest" / "screenshots"
    if shots.is_dir():
        shutil.rmtree(shots, ignore_errors=True)
    started = time.time()
    done_at = None
    with open(log_path, "w", encoding="utf-8", errors="replace") as log:
        process = subprocess.Popen(command, cwd=src, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                   text=True, encoding="utf-8", errors="replace")
        progress = Progress(scenarios)

        def pump():
            for line in process.stdout:
                log.write(line)
                progress.read(line, time.time())

        reader = threading.Thread(target=pump, daemon=True)
        reader.start()
        stopped, timed_out = None, False
        while process.poll() is None:
            time.sleep(2)
            if progress.ended() and done_at is None:
                done_at = time.time()
            if done_at and time.time() - done_at > 120:
                stopped = "hung after the scenario ended"
            elif progress.hung(time.time()):
                stopped = f"hung closing the world of {progress.verdict[0]}"
            elif time.time() - started > timeout * 60:
                stopped, timed_out = f"stopped after {timeout} minutes", True
            if stopped:
                stop_tree(process.pid)
                stray_games()
                break
        process.wait()
        reader.join(timeout=10)
    text = log_path.read_text("utf-8", "replace")
    failures = [l.strip() for l in text.splitlines()
                if re.search(r"AssertionError|LHTEST scenario \S+ failed|What went wrong|FAILED|Exception in thread", l)][:20]
    # A game that never got to a scenario would not get to one the next time either.
    left = progress.left() if progress.playing and not timed_out else []
    checked = progress.all_done() or stopped and progress.verdict is not None
    ok = checked and not progress.failed and (process.returncode == 0 or stopped)
    # Screenshots, named without their number: near-models-a.png.
    for shot in sorted(shots.glob("*.png")) if shots.is_dir() else []:
        name = re.sub(rf"^(\d+_|frame_)?{SCENARIO}-", "", shot.name)
        if name != shot.name:
            shutil.copy2(shot, out / name)
    # What an earlier game of this profile said is kept.
    stats, perf_lines = json.loads((out / "stats.json").read_text("utf-8")) if number else {}, []
    for line in text.splitlines():
        m = re.search(rf"LHTEST {SCENARIO} stat ([^=]+)=(.*)$", line)
        if m:
            stats[m.group(1).strip()] = m.group(2).strip()
        m = re.search(rf"LHTEST {SCENARIO} perf \| ?(.*)$", line)
        if m:
            perf_lines.append(m.group(1))
    (out / "stats.json").write_text(json.dumps(stats, indent=2, sort_keys=True), "utf-8")
    if perf_lines:
        (out / "perf.txt").write_text("\n".join(perf_lines) + "\n", "utf-8")
    return {"ok": bool(ok), "exit": process.returncode, "stopped": stopped, "failures": failures,
            "minutes": round((time.time() - started) / 60, 1), "versions": setup["versions"], "loader": setup["loader"]}, left


# --- Comparing ---------------------------------------------------------------------------------

def image(path: Path):
    import numpy as np
    from PIL import Image
    return np.asarray(Image.open(path).convert("RGB"), dtype=np.int16)


def blobs(mask, cell: int = 6, pad: int = 14, most: int = 8) -> list[tuple[int, int, int, int]]:
    """The places where something changed, as boxes (left, top, right, bottom), largest first: the
    pixels gathered by cells of a few pixels, touching cells merged."""
    import numpy as np
    ys, xs = np.nonzero(mask)
    cells = {(int(y) // cell, int(x) // cell) for y, x in zip(ys, xs)}
    boxes, seen = [], set()
    for start in cells:
        if start in seen:
            continue
        seen.add(start)
        group, todo = [], [start]
        while todo:
            cy, cx = todo.pop()
            group.append((cy, cx))
            for dy in (-1, 0, 1):
                for dx in (-1, 0, 1):
                    other = (cy + dy, cx + dx)
                    if other in cells and other not in seen:
                        seen.add(other)
                        todo.append(other)
        top, left = min(g[0] for g in group) * cell, min(g[1] for g in group) * cell
        bottom, right = (max(g[0] for g in group) + 1) * cell, (max(g[1] for g in group) + 1) * cell
        boxes.append((len(group), max(0, left - pad), max(0, top - pad),
                      min(mask.shape[1], right + pad), min(mask.shape[0], bottom + pad)))
    boxes.sort(reverse=True)
    return [b[1:] for b in boxes[:most]]


def compare_shot(new_dir: Path, old_dir: Path, shot: str, limits: dict, diff_to: Path | None) -> dict:
    """One shot (its pair -a, -b) against another run's.

    A pixel counts when it is steady in both pairs (what moves by itself, a shader's water, is left
    out) and differs by more than the tolerance. Then only what changed over at least two pixels by
    two counts: a terrain's edge shifted by a pixel draws thin lines, a mob is a blob."""
    import numpy as np
    from PIL import Image
    paths = [new_dir / f"{shot}-a.png", new_dir / f"{shot}-b.png", old_dir / f"{shot}-a.png", old_dir / f"{shot}-b.png"]
    if not paths[0].is_file():
        return {"verdict": "missing", "note": "no picture in this run"}
    if not paths[2].is_file():
        return {"verdict": "new", "note": "nothing to compare with"}
    a, b, c, d = (image(p) if p.is_file() else None for p in paths)
    b = a if b is None else b
    d = c if d is None else d
    if a.shape != c.shape:
        return {"verdict": "changed", "note": f"size {c.shape[1]}x{c.shape[0]} -> {a.shape[1]}x{a.shape[0]}"}
    steady = (np.abs(a - b).max(axis=2) <= limits["noise"]) & (np.abs(c - d).max(axis=2) <= limits["noise"])
    changed = (np.abs(a - c).max(axis=2) > limits["tolerance"]) & steady
    # Two by two: thin lines go, blobs stay.
    core = np.zeros_like(changed)
    core[:-1, :-1] = changed[:-1, :-1] & changed[1:, :-1] & changed[:-1, 1:] & changed[1:, 1:]
    share = changed.sum() / max(1, steady.sum())
    unsteady = 1 - steady.mean()
    if "max_pixels" in limits:
        verdict = "changed" if core.sum() > limits["max_pixels"] else "same"
    else:
        verdict = "changed" if share > limits["max_changed"] else "same"
    boxes = blobs(core) if verdict == "changed" else []
    if diff_to is not None and verdict == "changed":
        grey = c.mean(axis=2, keepdims=True).repeat(3, axis=2) * 0.45
        grey[~steady] = grey[~steady] * 0.5 + np.array([0, 40, 110])
        grey[changed & ~core] = [120, 60, 60]
        grey[core] = [255, 30, 30]
        for left, top, right, bottom in boxes:
            grey[top, left:right] = grey[bottom - 1, left:right] = [255, 200, 0]
            grey[top:bottom, left] = grey[top:bottom, right - 1] = [255, 200, 0]
        strip = np.concatenate([c, np.full((c.shape[0], 4, 3), 255), a, np.full((c.shape[0], 4, 3), 255), grey], axis=1)
        diff_to.parent.mkdir(parents=True, exist_ok=True)
        Image.fromarray(strip.clip(0, 255).astype("uint8")).save(diff_to)
        # Each place that changed, before and after, enlarged: a far mob is a few pixels.
        zooms = []
        for left, top, right, bottom in boxes:
            scale = max(2, min(8, 240 // max(bottom - top, right - left, 1)))
            pair = [Image.fromarray(x[top:bottom, left:right].clip(0, 255).astype("uint8")) for x in (c, a)]
            pair = [p.resize((p.width * scale, p.height * scale), Image.NEAREST) for p in pair]
            row = Image.new("RGB", (pair[0].width * 2 + 6, pair[0].height), (255, 255, 255))
            row.paste(pair[0], (0, 0))
            row.paste(pair[1], (pair[0].width + 6, 0))
            zooms.append(row)
        if zooms:
            sheet = Image.new("RGB", (max(z.width for z in zooms), sum(z.height + 6 for z in zooms)), (255, 255, 255))
            y = 0
            for z in zooms:
                sheet.paste(z, (0, y))
                y += z.height + 6
            sheet.save(diff_to.with_name(f"{shot}-zoom.png"))
    return {"verdict": verdict, "changed": round(float(share), 6), "unsteady": round(float(unsteady), 4),
            "pixels": int(core.sum()), "places": len(boxes)}


def log_lines(path: Path) -> set[str]:
    """The warnings and errors of a game's log, without what differs from run to run (times,
    numbers, paths), so that two logs compare."""
    found: set[str] = set()
    if not path.is_file():
        return found
    lines = path.read_text("utf-8", "replace").splitlines()
    for i, line in enumerate(lines):
        if not re.search(r"/(WARN|ERROR|FATAL)\]|Exception|^\s*Caused by", line):
            continue
        # The mod's own, or an error whose stack goes through it: the other mods' warnings come and
        # go from one run to the next (Distant Horizons' pools, the server falling behind).
        if re.search(r"/(WARN|ERROR|FATAL)\]", line):
            if not re.search(r"Living Horizon|livinghorizon", line):
                continue
        elif not re.search(r"livinghorizon", " ".join(lines[i + 1:i + 5])):
            continue
        line = re.sub(r"^\[[^\]]*\] ", "", line.strip())
        line = re.sub(r"[A-Za-z]:[\\/][^\s,'\"]*", "<path>", line)
        line = re.sub(r"\d+", "N", line)
        found.add(line[:240])
    return found


def shots_in(folder: Path) -> list[str]:
    return sorted({p.name[:-6] for p in folder.glob("*-a.png")})


def number(value: str):
    try:
        return float(value)
    except ValueError:
        return None


def compare_stats(new: dict, old: dict) -> list[dict]:
    rows = []
    for key in sorted(set(new) | set(old)):
        a, b = new.get(key), old.get(key)
        if a != b:
            rows.append({"key": key, "was": b, "now": a})
    return rows


def perf_table(path: Path) -> dict:
    """phase -> average frame time in ms, from the benchmark report's frame table."""
    table, inside = {}, False
    if not path.is_file():
        return table
    for line in path.read_text("utf-8").splitlines():
        if line.startswith("== Frames"):
            inside = True
            continue
        if inside:
            if not line.strip() or line.startswith("cost ms"):
                break
            parts = line.split()
            if parts[0] != "phase" and len(parts) >= 4 and number(parts[3]) is not None:
                table[parts[0]] = float(parts[3])
    return table


def compare_run(run: Path, config: dict, against: Path | None = None) -> dict:
    """Every node and profile of a run against the baselines (or another run), and every node
    against the reference node."""
    say(f"comparing {run.name}" + (f" with {against.name}" if against else ""))
    summary = {"run": run.name, "against": against.name if against else None, "cells": {}, "cross": {}}
    reference = config["reference_node"]
    for node_dir in sorted(p for p in run.iterdir() if p.is_dir() and not p.name.startswith("_")):
        for profile_dir in sorted(p for p in node_dir.iterdir() if p.is_dir()):
            node, name = node_dir.name, profile_dir.name
            limits = config["profiles"].get(name, config["profiles"]["vanilla"])
            base = (against / node / name) if against else HOME / "baselines" / node / name
            played = json.loads((profile_dir / "run.json").read_text("utf-8")) if (profile_dir / "run.json").is_file() else {}
            cell = {"played": played, "shots": {}, "stats": [], "perf": []}
            labels = [p.split("-")[0] + "-" for p in packs_of(config["profiles"].get(name, {}))]
            for shot in shots_in(profile_dir) or shots_in(base):
                # The pass without shaders is held to the plain limits; only the shaded ones get the looser ones.
                shaded = not labels or shot.startswith(("shaders-", *labels))
                shot_limits = limits if shaded else {**limits, **{k: config["profiles"]["vanilla"][k]
                                                                  for k in ("noise", "tolerance", "max_pixels")}}
                cell["shots"][shot] = compare_shot(profile_dir, base, shot, shot_limits,
                                                   run / "_diff" / node / name / f"{shot}.png")
            stats_new = json.loads((profile_dir / "stats.json").read_text("utf-8")) if (profile_dir / "stats.json").is_file() else {}
            if (base / "stats.json").is_file():
                cell["stats"] = compare_stats(stats_new, json.loads((base / "stats.json").read_text("utf-8")))
            old_perf, new_perf = perf_table(base / "perf.txt"), perf_table(profile_dir / "perf.txt")
            for phase, ms in new_perf.items():
                was = old_perf.get(phase)
                if was is not None:
                    slower = ms - was > config["perf"]["slower_ms"] and ms > was * (1 + config["perf"]["slower_share"])
                    cell["perf"].append({"phase": phase, "was": was, "now": ms, "slower": slower})
            # New warnings and errors in the game's log: a bug does not always show in a picture.
            if (base / "game.log").is_file():
                cell["log"] = sorted(log_lines(profile_dir / "game.log") - log_lines(base / "game.log"))[:40]
            cell["baseline"] = (base / ("run.json" if against else "approved.json")).is_file()
            reference = "approved" if not against else against.name
            if (base / "approved.json").is_file() and not against:
                reference = "approved " + str(json.loads((base / "approved.json").read_text("utf-8")).get("tag") or "")
            sheet = review_sheet(profile_dir, base, cell["shots"], run / "_review" / f"{node}-{name}.png",
                                 f"{node} / {name}: reference {reference.strip()}", run / "_diff" / node / name)
            cell["review"] = str(sheet.relative_to(run)).replace("\\", "/") if sheet else None
            cell["status"] = status_of(cell)
            summary["cells"].setdefault(node, {})[name] = cell
            # Between versions: this node against the reference node, same profile, same run.
            ref_dir = run / reference / name
            if node != reference and ref_dir.is_dir():
                cross_limits = {k: v for k, v in limits.items() if k != "max_pixels"} | config["cross_version"]
                cross = {shot: compare_shot(profile_dir, ref_dir, shot, cross_limits,
                                            run / "_cross" / node / name / f"{shot}.png")
                         for shot in shots_in(profile_dir)}
                ref_stats = json.loads((ref_dir / "stats.json").read_text("utf-8")) if (ref_dir / "stats.json").is_file() else {}
                counts = [r for r in compare_stats(stats_new, ref_stats)
                          if r["key"].endswith((".remembered", ".shown", ".live")) or r["key"] in ("placed", "crowd")]
                summary["cross"].setdefault(node, {})[name] = {"shots": cross, "counts": counts}
    (run / "summary.json").write_text(json.dumps(summary, indent=2), "utf-8")
    report(run, summary, config)
    return summary


def status_of(cell: dict) -> str:
    if not cell["played"].get("ok", False):
        return "failed"
    if not cell["baseline"]:
        return "new"
    if any(s["verdict"] in ("changed", "missing") for s in cell["shots"].values()) or cell["stats"] \
            or cell.get("log") or any(p["slower"] for p in cell["perf"]):
        return "changed"
    return "same"


# --- The report --------------------------------------------------------------------------------

STYLE = """
:root{--bg:#f6f7f9;--fg:#1d2330;--mute:#5d6678;--card:#fff;--line:#d9dde5;--same:#1f8a4c;--changed:#c26a00;
--failed:#c0262d;--new:#3b6fd8;--skip:#8a8f99}
@media (prefers-color-scheme:dark){:root{--bg:#14171d;--fg:#e4e7ee;--mute:#9aa3b5;--card:#1c2028;--line:#2e3440}}
body{margin:0;background:var(--bg);color:var(--fg);font:14px/1.45 system-ui,sans-serif}
main{max-width:1500px;margin:0 auto;padding:24px 16px}h1{font-size:22px;margin:0 0 4px}h2{font-size:17px;margin:28px 0 8px}
h3{font-size:15px;margin:18px 0 6px}.mute{color:var(--mute)}table{border-collapse:collapse;background:var(--card)}
td,th{border:1px solid var(--line);padding:4px 8px;text-align:left;vertical-align:top}
.same{color:var(--same)}.changed{color:var(--changed)}.failed{color:var(--failed)}.new{color:var(--new)}.skip{color:var(--skip)}
.pill{font-weight:600}img{max-width:100%;border:1px solid var(--line);display:block;margin:4px 0 10px}
.wrap{overflow-x:auto}details{background:var(--card);border:1px solid var(--line);padding:8px 12px;margin:8px 0}
code{font-size:12px}
"""


def review_sheet(new_dir: Path, old_dir: Path, shots: dict, to: Path, title: str, diffs: Path | None = None) -> Path | None:
    """Every viewpoint of a node and profile on one picture, half size: the reference, this run, and
    what the comparison found (in red, framed in yellow; in blue what moves by itself and is left
    out). What a person looks at to say whether a change is a regression, and whether the bench
    missed one they can see."""
    from PIL import Image, ImageDraw
    rows = [shot for shot in shots if (new_dir / f"{shot}-a.png").is_file()]
    if not rows:
        return None
    w, h, label, gap = 427, 240, 18, 6
    sheet = Image.new("RGB", (w * 3 + gap * 4, 30 + len(rows) * (h + label + gap)), (24, 26, 32))
    draw = ImageDraw.Draw(sheet)
    draw.text((gap, 8), f"{title}      reference  |  this run  |  what the bench found", fill=(230, 230, 230))
    y = 30
    for shot in rows:
        verdict = shots[shot]
        changed = verdict.get("verdict") == "changed"
        note = f"{shot}: {verdict.get('verdict')}" + (f", {verdict.get('pixels')} px in {verdict.get('places')} places"
                                                      if changed else "")
        draw.text((gap, y + 2), note, fill=(255, 120, 110) if changed else (170, 220, 170))
        for column, folder in enumerate((old_dir, new_dir)):
            path = folder / f"{shot}-a.png"
            x = gap + column * (w + gap)
            if path.is_file():
                with Image.open(path) as picture:
                    sheet.paste(picture.convert("RGB").resize((w, h)), (x, y + label))
            else:
                draw.text((x + 10, y + label + 10), "no picture", fill=(200, 200, 200))
            if changed:
                draw.rectangle((x - 2, y + label - 2, x + w + 1, y + label + h + 1), outline=(255, 40, 40), width=2)
        # The third panel of the comparison's strip; the picture dimmed when nothing changed.
        x = gap + 2 * (w + gap)
        strip = diffs / f"{shot}.png" if diffs else None
        if changed and strip and strip.is_file():
            with Image.open(strip) as picture:
                third = picture.convert("RGB")
                width = (third.width - 8) // 3
                sheet.paste(third.crop((2 * (width + 4), 0, third.width, third.height)).resize((w, h)), (x, y + label))
        elif (new_dir / f"{shot}-a.png").is_file():
            with Image.open(new_dir / f"{shot}-a.png") as picture:
                dim = picture.convert("L").convert("RGB").resize((w, h)).point(lambda v: v * 0.35)
                sheet.paste(dim, (x, y + label))
            draw.text((x + 10, y + label + 10), "nothing found" if verdict.get("verdict") == "same"
                      else str(verdict.get("note", verdict.get("verdict"))), fill=(170, 220, 170))
        y += h + label + gap
    to.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(to)
    return to


def report(run: Path, summary: dict, config: dict) -> None:
    cells = summary["cells"]
    nodes = [n for n in config["nodes"] if n in cells] + [n for n in cells if n not in config["nodes"]]
    profiles = list(config["profiles"])
    e = html.escape
    compared = f"run {summary['against']}" if summary.get("against") else "the approved baselines on this machine"
    out = [f"<!doctype html><meta charset=utf-8><meta name=viewport content='width=device-width,initial-scale=1'>"
           f"<title>Regression bench</title><style>{STYLE}</style><main>",
           f"<h1>Regression bench: {e(run.name)}</h1>",
           f"<p class=mute>Compared with {e(compared)}. Diff strips: before | this run | "
           f"what changed in red, circled in yellow (blue: pixels that move by themselves, left out).</p>",
           "<h2>Summary</h2><div class=wrap><table><tr><th>node</th>"
           + "".join(f"<th>{e(p)}</th>" for p in profiles) + "</tr>"]
    for node in nodes:
        row = [f"<tr><th>{e(node)}</th>"]
        for name in profiles:
            cell = cells[node].get(name)
            if not cell:
                row.append("<td class=skip>-</td>")
                continue
            changed = sum(1 for s in cell["shots"].values() if s["verdict"] != "same")
            row.append(f"<td><a class='pill {cell['status']}' href='#{e(node)}-{e(name)}'>{cell['status']}</a>"
                       + (f" <span class=mute>{changed} shot(s)</span>" if cell["status"] == "changed" and changed else "")
                       + f"<br><span class=mute>{cell['played'].get('minutes', '?')} min</span></td>")
        out.append("".join(row) + "</tr>")
    out.append("</table></div>")

    out.append("<h2>Details</h2>")
    for node in nodes:
        for name in profiles:
            cell = cells[node].get(name)
            if not cell:
                continue
            played = cell["played"]
            out.append(f"<details id='{e(node)}-{e(name)}' {'open' if cell['status'] in ('changed', 'failed') else ''}>"
                       f"<summary><b>{e(node)} / {e(name)}</b> <span class='pill {cell['status']}'>{cell['status']}</span>"
                       f" <span class=mute>{e(', '.join(f'{k} {v}' for k, v in played.get('versions', {}).items()))}</span></summary>")
            if played.get("stopped"):
                out.append(f"<p class=changed>{e(played['stopped'])}</p>")
            for failure in played.get("failures", []):
                out.append(f"<p class=failed><code>{e(failure)}</code></p>")
            out.append(f"<p><a href='{e(node)}/{e(name)}/game.log'>game log</a></p>")
            if cell.get("review"):
                out.append(f"<p class=mute>Every viewpoint, reference | this run:</p><img loading=lazy src='{e(cell['review'])}'>")
            rows = "".join(f"<tr><td>{e(shot)}</td><td class={s['verdict']}>{s['verdict']}</td>"
                           f"<td>{s['pixels'] if 'pixels' in s else e(s.get('note', ''))}</td><td>{s.get('places', '')}</td>"
                           f"<td>{s.get('unsteady', '')}</td></tr>" for shot, s in cell["shots"].items())
            out.append(f"<table><tr><th>shot</th><th>verdict</th><th>pixels changed</th><th>places</th><th>moving by itself</th></tr>{rows}</table>")
            for shot, s in cell["shots"].items():
                if s["verdict"] == "changed" and (run / "_diff" / node / name / f"{shot}.png").is_file():
                    out.append(f"<h3>{e(shot)}</h3><img loading=lazy src='_diff/{e(node)}/{e(name)}/{e(shot)}.png'>")
                    if (run / "_diff" / node / name / f"{shot}-zoom.png").is_file():
                        out.append(f"<p class=mute>Each place that changed, before | after:</p>"
                                   f"<img loading=lazy style='max-width:min(100%,900px)' "
                                   f"src='_diff/{e(node)}/{e(name)}/{e(shot)}-zoom.png'>")
                elif s["verdict"] in ("new", "missing") and (run / node / name / f"{shot}-a.png").is_file():
                    out.append(f"<h3>{e(shot)}</h3><img loading=lazy src='{e(node)}/{e(name)}/{e(shot)}-a.png'>")
            if cell.get("log"):
                out.append("<h3>New warnings and errors in the game's log</h3>"
                           + "".join(f"<p class=failed><code>{e(line)}</code></p>" for line in cell["log"]))
            if cell["stats"]:
                out.append("<h3>Numbers that changed</h3><table><tr><th>what</th><th>baseline</th><th>now</th></tr>"
                           + "".join(f"<tr><td>{e(r['key'])}</td><td>{e(str(r['was']))}</td><td>{e(str(r['now']))}</td></tr>"
                                     for r in cell["stats"]) + "</table>")
            if cell["perf"]:
                out.append("<h3>Frame times (ms)</h3><table><tr><th>phase</th><th>baseline</th><th>now</th><th></th></tr>"
                           + "".join(f"<tr><td>{e(p['phase'])}</td><td>{p['was']:.2f}</td><td>{p['now']:.2f}</td>"
                                     f"<td class={'changed' if p['slower'] else 'same'}>{'slower' if p['slower'] else ''}</td></tr>"
                                     for p in cell["perf"]) + "</table>")
            out.append("</details>")

    cross = summary["cross"]
    if cross:
        out.append(f"<h2>Between versions (against {e(config['reference_node'])})</h2>"
                   "<p class=mute>The game draws a little differently from one version to the next: these only inform."
                   " Mob counts that differ are listed, since the same world should hold the same mobs.</p>")
        for node in nodes:
            for name in profiles:
                c = cross.get(node, {}).get(name)
                if not c:
                    continue
                changed = {shot: s for shot, s in c["shots"].items() if s["verdict"] == "changed"}
                if not changed and not c["counts"]:
                    out.append(f"<p><b>{e(node)} / {e(name)}</b> <span class=same>same as {e(config['reference_node'])}</span></p>")
                    continue
                out.append(f"<details><summary><b>{e(node)} / {e(name)}</b> <span class=changed>{len(changed)} shot(s) differ"
                           f"{', mob counts differ' if c['counts'] else ''}</span></summary>")
                if c["counts"]:
                    out.append(f"<table><tr><th>count</th><th>{e(config['reference_node'])}</th><th>{e(node)}</th></tr>"
                               + "".join(f"<tr><td>{e(r['key'])}</td><td>{e(str(r['was']))}</td><td>{e(str(r['now']))}</td></tr>"
                                         for r in c["counts"]) + "</table>")
                for shot, s in changed.items():
                    out.append(f"<h3>{e(shot)} <span class=mute>{s.get('changed', '')}</span></h3>"
                               f"<img loading=lazy src='_cross/{e(node)}/{e(name)}/{e(shot)}.png'>")
                out.append("</details>")
    out.append("</main>")
    (run / "report.html").write_text("\n".join(out), "utf-8")
    say(f"report: {run / 'report.html'}")


# --- Commands ----------------------------------------------------------------------------------

def plays(profile: dict, node: str, asked: bool) -> bool:
    """Whether a profile is played on a node: on its own `nodes` where it lists some (an old version
    of a mod needs no check on every game version), unless the nodes were asked for by name."""
    return asked or not profile.get("nodes") or node in profile["nodes"]


def command_run(args, config: dict) -> Path:
    src, label = checkout(args.ref, config)
    if not (src / SCENARIOS / "RegressionScenario.java").is_file():
        sys.exit(f"bench: {label} has no regression scenario (it came after this build)")
    tables = nodes_of(src)
    base_loader = tables["deps"]["fabric_loader"] if "deps" in tables else "0"
    nodes = pick(args.nodes, config["nodes"], "node")
    names = pick(args.profiles, [n for n, p in config["profiles"].items() if not p.get("crowd")], "profile")
    stamp = dt.datetime.now().strftime("%Y%m%d-%H%M")
    run = HOME / "results" / f"{label}_{stamp}"
    run.mkdir(parents=True)
    (run / "_run.json").write_text(json.dumps({"ref": args.ref, "label": label, "nodes": nodes, "profiles": names,
                                               "perf": args.perf, "started": stamp,
                                               "commit": git("rev-parse", "HEAD", cwd=src)}, indent=2), "utf-8")
    pins = load_pins()
    for node in nodes:
        if node not in tables:
            say(f"no node {node} in this build, skipped")
            continue
        game = tables[node]["mod"]["mc_releases"][-1]
        for name in names:
            if not plays(config["profiles"][name], node, bool(args.nodes)):
                continue
            setup = instance(node, game, name, config["profiles"][name], pins, args.update_mods,
                             config.get("speed_mods", []))
            save_pins(pins)
            if not setup:
                continue
            say(f"{node} / {name}: playing")
            result = play(src, node, setup, run / node / name, args.perf, base_loader, config["timeout_minutes"])
            say(f"{node} / {name}: {'ok' if result['ok'] else 'FAILED'} in {result['minutes']} min"
                + (f" ({result['stopped']})" if result["stopped"] else ""))
    if not args.no_compare:
        compare_run(run, config)
    return run


def command_jars(args, config: dict) -> list[Path]:
    """Releases' published jars, on any loader and version, driven from outside (jars.py): one
    launch per release, node and profile, several at once. The later releases are compared with
    the first (or with --against); one release alone is compared with this machine's references,
    which are made first from the newest full release where there are none yet."""
    # The crowds are played only when named.
    args.profiles = args.profiles or ",".join(n for n, p in config["profiles"].items() if not p.get("crowd"))
    import jars
    from concurrent.futures import ThreadPoolExecutor
    tables = nodes_of(REPO)
    known = [n for n, t in tables.items() if isinstance(t, dict) and "mod" in t]
    if args.nodes == "all":
        nodes = known
    else:
        nodes = pick(args.nodes, known, "node") if args.nodes else config["jar_nodes"]
    names = pick(args.profiles, list(config["profiles"]), "profile")
    if len(args.tag) == 1 and not args.against:
        # References are only ever made by `approve`, once the user has validated a run: a release
        # approved on its own would hide the regressions it brought.
        have = references()
        missing = [(n, p) for n in nodes for p in names
                   if (n, p) not in have and plays(config["profiles"][p], n, bool(args.nodes))]
        if missing:
            say(f"no validated reference for {len(missing)} game(s) and profile(s) on this machine: "
                + ", ".join(f"{n}/{p}" for n, p in missing) + "; they come out as new")
    stamp = dt.datetime.now().strftime("%Y%m%d-%H%M")
    pins = load_pins()
    runs: dict[str, Path] = {}
    tasks = []
    # Everything shared is fetched and installed first, one at a time; then the games run side by side.
    for tag in args.tag:
        run = HOME / "results" / f"{tag}-jars_{stamp}"
        if run.exists():  # two runs in the same minute
            run = run.with_name(run.name + dt.datetime.now().strftime("%S"))
        run.mkdir(parents=True)
        runs[tag] = run
        (run / "_run.json").write_text(json.dumps({"tag": tag, "mode": "jars", "nodes": nodes, "profiles": names,
                                                   "started": stamp}, indent=2), "utf-8")
    for node in nodes:
        game, loader = jars.node_parts(node, tables)
        loader_pin = jars.loader_version(game, loader, pins, args.update_mods)
        save_pins(pins)
        jars.install(game, loader, HOME, loader_pin)
        here = [name for name in names if plays(config["profiles"][name], node, bool(args.nodes))]
        for name in here:
            played = config["profiles"][name]
            (jars.scene if not played.get("crowd") else jars.crowd_shaded_world if packs_of(played) else jars.crowd_world)(HOME, game)
        for name in here:
            profile = config["profiles"][name]
            projects = [JAR_MODS.get((p, loader), p) for p in profile.get("mods", [])]
            if loader in ("fabric", "quilt"):
                projects.insert(0, "fabric-api")
            extra = with_speed(projects, config.get("speed_mods", []), game, loader, pins, args.update_mods,
                               profile.get("optional", []))
            shaders = True
            if isinstance(extra, str) and any(p in ("iris", "oculus") for p in projects):
                # No Iris that fits the far terrain mod on this version (Distant Horizons on 1.20.2 and
                # 1.20.4, Voxy 0.2.21 through its Sodium): the far terrain is still worth playing, without shaders.
                say(f"{node} / {name}: {extra}, played without shaders")
                projects = [p for p in projects if p not in ("iris", "oculus")]
                extra = with_speed(projects, config.get("speed_mods", []), game, loader, pins, args.update_mods,
                                   profile.get("optional", []))
                shaders = False
            missing = extra if isinstance(extra, str) else None
            packs = []
            for project in [] if missing or not shaders else packs_of(profile):
                pin = resolve(project, game, "iris", pins, args.update_mods)
                if pin:
                    packs.append(fetched(project, pin))
                else:
                    say(f"{node} / {name}: no {project} for {game}, without it")
            save_pins(pins)
            if missing:
                say(f"{node} / {name}: {missing}, skipped")
                continue
            versions = {p.parent.name: p.name for p in extra} | ({loader: loader_pin} if loader_pin else {}) \
                | {pack.parent.name: pack.name for pack in packs}
            for tag in args.tag:
                jar = jars.release_jar(tag, node, config["repository"], HOME, github)
                tasks.append((tag, node, name, jar, extra, packs, profile.get("settle", args.settle), versions, loader_pin))

    # The far terrain each set of mods draws, built once per game version and kept: a launch of
    # its own, before the others, since the pictures of every release must start from the same one.
    warmups = {}
    for tag, node, name, jar, extra, packs, settle, versions, loader_pin in tasks:
        key = jars.lod_key(extra)
        game = jars.node_parts(node, tables)[0]
        if key and not jars.lod_cache(HOME, game, key).is_dir():
            warmups.setdefault((game, key), (node, name, jar, extra, packs, settle, loader_pin))

    def warm(item):
        (game, key), (node, name, jar, extra, packs, settle, loader_pin) = item
        say(f"{node} / {name}: building the far terrain once ({key})")
        # Distant Horizons builds its terrain while the game runs; Voxy imports the save in seconds.
        wait = args.settle if "voxy" in key.lower() and "distanthorizons" not in key.lower() else max(settle, args.warm_settle)
        said = jars.warm_up(HOME, node, tables, jar, extra, packs, HOME / "warmups" / f"{node}-{key}",
                            wait, loader_pin, instance=f"{node}-{name}-warmup")
        say(f"{node} / {name}: {said}")

    parallel = args.parallel or games_at_once()

    def game_folder(node: str, name: str, tag: str) -> str:
        """One folder per game and profile, kept and used again by every build: one per build filled
        the disk (53 GB). Builds played side by side take one each, numbered."""
        place = args.tag.index(tag) if parallel > 1 else 0
        return f"{node}-{name}" + (f"-{place + 1}" if place else "")

    def one(task):
        tag, node, name, jar, extra, packs, settle, versions, loader_pin = task
        out = runs[tag] / node / name
        say(f"{tag} {node} / {name}: starting")
        # The far terrain is there already: only the game's own chunks and the shaders to wait for.
        wait = args.wait
        if jars.lod_key(extra):
            # The far terrain is kept, but loaded from disk as the camera moves: a little more time.
            settle, wait = args.settle + 10, max(args.wait, 1.0)
        result = jars.play(HOME, node, tables, jar, extra, packs, out, settle, wait, loader_pin,
                           instance=game_folder(node, name, tag), shader_settle=args.shader_settle, memory=args.memory,
                           fps=args.fps, crowd=config["profiles"][name].get("crowd", False))
        result["versions"] = versions
        (out / "stats.json").write_text(json.dumps(result.pop("stats", {}), indent=2), "utf-8")
        (out / "run.json").write_text(json.dumps(result, indent=2), "utf-8")
        say(f"{tag} {node} / {name}: {'ok' if result['ok'] else 'FAILED (' + str(result['stopped']) + ')'}"
            f" in {result['minutes']} min")

    if warmups:
        say(f"{len(warmups)} far terrain(s) to build first, {parallel} at a time")
        with ThreadPoolExecutor(max_workers=parallel) as pool:
            for future in [pool.submit(warm, item) for item in warmups.items()]:
                future.result()
    say(f"{len(tasks)} game(s) to play, {parallel} at a time")
    with ThreadPoolExecutor(max_workers=parallel) as pool:
        for future in [pool.submit(one, task) for task in tasks]:
            future.result()
    against = find_run(args.against) if args.against else (runs[args.tag[0]] if len(args.tag) > 1 else None)
    for tag in args.tag:
        if against is None:
            compare_run(runs[tag], config)  # with the approved pictures
        elif runs[tag] != against:
            compare_run(runs[tag], config, against)
    return list(runs.values())


def packs_of(profile: dict) -> list[str]:
    """A profile's shader packs, Modrinth projects: `shaderpacks`, or the one `shaderpack`."""
    return list(profile.get("shaderpacks") or ([profile["shaderpack"]] if profile.get("shaderpack") else []))


# A profile names the Fabric mods; on another loader the same part is another mod.
JAR_MODS = {("sodium", "forge"): "embeddium", ("iris", "forge"): "oculus"}


def games_at_once() -> int:
    """As many games as the memory holds: 4 GB each (3 for Java, 1 for the rest), 2 GB kept free."""
    try:
        import psutil
        free = psutil.virtual_memory().available / 2 ** 30
    except ImportError:
        return 1
    return max(1, min(6, int((free - 2) // 4)))


def find_run(name: str) -> Path:
    results = HOME / "results"
    exact = results / name
    if exact.is_dir():
        return exact
    matches = sorted(p for p in results.glob(f"{name}*") if p.is_dir())
    if name == "last":
        matches = sorted((p for p in results.iterdir() if p.is_dir()), key=lambda p: p.stat().st_mtime)
    if not matches:
        sys.exit(f"bench: no run {name} in {results}")
    return matches[-1]


def command_approve(args, config: dict) -> None:
    run = find_run(args.run)
    nodes = pick(args.nodes, [p.name for p in run.iterdir() if p.is_dir() and not p.name.startswith("_")], "node")
    approve_run(run, nodes, args.profiles.split(",") if args.profiles else None, args.force)


def approve_run(run: Path, nodes: list[str] | None = None, profiles: list[str] | None = None,
                force: bool = False, cells: set | None = None) -> None:
    """Makes a run's pictures (and frame rates) this machine's references, node by node; only the
    (node, profile) pairs of `cells` when given."""
    for node in nodes if nodes is not None else [p.name for p in run.iterdir() if p.is_dir() and not p.name.startswith("_")]:
        if not (run / node).is_dir():
            continue
        for profile_dir in sorted(p for p in (run / node).iterdir() if p.is_dir()):
            if profiles and profile_dir.name not in profiles:
                continue
            if cells is not None and (node, profile_dir.name) not in cells:
                continue
            if not (profile_dir / "run.json").is_file():
                continue
            played = json.loads((profile_dir / "run.json").read_text("utf-8"))
            if not played.get("ok") and not force:
                say(f"{node} / {profile_dir.name}: failed, not approved (--force to approve anyway)")
                continue
            base = HOME / "baselines" / node / profile_dir.name
            if base.is_dir():
                shutil.rmtree(base)
            shutil.copytree(profile_dir, base)
            started = json.loads((run / "_run.json").read_text("utf-8")) if (run / "_run.json").is_file() else {}
            import jars
            (base / "approved.json").write_text(json.dumps({"run": run.name, "tag": started.get("tag") or started.get("label"),
                                                            "at": dt.datetime.now().isoformat(),
                                                            "scene": jars.SCENE_VERSION}), "utf-8")
            say(f"{node} / {profile_dir.name}: approved from {run.name}")


def command_watch(args, config: dict) -> None:
    tag = latest_dev(config["repository"])
    results = HOME / "results"
    if results.is_dir() and any(p.name.startswith(f"{tag}_") for p in results.iterdir()):
        say(f"{tag} already benched")
        return
    say(f"new develop build {tag}")
    args.ref = tag
    command_run(args, config)


def command_mods(args, config: dict) -> None:
    src = REPO
    tables = nodes_of(src)
    pins = load_pins()
    for node in config["nodes"]:
        if node not in tables:
            continue
        game = tables[node]["mod"]["mc_releases"][-1]
        projects = sorted({p for prof in config["profiles"].values() for p in prof.get("mods", [])})
        packs = sorted({p for prof in config["profiles"].values() for p in packs_of(prof)})
        line = []
        for project in projects:
            pin = resolve(project, game, "fabric", pins, args.update)
            line.append(f"{project} {pin['version'] if pin else '-'}")
        for project in packs:
            pin = resolve(project, game, "iris", pins, args.update)
            line.append(f"{project} {pin['version'] if pin else '-'}")
        print(f"{node:8} ({game}): " + ", ".join(line))
    save_pins(pins)
    if args.update:
        say("pins updated: the next run will differ from the baselines where a mod changed; approve it once checked")


def main() -> None:
    parser = argparse.ArgumentParser(description="Living Horizon's regression bench")
    sub = parser.add_subparsers(dest="command", required=True)
    run = sub.add_parser("run", help="play every node and profile, then compare")
    watch = sub.add_parser("watch", help="run the newest develop pre-release if not benched yet")
    for p in (run, watch):
        p.add_argument("--nodes")
        p.add_argument("--profiles")
        p.add_argument("--perf", action="store_true", help="run /livinghorizon benchmark too")
        p.add_argument("--update-mods", action="store_true", help="take the newest mod versions and pin them")
        p.add_argument("--no-compare", action="store_true")
    run.add_argument("--ref", default="latest-dev", help="latest-dev, develop, a tag, a commit, or local")
    compare = sub.add_parser("compare", help="compare a run (or 'last') again")
    compare.add_argument("run")
    compare.add_argument("--against", help="another run instead of the baselines")
    jar_parser = sub.add_parser("jars", help="a release's published jars, any loader and version")
    jar_parser.add_argument("--tag", required=True, action="append",
                            help="a release (v0.16.0); repeat it to compare the later ones with the first")
    jar_parser.add_argument("--nodes", help="nodes (1.20.1-forge,1.21.1-neoforge...), or all")
    jar_parser.add_argument("--profiles", default="vanilla")
    jar_parser.add_argument("--settle", type=int, default=20,
                            help="seconds in the world before the first picture (a profile's own when longer)")
    jar_parser.add_argument("--warm-settle", type=int, default=180,
                            help="seconds a far terrain mod gets to build the scene, once per version")
    jar_parser.add_argument("--wait", type=float, default=0.0,
                            help="seconds at each viewpoint before the pictures start (they wait for the view to settle anyway)")
    jar_parser.add_argument("--shader-settle", type=int, default=40,
                            help="seconds at most for the shader pack to compile and settle once turned on")
    jar_parser.add_argument("--parallel", type=int, help="games at once (default: as many as the memory holds)")
    jar_parser.add_argument("--memory", default="3G", help="Java heap of each game (2G lets more run at once)")
    jar_parser.add_argument("--fps", type=int, default=0, metavar="SECONDS",
                            help="read the frame rate for this many seconds at the spot, without shaders and with "
                                 "no frame cap: one game at a time, the others holding still and minimised")
    jar_parser.add_argument("--against", help="a run to compare with instead of the first release")
    jar_parser.add_argument("--update-mods", action="store_true")
    approve = sub.add_parser("approve", help="make a run's pictures the baselines")
    approve.add_argument("run")
    approve.add_argument("--nodes")
    approve.add_argument("--profiles")
    approve.add_argument("--force", action="store_true")
    mods = sub.add_parser("mods", help="the pinned mod versions")
    mods.add_argument("--update", action="store_true")
    sub.add_parser("runs", help="the runs kept")
    sub.add_parser("status", help="whether this machine has references, and from which release")
    args = parser.parse_args()
    config = settings()
    HOME.mkdir(parents=True, exist_ok=True)
    if args.command == "run":
        command_run(args, config)
    elif args.command == "watch":
        command_watch(args, config)
    elif args.command == "compare":
        compare_run(find_run(args.run), config, find_run(args.against) if args.against else None)
    elif args.command == "jars":
        command_jars(args, config)
    elif args.command == "approve":
        command_approve(args, config)
    elif args.command == "mods":
        command_mods(args, config)
    elif args.command == "status":
        have = references()
        if not have:
            print("no validated reference on this machine yet: play a release, check its pictures with the "
                  "user, then `approve <run>`")
        for (node, profile), approved in sorted(have.items()):
            print(f"{node:16} {profile:8} {approved.get('tag')}  (approved {approved.get('at', '')[:16]})")
        old = references(stale=True)
        if old:
            print("of an older scene, no reference any more: " + ", ".join(f"{n}/{p}" for n, p in sorted(old)))
        missing = [(n, p) for n in config["jar_nodes"] for p in ("dh", "voxy") if (n, p) not in have]
        if have and missing:
            print("no reference for: " + ", ".join(f"{n}/{p}" for n, p in missing) + " (or no such mod there)")
    elif args.command == "runs":
        for p in sorted((HOME / "results").iterdir() if (HOME / "results").is_dir() else []):
            summary = p / "summary.json"
            states = []
            if summary.is_file():
                cells = json.loads(summary.read_text("utf-8"))["cells"]
                states = [c["status"] for n in cells.values() for c in n.values()]
            print(f"{p.name}: " + ", ".join(f"{states.count(s)} {s}" for s in ("same", "changed", "failed", "new") if states.count(s)))


if __name__ == "__main__":
    main()
