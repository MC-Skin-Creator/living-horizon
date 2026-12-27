"""The takes drawn without the game, from the land surveyed and the cast as boxes: to frame a shot, and to
cut the film before it is filmed. The edit uses a draft wherever the take itself does not exist yet.

    python animatic.py                     the drafts of every take
    python animatic.py village ride        of these
    python animatic.py --sheet out.jpg village:0,2,4.5 ride:1    some moments of some scenes, on one page
"""
from __future__ import annotations

import argparse
import concurrent.futures
import json
import math
import pickle
import subprocess
import sys
import time
from functools import lru_cache
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import guesses
import scenes
import storyboard as story
import trailer
from camera import Pose, Preview, look
from land import Land
from places import DRAFTS, HEAVY, WORK
from world import SEEN, seen

W, H, STEP = 640, 360, 4  # one frame drawn in four: enough to feel a move

# Width, height and colour of what stands for each mob.
SIZE = {"sheep": (1.1, 1.3, (238, 238, 238)), "cow": (1.3, 1.4, (80, 55, 38)), "pig": (1.1, 0.9, (240, 165, 160)), "horse": (1.6, 1.7, (170, 100, 45)),
        "donkey": (1.5, 1.5, (110, 90, 75)), "goat": (1.0, 1.3, (225, 220, 205)), "villager": (0.6, 1.95, (130, 85, 60)), "iron_golem": (1.4, 2.7, (215, 205, 195)),
        "pillager": (0.6, 1.95, (70, 75, 85)), "enderman": (0.6, 2.9, (20, 10, 26)), "piglin": (0.6, 1.95, (236, 160, 130)), "ghast": (4, 4, (240, 240, 240)),
        "strider": (0.9, 1.7, (160, 50, 50)), "hoglin": (1.4, 1.4, (200, 110, 80)), "magma_cube": (2, 2, (90, 30, 10)), "zombified_piglin": (0.6, 1.95, (150, 160, 110))}
PLAYER = (0.6, 1.8, (40, 90, 200))
SKY = {"overworld": ((196, 214, 232), (70, 120, 200)), "the_nether": ((120, 40, 26), (70, 18, 14)), "the_end": ((46, 34, 62), (16, 10, 26))}


@lru_cache(None)
def survey(world: str) -> Land | None:
    """The relief of a dimension; none for the Nether, which has a roof."""
    folder = WORK / "survey" / world
    return Land(folder) if (folder / "index.json").exists() else None


@lru_cache(None)
def eye(world: str):
    """What draws a dimension: its own blocks, or its relief alone, kept beside the survey once its colours are worked out."""
    if world in SEEN:
        return seen(world, trailer.RUN / "saves" / trailer.WORLD, HEAVY / f"seen-{world}.pickle").view
    kept = HEAVY / f"animatic-{world}.pickle"
    if kept.exists() and kept.stat().st_mtime > (WORK / "survey" / world / "index.json").stat().st_mtime:
        return pickle.loads(kept.read_bytes())
    land = survey(world)
    found = Preview(land, land.colours(trailer.GAME_JAR))
    kept.write_bytes(pickle.dumps(found, 5))
    return found


@lru_cache(None)
def cast(world: str) -> dict[str, list[tuple[float, float, float]]]:
    """Where each of the cast stands."""
    land = survey(world)
    return {tag: [(p[0], p[1] if len(p) > 2 else floor(land, p[0], p[-1]), p[-1]) for p in places] for tag, places in trailer.cast(world).items()}


@lru_cache(None)
def guessed(world: str) -> list[tuple[float, float, float]]:
    """Those the mod guesses, once the game was there: every enderman of the End."""
    file = trailer.RUN / "config" / "livinghorizon" / "foreseen" / f"local-{trailer.WORLD.lower()}"
    return [mob["at"] for one in file.glob(f"*{world}.bin") for mob in guesses.read(one)[1]]


def floor(land: Land, x: float, z: float) -> float:
    i, j = math.floor(z) - land.z0, math.floor(x) - land.x0
    inside = 0 <= i < land.floor.shape[0] and 0 <= j < land.floor.shape[1]
    return float(land.floor[i, j]) if inside and land.floor[i, j] > -1000 else 64.0


