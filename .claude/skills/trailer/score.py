"""The trailer's music, written note by note on the same grid as its pictures: 100 beats a minute, so a
beat is 36 frames and a bar 144. The bars are those of the storyboard. A piano with its felt down, warm
pads, glass, and room to breathe: calm as the game's own music is, and none of its tunes. Every sound comes
from sound.py, so nobody else has a right to any of it."""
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
BARS = 54


class Mix:
    """Its buses, from one bar to another, with room for what rings after the last."""

    def __init__(self, first: int = 1, last: int = BARS):
        self.start, self.length = (first - 1) * BAR, (last - first + 1) * BAR + 8 * SR
        self.buses: dict[str, np.ndarray] = {}

    def add(self, bus: str, bar: float, beat: float, what: np.ndarray, gain: float = 1.0) -> None:
        """At a beat of a bar, both counted from 1."""
        self.put(bus, int(round(((bar - 1) * 4 + beat - 1) * BEAT)), what, gain)

    def put(self, bus: str, at: int, what: np.ndarray, gain: float = 1.0) -> None:
        track = self.buses.setdefault(bus, np.zeros((self.length, 2), np.float32))
        at -= self.start
        if at < 0:
            what, at = what[-at:], 0
        end = min(self.length, at + len(what))
        if end > at:
            track[at:end] += gain * what[: end - at]


# Each chord: its bass, then the notes held over it, from low to high.
CHORDS = {
    "F": (41, (57, 60, 65, 67)), "F/A": (45, (57, 60, 65, 69)), "C/E": (40, (55, 60, 64, 67)), "Dm7": (38, (57, 60, 65, 69)),
    "Bbmaj7": (34, (57, 62, 65, 69)), "Gm7": (43, (58, 62, 65, 69)), "Am7": (45, (55, 60, 64, 67)), "C7sus": (36, (58, 62, 65, 67)),
    "C": (36, (55, 60, 64, 67)), "Bbm6": (34, (58, 61, 65, 67)), "Dm": (38, (57, 62, 65, 69)), "Eb/D": (38, (58, 63, 67, 70)),
    "Bb#11": (34, (57, 62, 64, 69)), "C/Bb": (34, (55, 60, 64, 67)),
}
# By bar, or by half bar.
HARMONY = {
    1: "F", 2: "C/E", 3: "Dm7", 4: "Bbmaj7", 5: "Gm7", 6: "C7sus",
    7: "F", 8: "C/E", 9: "Dm7", 10: "Bbmaj7", 11: "C7sus",
    12: "Dm7", 13: "Bbmaj7", 14: "F/A", 15: "Dm", 16: "Bbm6",
    17: "F/A", 18: "Bbmaj7", 19: "F", 20: "C",
    21: "Dm7", 22: "Bbmaj7", 23: "C7sus", 24: "F", 25: "Bbmaj7",
    26: "Dm", 27: "Eb/D", 28: "Dm", 29: "Eb/D",
    30: "Bb#11", 31: "C/Bb", 32: "Am7", 33: "Bb#11", 34: "C7sus",
    35: "F", 36: "C/E", 37: "Dm7", 38: "Bbmaj7", 39: "C7sus", 40: "Bbmaj7", 41: "F/A",
    42: "Gm7", 43: "Am7", 44: "Bbmaj7", 45: "C7sus C", 46: "Dm7", 47: "Bbmaj7 C7sus",
    48: "F", 49: "C/E", 50: "Dm7", 51: "Bbmaj7", 52: "Gm7 C7sus", 53: "F", 54: "F",
}

# The tune, in (beat, length, note), one line a bar.
THEME = [
    [(1, 1, 69), (2, 1, 72), (3, 1.5, 79), (4.5, .5, 77)],
    [(1, 2, 76), (3, 1, 72), (4, 1, 74)],
    [(1, 1.5, 77), (2.5, .5, 76), (3, 1, 72), (4, 1, 69)],
    [(1, 2.5, 74), (3.5, .5, 72), (4, 1, 69)],
]
ANSWER = [
    [(1, 1, 69), (2, 1, 72), (3, 1.5, 81), (4.5, .5, 79)],
    [(1, 1.5, 77), (2.5, .5, 74), (3, 1, 77), (4, 1, 79)],
    [(1, 1, 77), (2, .5, 79), (2.5, .5, 77), (3, 1, 72), (4, 1, 69)],
]
# How hard each eighth note of a rolled chord is struck: nobody plays them alike.
HAND = (.40, .27, .31, .25, .35, .28, .32, .26)


def chords(bar: int) -> list[tuple[float, float, int, tuple[int, ...]]]:
    """The chords of a bar: the beat each starts on, how many it lasts, its bass and its notes."""
    names = HARMONY[bar].split()
    lasts = 4 / len(names)
    return [(1 + i * lasts, lasts, *CHORDS[name]) for i, name in enumerate(names)]


