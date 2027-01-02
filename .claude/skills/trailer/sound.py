"""Instruments made from nothing but arithmetic: what the trailer's music is played with."""
from __future__ import annotations

from functools import lru_cache

import numpy as np
from scipy import signal

SR = 48000
RNG = np.random.default_rng(20261224)
TABLE = 4096


def hz(note: float) -> float:
    return 440.0 * 2 ** ((note - 69) / 12)


def ramp(n: int) -> np.ndarray:
    return np.arange(n, dtype=np.float32) / SR


def envelope(n: int, attack: float, release: float, curve: float = 1.0) -> np.ndarray:
    """Up in {attack}, held, down in the last {release} seconds."""
    out = np.ones(n, np.float32)
    a, r = min(n, max(1, int(attack * SR))), min(n, max(1, int(release * SR)))
    out[:a] *= np.sin(np.linspace(0, np.pi / 2, a, dtype=np.float32)) ** curve
    out[n - r:] *= np.cos(np.linspace(0, np.pi / 2, r, dtype=np.float32)) ** curve
    return out


@lru_cache(maxsize=None)
def table(kind: str, note: int, bright: float) -> np.ndarray:
    """One cycle of a sound, holding only the harmonics that fit under half the sample rate."""
    f = hz(note)
    k = np.arange(1, max(2, int(min(15000, SR * 0.45) / f)) + 1)
    freq = k * f
    if kind == "saw":
        amp = 1 / k
    elif kind == "strings":
        # A saw through a wooden body: a hump round 300 and 2500 Hz, a soft top.
        amp = 1 / k * (0.6 + np.exp(-((np.log2(freq / 320)) / 0.9) ** 2) + 0.45 * np.exp(-((np.log2(freq / 2500)) / 0.5) ** 2))
    elif kind == "choir":
        formants = ((700, 110, 1.0), (1120, 130, 0.55), (2550, 180, 0.25), (3400, 260, 0.1))
        amp = sum(g / (1 + ((freq - c) / w) ** 2) for c, w, g in formants) + 0.25 / k ** 1.6
    elif kind == "square":
        amp = np.where(k % 2 == 1, 1 / k, 0)
    else:
        amp = np.where(k == 1, 1.0, 0)
    amp = amp / np.sqrt(1 + (freq / bright) ** 4)
    phase = np.arange(TABLE) / TABLE * 2 * np.pi
    wave = np.zeros(TABLE)
    shift = np.random.default_rng(note).uniform(0, 2 * np.pi, len(k)) if kind == "choir" else np.zeros(len(k))
    for kk, a, s in zip(k, amp, shift):
        if a > 1e-5:
            wave += a * np.sin(kk * phase + s)
    return (wave / np.abs(wave).max()).astype(np.float32)


def read(wave: np.ndarray, phase: np.ndarray) -> np.ndarray:
    at = (phase % 1.0) * TABLE
    i = at.astype(np.int32)
    part = (at - i).astype(np.float32)
    return wave[i % TABLE] * (1 - part) + wave[(i + 1) % TABLE] * part


def ensemble(kind: str, note: float, seconds: float, voices: int = 6, spread: float = 9, bright: tuple[float, float] = (900, 5000),
             swell: np.ndarray | None = None, vibrato: float = 5, attack: float = 0.35, release: float = 0.6, bend: float = 0.0) -> np.ndarray:
    """Several players on one note, a little apart in pitch and place; {swell}, 0 to 1, opens the sound."""
    n = int(seconds * SR)
    t = ramp(n)
    low, high = table(kind, int(round(note)), bright[0]), table(kind, int(round(note)), bright[1])
    if swell is None:
        swell = np.full(n, 0.5, np.float32)
    out = np.zeros((n, 2), np.float32)
    for v in range(voices):
        cents = spread * (2 * (v + 0.5) / voices - 1) + RNG.uniform(-1.5, 1.5)
        rate, start = RNG.uniform(4.6, 6.0), RNG.uniform(0, 1)
        wobble = vibrato * np.minimum(1, t / 0.7) * np.sin(2 * np.pi * (rate * t + start))
        scoop = -bend * np.exp(-t / 0.05)
        f = hz(note) * 2 ** ((cents + wobble + scoop * 100) / 1200)
        phase = RNG.uniform(0, 1) + np.cumsum(f, dtype=np.float64) / SR
        sound = read(low, phase) * (1 - swell) + read(high, phase) * swell
        pan = (v + 0.5) / voices
        out[:, 0] += sound * np.cos(pan * np.pi / 2)
        out[:, 1] += sound * np.sin(pan * np.pi / 2)
    return out * envelope(n, attack, release)[:, None] / np.sqrt(voices)


