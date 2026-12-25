"""The trailer's music, written note by note on the same grid as its pictures: 100 beats a minute, so a
beat is 36 frames and a bar 144. The bars are those of the storyboard."""
from __future__ import annotations

import sys
import wave
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np
from scipy import signal

import sound as s
from sound import SR

BEAT = SR * 60 // 100
BAR = 4 * BEAT
BARS = 44


class Mix:
    def __init__(self):
        self.length = BARS * BAR + 3 * SR
        self.buses: dict[str, np.ndarray] = {}

    def add(self, bus: str, bar: float, beat: float, what: np.ndarray, gain: float = 1.0) -> None:
        """At a beat of a bar, both counted from 1."""
        self.put(bus, int(round(((bar - 1) * 4 + beat - 1) * BEAT)), what, gain)

    def put(self, bus: str, at: int, what: np.ndarray, gain: float = 1.0) -> None:
        track = self.buses.setdefault(bus, np.zeros((self.length, 2), np.float32))
        if at < 0:
            what, at = what[-at:], 0
        end = min(self.length, at + len(what))
        if end > at:
            track[at:end] += gain * what[: end - at]


D, A_, B, G, E, FS, C = "D", "A", "B", "G", "E", "F#", "C"
# Each chord: its bass, then the notes held over it.
CHORDS = {
    "Dadd9": (38, (50, 57, 62, 64, 66)), "D/F#": (42, (50, 57, 62, 66, 69)), "Gmaj7": (43, (50, 55, 59, 62, 66)),
    "G": (43, (50, 55, 59, 62, 67)), "A": (45, (52, 57, 61, 64, 69)), "A/C#": (37, (52, 57, 61, 64, 69)),
    "Bm7": (47, (50, 54, 59, 62, 66)), "Bm7l": (35, (50, 54, 59, 62, 66)), "Em7": (40, (52, 55, 59, 62, 67)),
    "Asus4": (45, (52, 57, 62, 64, 69)), "Bm": (35, (47, 54, 59, 62, 66)), "C/B": (35, (48, 55, 60, 64, 67)),
    "Em": (40, (52, 55, 59, 64, 67)), "F#": (42, (54, 58, 61, 66, 70)), "Dmaj7": (38, (50, 57, 61, 64, 66)),
    "E/D": (38, (52, 56, 59, 64, 68)),
}
HARMONY = {1: "Dadd9", 2: "D/F#", 3: "Gmaj7", 4: "A/C#", 5: "Bm7", 6: "Em7",
           7: "Dadd9", 8: "A/C#", 9: "Bm7", 10: "Gmaj7", 11: "Dadd9", 12: "A/C#", 13: "Bm", 14: "Em",
           15: "G", 16: "D/F#", 17: "Em7", 18: "A", 19: "G", 20: "A", 21: "Bm7", 22: "Gmaj7",
           23: "Bm", 24: "C/B", 25: "Bm", 26: "C/B", 27: "Dmaj7", 28: "E/D", 29: "Dmaj7", 30: "E/D",
           31: "G", 32: "D/F#", 33: "Em7", 34: "A", 35: "Dadd9", 36: "A/C#", 37: "Bm7", 38: "G",
           39: "Dadd9", 40: "A/C#", 41: "G", 42: "Dadd9"}

# The tune, in (beat, length, note), one line a bar.
THEME = [
    [(1, .5, 69), (1.5, .5, 74), (2, 1, 78), (3, .5, 76), (3.5, .5, 78), (4, 1, 81)],
    [(1, 2.5, 76), (3.5, .5, 73), (4, .5, 74), (4.5, .5, 76)],
    [(1, 1, 78), (2, .5, 74), (2.5, .5, 78), (3, 1, 83), (4, .5, 81), (4.5, .5, 78)],
    [(1, 1.5, 81), (2.5, .5, 79), (3, 1, 78), (4, 1, 76)],
]
ANSWER = [
    [(1, .5, 69), (1.5, .5, 74), (2, 1, 78), (3, .5, 76), (3.5, .5, 78), (4, 1, 86)],
    [(1, 1.5, 85), (2.5, .5, 81), (3, 1, 76), (4, 1, 81)],
    [(1, 1.5, 83), (2.5, .5, 81), (3, 1, 78), (4, 1, 74)],
    [(1, 1, 76), (2, 1, 78), (3, 2, 74)],
]


