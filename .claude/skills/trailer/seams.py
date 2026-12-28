"""What jumps in a take from one frame to the next, and how the edit makes it come gently.

    python seams.py ride outro      looks through these takes, and says what it found
    python seams.py --holes ride    and whether something is missing in a frame of it
    python seams.py --turns daisy   and what turns at once there, a mob, while the camera is still
    python seams.py --film FILE     looks through a finished film, and keeps nothing

The edit does the first by itself for a take it has not looked through yet.

A piece of land changes hands as the camera comes near: drawn by Voxy, then by the game, whose shadows and
light are others. From one frame to the next the ground there turns darker or lighter. Where that is, frame by
frame, is written beside the take (<take>.mp4.seams.json); the edit reads it (Eased) and lets the new light
come over two thirds of a second. A hole, land missing for a frame or two (--holes), cannot be eased: film the take
again.
"""
from __future__ import annotations

import argparse
import json
import subprocess
import sys
from pathlib import Path

import cv2
import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from places import TAKES

# Looked at small, by squares of this many pixels.
WIDE, HIGH, SQUARE = 960, 540, 12
ROWS, COLUMNS = HIGH // SQUARE, WIDE // SQUARE
# Grey levels a square jumps by, and how many squares together are looked at.
JUMPS, TOGETHER = 3.5, 14
# Land does not jump by more than this: a mob that turns does, a flame too.
LAND = 13.5
# How long after the camera enters another chunk the land there may still change hands.
COMES = 100  # frames
# What the picture moves by from a frame to the next, past which nobody sees one: a spyglass going up, a flight.
FAST = 22
LASTS = 40  # frames
# Land that comes in pieces moves by no more than this meanwhile.
SLOW = 6
# The camera is as good as still when the picture moves by no more than this.
STILL = 3
GRID = np.dstack(np.meshgrid(np.arange(WIDE, dtype=np.float32), np.arange(HIGH, dtype=np.float32)))


def squares(picture: np.ndarray) -> np.ndarray:
    return picture.reshape(ROWS, SQUARE, COLUMNS, SQUARE).mean((1, 3))


def moved(picture: np.ndarray, flow: np.ndarray, border: int = cv2.BORDER_REPLICATE) -> np.ndarray:
    """The last picture where this one has the same things."""
    at = GRID + flow
    return cv2.remap(picture, at[..., 0], at[..., 1], cv2.INTER_LINEAR, borderMode=border)


def flows(preset: int = cv2.DISOPTICAL_FLOW_PRESET_FAST) -> cv2.DISOpticalFlow:
    return cv2.DISOpticalFlow_create(preset)


def changes(file: Path) -> tuple[np.ndarray, np.ndarray]:
    """How unlike each frame is to the one before, by squares, the camera's own move taken out; and by how much each square moved."""
    process = subprocess.Popen(["ffmpeg", "-v", "error", "-threads", "4", "-i", str(file), "-vf", f"scale={WIDE}:{HIGH}:flags=area,format=gray",
                                "-f", "rawvideo", "-"], stdout=subprocess.PIPE)
    dis, last, out, moves = flows(), None, [np.zeros((ROWS, COLUMNS), np.float32)], [np.zeros((ROWS, COLUMNS), np.float32)]
    while len(raw := process.stdout.read(WIDE * HIGH)) == WIDE * HIGH:
        now = np.frombuffer(raw, np.uint8).reshape(HIGH, WIDE)
        if last is not None:
            flow = dis.calc(now, last, None)
            at = GRID + flow
            unlike = np.abs(cv2.blur(now, (5, 5)).astype(np.float32) - cv2.blur(moved(last, flow), (5, 5)).astype(np.float32))
            # What has just come into view was nowhere the frame before.
            unlike[(at[..., 0] < 0) | (at[..., 1] < 0) | (at[..., 0] > WIDE - 1) | (at[..., 1] > HIGH - 1)] = 0
            out.append(squares(unlike))
            moves.append(squares(np.linalg.norm(flow, axis=-1)))
        last = now
    process.wait()
    return np.array(out), np.array(moves)


