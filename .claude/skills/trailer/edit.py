"""Cuts the trailer: the takes, the words, the labels, the waves between two worlds, the sound.

    python edit.py                         the whole film, in English
    python edit.py --language fr           in French
    python edit.py --shots village,ride    some shots only, one file each
    python edit.py --height 360 --step 2   small and quick, to look at the rhythm
    python edit.py --still 12.4            one frame of the film, as a picture

Each shot is made on its own, several at once, then they are put end to end with the sound. A take not
filmed yet is a grey card with its name.
"""
from __future__ import annotations

import argparse
import concurrent.futures
import json
import math
import os
import shutil
import subprocess
import sys
import time
from functools import lru_cache
from pathlib import Path

import cv2
import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import storyboard as story
import words
from logos import logo_of
from camera import Pose, rays
from places import DRAFTS, PARTS, ROOT, STILLS, TAKES, WORK, need

FPS = story.FPS


@lru_cache(None)
def titles() -> Path:
    """The logos are the user's, in the main checkout: they are not in the repository."""
    common = subprocess.run(["git", "rev-parse", "--path-format=absolute", "--git-common-dir"], cwd=ROOT, capture_output=True, text=True).stdout.strip()
    return Path(os.environ.get("LH_TITLES", Path(common).parent / "store" / "titles"))


@lru_cache(None)
def logo() -> str:
    file = titles() / "living-horizon_seul_ligne-3D_mix-couchant.png"
    if file.exists():
        return str(file)
    # On a computer that has not got it, so that the edit can be seen all the same.
    letters = WORK / "name.png"
    if not letters.exists():
        print(f"no {file.name} in {file.parent}: the name in plain letters stands for the logo", flush=True)
        words.wordmark("Living Horizon", letters)
    return str(letters)


class Reader:
    """The frames of a take, one after the other, at the size asked for."""

    def __init__(self, take: str, width: int, height: int, first: int, step: int):
        self.name, self.width, self.height, self.first, self.step = take, width, height, first, step
        self.file = film(take)
        self.notes = notes(take)
        self.process, self.at, self.last = None, None, None

    def frame(self, i: int) -> np.ndarray:
        """Frame i of the take; asked for in order."""
        if not self.file.exists():
            return card(self.name, self.width, self.height, i).copy()
        if self.process is None:
            seek = ["-ss", f"{max(0, i - 0.5) / FPS:.6f}"] if i else []
            rate = f"select='not(mod(n,{self.step}))'," if self.step > 1 else ""
            self.process = subprocess.Popen(
                ["ffmpeg", "-v", "error", *seek, "-i", str(self.file), "-vf",
                 f"{rate}scale={self.width}:{self.height}:flags=lanczos+accurate_rnd+full_chroma_int:in_color_matrix=bt709:in_range=tv:out_range=pc,format=rgb24",
                 "-fps_mode", "passthrough", "-f", "rawvideo", "-"], stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, bufsize=self.width * self.height * 3)
            self.at = i
        while self.at <= i:
            data = self.process.stdout.read(self.width * self.height * 3)
            if len(data) < self.width * self.height * 3:
                if self.last is None:
                    raise SystemExit(f"{self.name} has no frame {i}")
                print(f"{self.name}: shorter than asked, frame {i}", flush=True)
                break
            self.last = np.frombuffer(data, np.uint8).reshape(self.height, self.width, 3)
            self.at += self.step
        return self.last.copy()

    def close(self) -> None:
        if self.process:
            self.process.kill()
            self.process.wait()


def film(take: str) -> Path:
    """The take, or its draft until it is filmed (animatic.py)."""
    file = TAKES / f"{take}.mp4"
    return file if file.exists() else DRAFTS / f"{take}.mp4"


@lru_cache(None)
def notes(take: str) -> list[dict]:
    file = film(take).with_suffix(".mp4.jsonl")
    return [json.loads(line) for line in file.read_text().splitlines()] if file.exists() else []