def struck(mix: Mix, bar: float, beat: float, note: int, velocity: float, gain: float = 1.0, seconds: float = 6.0, bus: str = "keys") -> None:
    """A key of the piano. Off the beat it comes a few thousandths of a second early or late, as a hand does."""
    late = 0 if float(beat).is_integer() else int(s.RNG.normal(0, 0.0055) * SR)
    mix.put(bus, int(round(((bar - 1) * 4 + beat - 1) * BEAT)) + late, s.felt(note, round(velocity / 0.04) * 0.04, seconds), gain)


def written(mix: Mix, bar: int, notes, gain: float = 1.0, seconds: float = 6.0, bus: str = "keys") -> None:
    for beat, note, velocity in notes:
        struck(mix, bar, beat, note, velocity, gain, seconds, bus)


def rolled(mix: Mix, first: int, last: int, gain: float, order=(-1, 0, 1, 2, 3, 2, 1, 2), octave: int = 0, soft: float = 1.0) -> None:
    """The chords, one note after the other, two a beat; -1 is the bass."""
    for bar in range(first, last + 1):
        for start, lasts, root, notes in chords(bar):
            for i in range(int(lasts * 2)):
                k = order[i % len(order)]
                note = root if k == -1 else notes[k] + octave
                struck(mix, bar, start + i / 2, note, soft * HAND[int(start * 2 - 2 + i) % 8], gain, 3.6)


def pads(mix: Mix, first: int, last: int, gain: float, opening=(0.25, 0.4), air: float = 0.0, seconds: float = 0.9) -> None:
    """What holds it all: slow strings and an old synthesizer, each chord dying under the next one."""
    for bar in range(first, last + 1):
        for start, lasts, _, notes in chords(bar):
            u = (bar - first + (start - 1) / 4) / max(1, last - first + 1)
            length = lasts * BEAT / SR + 1.1
            n = int(length * SR)
            swell = (opening[0] + (opening[1] - opening[0]) * u + 0.12 * np.sin(np.pi * s.ramp(n) / length)).astype(np.float32)
            for k, note in enumerate(notes):
                mix.add("pad", bar, start, s.ensemble("saw", note, length, 5, 9, (260, 1700), swell, 4, seconds, 1.1), gain * 0.12)
                mix.add("pad", bar, start, s.ensemble("strings", note, length, 5, 10, (420, 2600), swell, 5, seconds, 1.1), gain * 0.08)
                if air and k < 3:
                    # Over the tune, never where it is sung.
                    mix.add("air", bar, start, s.ensemble("choir", note + 24, length, 5, 15, (2200, 6000), None, 11, 1.1, 1.1), air * 0.07)


def basses(mix: Mix, first: int, last: int, gain: float, pattern=((1, 2.4, 0), (3.5, 1.4, 0))) -> None:
    for bar in range(first, last + 1):
        parts = chords(bar)
        for beat, length, up in pattern:
            root = [root for start, _, root, _ in parts if start <= beat][-1]
            mix.add("bass", bar, beat, s.bass(root + up, length * BEAT / SR, 1.0, 260), gain)


def tune(mix: Mix, first: int, lines, velocity: float, strings: float = 0.0, doubled: float = 0.0, loud: float = 1.0) -> None:
    """The tune, on the piano, and behind it whoever else sings it."""
    for k, line in enumerate(lines):
        for beat, length, note in line:
            seconds = length * BEAT / SR
            struck(mix, first + k, beat, note, velocity, loud, 5.0)
            if doubled:
                struck(mix, first + k, beat, note + 12, doubled, loud, 4.0)
            if strings:
                n = int((seconds + 0.5) * SR)
                swell = (np.clip(s.ramp(n) / 0.5, 0, 1) * 0.55).astype(np.float32)
                for up, share in ((0, 1.0), (-12, 0.6)):
                    mix.add("lead", first + k, beat, s.ensemble("strings", note + up, seconds + 0.5, 7, 11, (700, 4200), swell, 7, 0.09, 0.45), strings * share)


def glass(mix: Mix, bar: float, notes, gain: float = 1.0, seconds: float = 3.0, bus: str = "glass") -> None:
    for beat, note, loud in notes:
        mix.add(bus, bar, beat, s.bell(note, loud, seconds), gain)


def plucked(mix: Mix, bar: int, notes, gain: float = 1.0) -> None:
    for beat, note, velocity in notes:
        mix.add("pluck", bar, beat, s.pluck(note, round(velocity / 0.05) * 0.05), gain)