def pace(moves: np.ndarray) -> np.ndarray:
    """What most of each frame moves by."""
    return np.percentile(moves.reshape(len(moves), -1), 75, axis=1)


def found(change: np.ndarray, moves: np.ndarray, together: int = TOGETHER) -> list[dict]:
    """The frames where something jumps, beside what usually changes there around that time."""
    out, whole = [], pace(moves)
    for f in range(1, len(change)):
        near = [k for k in range(max(1, f - 4), min(len(change), f + 5)) if abs(k - f) > 1]
        if whole[near].max(initial=0) > FAST:
            continue
        jumps = (change[f] - 1.6 * np.median(change[near], 0) > JUMPS).astype(np.uint8)
        count, labels, stats, middles = cv2.connectedComponentsWithStats(jumps, connectivity=8)
        own = [k for k in range(1, count) if stats[k, cv2.CC_STAT_AREA] >= together]
        if own:
            mask = np.isin(labels, own)
            largest = max(own, key=lambda k: stats[k, cv2.CC_STAT_AREA])
            out.append({"frame": f, "squares": int(mask.sum()), "by": round(float(change[f][mask].mean()), 1), "moves": round(float(np.median(moves[f][mask])), 1),
                        "round": [round(float((v + 0.5) * SQUARE / of), 3) for v, of in zip(middles[largest], (WIDE, HIGH))], "mask": np.argwhere(mask).tolist()})
    return out


def beside(take: str) -> Path:
    return TAKES / f"{take}.mp4.seams.json"