@lru_cache(64)
def card(name: str, width: int, height: int, i: int) -> np.ndarray:
    frame = np.full((height, width, 3), 70, np.uint8)
    frame[:, : max(1, width * (i % 60) // 60)] = 80
    words.text(name, 8, s=height / 1440).onto(frame, round(width * 0.04), round(height * 0.1))
    return frame


def pose(noted: list[dict], i: float) -> Pose | None:
    """Where the camera was, between two frames too."""
    if not noted:
        return None
    i = min(max(i, 0), len(noted) - 1)
    a, b = noted[int(i)]["pose"], noted[min(int(i) + 1, len(noted) - 1)]["pose"]
    u = i - int(i)
    v = [p + (q - p) * u for p, q in zip(a, b)]
    v[3] = a[3] + ((b[3] - a[3] + 180) % 360 - 180) * u
    v[6] = math.degrees(2 * math.atan(math.exp((1 - u) * math.log(math.tan(math.radians(a[6] / 2))) + u * math.log(math.tan(math.radians(b[6] / 2))))))
    return Pose(*v)


# --- The picture --------------------------------------------------------------------------------


def turn(from_: Pose, to: Pose, width: int, height: int) -> np.ndarray:
    """What a view turned or zoomed a little does to the picture, whatever the distance."""
    def matrix(p: Pose) -> np.ndarray:
        right, up, forward = p.axes()
        f = p.focal(height)
        lens = np.array([[f, 0, width / 2], [0, f, height / 2], [0, 0, 1]])
        return lens @ np.stack([right, -up, forward])
    m = matrix(to) @ np.linalg.inv(matrix(from_))
    return m / m[2, 2]


def blurred(frame: np.ndarray, noted: list[dict], i: int, shutter: float = 0.9) -> np.ndarray:
    """The blur of a fast turn or zoom, as a shutter would leave it; nothing for a slow one."""
    if not noted or i <= 0 or i >= len(noted) - 1:
        return frame
    h, w = frame.shape[:2]
    here, before, after = pose(noted, i), pose(noted, i - shutter / 2), pose(noted, i + shutter / 2)
    corners = np.float32([[[0, 0], [w, 0], [0, h], [w, h], [w / 2, h / 2]]])
    moved = np.abs(cv2.perspectiveTransform(corners, turn(before, after, w, h)) - corners).max() * 1440 / h
    if moved < 9:
        return frame
    # Close enough that a point of light leaves a line, not dots.
    count = int(min(90, 3 + moved / 4))
    total = np.zeros((h, w, 3), np.uint16)
    for k in range(count):
        there = pose(noted, i + ((k + 0.5) / count - 0.5) * shutter)
        total += cv2.warpPerspective(frame, turn(here, there, w, h), (w, h), flags=cv2.INTER_LINEAR, borderMode=cv2.BORDER_REPLICATE)
    return (total / count + 0.5).astype(np.uint8)


def distances(take: str, i: int, width: int, height: int, at: Pose | None) -> np.ndarray:
    """How far each point of the picture is, in blocks: as the director noted it, or over flat land."""
    file = TAKES / f"{story.DEPTHS.get(take, take)}.mp4.depth" / f"{i:05d}.f16"
    if at is None:
        d = np.geomspace(4000, 20, height, dtype=np.float32)[:, None].repeat(width, 1)
    else:
        look = rays(at, width // 2, height // 2)
        long = np.linalg.norm(look, axis=-1)
        if file.exists():
            ahead = np.fromfile(file, "<f2").astype(np.float32)
            full = round(math.sqrt(len(ahead) * 9 / 16))
            ahead = cv2.resize(np.minimum(ahead.reshape(full, -1), 60000), (width // 2, height // 2), interpolation=cv2.INTER_NEAREST)
            d = ahead * long
            sky = ahead >= 59000
        else:
            down = -look[..., 1]
            d = np.where(down > 1e-4, (at.y - 66) / np.maximum(down, 1e-4), 1e6) * long
            sky = d > 6000
        # The sky after the land, from the horizon up.
        lift = np.clip(look[..., 1] / long, 0, 1)
        d = np.where(sky, 5200 * np.exp(lift * 2.2), d).astype(np.float32)
    return cv2.resize(d, (width, height), interpolation=cv2.INTER_LINEAR)


def wave(before: np.ndarray, after: np.ndarray, away: np.ndarray, u: float, lasts: float = 1.4, brings: bool = False) -> np.ndarray:
    """One world over the other: from the camera to the horizon, a front of light over the relief, in as many
    seconds as it lasts. Those it brings are made of that light at first, then have their own colours."""
    # Where it is first seen: the ground is some forty blocks away under the eye that sees life come.
    start = math.log(38 if brings else 26)
    way = math.log(14000) - start
    # The one that brings life goes slowly over the plain they live on, then runs to the mountains.
    times = np.linspace(0, 1, 257)
    ways = 0.55 * times + 0.45 * times ** 4 if brings else times
    front = start + way * float(np.interp(u, times, ways))
    passed = front - np.log(np.maximum(away, 1))
    done = np.clip(passed / 0.045, 0, 1)[..., None]
    picture = before * (1 - done) + after * done
    if brings:
        h = before.shape[0]
        reached = np.interp((np.log(np.maximum(away, 1)) - start) / way, ways, times)
        since = (np.maximum(u - reached, 0) * lasts).astype(np.float32)
        # Who was not there: whatever differs between the two pictures, their shadows less.
        new = np.abs(after.astype(np.int16) - before).max(-1).astype(np.float32)
        new = np.clip((new - 26) / 44, 0, 1) * done[..., 0]
        young = new * np.exp(-since / 0.42)
        round_them = cv2.GaussianBlur(young, (0, 0), h / 420) * 0.9 + cv2.GaussianBlur(young, (0, 0), h / 90) * 1.5
        gold = np.array((255, 214, 138), np.float32)
        picture += (gold - picture) * np.clip(young * 0.92, 0, 1)[..., None]
        picture += gold * (np.clip(round_them, 0, 0.85) * (1 - young))[..., None] * (1 - picture / 300)
    trail = 0.5 if not brings else 0.7
    strength = min(1, (1 - u) * 3.2)
    light = np.where(passed > 0, np.exp(-passed / trail * 2.6) * (0.62 if not brings else 0.7), 0) + np.exp(-((passed - 0.012) / 0.028) ** 2) * 0.9
    # Orange at the front, blue where it dies away.
    ramp = words.dawn(1 - np.linspace(0, 1, 256))
    colour = ramp[(np.clip(passed / trail, 0, 1) * 255).astype(np.uint8)]
    light = (light * strength)[..., None]
    return (picture + colour * light * (1 - picture / 330)).clip(0, 255).astype(np.uint8)


@lru_cache(4)
def scope(size: int, width: int, height: int) -> tuple[np.ndarray, np.ndarray]:
    """How much of the picture the spyglass lets through, and the glints on its glass."""
    glass = words.texture("misc/spyglass_scope").astype(np.float32) / 255
    alpha, glint = glass[..., 3], (glass[..., :3] * glass[..., 3:] * 255).round().astype(np.uint8)
    corner = ((width - size) // 2, (height - size) // 2)
    lets, light = Image.new("L", (width, height)), Image.new("RGB", (width, height))
    lets.paste(Image.fromarray(((1 - alpha) * 255).round().astype(np.uint8)).resize((size, size), Image.BICUBIC), corner)
    light.paste(Image.fromarray(glint).resize((size, size), Image.BICUBIC), corner)
    return np.asarray(lets).astype(np.float32)[..., None] / 255, np.asarray(light).astype(np.float32)


def spyglass(frame: np.ndarray, t: float) -> np.ndarray:
    """The game's own overlay, opening as it does when raised."""
    h, w = frame.shape[:2]
    size = 0.5 + 0.625 * (1 - 0.5 ** (max(0.0, t) * 20 * 0.62))
    size = 1.125 if size > 1.1235 else size
    lets, light = scope(round(h * size), w, h)
    return (frame * lets + light).clip(0, 255).astype(np.uint8)


def portal(frame: np.ndarray, u: float, t: float) -> np.ndarray:
    """Standing in a nether portal: the world sways, then all is purple."""
    if u <= 0:
        return frame
    h, w = frame.shape[:2]
    sway = u * u * 0.09
    m = cv2.getRotationMatrix2D((w / 2, h / 2), math.degrees(math.sin(t * 5.2) * sway * 0.6), 1 + sway * (1.1 + 0.5 * math.sin(t * 7.1)))
    frame = cv2.warpAffine(frame, m, (w, h), flags=cv2.INTER_LINEAR, borderMode=cv2.BORDER_REFLECT)
    strip = words.texture("block/nether_portal")
    count = strip.shape[0] // strip.shape[1]
    k = t * 20 % count
    a, b = (strip[int(j) % count * strip.shape[1]:][: strip.shape[1], :, :3].astype(np.float32) for j in (k, k + 1))
    tile = cv2.resize(a + (b - a) * (k % 1), (w // 8, h // 8), interpolation=cv2.INTER_NEAREST)
    purple = cv2.resize(cv2.GaussianBlur(tile, (0, 0), h / 700), (w, h), interpolation=cv2.INTER_LINEAR) * 1.12
    alpha = min(1.0, u ** 1.6)
    return (frame * (1 - alpha) + purple * alpha).clip(0, 255).astype(np.uint8)


def cleared(frame: np.ndarray, much: float, light: float) -> np.ndarray:
    """The air between the eye and what is far taken off, as thick as it is there: about the darkest there is around."""
    h, w = frame.shape[:2]
    low = cv2.resize(frame, (w // 8, h // 8), interpolation=cv2.INTER_AREA)
    k = max(3, round(h / 8 * 0.12) | 1)
    low = cv2.erode(low, np.ones((k, k), np.uint8), borderType=cv2.BORDER_REPLICATE).astype(np.float32)
    low = cv2.GaussianBlur(low, (0, 0), k * 0.9, borderType=cv2.BORDER_REPLICATE)
    air = cv2.resize(low, (w, h), interpolation=cv2.INTER_LINEAR) * (much / 255)
    x = (frame.astype(np.float32) / 255 - air) / (1 - air) * light
    # The brightest are held back rather than cut.
    x = np.clip(x, 0, None)
    x = x / (1 + np.maximum(x - 0.75, 0) * 0.9)
    return cv2.convertScaleAbs(np.minimum(x, 1), alpha=255)


def graded(frame: np.ndarray, look: dict) -> np.ndarray:
    """Haze, light, contrast and colour of a take, a touch."""
    if look == story.PLAIN:
        return frame
    if look["clear"] > 0.01:
        frame = cleared(frame, look["clear"], look["lift"])
    x, air = np.arange(256)[:, None] / 255, np.array(look["air"])
    x = np.clip((x - air) / (1 - air), 0, 1) * look["gain"]
    curve = np.clip(x * look["light"], 0, 1) ** (1 / look["gamma"])
    k = look["contrast"]
    curve = curve + k * (curve * curve * (3 - 2 * curve) - curve)
    warm = look["warm"]
    table = curve * (1 + warm, 1, 1 - warm)
    frame = cv2.LUT(frame, (table.clip(0, 1) * 255 + 0.5).astype(np.uint8)[:, None])
    colour = look["colour"]
    if colour != 1:
        grey = cv2.cvtColor(cv2.cvtColor(frame, cv2.COLOR_RGB2GRAY), cv2.COLOR_GRAY2RGB)
        frame = cv2.addWeighted(frame, colour, grey, 1 - colour, 0)
    return frame


class Cutter:
    """Makes the frames of one shot."""

    def __init__(self, shot: story.Shot, language: str, height: int, step: int, bare: bool = False):
        self.shot, self.language, self.step, self.bare = shot, language, step, bare
        self.h, self.w = height, height * 16 // 9
        self.readers: dict[str, Reader] = {}

    def reader(self, take: str) -> Reader:
        if take not in self.readers:
            self.readers[take] = Reader(take, self.w, self.h, 0, self.step)
        return self.readers[take]

    def picture(self, take: str, f: int) -> np.ndarray:
        reader = self.reader(take)
        i = f - story.TAKES[take].start
        frame = reader.frame(i)
        # From its beat on the eye goes along with whoever it found: they are the ones that stay sharp.
        if f < self.shot.extras.get("follows", 1e9) * story.BEAT:
            frame = blurred(frame, reader.notes, i)
        return graded(frame, story.look(take, i))

    def frame(self, f: int) -> np.ndarray:
        shot, extras, t = self.shot, self.shot.extras, f / FPS
        n = max(k for k, (start, _) in enumerate(shot.takes) if start <= f)
        start, take = shot.takes[n]
        frame = self.picture(take, f)
        long = story.WAVES.get(take, story.WAVE)
        if n and not extras.get("cuts") and f - start < long:
            under = self.picture(shot.takes[n - 1][1], f)
            noted = self.reader(take).notes
            i = f - story.TAKES[take].start
            frame = wave(under, frame, distances(take, i, self.w, self.h, pose(noted, i)), (f - start + 1) / long, long / FPS, take in story.WAVES)
        if "spyglass" in extras:
            frame = spyglass(frame, t - extras["spyglass"])
        for name, effect in (("into", 1), ("from", -1)):
            if name in extras:
                a, b = (beat * story.BEAT / FPS for beat in extras[name])
                u = min(1, max(0, (t - a) / (b - a)))
                frame = portal(frame, u if effect > 0 else 1 - u, t if effect < 0 else t - b)
        self.written(frame, take, f, t, n)
        if "dark" in extras:  # from black, or to it: (beat all dark, beat all light)
            for a, b in extras["dark"]:
                u = (t * FPS / story.BEAT - a) / (b - a)
                if (0 <= u <= 1) or (u < 0 and b > a and f / story.BEAT < a) or (u < 0 and b < a and f / story.BEAT > a):
                    k = min(1, max(0, u))
                    frame = (frame * (k * k * (3 - 2 * k))).astype(np.uint8)
        return frame

    def written(self, frame: np.ndarray, take: str, f: int, t: float, n: int) -> None:
        if self.bare:
            return
        shot, extras, beat = self.shot, self.shot.extras, story.BEAT / FPS
        noted = self.reader(take).notes
        i = f - story.TAKES[take].start
        for one in shot.texts:
            start, end = one.start * beat, one.end * beat
            if one.where != "middle":
                words.scrim(frame, 0.4 * words.shown(t, start - 0.1, end, 0.5, 0.3), "high" if one.where == "high" else "low")
        if shot.small and shot.small[-1].y > 0.9:
            words.scrim(frame, 0.5 * words.shown(t, shot.small[0].start * beat, shot.small[0].end * beat, 1.2, 0.3))
        if noted and i < len(noted):
            at, marks = pose(noted, i), noted[i].get("marks", {})
            for one in shot.labels:
                if one.mark not in marks:
                    continue
                u, v, ahead = at.project(marks[one.mark], self.w, self.h)
                if ahead > 0:
                    away = float(np.linalg.norm(np.array(marks[one.mark]) - at.place)) if one.distance else None
                    words.label(frame, one.words[self.language], u, v, away, t, one.start * beat, one.end * beat, self.language, one.side, one.stem)
            if "counter" in extras and (g := extras["counter"])["mark"] in marks:
                away = float(np.linalg.norm(np.array(marks[g["mark"]]) - at.place))
                words.counter(frame, away, t, g["start"] * beat, g["end"] * beat, self.language)
        for one in shot.texts:
            words.sentence(frame, one.words[self.language], t, one.start * beat, one.end * beat, one.where, one.size)
        for one in shot.small:
            words.small(frame, one.words[self.language], t, one.start * beat, one.end * beat, one.y, one.size)
        for one in shot.sliders:
            words.sliders(frame, [slid(slider, beat, self.language) for slider in one.list], one.y, t, one.start * beat, one.end * beat, self.language)
        if "badges" in extras:
            for g in extras["badges"]:
                words.badges(frame, [(name, logo_of(name)) for name in g.list], g.y, t, g.start * beat, g.end * beat, g.tall, g.step, g.middle)
        if shot.name in story.SETTINGS:
            words.small(frame, "  \u00b7  ".join(w[self.language] for w in (story.RENDER, story.SIMULATION)), t, 0.2, shot.frames / FPS + 9, 0.045, 1, 0.022)
        if "names" in extras:
            g = extras["names"]
            now = max(k for k, (start, _) in enumerate(g["list"]) if start * beat <= t + 1e-6)
            words.names(frame, g["heading"][self.language], [(w, logo_of(w)) for _, w in g["list"]], now, t - g["list"][now][0] * beat, t, g["start"] * beat, g["end"] * beat)
        if "logo" in extras:
            g = extras["logo"]
            words.title(frame, logo(), t, g["start"] * beat, g["end"] * beat, g.get("y", 0.37), g.get("wide", 0.62), g["under"][self.language])

    def close(self) -> None:
        for reader in self.readers.values():
            reader.close()


def slid(one: story.Slider, beat: float, language: str) -> dict:
    """What a slider says and where its handle is, by the second. The game has long words roll by in it; here it is as wide as they are."""
    def shows(t: float, language: str) -> tuple[str, float, bool]:
        if one.drag is None:
            return one.words[language], one.at, False
        start, end, there, then = one.drag
        u = min(1.0, max(0.0, (t / beat - start) / (end - start)))
        u = u * u * (3 - 2 * u)
        return (then if u >= 1 else one.words)[language], one.at + (there - one.at) * u, t / beat > start - 0.6
    said = [one.words, one.drag[3]] if one.drag else [one.words]
    return {"wide": max(one.wide, *(words.long(w[language]) // 2 * 2 + 26 for w in said)), "shows": shows}


# --- Putting it together ------------------------------------------------------------------------


def encoder(file: Path, width: int, height: int, fps: float, quality: int) -> subprocess.Popen:
    # Closed groups: the parts are put end to end as they are.
    return subprocess.Popen(
        ["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{width}x{height}", "-r", str(fps), "-i", "-", "-an",
         "-vf", "scale=out_color_matrix=bt709:out_range=tv:flags=accurate_rnd+full_chroma_int,format=yuv420p", "-c:v", "libx264", "-preset", "medium",
         "-crf", str(quality), "-g", "120", "-bf", "2", "-x264-params", "open-gop=0:aq-mode=3", "-profile:v", "high",
         "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-color_range", "tv", "-video_track_timescale", "15360", str(file)],
        stdin=subprocess.PIPE)


def cut(job: tuple) -> tuple[str, float]:
    name, language, height, step, quality, bare = job
    os.nice(5) if hasattr(os, "nice") else None
    cv2.setNumThreads(3)
    began = time.time()
    shot = next(s for s in story.SHOTS if s.name == name)
    file = part(name, language, height, bare)
    cutter = Cutter(shot, language, height, step, bare)
    out = encoder(file, cutter.w, cutter.h, FPS / step, quality)
    try:
        for f in range(0, shot.frames, step):
            out.stdin.write(cutter.frame(f).tobytes())
    finally:
        cutter.close()
        out.stdin.close()
    if out.wait():
        raise SystemExit(f"{name} could not be written")
    return name, time.time() - began


def part(name: str, language: str, height: int, bare: bool) -> Path:
    return PARTS / f"{height}{'-bare' if bare else ''}" / f"{name}-{language}.mp4"


def stamp(name: str, language: str) -> float:
    """When what a shot is made of last changed."""
    shot = next(s for s in story.SHOTS if s.name == name)
    files = [HERE / f for f in ("edit.py", "words.py", "storyboard.py", "camera.py", "logos.py")] + [film(take) for _, take in shot.takes]
    return max(f.stat().st_mtime for f in files if f.exists())


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--language", default="en", choices=("en", "fr"))
    parser.add_argument("--shots", default="", help="those only, commas between them; with --out, a clip of them with their sound")
    parser.add_argument("--height", type=int, default=1440)
    parser.add_argument("--step", type=int, default=1)
    parser.add_argument("--quality", type=int, default=15)
    parser.add_argument("--jobs", type=int, default=3)
    parser.add_argument("--bare", action="store_true", help="no words over the pictures")
    parser.add_argument("--again", action="store_true", help="makes the shots again even where nothing changed")
    parser.add_argument("--still", default="", help="seconds of the film, commas between them")
    parser.add_argument("--out", type=Path, help="where the film goes, or the stills")
    args = parser.parse_args()
    story.check()
    # Here, before the shots are cut side by side: where it is missing, one makes what stands for it.
    logo()
    if args.still:
        return stills(args)
    wanted = args.shots.split(",") if args.shots else [shot.name for shot in story.SHOTS]
    folder = part("x", args.language, args.height, args.bare).parent
    folder.mkdir(parents=True, exist_ok=True)
    need(PARTS, 3 * args.height / 1440)
    need(WORK, 1.5)
    jobs = [(name, args.language, args.height, args.step, args.quality, args.bare) for name in wanted
            if args.again or args.step > 1 or not (file := part(name, args.language, args.height, args.bare)).exists() or file.stat().st_mtime < stamp(name, args.language)]
    # The longest first: none is left alone at the end.
    jobs.sort(key=lambda job: -next(s.frames for s in story.SHOTS if s.name == job[0]))
    with concurrent.futures.ProcessPoolExecutor(args.jobs) as pool:
        for name, took in pool.map(cut, jobs):
            print(f"{name}: {took:.0f} s", flush=True)
    if args.shots and not args.out:
        return 0
    import mix
    sound = mix.write(WORK / "audio" / f"trailer-{args.language}.wav")
    out = args.out or WORK / f"living-horizon-trailer-{args.language}{'' if args.height == 1440 else f'-{args.height}p'}.mp4"
    join([shot for shot in story.SHOTS if shot.name in wanted], args, sound, out)
    print(out)
    return 0


def join(shots: list[story.Shot], args: argparse.Namespace, sound: Path, out: Path) -> None:
    """The shots end to end, each with its own piece of the sound."""
    listed = PARTS / f"{out.stem}.txt"
    listed.write_text("".join(f"file '{part(shot.name, args.language, args.height, args.bare).as_posix()}'\n" for shot in shots), encoding="utf-8")
    pieces = []
    for shot in shots:
        start, end = shot.first / FPS, (shot.first + shot.frames) / FPS
        if pieces and abs(pieces[-1][1] - start) < 1e-6:
            pieces[-1][1] = end
        else:
            pieces.append([start, end])
    whole = pieces == [[0, story.FRAMES / FPS]]
    cuts = "".join(f"[1:a]atrim={a}:{b},asetpts=PTS-STARTPTS,afade=t=in:d=0.15,afade=t=out:st={b - a - 0.3}:d=0.3[a{k}];" for k, (a, b) in enumerate(pieces))
    heard = ["-map", "1:a"] if whole else ["-filter_complex", cuts + "".join(f"[a{k}]" for k in range(len(pieces))) + f"concat=n={len(pieces)}:v=0:a=1[a]", "-map", "[a]"]
    done = subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "concat", "-safe", "0", "-i", str(listed), "-i", str(sound), "-map", "0:v", *heard,
                           "-c:v", "copy", "-c:a", "aac", "-b:a", "320k", "-movflags", "+faststart", str(out)])
    if done.returncode:
        raise SystemExit("the parts could not be put together")


def stills(args) -> int:
    frames = []
    for second in map(float, args.still.split(",")):
        f = round(second * FPS)
        shot = next(s for s in story.SHOTS if s.first <= f < s.first + s.frames)
        cutter = Cutter(shot, args.language, args.height, 1, args.bare)
        frames.append(cutter.frame(f - shot.first))
        cutter.close()
    columns = min(len(frames), 3 if len(frames) > 4 else 2)
    rows = -(-len(frames) // columns)
    h, w = frames[0].shape[:2]
    sheet = np.zeros((rows * h, columns * w, 3), np.uint8)
    for k, frame in enumerate(frames):
        sheet[k // columns * h:][:h, k % columns * w:][:, :w] = frame
    out = args.out or STILLS / "edit.jpg"
    Image.fromarray(sheet).save(out, quality=92)
    print(out)
    return 0


if __name__ == "__main__":
    sys.exit(main())