def band(mix: Mix, first: int, last: int, gain: float, kicks=(1, 3), brushes=(), shaken: int = 2, rims=()) -> None:
    """A few people keeping time, softly: a heart, a shaker, a brush."""
    heart = s.drum(96, 47, 0.045, 0.42, 0.12, 0.04)
    for bar in range(first, last + 1):
        for beat in kicks:
            mix.add("kick", bar, beat, heart, gain * (0.62 if beat == 1 else 0.5))
        for beat in brushes:
            mix.add("drums", bar, beat, s.brush(), 0.17 * gain)
        for beat, pitch in rims:
            mix.add("drums", bar, beat, s.rim(pitch), 0.10 * gain)
        for i in range(4 * shaken):
            weak = i % shaken != 0
            mix.add("drums", bar, 1 + i / shaken, s.hat(0.024 if weak else 0.034), (0.055 if weak else 0.085) * gain * (1 + 0.15 * np.sin(i * 1.9)))


def drawn_back(mix: Mix, bar: float, notes, beats: float, gain: float) -> None:
    """A chord heard backwards: it comes out of nowhere and ends where the bar starts."""
    n = int(beats * BEAT)
    chord = np.zeros((n + SR, 2), np.float32)
    for note in notes:
        sound = s.felt(note, 0.52, 5.0)[: len(chord)]
        chord[: len(sound)] += sound
    chord = chord + 1.4 * s.echo(chord, s.hall(3.2, 2200.0, 0.0))
    out = chord[:n][::-1].copy() * (np.linspace(0, 1, n, dtype=np.float32)[:, None] ** 1.5)
    out[-int(0.012 * SR):] *= np.linspace(1, 0, int(0.012 * SR), dtype=np.float32)[:, None]
    mix.put("fx", int((bar - 1) * BAR) - n, out, gain)


def alone(mix: Mix) -> None:
    """1-6: one player, a short horizon. A piano by itself; the far land adds a little air, and nothing lives there."""
    for bar, notes in {
        1: [(1, 41, .44), (1.5, 48, .28), (2, 57, .32), (3, 60, .28), (3.5, 67, .44), (4.5, 69, .32)],
        2: [(1, 40, .4), (1.5, 48, .28), (2, 55, .32), (3, 64, .4), (4, 60, .28), (4.5, 62, .32)],
        3: [(1, 38, .4), (1.5, 45, .28), (2, 53, .32), (2.5, 60, .28), (3, 65, .44), (3.5, 64, .36), (4, 60, .32)],
        4: [(1, 34, .48), (1.5, 41, .32), (2, 50, .32), (2.5, 57, .36), (3, 62, .36), (3.5, 65, .4), (4, 69, .44), (4.5, 72, .4)],
        5: [(1, 43, .44), (1, 74, .48), (2, 50, .28), (2.5, 58, .32), (3, 65, .32), (3.5, 70, .4), (4.5, 69, .36)],
        6: [(1, 36, .4), (1, 67, .4), (2, 55, .24), (3, 58, .24), (3, 65, .28)],
    }.items():
        written(mix, bar, notes, 1.15, 7.0)
    glass(mix, 4, [(1, 81, .10), (1.5, 84, .10), (2, 89, .09), (2.5, 91, .08)])
    pads(mix, 4, 5, 0.42, (0.05, 0.12), seconds=1.6)
    pads(mix, 6, 6, 0.2, (0.02, 0.02))


def life(mix: Mix) -> None:
    """7-11: they come with the light. The tune, whole, and everybody."""
    pads(mix, 7, 11, 0.8, (0.35, 0.5), air=0.7, seconds=0.35)
    basses(mix, 7, 11, 0.5)
    rolled(mix, 7, 11, 0.7)
    tune(mix, 7, [*THEME, [(1, 1, 72), (2, 1, 74), (3, 1.5, 70), (4.5, .5, 67)]], .68, 0.17, .24, 1.5)
    band(mix, 7, 7, 0.8, shaken=1)
    band(mix, 8, 11, 1.0, kicks=(1, 2.5, 3), brushes=(2, 4))
    glass(mix, 7, [(1, 77, .2), (1.25, 81, .18), (1.5, 84, .17), (1.75, 89, .16), (2, 93, .13)])
    for bar, notes in {8: [(3, 84, .12), (4, 86, .1)], 9: [(1, 89, .12), (3, 84, .1)], 10: [(2.5, 86, .12), (4, 81, .1)]}.items():
        glass(mix, bar, notes)