@lru_cache(maxsize=None)
def wood() -> tuple[np.ndarray, np.ndarray]:
    """What the board of a piano gives and what it keeps, all along its range, in decibels."""
    rough = np.random.default_rng(7).uniform(-6, 6, 92)
    return np.linspace(np.log2(25), np.log2(16000), 90), np.convolve(rough, (0.25, 0.5, 0.25), "valid")


@lru_cache(maxsize=None)
def felt(note: int, velocity: float, seconds: float) -> np.ndarray:
    """An upright piano with its felt down, heard from inside: a dull hammer, two strings a hair apart, the high
    partials gone first, the wood, and the hand."""
    n = int(seconds * SR)
    t = ramp(n)
    f0, rng = hz(note), np.random.default_rng(1000 + note)
    out = np.zeros((n, 2), np.float32)
    stiff, dull = 0.00011 * 2 ** ((note - 60) / 10), 300 + 1500 * velocity
    for k in range(1, max(1, min(30, int(7500 / f0))) + 1):
        f = k * f0 * np.sqrt(1 + stiff * k * k)
        loud = (0.25 + 0.75 * abs(np.sin(np.pi * k / 8.4))) / k ** 0.55 * np.exp(-f / dull) * 10 ** (np.interp(np.log2(f), *wood()) / 20)
        dies = float(np.clip(17 * (f / 180) ** -0.52, 0.7, 20))
        # A partial is not worked out past the moment it can no longer be heard.
        m = min(n, int(dies * 1.1 * SR))
        body = np.float32(loud) * (0.58 * np.exp(t[:m] * np.float32(-6.9 / (dies * 0.42))) + 0.42 * np.exp(t[:m] * np.float32(-6.9 / (dies * 1.1))))
        for cents, share in ((-0.35, 1.0), (0.5, 0.8)):
            turn = np.float32(2 * np.pi * f * 2 ** (cents / 1200))
            for side in (0, 1):
                out[:m, side] += share * body * np.sin(turn * t[:m] + np.float32(rng.uniform(0, 1.2)))
    rise = int((0.011 - 0.008 * velocity) * SR)
    out[:rise] *= (0.5 - 0.5 * np.cos(np.linspace(0, np.pi, rise, dtype=np.float32)))[:, None]
    level = float(np.sqrt((out[: int(0.3 * SR)] ** 2).mean()))
    out *= 0.17 * velocity ** 1.1 / level
    m = min(n, int(0.12 * SR))
    hand = np.stack([band(rng.standard_normal(m), 70, 380) * np.exp(-t[:m] / 0.028) + 0.16 * band(rng.standard_normal(m), 900, 3400) * np.exp(-t[:m] / 0.011) for _ in (0, 1)], 1)
    out[:m] += 0.11 * velocity * hand
    r = min(n, int(0.4 * SR))
    out[n - r:] *= np.cos(np.linspace(0, np.pi / 2, r, dtype=np.float32))[:, None]
    # Low notes to the left, high ones to the right, as one sits before it.
    pan = np.clip(0.5 + (note - 62) / 150, 0.34, 0.66)
    return out * np.array([np.cos(pan * np.pi / 2), np.sin(pan * np.pi / 2)], np.float32) * np.float32(1.4)


@lru_cache(maxsize=None)
def pluck(note: int, velocity: float, seconds: float = 1.8) -> np.ndarray:
    """A nylon string, let go at a sixth of its length: its shape goes round and round it, duller at each turn."""
    f, n = hz(note), int(seconds * SR)
    length = int(SR / f - 0.5)
    own = SR / (length + 0.5)
    m, rng = int(n * f / own) + 8, np.random.default_rng(note)
    keeps = 0.5 * 10 ** (-3 / (f * 3.0 * (220 / f) ** 0.4))
    turns = np.zeros(length + 2)
    turns[0], turns[length], turns[length + 1] = 1, -keeps, -keeps
    out = np.zeros((n, 2), np.float32)
    for side in (0, 1):
        shape = np.zeros(m)
        shape[:length] = np.where(np.arange(length) < length / 6, 1, -0.2) + rng.uniform(-0.22, 0.22, length)
        shape = signal.sosfilt(signal.butter(1, 500 + 3200 * velocity, fs=SR, output="sos"), shape)
        out[:, side] = np.interp(np.arange(n) * f / own, np.arange(m), signal.lfilter([1], turns, shape))
    out = signal.sosfilt(signal.butter(1, 60, "highpass", fs=SR, output="sos"), out, axis=0).astype(np.float32)
    out *= 0.16 * velocity / float(np.sqrt((out[: int(0.2 * SR)] ** 2).mean()))
    return out * envelope(n, 0.002, 0.3)[:, None]


