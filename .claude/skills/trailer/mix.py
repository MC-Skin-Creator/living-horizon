"""The film's sound: the music, the bars of the game's own track that the storyboard asks for (SONG, BARS), and over it
what is seen: the game's sounds, and the waves and rushes of the edit, made in sound.py. The storyboard says which, and on
what beat (SOUNDS)."""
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
THIRDS = 100 * 2 ** (np.arange(23) / 3)  # thirds of an octave, from 100 Hz to 16 kHz


@lru_cache(None)
def objects(index: str) -> dict:
    import trailer
    return json.loads((trailer.META / "assets" / "indexes" / f"{index}.json").read_text(encoding="utf-8"))["objects"]


def sound_file(name: str, index: str) -> Path | None:
    """One of the game's sounds, as the launcher keeps it for the versions of that index."""
    import trailer
    key = objects(index).get(f"minecraft/sounds/{name}.ogg", {"hash": ""})["hash"]
    file = trailer.META / "assets" / "objects" / key[:2] / key
    return file if key and file.exists() else None


def read(file: Path) -> np.ndarray:
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(file), "-f", "f32le", "-ac", "2", "-ar", str(SR), "-"], capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.float32).reshape(-1, 2).copy()


@lru_cache(None)
def recorded(name: str) -> np.ndarray:
    """One of the game's sounds, as loud as any other: read from the launcher's files, never copied."""
    import trailer
    data = read(sound_file(name, trailer.asset_index()))
    level = np.sqrt(signal.sosfiltfilt(signal.butter(1, 8, fs=SR, output="sos"), (data ** 2).mean(1)).clip(1e-12)).max()
    return data * min(0.25 / max(level, 1e-6), 1 / max(np.abs(data).max(), 1e-6))


def made(name: str) -> np.ndarray:
    """The edit's own: a wave of light going to the horizon, the rush of an eye going far, a cymbal played backwards."""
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
    elif kind == "swell":
        out = s.cymbal(seconds)[::-1]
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


