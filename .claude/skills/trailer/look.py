"""Pictures to judge by, before and after a take is filmed.

    python look.py scene out.jpg village:0,2.4 horses:1                     what a scene's camera sees at these seconds, in the open game
    python look.py spot out.jpg the_end "1260,138,-19>1214,70,86@15" ...    from anywhere in the open game: from, at, field of view
    python look.py frames out.jpg ghasts 5,100,200,280                      frames of a take, side by side
    python look.py follow out.jpg ghasts ghast13,ghast10 5,100,200,280      its movers that fly, close up, over time
"""
from __future__ import annotations

import argparse
import json
import subprocess
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import scenes
import storyboard as story
from camera import Pose, look
from places import STILLS, TAKES


def page(pictures: list[tuple[str, Image.Image]], out: str, columns: int = 2, wide: int = 1280) -> None:
    """Pictures on one sheet, each under its name."""
    columns = min(columns, len(pictures))
    tall = max(round(image.height * wide / image.width) for _, image in pictures)
    sheet = Image.new("RGB", (columns * wide, -(-len(pictures) // columns) * tall))
    for k, (name, image) in enumerate(pictures):
        image = image.convert("RGB").resize((wide, round(image.height * wide / image.width)), Image.LANCZOS)
        ImageDraw.Draw(image).text((6, 4), name, fill="white", stroke_width=2, stroke_fill="black")
        sheet.paste(image, (k % columns * wide, k // columns * tall))
    sheet.save(out, quality=92)


def still(name: str, scene: scenes.Scene, pose: Pose, t: float, wait: float) -> tuple[str, Image.Image]:
    """The scene as it is filmed, in one picture."""
    import trailer
    trailer.dress(scenes.PACKS[scene.pack], scene)
    STILLS.mkdir(parents=True, exist_ok=True)
    file = STILLS / f"_{name.replace(' ', '_')}.png"
    trailer.play("Look", {**scene.args, "settings": scene.args.get("settings", {}), "dimension": scene.world, **({"time": scene.time} if scene.time is not None else {}),
                          "pose": [pose.x, pose.y, pose.z, pose.yaw, pose.pitch, pose.fov], "file": str(file), "wait": wait, "t": t})
    return name, Image.open(file)


def of_scenes(args: argparse.Namespace) -> None:
    wanted = [(name, float(t)) for one in args.wanted for name, _, times in [one.partition(":")] for t in times.split(",")]
    page([still(f"{name} {t:g}", scenes.SCENES[name], look(*map(as_floats, scenes.SCENES[name].path(t))), t, args.seconds) for name, t in wanted], args.out)


def of_spots(args: argparse.Namespace) -> None:
    scene = scenes.Scene(None, args.world, args.pack, args.time, {"settings": json.loads(args.settings)})
    pictures = []
    for k, spot in enumerate(args.wanted):
        here, _, there = spot.partition(">")
        there, _, fov = there.partition("@")
        pose = look(tuple(map(float, here.split(","))), tuple(map(float, there.split(","))), float(fov or 70))
        pictures.append(still(f"spot {k}", scene, pose, 0, args.seconds))
    page(pictures, args.out)


def as_floats(value):
    return tuple(map(float, value)) if isinstance(value, (tuple, list, np.ndarray)) else float(value)


def grab(take: str, frames: list[int], width: int, height: int) -> np.ndarray:
    """These frames of a take, in this order of number."""
    chosen = "+".join(f"eq(n\\,{frame})" for frame in frames)
    done = subprocess.run(["ffmpeg", "-v", "error", "-i", str(TAKES / f"{take}.mp4"), "-vf",
                           f"select='{chosen}',scale={width}:{height}:in_color_matrix=bt709:in_range=tv:out_range=pc:flags=area,format=rgb24",
                           "-fps_mode", "passthrough", "-f", "rawvideo", "-"], capture_output=True, check=True)
    return np.frombuffer(done.stdout, np.uint8).reshape(-1, height, width, 3)


def numbers(text: str) -> list[int]:
    return sorted(int(n) for n in text.split(","))


def of_frames(args: argparse.Namespace) -> None:
    frames = numbers(args.frames)
    page([(f"{args.take} {frame}", Image.fromarray(picture)) for frame, picture in zip(frames, grab(args.take, frames, 1280, 720))], args.out, args.columns)


def of_movers(args: argparse.Namespace) -> None:
    """A mob drawn twice shows here: the one that follows its way, and another that stays behind."""
    take, frames = story.TAKES[args.take], numbers(args.frames)
    ways = {way["group"]: way for way in scenes.SCENES[take.scene].args.get("movers", []) if len(way["path"][0]) > 2}
    poses = [json.loads(line)["pose"] for line in (TAKES / f"{args.take}.mp4.jsonl").read_text(encoding="utf-8").splitlines()]
    pictures, out = grab(args.take, frames, 2560, 1440), []
    for group in args.who.split(","):
        for frame, picture in zip(frames, pictures):
            x, y, z = scenes.along(ways[group]["path"], ways[group]["from"] + ways[group]["speed"] * (take.start + frame) / story.FPS)
            pose = Pose(*poses[frame])
            u, v, _ = pose.project((x, y + 2, z), 2560, 1440)
            wide = np.pad(picture, ((200, 200), (200, 200), (0, 0)))
            u, v = int(np.clip(u, -90, 2650)) + 200, int(np.clip(v, -90, 1530)) + 200
            close = Image.fromarray(wide[v - 60:v + 60, u - 100:u + 100])
            out.append((f"{group} frame {frame}, {np.linalg.norm(np.array([x, y, z]) - pose.place):.0f} blocks", close))
    page(out, args.out, len(frames), 480)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    commands = parser.add_subparsers(dest="command", required=True)
    one = commands.add_parser("scene")
    one.add_argument("out")
    one.add_argument("wanted", nargs="+")
    one.set_defaults(call=of_scenes)
    two = commands.add_parser("spot")
    two.add_argument("out")
    two.add_argument("world")
    two.add_argument("wanted", nargs="+")
    two.add_argument("--pack", default="photon", help="by its short name in scenes.py")
    two.add_argument("--time", type=int, default=None)
    two.add_argument("--settings", default="{}", help="the mod's, as JSON")
    two.set_defaults(call=of_spots)
    for each in (one, two):
        each.add_argument("--seconds", type=float, default=2, help="how long the picture settles")
    one = commands.add_parser("frames")
    one.add_argument("out")
    one.add_argument("take")
    one.add_argument("frames")
    one.add_argument("--columns", type=int, default=2)
    one.set_defaults(call=of_frames)
    one = commands.add_parser("follow")
    one.add_argument("out")
    one.add_argument("take")
    one.add_argument("who")
    one.add_argument("frames")
    one.set_defaults(call=of_movers)
    args = parser.parse_args()
    args.call(args)
    return 0


if __name__ == "__main__":
    sys.exit(main())