@lru_cache(maxsize=None)
def bell(note: int, velocity: float, seconds: float) -> np.ndarray:
    """Glass and air: a few partials that no string has."""
    n = int(seconds * SR)
    t = ramp(n)
    out = np.zeros(n, np.float32)
    for ratio, amp, fall in ((1, 1, 1.0), (2.756, 0.42, 0.55), (5.404, 0.2, 0.3), (8.93, 0.08, 0.18), (0.5, 0.18, 1.2)):
        if hz(note) * ratio < 15000:
            out += amp * np.exp(-t * 4.2 / (seconds * fall)) * np.sin(2 * np.pi * hz(note) * ratio * t).astype(np.float32)
    out[: int(0.002 * SR)] *= np.linspace(0, 1, int(0.002 * SR), dtype=np.float32)
    pan = RNG.uniform(0.25, 0.75)
    return velocity * np.stack([out * np.cos(pan * np.pi / 2), out * np.sin(pan * np.pi / 2)], 1)


@lru_cache(maxsize=None)
def bass(note: int, seconds: float, drive: float = 1.4, bright: float = 420) -> np.ndarray:
    n = int(seconds * SR)
    phase = np.cumsum(np.full(n, hz(note), np.float64)) / SR
    sound = 0.8 * np.sin(2 * np.pi * phase).astype(np.float32) + 0.5 * read(table("saw", note, bright), phase) + 0.25 * read(table("saw", note + 12, bright * 2), phase * 2)
    sound = np.tanh(sound * drive) / np.tanh(drive)
    return np.repeat((sound * envelope(n, 0.008, 0.08))[:, None], 2, 1)


def band(noise: np.ndarray, low: float, high: float, order: int = 2) -> np.ndarray:
    return signal.sosfilt(signal.butter(order, [low, high], "bandpass", fs=SR, output="sos"), noise).astype(np.float32)


@lru_cache(maxsize=None)
def drum(top: float, bottom: float, sweep: float, seconds: float, skin: float, click: float = 0.3) -> np.ndarray:
    """A skin struck: its pitch falls from {top} to {bottom} Hz."""
    n = int(seconds * SR)
    t = ramp(n)
    f = bottom + (top - bottom) * np.exp(-t / sweep)
    body = np.sin(2 * np.pi * np.cumsum(f, dtype=np.float64) / SR).astype(np.float32) * np.exp(-t * 5.5 / seconds)
    noise = RNG.standard_normal(n).astype(np.float32)
    hit = band(noise, 180, 1100) * np.exp(-t / 0.045) * skin + band(noise, 2200, 7000) * np.exp(-t / 0.008) * click
    out = np.tanh(1.5 * (body + hit))
    out[: int(0.0015 * SR)] *= np.linspace(0, 1, int(0.0015 * SR), dtype=np.float32)
    return np.repeat(out[:, None], 2, 1)


@lru_cache(maxsize=None)
def brush(seconds: float = 0.3) -> np.ndarray:
    """A snare drum, stroked."""
    n = int(seconds * SR)
    t = ramp(n)
    out = np.stack([band(RNG.standard_normal(n), 500, 5200) * np.exp(-t / 0.075) for _ in (0, 1)], 1)
    out[:, :] += (0.35 * np.sin(2 * np.pi * 172 * t) * np.exp(-t / 0.04))[:, None]
    out[: int(0.006 * SR)] *= np.linspace(0, 1, int(0.006 * SR), dtype=np.float32)[:, None]
    return out


@lru_cache(maxsize=None)
def rim(pitch: float = 820) -> np.ndarray:
    """A stick on the edge of a drum: a small piece of wood."""
    n = int(0.12 * SR)
    t = ramp(n)
    out = (np.sin(2 * np.pi * pitch * t) + 0.6 * np.sin(2 * np.pi * pitch * 1.62 * t)) * np.exp(-t / 0.011) + 0.3 * band(RNG.standard_normal(n), 1500, 6000) * np.exp(-t / 0.004)
    return np.repeat(out[:, None].astype(np.float32), 2, 1)


@lru_cache(maxsize=None)
def hat(seconds: float = 0.06) -> np.ndarray:
    n = int(max(seconds * 4, 0.05) * SR)
    t = ramp(n)
    out = np.stack([band(RNG.standard_normal(n), 7500, 15500) for _ in range(2)], 1)
    return out * np.exp(-t / seconds)[:, None]