def stage(name: str, t: float) -> tuple[list, dict]:
    """The boxes in a scene at a moment, and the points its labels follow."""
    scene = scenes.SCENES[name]
    land, args = survey(scene.world), scene.args
    where = {tag: list(places) for tag, places in cast(scene.world).items()}
    for mover in args.get("movers", []):
        where[mover["group"]] = [walked(land, mover, t, slot) for slot in mover["slots"]]
    kinds = {group.tag: group.type for group in scenes.CAST.get(scene.world, [])}
    boxes = [(*place, *SIZE.get(kinds[tag], (1, 1.5, (200, 60, 200)))) for tag, places in where.items() for place in places]
    online = [walked(land, player, t, player.get("slot", (0, 0))) for player in args.get("online", [])]
    boxes += [(*place, 1.8, 0.7, (255, 70, 60)) for place in online]
    for actor in args.get("actors", []):
        x, y, z = walked(land, actor, t, (0, 0))
        boxes.append((x, y + (1.2 if "mount" in actor else 0), z, *PLAYER))
    if args.get("settings", {}).get("seedMobs"):
        # Not where the client holds the land: 12 chunks round the camera.
        eye_x, _, eye_z = scene.path(t)[0]
        boxes += [(*place, *SIZE["enderman"]) for place in guessed(scene.world) if math.hypot(place[0] - eye_x, place[2] - eye_z) > 210]
    herd = args.get("horses")
    boxes += [(*walked(land, herd, t, slot), *SIZE["horse"]) for slot in herd["slots"]] if herd else []
    boxes += [(p["at"][0], floor(land, *p["at"]), p["at"][1], *PLAYER) for p in args.get("resting", [])]
    marks = {}
    for mark, at in args.get("marks", {}).items():
        if isinstance(at, list):
            marks[mark] = at
        elif "copy" in at:
            continue
        else:
            x, y, z = online[at["online"]] if "online" in at else where[at["group"]][at["rank"]]
            marks[mark] = [x, y + at.get("up", 0), z]
    return boxes, marks


def walked(land: Land, way: dict, t: float, slot) -> tuple[float, float, float]:
    s = way.get("from", 0) + way["speed"] * t - slot[0]
    p, q = scenes.along(way["path"], s), scenes.along(way["path"], s + 0.5)
    yaw = math.atan2(q[-1] - p[-1], q[0] - p[0]) - math.pi / 2
    x, z = p[0] - math.cos(yaw) * slot[1], p[-1] - math.sin(yaw) * slot[1]
    return x, p[1] + (slot[2] if len(slot) > 2 else 0) if len(p) > 2 else floor(land, x, z), z


def draw(name: str, t: float, width: int, height: int) -> tuple[np.ndarray, Pose, dict]:
    scene = scenes.SCENES[name]
    pose = look(*scene.path(t))
    boxes, marks = stage(name, t)
    far, sky = {"the_nether": 500, "the_end": 800}.get(scene.world, 3000), SKY[scene.world]
    return eye(scene.world)(pose, width, height, far=far, haze=far * 0.85, boxes=boxes, sky=sky[0] if scene.world in SEEN else sky), pose, marks


def draft(take: str) -> str:
    began, film = time.time(), story.TAKES[take]
    DRAFTS.mkdir(parents=True, exist_ok=True)
    out = subprocess.Popen(["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(story.FPS), "-i", "-", "-an",
                            "-vf", "scale=out_color_matrix=bt709:out_range=tv,format=yuv444p", "-c:v", "libx264", "-preset", "veryfast", "-crf", "14",
                            "-colorspace", "bt709", "-color_range", "tv", str(DRAFTS / f"{take}.mp4")], stdin=subprocess.PIPE)
    with open(DRAFTS / f"{take}.mp4.jsonl", "w") as notes:
        for i in range(film.frames):
            t = (film.start + i) / story.FPS
            if i % STEP == 0:
                picture, _, _ = draw(film.scene, t, W, H)
            pose, marks = look(*scenes.SCENES[film.scene].path(t)), stage(film.scene, t)[1]
            notes.write(json.dumps({"frame": i, "pose": [pose.x, pose.y, pose.z, pose.yaw, pose.pitch, pose.roll, pose.fov], "marks": marks}) + "\n")
            out.stdin.write(picture.tobytes())
    out.stdin.close()
    out.wait()
    return f"{take}: {film.frames} frames, {time.time() - began:.0f} s"


def sheet(out: str, wanted: list[str]) -> None:
    from PIL import Image, ImageDraw
    items = [(name, float(t)) for one in wanted for name, _, times in [one.partition(":")] for t in times.split(",")]
    columns = 2 if len(items) < 7 else 3
    page = Image.new("RGB", (columns * W, -(-len(items) // columns) * H))
    for k, (name, t) in enumerate(items):
        picture, pose, marks = draw(name, t, W, H)
        image = Image.fromarray(picture)
        pen = ImageDraw.Draw(image)
        for mark, place in marks.items():
            u, v, ahead = pose.project(place, W, H)
            if ahead > 0:
                pen.line([(u, v), (u, v - 16)], fill="yellow")
                pen.text((u + 3, v - 26), f"{mark} {np.linalg.norm(np.array(place) - pose.place):.0f}", fill="yellow", stroke_width=2, stroke_fill="black")
        pen.text((4, 3), f"{name} {t}", fill="white", stroke_width=2, stroke_fill="black")
        page.paste(image, (k % columns * W, k // columns * H))
    page.save(out, quality=90)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("wanted", nargs="*")
    parser.add_argument("--sheet", default="")
    parser.add_argument("--jobs", type=int, default=6)
    args = parser.parse_args()
    if args.sheet:
        sheet(args.sheet, args.wanted)
        return 0
    takes = args.wanted or list(story.TAKES)
    for world in {scenes.SCENES[story.TAKES[take].scene].world for take in takes}:
        eye(world)
    with concurrent.futures.ProcessPoolExecutor(args.jobs) as pool:
        for done in pool.map(draft, sorted(takes, key=lambda take: -story.TAKES[take].frames)):
            print(done, flush=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())