def pads(mix: Mix, first: int, last: int, gain: float, opening=(0.2, 0.5), choir: float = 0.0, voices: int = 7) -> None:
    for bar in range(first, last + 1):
        _, notes = CHORDS[HARMONY[bar]]
        u = (bar - first) / max(1, last - first)
        n = int(1.12 * BAR)
        swell = np.full(n, opening[0] + (opening[1] - opening[0]) * u, np.float32)
        for note in notes:
            mix.add("pad", bar, 1, s.ensemble("strings", note, 1.12 * BAR / SR, voices, 11, (500, 3800), swell, 6, 0.3, 0.45), gain * 0.2)
            if choir:
                mix.add("choir", bar, 1, s.ensemble("choir", note + 12, 1.12 * BAR / SR, 5, 16, (2500, 6000), None, 12, 0.5, 0.5), choir * 0.13)


def basses(mix: Mix, first: int, last: int, gain: float, pattern) -> None:
    for bar in range(first, last + 1):
        root, _ = CHORDS[HARMONY[bar]]
        for beat, length, up in pattern:
            mix.add("bass", bar, beat, s.bass(root + up, length * BEAT / SR), gain)


def pulse(mix: Mix, first: int, last: int, gain: float, step: float = 0.5, rise: bool = False, octave: int = 12) -> None:
    """Short strings, the engine under the flights."""
    order = (0, 2, 1, 3, 2, 4, 3, 2)
    count = int(4 / step)
    for bar in range(first, last + 1):
        _, notes = CHORDS[HARMONY[bar]]
        for i in range(count):
            u = ((bar - first) * count + i) / ((last - first + 1) * count)
            loud = gain * ((0.35 + 0.75 * u) if rise else 1) * (1.0 if i % int(1 / step) == 0 else 0.62)
            n = int(step * BEAT * 1.5)
            swell = np.exp(-s.ramp(n) / 0.07) * (0.55 + 0.45 * (u if rise else 0.5))
            note = notes[order[i % 8] % len(notes)] + octave
            sound = s.ensemble("strings", note, n / SR, 4, 8, (600, 7000), swell.astype(np.float32), 0, 0.006, 0.12) * np.exp(-s.ramp(n) / 0.16)[:, None]
            mix.add("pulse", bar, 1 + i * step, sound, loud)


def tune(mix: Mix, first: int, lines, gain: float, voice: str = "both", octave: int = 0) -> None:
    for k, line in enumerate(lines):
        for beat, length, note in line:
            seconds = length * BEAT / SR
            if voice in ("both", "strings"):
                n = int((seconds + 0.22) * SR)
                swell = np.clip(s.ramp(n) / 0.25, 0, 1) * 0.75
                mix.add("lead", first + k, beat, s.ensemble("strings", note + octave, seconds + 0.22, 8, 12, (900, 7000), swell.astype(np.float32), 9, 0.05, 0.22), gain)
                mix.add("lead", first + k, beat, s.ensemble("strings", note + octave - 12, seconds + 0.22, 6, 12, (900, 5000), swell.astype(np.float32), 8, 0.05, 0.22), gain * 0.7)
            if voice in ("both", "piano"):
                mix.add("keys", first + k, beat, s.piano(note + octave, 0.75, seconds + 1.6, 0.6), gain * 1.0)