def cymbal(seconds: float = 3.2) -> np.ndarray:
    n = int(seconds * SR)
    t = ramp(n)
    metal = sum(np.sign(np.sin(2 * np.pi * f * t + RNG.uniform(0, 6))) for f in (317, 421, 563, 733, 941, 1213, 1571)).astype(np.float32) / 7
    out = np.zeros((n, 2), np.float32)
    for side in (0, 1):
        air = RNG.standard_normal(n).astype(np.float32)
        out[:, side] = 0.7 * band(air, 4500, 16000) * np.exp(-t * 4.2 / seconds) + 0.35 * band(metal * (1 + 0.3 * air), 3500, 12000) * np.exp(-t * 6 / seconds)
    out[: int(0.002 * SR)] *= np.linspace(0, 1, int(0.002 * SR), dtype=np.float32)[:, None]
    return out


def sweep(seconds: float, centre, width: float, gain) -> np.ndarray:
    """Wind of a moving colour: noise kept round {centre(u)} Hz, {gain(u)} loud, u from 0 to 1."""
    n = int(seconds * SR)
    size, hop = 2048, 512
    window = np.hanning(size)
    freq = np.fft.rfftfreq(size, 1 / SR)
    octaves = np.log2(np.maximum(freq, 20))
    out = np.zeros((n + size, 2), np.float32)
    for start in range(0, n, hop):
        u = start / n
        mask = np.exp(-(((octaves - np.log2(centre(u))) / width) ** 2)) * gain(u)
        for side in (0, 1):
            grain = np.fft.irfft(np.fft.rfft(RNG.standard_normal(size) * window) * mask)
            out[start:start + size, side] += (grain * window).astype(np.float32)
    out = out[:n]
    peak = np.abs(out).max()
    return out / peak if peak > 0 else out


def boom(seconds: float = 3.0, top: float = 95, bottom: float = 31) -> np.ndarray:
    """A door closing on the world."""
    n = int(seconds * SR)
    t = ramp(n)
    f = bottom + (top - bottom) * np.exp(-t / 0.22)
    low = np.sin(2 * np.pi * np.cumsum(f, dtype=np.float64) / SR).astype(np.float32) * np.exp(-t * 4.0 / seconds)
    out = np.zeros((n, 2), np.float32)
    for side in (0, 1):
        noise = RNG.standard_normal(n).astype(np.float32)
        out[:, side] = np.tanh(1.8 * low) + 0.55 * band(noise, 60, 900) * np.exp(-t / 0.16) + 0.18 * band(noise, 1500, 6000) * np.exp(-t / 0.05)
    return out


@lru_cache(maxsize=None)
def hall(seconds: float, dark: float, before: float = 0.02) -> np.ndarray:
    """The echo of a place that is not there: noise dying away, its high part first."""
    n = int(seconds * SR)
    t = ramp(n)
    rng = np.random.default_rng(int(seconds * 1000 + dark))
    out = np.zeros((n, 2), np.float32)
    edges = (120, 350, 900, 2200, 5000, 11000)
    for low, high in zip(edges, edges[1:]):
        fall = seconds / (1 + (np.sqrt(low * high) / dark) ** 1.1)
        for side in (0, 1):
            out[:, side] += band(rng.standard_normal(n), low, high) * np.exp(-6.9 * t / fall)
    out[: int(0.012 * SR)] *= np.linspace(0, 1, int(0.012 * SR), dtype=np.float32)[:, None]
    out = np.concatenate([np.zeros((int(before * SR), 2), np.float32), out])
    return out / np.sqrt((out ** 2).sum(0)).max()


def repeats(sound: np.ndarray, seconds: float, keeps: float, times: int = 6, dark: float = 2000) -> np.ndarray:
    """What a tape says again: later, softer and duller each time, from one side, then from the other."""
    out, part = np.zeros_like(sound), sound
    sos = signal.butter(1, dark, fs=SR, output="sos")
    for i in range(1, times + 1):
        part = signal.sosfilt(sos, part, axis=0).astype(np.float32) * keeps
        late = int(i * seconds * SR)
        if late >= len(sound):
            break
        out[late:] += part[:-late] * np.array((1.25, 0.6) if i % 2 else (0.6, 1.25), np.float32)
    return out


def tape(sound: np.ndarray, wow: float = 0.45, flutter: float = 0.02) -> np.ndarray:
    """Played on an old machine: its pitch breathes by a few hundredths of a half tone."""
    n = len(sound)
    t = np.arange(n) / SR
    late = 2 + wow * (np.sin(2 * np.pi * 0.53 * t) + 0.5 * np.sin(2 * np.pi * 0.29 * t + 1.7)) + flutter * np.sin(2 * np.pi * 5.7 * t)
    at = np.arange(n) - late * SR / 1000
    return np.stack([np.interp(at, np.arange(n), sound[:, side]) for side in (0, 1)], 1).astype(np.float32)


def echo(sound: np.ndarray, place: np.ndarray) -> np.ndarray:
    return np.stack([signal.fftconvolve(sound[:, side], place[:, side])[: len(sound)] for side in (0, 1)], 1).astype(np.float32)
