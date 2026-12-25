"""The film's sound: the music, and over it what is seen: the game's own sounds, and the waves and rushes
of the edit, made in sound.py. The storyboard says which, and on what beat (SOUNDS)."""
from __future__ import annotations

import json
import subprocess
from functools import lru_cache
from pathlib import Path

import numpy as np
from scipy import signal

import score
import sound as s
import storyboard as story

SR = s.SR


@lru_cache(None)
def objects() -> dict:
    import trailer
    return json.loads((trailer.META / "assets" / "indexes" / f"{trailer.asset_index()}.json").read_text())["objects"]


@lru_cache(None)
def recorded(name: str) -> np.ndarray:
    """One of the game's sounds, as loud as any other: read from the launcher's files, never copied."""
    import trailer
    key = objects()[f"minecraft/sounds/{name}.ogg"]["hash"]
    file = trailer.META / "assets" / "objects" / key[:2] / key
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(file), "-f", "f32le", "-ac", "2", "-ar", str(SR), "-"], capture_output=True, check=True).stdout
    data = np.frombuffer(raw, np.float32).reshape(-1, 2).copy()
    level = np.sqrt(signal.sosfiltfilt(signal.butter(1, 8, fs=SR, output="sos"), (data ** 2).mean(1)).clip(1e-12)).max()
    return data * min(0.25 / max(level, 1e-6), 1 / max(np.abs(data).max(), 1e-6))


def made(name: str) -> np.ndarray:
    """The edit's own: a wave of light going to the horizon, the rush of an eye going far, a breath before it."""
    kind, _, seconds = name.partition(":")
    seconds = float(seconds or 1)
    n = int(seconds * SR)
    u = np.linspace(0, 1, n, dtype=np.float32)
    if kind == "wave":
        body = s.sweep(seconds, lambda v: 180 * 24 ** (v ** 0.8), 0.9, lambda v: min(1, v * 9) * (1 - v) ** 1.3)
        air = s.sweep(seconds, lambda v: 2600 + 6000 * v, 0.7, lambda v: min(1, v * 5) * (1 - v) ** 2)
        low = np.sin(2 * np.pi * np.cumsum(52 + 30 * np.exp(-u * 6), dtype=np.float64) / SR) * np.minimum(1, u * 40) * np.exp(-u * 5)
        out = body + 0.4 * air + 0.7 * low[:, None]
    elif kind == "rush":
        out = np.vstack([s.sweep(seconds, lambda v: 240 * 14 ** v, 1.1, lambda v: v ** 2.2),
                         0.8 * s.sweep(0.5, lambda v: 3000 * 0.1 ** v, 1.2, lambda v: (1 - v) ** 3)])
    else:
        raise ValueError(name)
    return (out * (0.9 / np.abs(out).max())).astype(np.float32)


def played(cue: story.Cue) -> np.ndarray:
    data = made(cue.sound) if ":" in cue.sound else recorded(cue.sound)
    if cue.rate != 1:
        n = int(len(data) / cue.rate)
        at = np.arange(n) * cue.rate
        data = np.stack([np.interp(at, np.arange(len(data)), data[:, k]) for k in (0, 1)], -1)
    if cue.length:
        n = int(cue.length * SR)
        data = np.tile(data, (-(-n // len(data)), 1))[:n]
    if cue.far:
        # The air keeps the treble of what is far away.
        data = signal.sosfilt(signal.butter(2, 9000 * (1 - cue.far) ** 1.6 + 700, fs=SR, output="sos"), data, axis=0)
    data = data * s.envelope(len(data), max(0.004, cue.rises), max(0.02, cue.falls))[:, None]
    left, right = np.cos((cue.pan + 1) * np.pi / 4), np.sin((cue.pan + 1) * np.pi / 4)
    return (data * np.array([left, right]) * np.sqrt(2) * 10 ** (cue.gain / 20)).astype(np.float32)


def composed(file: Path) -> np.ndarray:
    """The music, played again only once its score or its instruments have changed."""
    if not file.exists() or file.stat().st_mtime < max(Path(module.__file__).stat().st_mtime for module in (score, s)):
        print("playing the music", flush=True)
        file.parent.mkdir(parents=True, exist_ok=True)
        np.save(file, score.mixdown(score.compose()))
    return np.load(file)


def write(out: Path, music: bool = True, cues: bool = True) -> Path:
    length = round(story.FRAMES / story.FPS * SR)
    folder = Path(__file__).resolve().parents[3] / "build" / "trailer" / "audio"
    dry, far = np.zeros((length + 6 * SR, 2), np.float32), np.zeros((length + 6 * SR, 2), np.float32)
    starts = {shot.name: shot.first for shot in story.SHOTS}
    for cue in story.SOUNDS if cues else ():
        data = played(cue)
        at = round((starts[cue.shot] + cue.beat * story.BEAT) / story.FPS * SR)
        end = min(len(dry), at + len(data))
        dry[at:end] += data[: end - at] * (1 - 0.6 * cue.far)
        far[at:end] += data[: end - at] * (0.1 + 0.55 * cue.far)
    total = dry + s.echo(far, s.hall(2.6, 2200.0, 0.02))[: len(dry)]
    total = total[:length]
    if music:
        tune = composed(folder / "music.npy")[:length]
        total[: len(tune)] += tune
    fade = int(0.35 * SR)
    total[-fade:] *= np.cos(np.linspace(0, np.pi / 2, fade, dtype=np.float32))[:, None]
    out.parent.mkdir(parents=True, exist_ok=True)
    score.save(out, score.master(total) if music else np.clip(total, -0.98, 0.98))
    return out


if __name__ == "__main__":
    import sys
    print(write(Path(sys.argv[1]), "effects" not in sys.argv[2:], "music" not in sys.argv[2:]))