def village(mix: Mix) -> None:
    """12-14: far off, a village at work: the tune's answer, on strings one plucks."""
    pads(mix, 12, 14, 0.6, (0.25, 0.35))
    basses(mix, 12, 14, 0.42)
    band(mix, 12, 14, 0.8, kicks=(1, 3), rims=((2, 820), (4, 980)))
    for k, bar in enumerate((12, 13, 14)):
        _, _, root, notes = chords(bar)[0]
        plucked(mix, bar, [(1 + i / 2, (root + 12 if j < 0 else notes[j]), .3 + .1 * (i % 4 == 0)) for i, j in enumerate((-1, 1, 2, 3, 1, 2, 3, 2))], 0.8)
        for beat, _, note in ANSWER[k]:
            plucked(mix, bar, [(beat, note, .6)])
            struck(mix, bar, beat, note, .4, 0.9, 4.0)


def raid(mix: Mix) -> None:
    """15-16: men with crossbows, still far: the light goes, half a tone at a time."""
    pads(mix, 15, 16, 0.75, (0.08, 0.2))
    deep = s.drum(84, 41, 0.07, 0.9, 0.5, 0.05)
    for bar in (15, 16):
        for beat, loud in ((1, 1.0), (2.5, .6), (3, .75), (4.5, .5)):
            mix.add("kick", bar, beat, deep, 0.5 * loud)
        root = chords(bar)[0][2]
        for i in range(8):
            mix.add("bass", bar, 1 + i / 2, s.bass(root, .42 * BEAT / SR, 1.1, 230), 0.34 if i % 4 else 0.46)
    written(mix, 15, [(1, 38, .56), (1, 50, .48), (2.5, 53, .4), (3.5, 52, .4), (4.5, 50, .36)], 1.0)
    written(mix, 16, [(1, 34, .56), (1, 46, .48), (2.5, 49, .4), (3.5, 48, .4), (4.5, 46, .36)], 1.0)
    # D, D flat, then the C of the next bar.
    for bar, note in ((15, 62), (16, 61)):
        n = int((BAR + 0.7 * SR))
        swell = np.linspace(0.1, 0.45, n, dtype=np.float32)
        for up in (0, -12):
            mix.add("lead", bar, 1, s.ensemble("strings", note + up, n / SR, 8, 10, (300, 2200), swell, 6, 0.5, 0.6), 0.17)


def gallop(mix: Mix) -> None:
    """17-20: an eye to the spyglass, held breath; there they are; then the gallop."""
    pads(mix, 17, 18, 0.42, (0.08, 0.2))
    written(mix, 17, [(1, 45, .36), (1, 72, .44), (2.5, 69, .32), (4, 65, .28)], 1.1)
    written(mix, 18, [(1, 34, .4), (1.5, 57, .28), (2, 62, .32), (2.5, 65, .36), (3, 74, .48), (4, 72, .4), (4.5, 69, .36)], 1.1)
    pads(mix, 19, 20, 0.8, (0.4, 0.5), seconds=0.3)
    basses(mix, 19, 20, 0.44, ((1, .9, 0), (2, .9, 7), (3, .9, 0), (4, .9, 7)))
    band(mix, 19, 20, 1.15, kicks=(1, 2, 3, 4), brushes=(2, 4), shaken=4)
    for bar in (19, 20):
        _, _, root, notes = chords(bar)[0]
        for beat in range(4):
            low, a, b = root + 12, notes[(0, 1, 2, 1)[beat]], notes[(1, 2, 3, 2)[beat]]
            # A long step, then two short ones: a horse.
            plucked(mix, bar, [(1 + beat, low, .55), (1.5 + beat, a, .4), (1.75 + beat, b, .45)], 0.95)
    tune(mix, 19, [[(1, .5, 72), (1.5, .5, 77), (2, 1, 79), (3, .5, 81), (3.5, .5, 79), (4, 1, 77)],
                   [(1, .5, 79), (1.5, .5, 77), (2, 1, 76), (3, 1, 72), (4, 1, 79)]], .56, 0.07)