def beat(mix: Mix, first: int, last: int, gain: float, kind: str = "full") -> None:
    kick, big, mid = s.drum(150, 47, 0.035, 0.45, 0.35, 0.5), s.drum(120, 50, 0.06, 1.3, 1.0, 0.35), s.drum(190, 88, 0.04, 0.6, 0.9, 0.4)
    for bar in range(first, last + 1):
        if kind in ("full", "half"):
            for b in ((1, 2.5, 3) if kind == "full" else (1, 3.5)):
                mix.add("kick", bar, b, kick, 0.95 * gain)
            for b in ((2, 4) if kind == "full" else (3,)):
                mix.add("drums", bar, b, s.snare(), 0.4 * gain)
            for i in range(8 if kind == "full" else 4):
                b = 1 + i * (0.5 if kind == "full" else 1)
                mix.add("drums", bar, b, s.hat(0.035 if i % 2 == 0 else 0.055), (0.16 if i % 2 == 0 else 0.24) * gain)
            mix.add("drums", bar, 1, big, 0.55 * gain)
            if bar == last or (bar - first) % 4 == 3:
                for i, b in enumerate((3.5, 3.75, 4, 4.25, 4.5, 4.75)):
                    mix.add("drums", bar, b, mid, gain * (0.25 + 0.07 * i))
        elif kind == "war":
            for b, loud in ((1, 1.0), (1.75, 0.55), (2.5, 0.8), (3, 0.6), (3.5, 0.9), (4.25, 0.5), (4.5, 0.65)):
                mix.add("drums", bar, b, big, 0.72 * loud * gain)
                mix.add("kick", bar, b, kick, 0.5 * loud * gain)
            for i in range(16):
                mix.add("drums", bar, 1 + i / 4, mid, gain * (0.17 if i % 4 else 0.3))
                mix.add("drums", bar, 1 + i / 4, s.hat(0.028), gain * (0.12 if i % 4 else 0.26))
            for b in (2, 4):
                mix.add("drums", bar, b, s.snare(), 0.34 * gain)
                mix.add("keys", bar, b, s.bell(83, 0.3, 0.7), 0.45 * gain)


def horns(mix: Mix, bar: float, beat_: float, note: int, beats: float, gain: float) -> None:
    n = int(beats * BEAT * 1.1)
    u = s.ramp(n) / (n / SR)
    swell = np.clip(np.minimum(u / 0.12, 1.15 - 0.6 * u), 0, 1).astype(np.float32)
    for k, loud in ((0, 1.0), (12, 0.6), (7, 0.35), (-12, 0.6)):
        sound = s.ensemble("saw", note + k, n / SR, 5, 10, (220, 2600), swell, 3, 0.03, 0.4, 0.7)
        mix.add("brass", bar, beat_, np.tanh(1.7 * sound), gain * loud)


def empty(mix: Mix) -> None:
    # 1-6: a piano alone over the empty land; each picture adds one thing, then takes everything away.
    arpeggio = {1: (38, 45, 50, 52, 54, 52, 50, 45), 2: (42, 50, 57, 62, 64, 62, 57, 50), 3: (43, 50, 55, 59, 62, 59, 57, 50), 4: (37, 52, 57, 61, 64, 61, 57, 52)}
    for bar, notes in arpeggio.items():
        for i, note in enumerate(notes):
            mix.add("keys", bar, 1 + i * 0.5, s.piano(note, 0.42 + 0.12 * (i == 0) + 0.03 * bar, 3.4), 0.62)
    for bar, line in ((1, [(1, 78), (4, 76)]), (2, [(1, 74), (3, 73), (4, 74)]), (3, [(1, 78), (3, 81), (4, 83)]), (4, [(1, 81), (3, 76), (4, 73)])):
        for b, note in line:
            mix.add("keys", bar, b, s.piano(note, 0.55, 4.0), 0.72)
    for b, note, loud in ((1, 47, .5), (1, 74, .5), (2, 54, .35), (3, 62, .38), (3, 73, .42), (4, 59, .3)):
        mix.add("keys", 5, b, s.piano(note, loud, 4.5), 0.75)
    for b, note, loud in ((1, 40, .42), (1, 71, .4), (2.5, 55, .28), (3, 67, .3)):
        mix.add("keys", 6, b, s.piano(note, loud, 4.5), 0.7)
    pads(mix, 3, 4, 0.34, (0.08, 0.3), voices=5)
    pads(mix, 5, 5, 0.16, (0.02, 0.02), voices=5)
    for i, note in enumerate((86, 90, 93, 98, 102, 105, 110)):
        mix.add("keys", 3, 1 + i * 0.25, s.bell(note, 0.16, 2.6), 0.8)


def life(mix: Mix) -> None:
    # 7-10: life. The whole band, and the tune.
    pads(mix, 7, 10, 0.8, (0.45, 0.6), choir=0.5)
    basses(mix, 7, 10, 0.5, ((1, 1.4, 0), (2.5, .9, 0), (3.5, .5, 12), (4, .9, 7)))
    beat(mix, 7, 10, 1.0)
    pulse(mix, 7, 10, 0.16)
    tune(mix, 7, THEME, 0.24)