def thirds(sound: np.ndarray, size: int = 4096) -> np.ndarray:
    """How loud each third of an octave is, moment by moment, in decibels."""
    sound = np.pad(sound, (0, max(0, size - len(sound))))
    moments = sound[np.arange(0, len(sound) - size + 1, size // 2)[:, None] + np.arange(size)]
    power = np.abs(np.fft.rfft(moments * np.hanning(size), axis=1)) ** 2
    starts = np.searchsorted(np.fft.rfftfreq(size, 1 / SR), THIRDS)
    return 10 * np.log10(np.add.reduceat(power, starts, axis=1)[:, :-1] + 1e-9)


def stands_out(data: np.ndarray, tune: np.ndarray) -> float:
    """How far a sound comes out of the music under it, in decibels, in the three thirds of an octave where it does best."""
    a, b = thirds(data.mean(1)), thirds(tune.mean(1))
    n = min(len(a), len(b))
    loud = a[:n].max(1) > a[:n].max() - 20
    return float(np.percentile(np.sort((a[:n] - b[:n])[loud], axis=1)[:, -3:].mean(1), 75))


def lift(cue: story.Cue, data: np.ndarray, tune: np.ndarray) -> float:
    """What a sound is raised by, in decibels, to be heard over the music: its gain says how much it stands
    out, -17 barely, -12 clearly. One in a silence is left as it is, and none covers the music: one it drowns stays small."""
    data = data * (1 - 0.6 * cue.far)
    under = 10 * np.log10(((tune ** 2).mean() + 1e-9) / ((data ** 2).mean() + 1e-9)) - 8
    return min(9.0, max(0.0, min(8.0, (cue.gain + 17) * 1.2) - stands_out(data, tune)), max(0.0, under))


def loudness(sound: np.ndarray) -> np.ndarray:
    """Its level over a quarter of a second or so, as it goes."""
    return np.sqrt(signal.sosfiltfilt(signal.butter(1, 4, fs=SR, output="sos"), (sound ** 2).mean(1)).clip(1e-12))


# What the track is raised by, in decibels, at its own bars: it opens under what a telephone gives, and so does its break.
RAISED = {3: 7, 5: 4, 8.99: 3, 9: 1, 20.99: 1, 41: 4, 44.99: 3, 45: 1.5, 48: 0.5, 49: 0, 72.99: 0, 73: 1}


def widened(one: np.ndarray) -> np.ndarray:
    """A single channel made two: a little of what is over its bass goes to each side, and is gone again where both are added up."""
    n = int(0.03 * SR)
    burst = np.random.default_rng(92).standard_normal(n) * np.exp(-np.arange(n) / (0.009 * SR))
    high = signal.sosfilt(signal.butter(2, 220, "highpass", fs=SR, output="sos"), one)
    side = 0.42 * signal.fftconvolve(high, burst / np.sqrt((burst ** 2).sum()))[: len(one)]
    return np.stack([one + side, one - side], 1).astype(np.float32)


def song() -> np.ndarray:
    """The bars of the track the film hears, end to end on their bar lines; what is cut off goes on ringing a little."""
    import trailer
    files = [sound_file(story.SONG, index.stem) for index in (trailer.META / "assets" / "indexes").glob("*.json")]
    # Some versions of the game have it lighter: the best there is.
    whole = widened(read(max(filter(None, files), key=lambda file: file.stat().st_size)).mean(1))
    bar = 4 * 60 / story.TEMPO
    at = np.arange(len(whole)) / SR / bar + 1
    whole *= 10 ** (np.interp(at, list(RAISED), list(RAISED.values())) / 20)[:, None].astype(np.float32)
    parts = [[(first - 1) * bar, (first - 1 + bars) * bar] for first, bars in story.BARS]
    parts[0][0] -= story.LIGHT / story.FPS  # what comes before the light
    parts[-1][1] = len(whole) / SR
    out = np.zeros((round(sum(b - a for a, b in parts) * SR) + 4 * SR, 2), np.float32)
    beat, now = int(60 / story.TEMPO * SR), 0
    for k, (a, b) in enumerate(parts):
        first, last = k == 0, k + 1 == len(parts)
        # A part comes in just before its bar line, for its first note to be whole; the one before is gone by then.
        early = 0 if first else int(0.004 * SR)
        piece = whole[round(a * SR) - early : round(b * SR)].copy()
        rise, fall = int(0.05 * SR) if first else early, int(0.012 * SR)
        piece[:rise] *= np.linspace(0, 1, rise, dtype=np.float32)[:, None]
        if not last:
            piece[-fall:] *= np.cos(np.linspace(0, np.pi / 2, fall, dtype=np.float32))[:, None]
        out[now - early : now - early + len(piece)] += piece
        now += len(piece) - early
        if not last:
            end = piece[-beat:]
            rings = s.echo(np.pad(end * np.linspace(0, 1, beat, dtype=np.float32)[:, None], ((0, 3 * SR), (0, 0))), s.hall(2.4, 2600.0, 0.0))[beat:]
            out[now : now + len(rings)] += rings * 0.3 * np.sqrt((end ** 2).mean() / max(1e-9, (rings[: SR // 10] ** 2).mean()))
    return out


def write(out: Path, music: bool = True, cues: bool = True, told: bool = False) -> Path:
    length = round(story.FRAMES / story.FPS * SR)
    dry, far = np.zeros((length + 6 * SR, 2), np.float32), np.zeros((length + 6 * SR, 2), np.float32)
    starts = {shot.name: shot.first - shot.skips for shot in story.SHOTS}
    tune = np.zeros_like(dry)
    if music:
        whole = song()[:length]
        tune[: len(whole)] = whole
    heard = [(cue, played(cue), round((starts[cue.shot] + cue.beat * story.BEAT) / story.FPS * SR)) for cue in story.SOUNDS] if cues else []
    more = [lift(cue, data[: len(tune) - at], tune[at : at + len(data)]) if music else 0.0 for cue, data, at in heard]
    kinds = [(cue.shot, cue.sound.rstrip("0123456789")) for cue, _, _ in heard]
    # The steps of a gallop, the cracks of a fire: raised together, or they would come and go.
    more = [float(np.median([m for m, k in zip(more, kinds) if k == kind])) if kinds.count(kind) > 3 else own for own, kind in zip(more, kinds)]
    for (cue, data, at), lifted in zip(heard, more):
        if told:
            print(f"{cue.shot:10} {cue.beat:5.2f}  {cue.sound:28} {cue.gain:5} raised by {lifted:4.1f} dB")
        end = min(len(dry), at + len(data))
        data = data * 10 ** (lifted / 20)
        dry[at:end] += data[: end - at] * (1 - 0.6 * cue.far)
        far[at:end] += data[: end - at] * (0.1 + 0.55 * cue.far)
    total = dry + s.echo(far, s.hall(2.6, 2200.0, 0.02))[: len(dry)]
    if music:
        # It steps back a little, 2.5 dB at most, while something is heard over it.
        total += tune * (1 - 0.25 * np.clip(2 * loudness(total) / (loudness(tune) + 1e-4), 0, 1))[:, None].astype(np.float32)
    total = total[:length]
    fade = int(0.35 * SR)
    total[-fade:] *= np.cos(np.linspace(0, np.pi / 2, fade, dtype=np.float32))[:, None]
    out.parent.mkdir(parents=True, exist_ok=True)
    score.save(out, score.master(total) if music else np.clip(total, -0.98, 0.98))
    return out


if __name__ == "__main__":
    import sys
    print(write(Path(sys.argv[1]), "effects" not in sys.argv[2:], "music" not in sys.argv[2:], True))