def crossings(take: str) -> list[int]:
    """The frames where the camera enters another chunk: no land changes hands otherwise."""
    lines = (TAKES / f"{take}.mp4.jsonl").read_text().splitlines()
    chunks = [(int(x // 16), int(z // 16)) for x, _, z, *_ in (json.loads(line)["pose"] for line in lines)]
    return [f for f in range(1, len(chunks)) if chunks[f] != chunks[f - 1]]


def land(jumps: list[dict], crossed: list[int]) -> list[dict]:
    """Of what jumps, the land: it does so once, after the camera came near, and by little. It may come in pieces, a few
    frames apart, each in its own place; what goes by the lens, quicker, jumps again and again."""
    out = []
    for one in jumps:
        f, own = one["frame"], {tuple(s) for s in one["mask"]}
        beside = [other for other in jumps if 0 < abs(f - other["frame"]) < 4]
        alone = all(3 * other["squares"] < one["squares"] for other in beside)
        apart = one["moves"] <= SLOW and all(3 * len(own & {tuple(s) for s in other["mask"]}) < len(own) for other in beside)
        if (alone or apart) and one["by"] <= LAND and any(0 <= f - c <= COMES for c in crossed):
            out.append(one)
    return out


def holes(file: Path) -> list[tuple[int, int, list[float]]]:
    """The frames where a piece of the picture is unlike the frame before and the one after, those two alike: how many squares, and where."""
    process = subprocess.Popen(["ffmpeg", "-v", "error", "-threads", "4", "-i", str(file), "-vf", f"scale={WIDE}:{HIGH}:flags=area,format=gray",
                                "-f", "rawvideo", "-"], stdout=subprocess.PIPE)
    kept, out, n = [], [], 0
    while len(raw := process.stdout.read(WIDE * HIGH)) == WIDE * HIGH:
        kept = [*kept[-3:], np.frombuffer(raw, np.uint8).reshape(HIGH, WIDE).astype(np.int16)]
        for gone in (1, 2):
            if len(kept) < gone + 2:
                continue
            before, here, after = kept[-gone - 2], kept[-gone - 1], kept[-1]
            unlike = squares(np.minimum(np.abs(here - before), np.abs(here - after)))
            count, _, stats, middles = cv2.connectedComponentsWithStats((unlike > 1.4 * squares(np.abs(before - after)) + 9).astype(np.uint8), connectivity=8)
            if count > 1 and (most := 1 + int(stats[1:, cv2.CC_STAT_AREA].argmax())) and stats[most, cv2.CC_STAT_AREA] >= 6:
                out.append((n - gone, int(stats[most, cv2.CC_STAT_AREA]), [round(float((v + 0.5) * SQUARE / of), 3) for v, of in zip(middles[most], (WIDE, HIGH))]))
        n += 1
    process.wait()
    return out


def turns(change: np.ndarray, moves: np.ndarray) -> list[dict]:
    """What is small and moves all at once, then rests, where the picture is still: from which frame to which, how much, and where."""
    out = []
    for f in np.flatnonzero(pace(moves) <= STILL):
        usual = np.median(change[max(1, f - 14):f + 15:2], 0)
        count, labels, stats, middles = cv2.connectedComponentsWithStats((change[f] > 3 * usual + 2.2).astype(np.uint8), connectivity=8)
        for k in range(1, count):
            if f < 2 or stats[k, cv2.CC_STAT_AREA] < 2:
                continue
            much, (x, y) = float(change[f][labels == k].sum()), ((v + 0.5) * SQUARE / of for v, of in zip(middles[k], (WIDE, HIGH)))
            same = next((one for one in out if f - one["to"] <= 3 and abs(x - one["round"][0]) < 0.06 and abs(y - one["round"][1]) < 0.1), None)
            if same:
                same["to"], same["much"] = int(f), same["much"] + much
            else:
                out.append({"frame": int(f), "to": int(f), "much": much, "round": [round(float(x), 3), round(float(y), 3)]})
    return out


def sought(take: str) -> list[dict]:
    """The seams of a take, looked for again once it was filmed again."""
    file, film = beside(take), TAKES / f"{take}.mp4"
    if not film.exists():
        return []
    if not file.exists() or file.stat().st_mtime < max(film.stat().st_mtime, Path(__file__).stat().st_mtime):
        crossed = crossings(take)
        file.write_text(json.dumps(land(found(*changes(film)), crossed) if crossed else []))
    return json.loads(file.read_text())


class Eased:
    """The frames of a take, asked for in order, the light of a seam brought over LASTS frames."""

    def __init__(self, take: str):
        self.seams = {s["frame"]: s["mask"] for s in sought(take)}
        self.layers: list[list] = []
        self.dis = flows()
        self.grey = self.shown = self.flow = None

    def frame(self, i: int, picture: np.ndarray) -> np.ndarray:
        if not self.layers and i not in self.seams and i + 1 not in self.seams and i + 2 not in self.seams:
            self.grey = None
            return picture
        small = cv2.resize(picture, (WIDE, HIGH), interpolation=cv2.INTER_AREA).astype(np.float32)
        grey = cv2.cvtColor(small, cv2.COLOR_RGB2GRAY).astype(np.uint8)
        if self.grey is not None:
            # At a seam the land has changed its light: it goes on as it went the frame before.
            if i not in self.seams or self.flow is None:
                self.flow = self.dis.calc(grey, self.grey, None)
            self.layers = [[i0, self.carried(light, self.flow)] for i0, light in self.layers if i - i0 < LASTS]
            if i in self.seams:
                old = cv2.GaussianBlur(moved(self.shown, self.flow), (0, 0), 1.6)
                wanted = np.clip(np.log(old + 6) - np.log(cv2.GaussianBlur(small, (0, 0), 1.6) + 6), -1.3, 1.3)
                self.layers.append([i, (wanted - self.light(i)) * self.where(self.seams[i]) * self.dry(small)])
        light = self.light(i)
        self.grey, self.shown = grey, small * np.exp(light)
        if not self.layers:
            return picture
        gain = np.exp(cv2.resize(light, (picture.shape[1], picture.shape[0]), interpolation=cv2.INTER_LINEAR))
        return np.clip(picture * gain + 0.5, 0, 255).astype(np.uint8)

    @staticmethod
    def carried(light: np.ndarray, flow: np.ndarray) -> np.ndarray:
        """The light on the things it was on. What has just come into view takes after what it came in beside, smoothed:
        the last row of pixels, drawn out as the camera backs away, would be a curtain over the picture."""
        at = GRID + flow
        out = cv2.remap(light, at[..., 0], at[..., 1], cv2.INTER_LINEAR, borderMode=cv2.BORDER_REPLICATE)
        new = (at[..., 0] < 0) | (at[..., 1] < 0) | (at[..., 0] > WIDE - 1) | (at[..., 1] > HIGH - 1)
        if new.any():
            out[new] = cv2.remap(cv2.GaussianBlur(light, (0, 0), SQUARE), at[..., 0], at[..., 1], cv2.INTER_LINEAR, borderMode=cv2.BORDER_REPLICATE)[new]
        return out

    @staticmethod
    def dry(small: np.ndarray) -> np.ndarray:
        """0 on water, 1 elsewhere: other waves come at a seam, not another light, and the old ones would show through them."""
        red, green, blue = cv2.split(cv2.blur(small, (2 * SQUARE + 1,) * 2))
        water = (blue > 1.6 * red) & (blue > 1.15 * green)
        return 1 - cv2.GaussianBlur(water.astype(np.float32), (0, 0), SQUARE / 2)[..., None]

    def light(self, i: int) -> np.ndarray:
        """The logarithm of what the picture is multiplied by."""
        total = np.zeros((HIGH, WIDE, 3), np.float32)
        for i0, light in self.layers:
            u = min(1, (i - i0) / LASTS)
            total += light * (1 - u * u * (3 - 2 * u))
        return total

    @staticmethod
    def where(mask: list) -> np.ndarray:
        """1 where the land changed hands, less and less round it."""
        own = np.zeros((ROWS, COLUMNS), np.uint8)
        own[tuple(np.array(mask).T)] = 1
        own = cv2.dilate(own, np.ones((3, 3), np.uint8))
        return cv2.GaussianBlur(cv2.resize(own, (WIDE, HIGH), interpolation=cv2.INTER_NEAREST).astype(np.float32), (0, 0), SQUARE / 2)[..., None]


def said(name: str, frames: int, seams: list[dict], most: int) -> None:
    print(f"{name}: {frames} frames, {len(seams)} jumps", flush=True)
    for s in sorted(seams, key=lambda s: -s["squares"] * s["by"])[:most]:
        print(f"    frame {s['frame']} ({s['frame'] / 60:.2f} s): {s['squares']} squares by {s['by']}, round {s['round']}", flush=True)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("takes", nargs="*")
    parser.add_argument("--film", type=Path)
    parser.add_argument("--holes", action="store_true", help="looks for land or a mob missing for a frame or two as well; a fast move of the camera looks like one")
    parser.add_argument("--turns", action="store_true", help="looks for what is small and moves all at once as well; a fire does so all the time")
    parser.add_argument("--most", type=int, default=12, help="how many are said of each")
    args = parser.parse_args()
    cv2.setNumThreads(3)
    for take in args.takes:
        seams = sought(take)
        said(take, len((TAKES / f"{take}.mp4.jsonl").read_text().splitlines()), seams, args.most)
    films = [args.film] if args.film else []
    files = [*[TAKES / f"{take}.mp4" for take in args.takes], *films]
    for file in files if args.turns else films:
        change, moves = changes(file)
        if file in films:
            said(file.name, len(change), found(change, moves), args.most)
        if args.turns:
            turned = sorted(turns(change, moves), key=lambda one: -one["much"])
            print(f"{file.name}: {len(turned)} small things that move at once" + "".join(
                f"\n    frames {one['frame']} to {one['to']} ({one['frame'] / 60:.2f} s): {one['much']:.0f}, round {one['round']}" for one in turned[:args.most]), flush=True)
    for file in files if args.holes else []:
        gone = holes(file)
        print(f"{file.name}: {len(gone)} frames with something missing" + "".join(f"\n    frame {f} ({f / 60:.2f} s): {many} squares, round {where}"
                                                                             for f, many, where in sorted(gone, key=lambda g: -g[1])[:args.most]), flush=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())