def seen(mix: Mix) -> None:
    # 11-14: the village, then the pillagers: the same drive, the light gone out of it.
    pads(mix, 11, 12, 0.55, (0.35, 0.4))
    basses(mix, 11, 12, 0.46, ((1, .9, 0), (2.5, .5, 0), (3, .9, 0), (4.5, .5, 12)))
    beat(mix, 11, 12, 0.85)
    pulse(mix, 11, 12, 0.2)
    for bar, line in ((11, [(1, 74), (1.5, 78), (2, 81), (3, 78), (4, 76)]), (12, [(1, 76), (1.5, 73), (2, 69), (3, 73), (4, 76)])):
        for b, note in line:
            mix.add("keys", bar, b, s.piano(note, 0.72, 2.4, 0.5), 0.6)
            mix.add("keys", bar, b, s.bell(note + 12, 0.12, 1.6), 0.8)
    pads(mix, 13, 14, 0.6, (0.25, 0.5))
    basses(mix, 13, 14, 0.5, tuple((1 + i * .5, .42, 0) for i in range(8)))
    beat(mix, 13, 14, 0.6, "war")
    pulse(mix, 13, 14, 0.2, 0.25, octave=0)
    horns(mix, 13, 1, 47, 3.5, 0.13)
    horns(mix, 14, 1, 52, 2, 0.12)
    horns(mix, 14, 3, 54, 2, 0.14)


def horse(mix: Mix) -> None:
    # 15-18: looking for a horse: held breath, then the gallop.
    for bar in (15, 16):
        _, notes = CHORDS[HARMONY[bar]]
        for i in range(8):
            mix.add("keys", bar, 1 + i * .5, s.piano(notes[(0, 2, 3, 4, 3, 2, 3, 1)[i]] + 12, 0.45, 2.2, 0.7), 0.5)
        mix.add("bass", bar, 1, s.bass(CHORDS[HARMONY[bar]][0], 3.8 * BEAT / SR, 1.0, 260), 0.34)
        for i in range(4):
            mix.add("drums", bar, 1 + i, s.hat(0.03), 0.15)
    pads(mix, 15, 16, 0.4, (0.12, 0.35))
    pads(mix, 17, 18, 0.75, (0.45, 0.65))
    basses(mix, 17, 18, 0.5, ((1, .45, 0), (1.5, .45, 0), (2, .45, 12), (2.5, .45, 0), (3, .45, 0), (3.5, .45, 0), (4, .45, 12), (4.5, .45, 7)))
    beat(mix, 17, 18, 0.95)
    pulse(mix, 17, 18, 0.2, 0.25)
    tune(mix, 17, [[(1, 1, 79), (2, .5, 78), (2.5, .5, 76), (3, 1.5, 83), (4.5, .5, 81)], [(1, 1.5, 81), (2.5, .5, 76), (3, 1, 85), (4, 1, 88)]], 0.24)


