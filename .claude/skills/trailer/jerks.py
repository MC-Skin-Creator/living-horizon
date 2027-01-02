"""What goes forward in jerks in a take, which no still shows.

    python jerks.py players outro        looks through these takes
    python jerks.py players:580:720      from one frame to another
    python jerks.py --film FILE          a finished film

Points of the picture are followed for two thirds of a second. The camera's own movement taken off (its place is
written beside a take), the way of each should be a curve. Several points of one place off theirs together are
said, with how far and how often: players shared five times a second were off by 12 pixels every 14 frames. A
leg or a wing is off by two or three: look at the frames before filming anything again. A finished film says
nothing of its camera, whose quick moves read there as jerks every ten frames: look through the takes for those.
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
from camera import Pose
from places import TAKES

WIDE, HIGH, LASTS = 1920, 1080, 41
POINTS, APART = 2600, 9
# Pixels off the curve: of a point, and of a place, a square of so many pixels where three points agree.
POINT, PLACE, SQUARE = 1.2, 1.0, 120
SEEN = dict(winSize=(17, 17), maxLevel=4)


def frames(file: Path) -> int:
    out = subprocess.run(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", str(file)], capture_output=True, text=True, check=True)
    return round(float(out.stdout) * 60)


def pictures(file: Path, first: int) -> np.ndarray:
    out = subprocess.run(["ffmpeg", "-v", "error", "-ss", f"{max(0, first - 0.5) / 60:.6f}", "-i", str(file), "-frames:v", str(LASTS),
                          "-vf", f"scale={WIDE}:{HIGH}:flags=area,format=gray", "-f", "rawvideo", "-"], capture_output=True, check=True)
    return np.frombuffer(out.stdout, np.uint8).reshape(-1, HIGH, WIDE)


def ways(seen: np.ndarray) -> np.ndarray:
    """Where each point is, frame by frame: those found again there and back all along."""
    points = cv2.goodFeaturesToTrack(seen[0], POINTS, 0.004, APART)
    if points is None:
        return np.zeros((len(seen), 0, 2), np.float32)
    out, kept = [points[:, 0]], np.ones(len(points), bool)
    for before, after in zip(seen, seen[1:]):
        there, found, _ = cv2.calcOpticalFlowPyrLK(before, after, points, None, **SEEN)
        back, again, _ = cv2.calcOpticalFlowPyrLK(after, before, there, None, **SEEN)
        kept &= (found[:, 0] > 0) & (again[:, 0] > 0) & (np.hypot(*(back - points)[:, 0].T) < 0.6)
        out.append(there[:, 0])
        points = there
    return np.array(out)[:, kept]


def steady(way: np.ndarray, poses: list[Pose]) -> tuple[np.ndarray, np.ndarray]:
    """The same points as the camera of the middle of it would have them, were it to stand there; and its lens then."""
    out, lens = np.zeros(way.shape), np.array([pose.focal(HIGH) for pose in poses])
    right, up, ahead = poses[len(poses) // 2].axes()
    for i, pose in enumerate(poses):
        x, y, z = pose.axes()
        to = z + np.outer((way[i, :, 0] - WIDE / 2) / lens[i], x) + np.outer((HIGH / 2 - way[i, :, 1]) / lens[i], y)
        out[i] = np.stack([to @ right, -(to @ up)], -1) / (to @ ahead)[:, None]
    return out, lens[:, None, None]


def jerks(way: np.ndarray, first: int, poses: list[Pose]) -> list[dict]:
    """The places whose points leave their curves together."""
    seen, lens = steady(way, poses) if poses else (way, 1)
    base = np.vander(np.linspace(-1, 1, len(way)), 5)
    off = (seen - np.einsum("ij,jkl->ikl", base @ np.linalg.pinv(base), seen)) * lens
    off -= np.median(off, axis=1, keepdims=True)
    # What goes to and fro less than three times is a curve a little too tight for the fit.
    waves = np.fft.rfft(off, axis=0)
    waves[:3] = 0
    off = np.fft.irfft(waves, len(way), axis=0)
    places: dict[tuple[int, int], list[int]] = {}
    for k in np.flatnonzero(np.sqrt((off ** 2).sum(-1).mean(0)) > POINT):
        places.setdefault((int(way[0, k, 0] // SQUARE), int(way[0, k, 1] // SQUARE)), []).append(k)
    out = []
    for points in places.values():
        together = np.median(off[:, points], axis=1)
        by = float(np.sqrt((together ** 2).sum(-1).mean()))
        if len(points) >= 3 and by > PLACE:
            often = int(np.abs(np.fft.rfft(together, axis=0)).sum(1).argmax())
            out.append({"frame": first, "at": np.median(way[0, points], axis=0).astype(int).tolist(), "by": by, "every": len(way) / often})
    return out


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("takes", nargs="*")
    parser.add_argument("--film", type=Path)
    parser.add_argument("--every", type=int, default=90, help="frames between two looks, 41 at least")
    parser.add_argument("--most", type=int, default=8, help="how many are said of each")
    args = parser.parse_args()
    for wanted in args.takes or ([str(args.film)] if args.film else []):
        name, *part = [wanted] if args.film else wanted.split(":")
        file = args.film or TAKES / f"{name}.mp4"
        first, last = (int(part[0]), int(part[1])) if part else (0, frames(file))
        noted = file.with_name(file.name + ".jsonl")
        poses = [] if args.film or not noted.exists() else [Pose(*json.loads(line)["pose"]) for line in noted.read_text().splitlines()]
        found = []
        for f in range(first, max(first + 1, last - LASTS), max(LASTS, args.every)):
            seen = pictures(file, f)
            way = ways(seen) if len(seen) == LASTS else np.zeros((LASTS, 0, 2))
            if way.shape[1] >= 12:
                found += jerks(way, f, poses[f:f + LASTS])
        print(f"{name}: {len(found)} places in jerks", flush=True)
        for one in sorted(found, key=lambda one: -one["by"])[:args.most]:
            print(f"   from frame {one['frame']}, at {one['at']}: off by {one['by']:.1f} pixels, every {one['every']:.0f} frames", flush=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())