def far(mix: Mix) -> None:
    """21-25: how far? One cow, one shot: it climbs to the first beat of 24, where she is, three thousand blocks away."""
    rolled(mix, 21, 22, 0.9, soft=0.9)
    basses(mix, 21, 23, 0.36, ((1, 3.8, 0),))
    pads(mix, 21, 23, 0.7, (0.08, 0.6), air=0.3)
    written(mix, 21, [(1, 69, .44), (3, 72, .4)], 1.1)
    written(mix, 22, [(1, 74, .44), (3, 77, .44), (4, 76, .4)], 1.1)
    _, _, _, notes = chords(23)[0]
    for i in range(16):
        plucked(mix, 23, [(1 + i / 4, notes[i % 4] + 12 * (i // 4 % 2) + (12 if i >= 8 else 0), .25 + .02 * i)], 0.55 + 0.03 * i)
        mix.add("drums", 23, 1 + i / 4, s.drum(170, 92, 0.03, 0.3, 0.7, 0.15), 0.02 + 0.014 * i)
    rolled(mix, 23, 23, 0.85)
    written(mix, 23, [(1, 79, .48), (2, 81, .48), (3, 82, .52), (4, 84, .56)], 1.0)
    # There.
    written(mix, 24, [(1, 29, .6), (1, 41, .6), (1, 53, .52), (1, 60, .48), (1, 69, .56), (1, 77, .6), (2, 72, .36), (3, 79, .48), (4.5, 77, .4)], 1.0, 8.0)
    written(mix, 25, [(1, 34, .48), (1, 76, .44), (1.5, 57, .28), (2, 62, .28), (3, 74, .4), (3.5, 65, .28), (4, 69, .32)], 0.95, 7.0)
    pads(mix, 24, 25, 1.0, (0.6, 0.1), air=0.9, seconds=0.25)
    basses(mix, 24, 25, 0.46, ((1, 3.9, 0),))
    band(mix, 24, 24, 0.7, kicks=(1, 3), shaken=1)
    glass(mix, 24, [(1, 81, .2), (1.5, 84, .17), (2, 89, .16), (2.5, 91, .13), (3, 96, .1)])


def nether(mix: Mix) -> None:
    """26-29: the Nether: one low note that never ends, and a piano a long way down."""
    for bar in range(26, 30):
        n = BAR + SR
        slow = (0.35 + 0.3 * np.sin(2 * np.pi * (s.ramp(n) / 9.6 + (bar - 26) / 4))).astype(np.float32)
        for note, loud in ((26, .30), (38, .20), (45, .10)):
            mix.add("pad", bar, 1, s.ensemble("saw", note, n / SR, 5, 14, (110, 620), slow, 3, 0.8, 1.0), loud)
        mix.add("fx", bar, 1, s.sweep(BAR / SR, lambda u: 320 + 180 * np.sin(2 * np.pi * u), 0.9, lambda u: 0.35 + 0.65 * np.sin(np.pi * u)), 0.05)
    pads(mix, 26, 29, 0.5, (0.02, 0.14), seconds=1.2)
    deep = s.drum(70, 36, 0.09, 1.2, 0.6, 0.02)
    for bar in range(26, 30):
        for beat, loud in ((1, 1.0), (1.75, .55), (3, .8), (3.75, .45)):
            mix.add("kick", bar, beat, deep, 0.52 * loud)
        mix.add("drums", bar, 4.5, s.rim(410), 0.09)
        mix.add("drums", bar, 2.5, s.rim(530), 0.06)
    for bar, notes in {26: [(1, 26, .64), (1, 38, .56), (2.5, 41, .4), (3.5, 45, .4), (4.5, 44, .36)], 27: [(1, 39, .52), (2.5, 46, .4), (4, 43, .4)],
                       28: [(1, 26, .64), (1, 38, .56), (2.5, 41, .4), (3.5, 48, .44), (4.5, 45, .36)], 29: [(1, 39, .52), (2.5, 46, .4), (3.5, 51, .4), (4.5, 50, .36)]}.items():
        written(mix, bar, notes, 1.1, 7.0, "echoed")
    for bar, notes in {26: [(3, 74, .07)], 27: [(1.5, 75, .08), (3.5, 82, .05)], 28: [(2.5, 77, .07)], 29: [(1.5, 75, .08), (4, 70, .06)]}.items():
        glass(mix, bar, notes, 1.0, 4.0, "echoed")


def end(mix: Mix) -> None:
    """30-34: the End: no ground, no heart to walk to. Glass, one after the other, farther and farther."""
    pads(mix, 30, 34, 0.5, (0.06, 0.3), air=1.5, seconds=1.3)
    for bar, note in ((30, 34), (31, 34), (32, 33), (33, 34), (34, 36)):
        mix.add("bass", bar, 1, s.bass(note, 4.2 * BEAT / SR, 0.8, 160), 0.36)
        mix.add("kick", bar, 1, s.drum(66, 38, 0.08, 1.0, 0.1, 0.0), 0.4)
        mix.add("fx", bar, 1, s.sweep(BAR / SR, lambda u: 4200 + 2200 * np.sin(2 * np.pi * u), 0.6, lambda u: 0.3 + 0.7 * np.sin(np.pi * u)), 0.035)
    for bar, notes in {30: [(1, 81, .24), (2.5, 76, .16), (4, 88, .14)], 31: [(1, 79, .2), (2.5, 84, .16), (4, 76, .13)],
                       32: [(1, 88, .2), (2, 84, .14), (3, 79, .16), (4.5, 91, .1)], 33: [(1, 81, .2), (2, 88, .15), (3.5, 86, .12)],
                       34: [(1, 82, .18), (2, 86, .15), (3, 89, .15), (4, 91, .14)]}.items():
        glass(mix, bar, notes, 1.0, 4.0, "echoed")
    for bar, notes in {30: [(1, 57, .36), (3, 69, .4)], 31: [(1, 55, .32), (3.5, 72, .36)], 32: [(1, 57, .32), (2.5, 67, .36)], 33: [(1, 57, .36), (3, 76, .4)],
                       34: [(1, 58, .36), (2.5, 65, .32), (3.5, 67, .36), (4.5, 70, .4)]}.items():
        written(mix, bar, notes, 1.0, 7.0, "echoed")


def friends(mix: Mix) -> None:
    """35-41: other players, wherever they are; then those who left, by their fire. The tune, as one hums it."""
    pads(mix, 35, 39, 0.75, (0.25, 0.4), air=0.25)
    basses(mix, 35, 39, 0.42)
    rolled(mix, 35, 39, 0.8, soft=0.92)
    tune(mix, 35, [*THEME, [(1, 1, 72), (2, 1, 74), (3, 1, 77), (4, 1, 79)]], .56, 0.06, 0, 1.2)
    band(mix, 35, 39, 0.75, kicks=(1, 3), rims=((2, 820), (4, 820)))
    pads(mix, 40, 41, 0.35, (0.04, 0.08), seconds=1.4)
    written(mix, 40, [(1, 34, .4), (1.5, 50, .28), (2, 57, .28), (3, 62, .32), (3.5, 69, .4), (4.5, 67, .32)], 1.25, 7.0)
    written(mix, 41, [(1, 33, .36), (1, 65, .36), (1.5, 48, .24), (2, 57, .28), (3, 60, .28), (3.5, 65, .36), (4, 67, .32), (4.5, 69, .32)], 1.25, 7.0)


def birds(mix: Mix) -> None:
    """42-44: birds: the bass climbs, and everything with it."""
    pads(mix, 42, 44, 0.85, (0.2, 0.6), air=0.6)
    basses(mix, 42, 44, 0.42, ((1, 3.8, 0),))
    for bar in (42, 43, 44):
        _, _, _, notes = chords(bar)[0]
        for i in range(16):
            u = ((bar - 42) * 16 + i) / 48
            plucked(mix, bar, [(1 + i / 4, notes[(0, 1, 2, 3, 2, 3, 1, 2)[i % 8]] + 12, .25 + .25 * u + .06 * (i % 4 == 0))], 0.42 + 0.35 * u)
    band(mix, 43, 43, 0.6, kicks=(1, 3))
    band(mix, 44, 44, 0.9, kicks=(1, 2, 3, 4), shaken=4)
    tune(mix, 42, [[(1, 3, 74), (4, 1, 77)], [(1, 3, 76), (4, 1, 79)], [(1, 2, 77), (3, 1, 81), (4, 1, 84)]], .52, 0.09)
    for bar, notes in {42: [(1.5, 86, .12), (2.5, 89, .11), (4, 93, .09)], 43: [(1.5, 88, .12), (3, 91, .11)], 44: [(1, 89, .13), (2, 93, .12), (3, 96, .11)]}.items():
        glass(mix, bar, notes)


def packs(mix: Mix) -> None:
    """45-47: one mod, one pack after the other, two beats each: six doors opened."""
    pads(mix, 45, 47, 0.85, (0.35, 0.55), seconds=0.2)
    basses(mix, 45, 47, 0.46, ((1, .9, 0), (2.5, .5, 0), (3, .9, 0), (4.5, .5, 0)))
    band(mix, 45, 47, 1.1, kicks=(1, 2.5, 3, 4.5), brushes=(2, 4), shaken=4)
    for k, top in enumerate((79, 76, 77, 81, 74, 79)):
        bar, beat = 45 + k // 2, 1 + 2 * (k % 2)
        _, _, root, notes = [c for c in chords(bar) if c[0] <= beat][-1]
        written(mix, bar, [(beat, root, .52), (beat, notes[1], .44), (beat, notes[2], .44), (beat, top, .6)], 1.0, 4.0)
        glass(mix, bar, [(beat, top + 12, .14)])
        plucked(mix, bar, [(beat + i / 2, notes[(0, 2, 3, 2)[i]], .4) for i in range(4)], 0.85)


def home(mix: Mix) -> None:
    """48-54: the tune again, all of it and everybody, while they fly away; then one chord, and what it leaves."""
    pads(mix, 48, 52, 0.9, (0.4, 0.55), air=1.0, seconds=0.3)
    basses(mix, 48, 52, 0.52)
    rolled(mix, 48, 52, 0.75)
    tune(mix, 48, [*THEME, [(1, 1, 70), (2, 1, 74), (3, 1, 77), (4, 1, 76)]], .72, 0.2, .28, 1.6)
    band(mix, 48, 52, 1.15, kicks=(1, 2.5, 3), brushes=(2, 4), shaken=4)
    for bar, notes in {48: [(1, 89, .16), (2, 93, .13), (3, 96, .11)], 49: [(3, 88, .12)], 50: [(1, 89, .13), (3, 93, .1)], 51: [(2.5, 86, .12), (4, 93, .1)]}.items():
        glass(mix, bar, notes)
    pads(mix, 53, 53, 1.0, (0.5, 0.2), air=1.0, seconds=0.25)
    mix.add("bass", 53, 1, s.bass(29, 6 * BEAT / SR, 0.9, 220), 0.46)
    written(mix, 53, [(1, 29, .6), (1, 41, .56), (1, 53, .44), (1, 60, .44), (1, 69, .52), (1, 77, .64), (2, 72, .32), (2.5, 79, .36), (3.5, 81, .36)], 1.1, 9.0)
    glass(mix, 53, [(1, 89, .16), (2, 93, .13), (4, 96, .1)], 1.0, 4.0)


def joints(mix: Mix) -> None:
    """What opens a chapter: a chord heard backwards, air, a cymbal one hardly touches."""
    for bar, beats, gain in ((4, 2, .30), (7, 4, .62), (19, 2, .28), (24, 4, .55), (30, 3, .42), (35, 2, .3), (45, 2, .3), (48, 4, .55)):
        _, _, root, notes = chords(bar)[0]
        drawn_back(mix, bar, (root + 12, *notes[1:]), beats, gain)
    metal = s.cymbal(4.0)
    metal[: int(0.02 * SR)] *= np.linspace(0, 1, int(0.02 * SR), dtype=np.float32)[:, None]
    for bar, loud in ((7, .20), (19, .08), (24, .16), (45, .09), (48, .20), (53, .12)):
        mix.add("drums", bar, 1, metal, loud)
        back = metal[: int(1.5 * BEAT)][::-1] * (np.linspace(0, 1, int(1.5 * BEAT), dtype=np.float32)[:, None] ** 2.5)
        mix.put("fx", (bar - 1) * BAR - len(back), back, loud * 0.8)
    for bar, loud in ((7, .30), (24, .28), (26, .34), (48, .26)):
        mix.add("fx", bar, 1, s.boom(3.4, 70, 34), loud)


# Each part, with its first and its last bar.
PARTS = ((alone, 1, 6), (life, 7, 11), (village, 12, 14), (raid, 15, 16), (gallop, 17, 20), (far, 21, 25), (nether, 26, 29), (end, 30, 34),
         (friends, 35, 41), (birds, 42, 44), (packs, 45, 47), (home, 48, 54), (joints, 1, 54))


def play(which: int) -> dict[str, tuple[int, np.ndarray]]:
    """One part alone; of each bus, only what is not silence."""
    part, first, last = PARTS[which]
    s.RNG = np.random.default_rng(which + 1)
    mix = Mix(first, last)
    part(mix)
    out = {}
    for name, track in mix.buses.items():
        heard = np.nonzero(np.abs(track).max(1) > 1e-6)[0]
        if len(heard):
            out[name] = (mix.start + int(heard[0]), track[heard[0]:heard[-1] + 1])
    return out


def compose(jobs: int = 4) -> Mix:
    mix = Mix()
    with ProcessPoolExecutor(jobs) as pool:
        for buses in pool.map(play, range(len(PARTS))):
            for name, (at, track) in buses.items():
                mix.put(name, at, track)
    return mix


# How loud each chapter is, in decibels at the start of a bar: what is held back makes the rest arrive.
LEVELS = {1: -5, 4: -4, 5: -6, 6.9: -7, 7: 0, 11.9: -1, 12: -3, 15: -3, 16.9: -3, 17: -7, 18.9: -5, 19: -1.5, 20.9: -2, 21: -6, 23: -3, 23.95: -1,
          24: 0, 25: -2, 25.9: -5, 26: -3, 29.9: -3.5, 30: -5, 34.9: -4, 35: -2.5, 39.9: -3.5, 40: -6, 41.9: -5, 42: -4, 44.9: -1.5, 45: -1, 47.9: -1, 48: 0,
          53: 0, 54: -3, 55: -6}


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
    duck = np.clip(1 - 0.6 * kick, 0.45, 1)[:, None]
    near, wide = s.hall(1.4, 2800.0, 0.014), s.hall(5.2, 1900.0, 0.035)
    # Each bus: its level, how much of it goes to the near and the far echo, whether the kick pushes it down, its low cut.
    plan = {"keys": (1.7, .14, .34, 0, 36), "echoed": (1.6, .10, .6, 0, 34), "pluck": (1.05, .2, .3, 0, 80), "glass": (0.9, .05, .75, 0, 300),
            "pad": (0.55, .08, .4, .8, 90), "air": (0.5, .05, .7, .5, 300), "bass": (0.25, 0, 0, .8, 36), "lead": (0.95, .14, .45, .3, 130),
            "drums": (1.1, .16, .14, 0, 60), "kick": (0.55, .03, .04, 0, 34), "fx": (0.75, .05, .35, 0, 34)}
    # What a small speaker and a tape would keep to themselves is given back: the hammer, the finger, the bow.
    bright = {"keys": 7, "echoed": 7, "pluck": 4, "pad": 6, "air": 5, "lead": 5, "drums": 3}
    total, to_near, to_wide = (np.zeros((mix.length, 2), np.float32) for _ in range(3))
    for name, track in mix.buses.items():
        level, a, b, pushed, cut = plan[name]
        if name in ("keys", "echoed", "pluck", "glass"):
            track = s.tape(track)
        if name == "echoed":
            track = track + s.repeats(track, 1.5 * BEAT / SR, 0.55)
        track = signal.sosfilt(signal.butter(2, cut, "highpass", fs=SR, output="sos"), track, axis=0).astype(np.float32) * level
        track = shelf(track, 1900, bright.get(name, 0)) * (1 - pushed * (1 - duck))
        total += track
        to_near += a * track
        to_wide += b * track
    total += 1.0 * s.echo(to_near, near) + 0.9 * s.echo(to_wide, wide)
    # The top of an old tape.
    total = signal.sosfilt(signal.butter(1, 15000, fs=SR, output="sos"), total, axis=0).astype(np.float32)
    total *= levels(mix.length)[:, None].astype(np.float32)
    # Its loudest bars at one level, whatever the instruments: what the master is set for.
    bars = [np.sqrt((total[k * BAR:(k + 1) * BAR] ** 2).mean()) for k in range(BARS)]
    return total * np.float32(0.17 / np.percentile(bars, 92))


def heard(sound: np.ndarray) -> float:
    """How loud it is to the ear from end to end, in LUFS (ITU-R BS.1770: what the sites that play videos go by)."""
    shelf = [1.53512485958697, -2.69169618940638, 1.19839281085285, 1.0, -1.69065929318241, 0.73248077421585]
    cut = [1.0, -2.0, 1.0, 1.0, -1.99004745483398, 0.99007225036621]
    power = (signal.sosfilt([shelf, cut], sound, axis=0) ** 2).sum(1)
    summed = np.concatenate([[0.0], np.cumsum(power, dtype=np.float64)])
    n, starts = int(0.4 * SR), np.arange(0, len(sound) - int(0.4 * SR), int(0.1 * SR))
    blocks = (summed[starts + n] - summed[starts]) / n + 1e-12
    level = lambda chosen: -0.691 + 10 * np.log10(chosen.mean())
    blocks = blocks[-0.691 + 10 * np.log10(blocks) > -70]
    return float(level(blocks[-0.691 + 10 * np.log10(blocks) > level(blocks) - 10]))


def held(sound: np.ndarray, peak: float) -> np.ndarray:
    """Never past {peak}: each blow is seen coming 4 ms ahead, turned down for its own time only, let go in 150."""
    step = SR // 1000
    n = -(-len(sound) // step)
    loud = np.pad(np.abs(sound).max(1), (0, n * step - len(sound))).reshape(n, step).max(1)
    need = np.minimum(1.0, peak / np.maximum(loud, 1e-6))
    need = np.minimum.reduce([np.roll(need, -k) for k in range(5)] + [np.roll(need, 1)])
    gain, now, back = np.empty(n), 1.0, 1 - np.exp(-1 / 150)
    for k in range(n):
        now = need[k] if need[k] < now else now + (need[k] - now) * back
        gain[k] = now
    gain = np.convolve(np.pad(gain, 1, mode="edge"), np.full(3, 1 / 3), "valid")
    smooth = np.interp(np.arange(len(sound)), (np.arange(n) + 0.5) * step, gain)
    return np.clip(sound * smooth[:, None], -peak, peak).astype(np.float32)


def master(total: np.ndarray, aim: float = -14.5, peak: float = 0.87) -> np.ndarray:
    """A slow hand on the loudest moments, then as loud as the sites want it, no sample past {peak}."""
    level = np.sqrt(signal.sosfiltfilt(signal.butter(1, 3.0, fs=SR, output="sos"), (total ** 2).mean(1)).clip(1e-9))
    gain = np.where(level > 0.2, (level / 0.2) ** (-0.45), 1.0)
    total = total * signal.sosfiltfilt(signal.butter(1, 6, fs=SR, output="sos"), gain)[:, None]
    drive = 1.0
    for _ in range(4):
        drive *= 10 ** ((aim - heard(held(total * drive, peak))) / 20)
    return held(total * drive, peak)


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