def far(mix: Mix) -> None:
    # 19-22: how far? One mob, one shot, and everything climbing.
    for bar in range(19, 23):
        root, notes = CHORDS[HARMONY[bar]]
        for i in range(16):
            u = ((bar - 19) * 16 + i) / 64
            note = notes[(0, 1, 2, 3, 4, 3, 2, 1)[i % 8]] + 12 + (12 if bar >= 21 else 0)
            mix.add("keys", bar, 1 + i / 4, s.piano(note, 0.32 + 0.4 * u, 1.2, 0.5), 0.42)
        mix.add("bass", bar, 1, s.bass(38, 4 * BEAT / SR, 1.2, 240 + 160 * (bar - 19)), 0.24 + 0.07 * (bar - 19))
        for i in range(4):
            mix.add("kick", bar, 1 + i, s.drum(120, 46, 0.04, 0.4, 0.2, 0.15), 0.32 + 0.12 * (bar - 19))
    pads(mix, 19, 22, 0.62, (0.05, 0.85), choir=0.35)
    pulse(mix, 20, 22, 0.24, 0.25, rise=True)
    for i in range(16):
        mix.add("drums", 21 + i // 8, 1 + (i % 8) * .5, s.snare(0.2), 0.06 + 0.02 * i)
    for i in range(14):
        mix.add("drums", 22, 1 + i / 4, s.drum(190, 90, 0.04, 0.4, 0.9, 0.4), 0.08 + 0.028 * i)


def nether(mix: Mix) -> None:
    # 23-26: the Nether.
    pads(mix, 23, 26, 0.5, (0.3, 0.5))
    beat(mix, 23, 26, 1.0, "war")
    basses(mix, 23, 26, 0.55, ((1, .45, 0), (1.75, .2, 0), (2, .45, 0), (2.5, .45, 0), (3, .45, 12), (3.5, .45, 0), (4, .45, 0), (4.5, .45, 1)))
    pulse(mix, 23, 26, 0.17, 0.25, octave=0)
    for bar, line in ((23, [(1, 47, 2), (3, 50, 1), (4, 49, 1)]), (24, [(1, 48, 3), (4, 47, 1)]), (25, [(1, 47, 2), (3, 54, 1), (4, 52, 1)]), (26, [(1, 52, 2), (3, 48, 2)])):
        for b, note, length in line:
            horns(mix, bar, b, note, length, 0.19)
    for bar in (23, 25):
        mix.add("fx", bar, 1, s.boom(2.8), 0.5)


def end(mix: Mix) -> None:
    # 27-30: the End: no ground, no beat to walk on.
    pads(mix, 27, 30, 0.42, (0.1, 0.35), choir=1.15)
    for bar in range(27, 31):
        root, notes = CHORDS[HARMONY[bar]]
        mix.add("bass", bar, 1, s.bass(root, 4.1 * BEAT / SR, 0.9, 200), 0.4)
        for i, (b, k) in enumerate(((1, 4), (1.75, 2), (2.5, 3), (3.25, 1), (4, 4), (4.5, 3))):
            mix.add("keys", bar, b, s.bell(notes[k] + 24, 0.3, 3.4), 0.42)
        mix.add("fx", bar, 1, s.sweep(BAR / SR, lambda u: 5200 + 2600 * np.sin(2 * np.pi * u), 0.7, lambda u: 0.4 + 0.6 * np.sin(np.pi * u)), 0.16)
        mix.add("kick", bar, 1, s.drum(110, 42, 0.05, 0.9, 0.25, 0.1), 0.6)
        mix.add("kick", bar, 3.5, s.drum(110, 42, 0.05, 0.7, 0.2, 0.1), 0.34)
    for bar, line in ((27, [(1, 78, 3), (4, 76, 1)]), (28, [(1, 80, 4)]), (29, [(1, 81, 2), (3, 78, 2)]), (30, [(1, 76, 2), (3, 80, 2)])):
        for b, note, length in line:
            n = length * BEAT / SR
            mix.add("choir", bar, b, s.ensemble("choir", note, n + 0.5, 7, 14, (3000, 7000), None, 14, 0.25, 0.5), 0.36)


def others(mix: Mix) -> None:
    # 31-34: the others: warm, close, a tune one hums.
    pads(mix, 31, 34, 0.55, (0.25, 0.5))
    basses(mix, 31, 34, 0.45, ((1, 1.4, 0), (2.5, .9, 0), (3.5, .5, 7), (4, .9, 12)))
    beat(mix, 31, 32, 0.8)
    beat(mix, 33, 34, 0.62, "half")
    for bar in range(31, 35):
        _, notes = CHORDS[HARMONY[bar]]
        for i in range(8):
            mix.add("keys", bar, 1 + i * .5, s.piano(notes[(0, 2, 3, 4, 2, 3, 4, 3)[i]] + 12, 0.5, 1.8, 0.7), 0.42)
    tune(mix, 31, [[(1, 1.5, 71), (2.5, .5, 74), (3, 1, 79), (4, 1, 78)], [(1, 2, 78), (3, .5, 74), (3.5, .5, 76), (4, 1, 78)],
                   [(1, 1.5, 79), (2.5, .5, 78), (3, 1, 76), (4, 1, 71)], [(1, 1.5, 73), (2.5, .5, 76), (3, 2, 81)]], 0.32, "piano")


def home(mix: Mix) -> None:
    # 35-42: the tune again, all of it, then home.
    pads(mix, 35, 41, 0.85, (0.5, 0.75), choir=0.75)
    basses(mix, 35, 41, 0.52, ((1, 1.4, 0), (2.5, .9, 0), (3.5, .5, 12), (4, .9, 7)))
    beat(mix, 35, 41, 1.05)
    pulse(mix, 35, 41, 0.2, 0.25)
    tune(mix, 35, THEME, 0.27)
    tune(mix, 39, ANSWER[:3], 0.29)
    pads(mix, 42, 42, 0.8, (0.6, 0.2), choir=0.8)
    mix.add("bass", 42, 1, s.bass(38, 5.5 * BEAT / SR, 1.1, 260), 0.45)
    for b, note, loud in ((1, 50, .6), (1, 57, .5), (1, 74, .7), (2, 78, .55), (3, 81, .5), (4, 86, .45)):
        mix.add("keys", 42, b, s.piano(note, loud, 6), 0.85)
    for b, note, loud in ((1.5, 74, .34), (2, 78, .3), (3, 86, .28)):
        mix.add("keys", 43, b, s.piano(note, loud, 5), 0.75)


def joints(mix: Mix) -> None:
    cymbal = s.cymbal(3.4)
    for bar, loud in ((7, .75), (11, .4), (17, .5), (23, .6), (31, .35), (35, .75), (39, .7), (42, .6)):
        mix.add("drums", bar, 1, cymbal, loud * 0.5)
    for bar, loud in ((7, 1.0), (35, .7), (42, .6)):
        mix.add("fx", bar, 1, s.boom(3.4), 0.62 * loud)
    # What announces a bar: air drawn in, ending on its first beat.
    for bar, bars, loud in ((7, 1.0, .5), (11, .5, .2), (17, .5, .26), (23, 2.0, .45), (31, .5, .18), (35, 1.0, .34), (39, .5, .22)):
        air = s.sweep(bars * BAR / SR, lambda u: 260 * 34 ** u, 1.0, lambda u: u ** 2.6)
        mix.put("fx", (bar - 1) * BAR - len(air), air, loud)
    rising = int(1.75 * BAR)
    f = 146.8 * 2 ** (2 * (s.ramp(rising) / (rising / SR)) ** 1.6)
    tone = s.read(s.table("saw", 62, 2600), np.cumsum(f, dtype=np.float64) / SR) * (s.ramp(rising) / (rising / SR)) ** 2.2
    mix.put("fx", 22 * BAR - rising, np.repeat(tone[:, None], 2, 1), 0.13)


PARTS = (empty, life, seen, horse, far, nether, end, others, home, joints)


def play(part) -> dict[str, tuple[int, np.ndarray]]:
    """One part alone; of each bus, only what is not silence."""
    s.RNG = np.random.default_rng(PARTS.index(part) + 1)
    mix = Mix()
    part(mix)
    out = {}
    for name, track in mix.buses.items():
        heard = np.nonzero(np.abs(track).max(1) > 1e-6)[0]
        if len(heard):
            out[name] = (int(heard[0]), track[heard[0]:heard[-1] + 1])
    return out


def compose() -> Mix:
    mix = Mix()
    with ProcessPoolExecutor(4) as pool:
        for buses in pool.map(play, PARTS):
            for name, (at, track) in buses.items():
                mix.put(name, at, track)
    return mix


# How loud each chapter is, in decibels at the start of a bar: what is held back makes the rest arrive.
LEVELS = {1: -11, 4: -9, 5: -13, 6.9: -14, 7: 0, 10: 0, 11: -2.5, 13: -2, 14.9: -1.5, 15: -8, 16.9: -7, 17: -1, 18.9: -1, 19: -8, 21: -5,
          22.9: 0, 23: 0.5, 26.9: 0, 27: -4.5, 30.9: -4, 31: -3.5, 34.9: -3, 35: 0, 39: 0.8, 42: 0, 43: -7, 45: -9}


def levels(length: int) -> np.ndarray:
    at = np.array([(bar - 1) * BAR for bar in LEVELS])
    return 10 ** (np.interp(np.arange(length), at, np.array(list(LEVELS.values()), float)) / 20)


def shelf(sound: np.ndarray, corner: float, decibels: float) -> np.ndarray:
    """All that is above {corner} Hz, louder."""
    high = signal.sosfilt(signal.butter(1, corner, "highpass", fs=SR, output="sos"), sound, axis=0)
    return sound + (10 ** (decibels / 20) - 1) * high.astype(np.float32)


def mixdown(mix: Mix) -> np.ndarray:
    kick = np.zeros(mix.length, np.float32)
    if "kick" in mix.buses:
        level = np.abs(mix.buses["kick"][:, 0])
        kick = signal.sosfiltfilt(signal.butter(1, 7, fs=SR, output="sos"), np.minimum(1, level * 1.6)).astype(np.float32)
    duck = np.clip(1 - 0.75 * kick, 0.35, 1)[:, None]
    near, far = s.hall(1.5, 3200.0, 0.012), s.hall(4.2, 1700.0, 0.03)
    # Each bus: its level, how much of it goes to the near and the far echo, whether the kick pushes it down, its low cut.
    plan = {"keys": (0.95, .16, .30, 0, 45), "pad": (0.8, .1, .34, 1, 130), "choir": (0.7, .05, .6, .6, 240), "bass": (0.42, 0, 0, 1, 30),
            "pulse": (1.7, .22, .18, .5, 200), "lead": (1.15, .16, .34, .3, 210), "brass": (1.25, .15, .38, .4, 70),
            "drums": (0.85, .18, .12, 0, 40), "kick": (0.9, .03, 0, 0, 28), "fx": (0.8, .05, .3, 0, 25)}
    total, to_near, to_far = (np.zeros((mix.length, 2), np.float32) for _ in range(3))
    for name, track in mix.buses.items():
        level, a, b, pushed, cut = plan[name]
        track = signal.sosfilt(signal.butter(2, cut, "highpass", fs=SR, output="sos"), track, axis=0).astype(np.float32) * level
        # What sings and what rings is given back the air these sounds were made without.
        track = shelf(track, 2400, {"keys": 5, "pad": 7, "choir": 8, "pulse": 5, "lead": 6, "brass": 8, "drums": 4}.get(name, 0))
        track = track * (1 - pushed * (1 - duck))
        total += track
        to_near += a * track
        to_far += b * track
    total += 1.0 * s.echo(to_near, near) + 0.9 * s.echo(to_far, far)
    return total * levels(mix.length)[:, None].astype(np.float32)


def master(total: np.ndarray, peak: float = 0.89) -> np.ndarray:
    """Glued by a slow hand on the loudest moments, and no sample past {peak}."""
    level = np.sqrt(signal.sosfiltfilt(signal.butter(1, 3.0, fs=SR, output="sos"), (total ** 2).mean(1)).clip(1e-9))
    aim = 0.2
    gain = np.where(level > aim, (level / aim) ** (-0.45), 1.0)
    gain = signal.sosfiltfilt(signal.butter(1, 6, fs=SR, output="sos"), gain)
    total = total * gain[:, None]
    total = np.tanh(1.05 * total)
    return (total * peak / np.abs(total).max()).astype(np.float32)


def save(path: Path, sound: np.ndarray) -> None:
    with wave.open(str(path), "wb") as out:
        out.setnchannels(2)
        out.setsampwidth(3)
        out.setframerate(SR)
        whole = np.clip(sound * 8388607, -8388608, 8388607).astype("<i4")
        out.writeframes(whole.reshape(-1, 1).view(np.uint8).reshape(-1, 4)[:, :3].tobytes())


if __name__ == "__main__":
    folder = Path(sys.argv[1])
    folder.mkdir(parents=True, exist_ok=True)
    music = compose()
    mixed = mixdown(music)
    np.save(folder / "music.npy", mixed)
    save(folder / "music.wav", master(mixed))
    print("music", round(len(mixed) / SR, 2), "s; peak before the master", round(float(np.abs(mixed).max()), 2))
    for name, track in music.buses.items():
        print(f"  {name:6} rms {np.sqrt((track ** 2).mean()):.3f} peak {np.abs(track).max():.2f}")
