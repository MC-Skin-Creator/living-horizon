"""What is written over the pictures, in the game's own letters: sentences, name tags that stay over what they
name, the game's sliders, the mods' logos, the film's own.

A letter is drawn as the game draws it: each of its pixels is a whole number of the film's, and stands on whole
ones. Sizes are those of a picture 1080 high (dots says what they are at another), as every length here is."""
from __future__ import annotations

import io
import json
import math
import re
import zipfile
from functools import lru_cache

import cv2
import numpy as np
from PIL import Image

from logos import logo_of

# The logo's own colours, from its top to its foot.
DAWN = np.array([(0.0, 112, 134, 226), (0.4, 196, 152, 198), (0.6, 232, 156, 152), (0.8, 255, 157, 100), (1.0, 255, 192, 120)], float)
WHITE, GOLD, GREY = (255, 255, 255), (255, 210, 64), (178, 182, 192)
# How many pixels wide a letter's pixel is: a sentence, a name, how far it is, small print, the game's widgets, the counter.
SAID, NAMED, FAR, PRINT, WIDGET, COUNTED = 6, 4, 3, 3, 4, 10


def dots(size: float, tall: int) -> int:
    """A letter's pixel at that height: the nearest whole number."""
    return max(1, round(size * tall / 1080))


def dawn(u) -> np.ndarray:
    """The colour that far down the logo, 0 to 1."""
    u = np.asarray(u, float)
    return np.stack([np.interp(u, DAWN[:, 0], DAWN[:, k]) for k in (1, 2, 3)], -1).astype(np.float32)


def out(t: float, start: float, length: float) -> float:
    """0 to 1 from start on: fast, then settling."""
    u = min(1.0, max(0.0, (t - start) / length))
    return 1 - (1 - u) ** 4


def shown(t: float, start: float, end: float, coming: float = 0.35, going: float = 0.25) -> float:
    """How visible something is that comes at start and is gone at end."""
    return out(t, start, coming) * min(1.0, max(0.0, (end - t) / going))


# --- The game's letters -------------------------------------------------------------------------


@lru_cache(None)
def jar() -> zipfile.ZipFile:
    """The game's own files, on the computer that plays it: none of them is in the repository."""
    import trailer
    return zipfile.ZipFile(trailer.GAME_JAR)


@lru_cache(None)
def texture(name: str) -> np.ndarray:
    return np.asarray(Image.open(io.BytesIO(jar().read(f"assets/minecraft/textures/{name}.png"))).convert("RGBA")).copy()


@lru_cache(None)
def alphabet() -> dict[str, tuple[np.ndarray, int]]:
    """Each letter's pixels, and how many of them stand over the line."""
    found: dict[str, tuple[np.ndarray, int]] = {}
    for sheet in json.loads(jar().read("assets/minecraft/font/include/default.json"))["providers"]:
        if sheet["type"] != "bitmap":
            continue
        pixels = texture(sheet["file"].split(":")[-1].removesuffix(".png"))[..., 3] > 0
        rows = sheet["chars"]
        h, w = pixels.shape[0] // len(rows), pixels.shape[1] // len(rows[0])
        for i, row in enumerate(rows):
            for j, letter in enumerate(row):
                # The first sheet that has a letter gives it, as in the game.
                if letter != "\0" and letter not in found:
                    found[letter] = pixels[i * h:(i + 1) * h, j * w:(j + 1) * w], sheet["ascent"]
    return found


SPACES = {" ": 4, "\u00a0": 4, "\u202f": 2}
OVER, UNDER = 10, 2  # rows of a line's pixels over the line the letters stand on, and under it


def advance(letter: str) -> int:
    if letter in SPACES:
        return SPACES[letter]
    inked = np.nonzero(alphabet()[letter][0].any(0))[0]
    return int(inked[-1]) + 2


def long(words: str) -> int:
    """How long a run of words is, in the letters' pixels."""
    return max(0, sum(map(advance, words)) - 1)


@lru_cache(4096)
def letters(words: str) -> np.ndarray:
    """A run of words, a pixel each."""
    run, x = np.zeros((OVER + UNDER, long(words)), bool), 0
    for letter in words:
        if letter not in SPACES:
            pixels, over = alphabet()[letter]
            top = OVER - over
            part = pixels[:OVER + UNDER - top]
            wide = min(part.shape[1], run.shape[1] - x)
            run[top:top + part.shape[0], x:x + wide] |= part[:, :wide]
        x += advance(letter)
    return run


class Sprite:
    """A picture with its own transparency, colours already multiplied by it; its middle or corner is where it is put."""

    def __init__(self, rgba: np.ndarray, dx: float = 0, dy: float = 0):
        self.rgba, self.dx, self.dy = rgba.astype(np.float32), dx, dy

    def onto(self, frame: np.ndarray, x: float, y: float, alpha: float = 1.0, crop: tuple[float, float] | None = None) -> None:
        """Lays it over the frame, its anchor at x, y, on whole pixels; crop keeps the part between two heights of the frame."""
        if alpha <= 0.003:
            return
        sprite, ix, iy = self.rgba, round(x - self.dx), round(y - self.dy)
        h, w = sprite.shape[:2]
        top, bottom = (0, frame.shape[0]) if crop is None else (max(0, round(crop[0])), min(frame.shape[0], round(crop[1])))
        y0, y1, x0, x1 = max(top, iy), min(bottom, iy + h), max(0, ix), min(frame.shape[1], ix + w)
        if y0 >= y1 or x0 >= x1:
            return
        part = sprite[y0 - iy:y1 - iy, x0 - ix:x1 - ix]
        under = frame[y0:y1, x0:x1]
        under[:] = (under * (1 - part[..., 3:] * alpha) + part[..., :3] * alpha + 0.5).clip(0, 255).astype(np.uint8)


def premultiplied(image: Image.Image) -> np.ndarray:
    a = np.asarray(image.convert("RGBA")).astype(np.float32)
    a[..., 3] /= 255
    a[..., :3] *= a[..., 3:]
    return a


@lru_cache(4096)
def text(words: str, pixel: int, colour: tuple | str = WHITE, edge: bool = True) -> Sprite:
    """A run of words, a letter's pixel that wide, its anchor the left end of the line it stands on: with the shadow
    the game gives it, and a thin dark edge all round, as on a glowing sign, that sand and sky do not swallow.
    "dawn" gives it the logo's colours, a row of pixels each."""
    run = letters(words)
    if colour == "dawn":
        # From the capitals' top to the line.
        rgb = np.broadcast_to(dawn(np.clip((np.arange(run.shape[0]) - (OVER - 7) + 0.5) / 7, 0, 1))[:, None], (*run.shape, 3))
    else:
        rgb = np.broadcast_to(np.array(colour, np.float32), (*run.shape, 3))
    pad = 5
    ink = np.pad(run, pad).astype(np.float32)
    lit = np.pad(rgb, ((pad, pad), (pad, pad), (0, 0)), mode="edge")
    under = np.roll(ink, (1, 1), (0, 1)) * (1 - ink)
    colours = lit * ink[..., None] + np.roll(lit, (1, 1), (0, 1)) / 4 * under[..., None]
    solid = np.maximum(ink, under)
    colours, alpha = (np.repeat(np.repeat(a, pixel, 0), pixel, 1) for a in (colours, solid))
    if edge:
        r = max(1, round(pixel * 0.42))
        around = cv2.dilate(alpha, np.ones((2 * r + 1, 2 * r + 1), np.uint8))
        halo = cv2.GaussianBlur(around, (0, 0), 1.6 * pixel) * 0.42
        behind = np.maximum(around * 0.82, halo)
        colours = colours + np.array((10, 9, 16), np.float32) * (behind * (1 - alpha))[..., None]
        alpha = alpha + behind * (1 - alpha)
    return Sprite(np.dstack([colours, alpha]), pad * pixel, (pad + OVER) * pixel)


def width(words: str, pixel: int) -> int:
    return long(words) * pixel


# --- Sentences ----------------------------------------------------------------------------------


@lru_cache(None)
def pieces(sentence: str) -> tuple[list[tuple[str, bool, int]], int]:
    """What a sentence is made of, one after the other, and where each starts, in the letters' pixels: its words,
    those between *stars* lit, and the logos of the mods named between braces."""
    found, x, bright = [], 0, False
    for one in re.findall(r"\{[^}]+\}|[^ ]+", sentence):
        if one[0] == "{":
            found.append((one, False, x))
            x += LOGO + 3
            continue
        bright = bright or one.startswith("*")
        plain = one.replace("*", "")
        if plain:
            found.append((plain, bright, x))
            x += long(plain) + 1 + SPACES[" "]
        if "*" in one[1:]:
            bright = False
    return found, x - 1 - SPACES[" "]


LOGO = 13  # how tall a logo is in a sentence, in the letters' pixels


def fitting(sentence: str, size: float, frame: np.ndarray, room: float = 0.92) -> int:
    """The size asked for, or the largest whole one the line fits the picture with."""
    return max(1, min(dots(size, frame.shape[0]), int(frame.shape[1] * room / max(1, pieces(sentence)[1]))))


# How far down the picture the line a sentence stands on is.
WHERE = {"low": 0.875, "middle": 0.545, "high": 0.16}


def sentence(frame: np.ndarray, words: str, t: float, start: float, end: float, where: str | float = "low", size: float = SAID) -> None:
    """Words that rise into place one after the other; seconds of the shot."""
    if not start - 0.02 <= t <= end:
        return
    pixel = fitting(words, size, frame)
    run, total = pieces(words)
    x0, base = round((frame.shape[1] - total * pixel) / 2), round(frame.shape[0] * WHERE.get(where, where))
    leaving = min(1.0, max(0.0, (end - t) / 0.22))
    for k, (one, bright, x) in enumerate(run):
        come = out(t, start + 0.055 * k, 0.5)
        seen, y = min(1, come * 1.4) * leaving, base + (1 - come) * 6 * pixel - (1 - leaving) * 2 * pixel
        if one[0] == "{":
            picture = icon(*logo_of(one[1:-1]), LOGO * pixel)
            if picture:
                picture.onto(frame, x0 + (x + LOGO / 2) * pixel, y - 3.5 * pixel, seen)
            continue
        text(one, pixel, GOLD if bright else WHITE).onto(frame, x0 + x * pixel, y, seen)


def small(frame: np.ndarray, words: str, t: float, start: float, end: float, y: float, size: float = PRINT) -> None:
    """A line of small print, in the middle."""
    seen = shown(t, start, end, 0.6, 0.3)
    if seen <= 0.003:
        return
    pixel = dots(size, frame.shape[0])
    text(words, pixel, (236, 240, 248)).onto(frame, (frame.shape[1] - width(words, pixel)) / 2, frame.shape[0] * y + (1 - seen) * 3 * pixel, seen)


UNIT = {"en": ("block", "blocks", ","), "fr": ("bloc", "blocs", "\u00a0")}


def blocks(distance: float, language: str) -> str:
    one, many, mark = UNIT[language]
    n = round(distance)
    return f"{n:,}".replace(",", mark) + " " + (one if n <= 1 else many)


def counter(frame: np.ndarray, distance: float, t: float, start: float, end: float, language: str) -> None:
    """How far one is, in large figures."""
    seen = shown(t, start, end, 0.6, 0.25)
    if seen <= 0.003:
        return
    h, w = frame.shape[:2]
    pixel, base = dots(COUNTED, h), h * 0.93
    digits, unit = blocks(distance, language).rsplit(" ", 1)
    x = round((w - width(f"{digits} {unit}", pixel)) / 2)
    # The figures change every frame: each at its own place, so that none of them trembles.
    for letter in digits:
        if letter not in SPACES:
            text(letter, pixel).onto(frame, x, base, seen)
        x += advance(letter) * pixel
    text(unit, pixel, GOLD).onto(frame, x + SPACES[" "] * pixel, base, seen)


def corner(frame: np.ndarray, lines: list[str], t: float, start: float, end: float) -> None:
    """What the game is set to, in the picture's corner, as the game's own debug screen writes it."""
    seen = shown(t, start, end, 0.4, 0.25)
    if seen <= 0.003:
        return
    pixel = dots(PRINT, frame.shape[0])
    left, top = 7 * pixel, 7 * pixel
    for k, words in enumerate(lines):
        y = top + 9 * k * pixel
        box(frame, left - pixel, y - pixel, left + width(words, pixel) + pixel, y + 8 * pixel, (58, 58, 62), 0.62 * seen)
        text(words, pixel, (232, 232, 232), False).onto(frame, left, y + 7 * pixel, seen)


# --- Name tags ----------------------------------------------------------------------------------


def tag(frame: np.ndarray, words: str, u: float, v: float, distance: float | None, t: float, start: float, end: float,
        language: str, stem: float = 0, more: str = "", within: tuple[float, float] = (0, 1)) -> None:
    """A name over what is at u, v, as the game writes one: on a dark plate, how far it is under it, and a point
    down to whom it names. {more}: words in grey under it instead. {within}: the part of the width it stays in."""
    if not start <= t <= end or not 0 <= u <= frame.shape[1] or not 0 <= v <= frame.shape[0] * 1.05:
        return
    h, w = frame.shape[:2]
    seen = shown(t, start, end, 0.3, 0.18)
    pixel, less, edge = dots(NAMED, h), dots(FAR, h), 3 * dots(NAMED, h)
    under = blocks(distance, language) if distance is not None else more
    name = width(words, pixel)
    wide = max(name, width(under, less)) + 2 * edge
    tall = 7 * pixel + 2 * edge + ((7 + 4) * less if under else 0)
    point, gap = 4 * pixel, 2 * pixel
    foot = round(v - gap - point - stem * h / 1080 + (1 - out(t, start, 0.35)) * 6 * pixel)
    left = round(min(max(u - wide / 2, within[0] * w + 2 * edge), within[1] * w - 2 * edge - wide))
    top = max(foot - tall, 2 * edge)
    foot = top + tall
    alpha = 0.6 * seen
    box(frame, left, top, left + wide, foot, (6, 6, 12), alpha)
    # Its point: a step narrower at each of the letters' pixels.
    x = round(min(max(u, left + 5 * pixel), left + wide - 5 * pixel))
    for k in range(3):
        box(frame, x - (2.5 - k) * pixel, foot + k * pixel, x + (2.5 - k) * pixel, foot + (k + 1) * pixel, (6, 6, 12), alpha)
    if stem:
        box(frame, x - pixel / 2, foot + 3 * pixel, x + pixel / 2, v - gap, (6, 6, 12), alpha)
    text(words, pixel, WHITE, False).onto(frame, left + (wide - name) // 2, top + edge + 7 * pixel, seen)
    if under:
        text(under, less, GOLD if distance is not None else GREY, False).onto(frame, left + (wide - width(under, less)) // 2, foot - edge, seen)


def box(frame: np.ndarray, x0: float, y0: float, x1: float, y1: float, colour, alpha: float) -> None:
    """A rectangle, on whole pixels."""
    a, b, c, d = max(0, round(x0)), max(0, round(y0)), min(frame.shape[1], round(x1)), min(frame.shape[0], round(y1))
    if a >= c or b >= d or alpha <= 0.003:
        return
    part = frame[b:d, a:c]
    part[:] = (part * (1 - alpha) + np.array(colour, np.float32) * alpha + 0.5).clip(0, 255).astype(np.uint8)


# --- The game's sliders -------------------------------------------------------------------------


def nine(name: str, wide: int, tall: int, left: int, top: int, right: int, bottom: int) -> np.ndarray:
    """One of the game's widgets at another size, as the game stretches it: its edges stay as they are."""
    a = texture(f"gui/sprites/widget/{name}")
    h, w = a.shape[:2]
    xs = np.r_[np.arange(left), left + np.arange(wide - left - right) % (w - left - right), np.arange(w - right, w)]
    ys = np.r_[np.arange(top), top + np.arange(tall - top - bottom) % (h - top - bottom), np.arange(h - bottom, h)]
    return a[ys][:, xs]


@lru_cache(256)
def slider(caption: str, wide: int, handle: int, pixel: int, lit: bool = False) -> Sprite:
    """A slider of the game's video settings, its handle that many of its pixels from its left; its anchor is its middle."""
    over = "_highlighted" if lit else ""
    a = nine("slider", wide, 20, 1, 1, 1, 1).copy()
    grip = nine(f"slider_handle{over}", 8, 20, 2, 2, 2, 3)
    a[:, handle:handle + 8] = np.where(grip[..., 3:] > 127, grip, a[:, handle:handle + 8])
    rgba = a.astype(np.float32)
    # The words over the handle, as in the game: white, their shadow a pixel away.
    run = letters(caption)
    x0, y0 = (wide - run.shape[1]) // 2, 6 - (OVER - 7)
    for dx, colour in ((1, 63), (0, 255)):
        rows, cols = np.nonzero(run)
        rgba[rows + y0 + dx, np.clip(cols + x0 + dx, 0, wide - 1)] = (colour, colour, colour, 255)
    rgba[..., 3] /= 255
    rgba[..., :3] *= rgba[..., 3:]
    return shaded(np.repeat(np.repeat(rgba, pixel, 0), pixel, 1), 4 * pixel, 2.2 * pixel, 0.55)


def shaded(rgba: np.ndarray, pad: int, soft: float, dark: float) -> Sprite:
    """A picture with a soft shadow round it; its anchor is its middle."""
    a = np.pad(rgba, ((pad, pad), (pad, pad), (0, 0)))
    a[..., 3] += cv2.GaussianBlur(a[..., 3], (0, 0), soft) * dark * (1 - a[..., 3])
    return Sprite(a, a.shape[1] / 2, a.shape[0] / 2)


def sliders(frame: np.ndarray, listed: list[dict], y: float, t: float, start: float, end: float, language: str) -> None:
    """The game's sliders, side by side: each its words and, by the second, where its handle is; the setting's name over it if it has one."""
    seen = shown(t, start, end, 0.5, 0.3)
    if seen <= 0.003:
        return
    pixel = dots(WIDGET, frame.shape[0])
    x = round((frame.shape[1] - (sum(one["wide"] for one in listed) + 10 * (len(listed) - 1)) * pixel) / 2)
    y = round(frame.shape[0] * y + (1 - seen) * 5 * pixel)
    for one in listed:
        caption, at, lit = one["shows"](t, language)
        slider(caption, one["wide"], round(at * (one["wide"] - 8)), pixel, lit).onto(frame, x + one["wide"] * pixel / 2, y, seen)
        if name := one.get("name"):
            text(name, pixel).onto(frame, x + (one["wide"] * pixel - width(name, pixel)) // 2, y - 15 * pixel, seen)
        x += (one["wide"] + 10) * pixel


# --- Logos --------------------------------------------------------------------------------------


@lru_cache(None)
def icon(file: str, inside: str, tall: int, shadow: bool = True) -> Sprite | None:
    """A mod's own logo, from its own file, or a picture; its anchor is its middle."""
    try:
        data = zipfile.ZipFile(file).read(inside) if inside else open(file, "rb").read()
    except (OSError, KeyError):
        return None
    a = premultiplied(Image.open(io.BytesIO(data)))
    wide = max(1, round(a.shape[1] * tall / a.shape[0]))
    # Small ones are drawn by the pixel and stay so.
    a = cv2.resize(a, (wide, tall), interpolation=cv2.INTER_AREA if a.shape[0] >= tall else cv2.INTER_NEAREST if a.shape[0] <= 64 else cv2.INTER_CUBIC)
    a = np.clip(a, 0, (255, 255, 255, 1)).astype(np.float32)
    return shaded(a, max(4, tall // 5), tall / 16, 0.55) if shadow else Sprite(a, a.shape[1] / 2, a.shape[0] / 2)


SUN = ("......rr......",
       ".r....rr....r.",
       "..r........r..",
       "....yyyyyy....",
       "...ywwwyyyy...",
       "...wwwyyyyy...",
       "rr.wwyyyyyo.rr",
       "rr.yyyyyyyo.rr",
       "...yyyyyyoo...",
       "...yyyyyooo...",
       "....yooooo....",
       "..r........r..",
       ".r....rr....r.",
       "......rr......")
RAYS = {".": (0, 0, 0, 0), "r": (255, 200, 52, 1), "y": (255, 226, 96, 1), "w": (255, 251, 210, 1), "o": (250, 188, 52, 1)}


@lru_cache(None)
def sun(tall: int) -> Sprite:
    """A little sun, for a shader pack: it brings no logo with it."""
    a = np.array([[RAYS[one] for one in row] for row in SUN], np.float32)
    a = cv2.resize(a, (tall, tall), interpolation=cv2.INTER_NEAREST)
    return Sprite(a, tall / 2, tall / 2)


def emblem(name: str, tall: int) -> Sprite | None:
    """A mod's logo, or the sun for a shader pack without one."""
    file, inside = logo_of(name)
    return icon(file, inside, tall, False) if file else sun(tall)


def names(frame: np.ndarray, heading: str, listed: list[str], now: int, t: float, start: float, end: float) -> None:
    """A list down the left side, each on its plate with its logo; round the one that draws the picture now, the
    white frame the game puts round what is chosen."""
    seen = shown(t, start, end, 0.4, 0.25)
    if seen <= 0.003:
        return
    h = frame.shape[0]
    pixel, big = dots(NAMED, h), dots(NAMED + 1, h)
    size, room = 14 * pixel, 3 * pixel
    tall, wide = size + 2 * room, size + 4 * room + max(width(words, pixel) for words in listed)
    step, x = tall + 2 * pixel, 14 * pixel
    y0 = round(h * 0.55 - (step * len(listed) - 2 * pixel) / 2)
    text(heading, big).onto(frame, x, y0 - 5 * pixel, seen)
    for i, words in enumerate(listed):
        come = out(t, start + 0.05 * i, 0.4)
        left, top, lit, clear = round(x - (1 - come) * 12 * pixel), y0 + i * step, i == now, seen * come
        if lit:
            # A pixel of the letters wide, and it comes with the cut.
            box(frame, left - pixel, top - pixel, left + wide + pixel, top + tall + pixel, WHITE, clear)
        box(frame, left, top, left + wide, top + tall, (0, 0, 0) if lit else (6, 6, 12), clear * (1 if lit else 0.6))
        if picture := emblem(words, size):
            picture.onto(frame, left + room + size / 2, top + tall / 2, clear * (1 if lit else 0.72))
        text(words, pixel, WHITE if lit else (196, 198, 208), False).onto(frame, left + 3 * room + size, top + (tall + 7 * pixel) // 2, clear)


def chips(frame: np.ndarray, rows: list[list[str]], t: float, start: float, end: float) -> None:
    """Mods on small plates, each with its logo, row over row down in the right corner."""
    if shown(t, start, end) <= 0.003:
        return
    h, w = frame.shape[:2]
    pixel = dots(PRINT, h)
    size, room, gap = 12 * pixel, 3 * pixel, 3 * pixel
    tall, k = size + 2 * room, 0
    wides = [[size + 4 * room + width(words, pixel) for words in row] for row in rows]
    # Rows as long as the longest: what is missing goes between the plates' words.
    longest = max(sum(row) + gap * (len(row) - 1) for row in wides)
    for i, (row, wide) in enumerate(zip(rows, wides)):
        top = h - 18 * pixel - (len(rows) - i) * (tall + gap) + gap
        spare, x = longest - sum(wide) - gap * (len(row) - 1), w - 18 * pixel - longest
        for j, words in enumerate(row):
            seen = shown(t, start + 0.07 * k, end, 0.4, 0.25)
            one = wide[j] + spare // len(row) + (j < spare % len(row))
            rise = round((1 - seen) * 8 * pixel)
            box(frame, x, top + rise, x + one, top + tall + rise, (6, 6, 12), 0.6 * seen)
            inner = x + (one - wide[j]) // 2
            if picture := emblem(words, size):
                picture.onto(frame, inner + room + size / 2, top + tall / 2 + rise, seen)
            text(words, pixel, WHITE, False).onto(frame, inner + 3 * room + size, top + (tall + 7 * pixel) // 2 + rise, seen)
            x += one + gap
            k += 1


# --- The film's own logo ------------------------------------------------------------------------


def sealed(image: Image.Image) -> Image.Image:
    """The logo with its outline whole. The black round its first letter is cracked: a letter's edge touches the
    clear ground there, which it does nowhere else, and the land showed through the L."""
    rgba = np.asarray(image).copy()
    solid = rgba[..., 3] > 127
    letters = solid & (rgba[..., :3].max(-1) > 40)
    rows, faces = np.flatnonzero(solid.any(1)), np.flatnonzero(letters.any(1))
    thick = int(faces[0] - rows[0]) if len(faces) else 0
    if thick < 2:
        return image
    square = lambda reach: np.ones((2 * reach + 1,) * 2, np.uint8)
    hull = cv2.fillConvexPoly(np.zeros(solid.shape, np.uint8), cv2.convexHull(cv2.findNonZero(solid.astype(np.uint8))), 1) > 0
    near = cv2.dilate(letters.astype(np.uint8), square(thick)) > 0
    _, gaps = cv2.connectedComponents((near & ~solid & hull).astype(np.uint8), connectivity=4)
    cracks = np.isin(gaps, np.setdiff1d(gaps[cv2.dilate(letters.astype(np.uint8), square(1)) > 0], 0))
    # Black, and so is what the edges of the cracks let through.
    mended = (cv2.dilate(cracks.astype(np.uint8), square(2)) > 0) & hull
    rgba[mended, :3] = (rgba[mended, :3] * (rgba[mended, 3:] / 255)).astype(np.uint8)
    rgba[mended, 3] = 255
    return Image.fromarray(rgba, "RGBA")


@lru_cache(None)
def logo(path: str, wide: int) -> Sprite:
    image = sealed(Image.open(path).convert("RGBA"))
    image = Image.fromarray((premultiplied(image) * np.array([1, 1, 1, 255], np.float32)).clip(0, 255).astype(np.uint8), "RGBA")
    image = image.resize((wide, round(image.height * wide / image.width)), Image.LANCZOS)
    a = np.asarray(image).astype(np.float32)
    a[..., 3] /= 255
    return shaded(a, wide // 24, wide / 110, 0.55)


def wordmark(name: str, file) -> None:
    """A name in the logo's colours, as a picture of its own."""
    rgba = text(name, 40, "dawn", False).rgba
    plain = rgba[..., :3] / np.maximum(rgba[..., 3:], 1e-3)
    Image.fromarray(np.dstack([plain, rgba[..., 3] * 255]).clip(0, 255).astype(np.uint8), "RGBA").save(file)


def title(frame: np.ndarray, path: str, t: float, start: float, end: float, y: float = 0.37, wide: float = 0.62, under: str = "", later: float = 0.9) -> None:
    """The logo comes up from a line of light, as from behind the horizon; then a few words under it."""
    if not start <= t <= end:
        return
    h, w = frame.shape[:2]
    s = h / 1080
    sprite = logo(path, round(w * wide) // 2 * 2)
    tall = sprite.rgba.shape[0] - 2 * (round(w * wide) // 2 * 2 // 24)
    leaving = min(1.0, max(0.0, (end - t) / 0.35))
    come = out(t, start + 0.12, 0.95)
    floor = h * y + tall / 2 + 8 * s
    glow = out(t, start, 0.35) * (1 - out(t, start + 0.7, 1.1))
    if glow > 0.004:
        reach = w * wide * (0.12 + 0.46 * out(t, start, 0.7))
        streak(frame, w / 2, floor, reach, 22 * s, glow * leaving)
    sprite.onto(frame, w / 2, h * y + (1 - come) * tall * 1.12, leaving * min(1, come * 3), None if come > 0.999 else (0, floor + (come > 0.98) * h))
    sweep(frame, sprite, w / 2, h * y, out(t, start + 0.75, 1.3), leaving * (come > 0.97))
    if under and t >= start + later:
        sentence(frame, under, t, start + later, end, (h * y + tall / 2 + 84 * s) / h, 5)


def streak(frame: np.ndarray, u: float, v: float, reach: float, thick: float, alpha: float) -> None:
    """A line of light, bright in its middle, gone at its ends."""
    x0, x1, y0, y1 = max(0, round(u - reach)), min(frame.shape[1], round(u + reach)), max(0, round(v - thick * 3)), min(frame.shape[0], round(v + thick * 3))
    if x0 >= x1 or y0 >= y1:
        return
    across = np.clip(1 - np.abs(np.arange(x0, x1) - u) / reach, 0, 1) ** 1.2
    d = np.abs(np.arange(y0, y1) + 0.5 - v) / thick
    core, halo = np.exp(-(d * 9) ** 2), np.exp(-(d * 1.4) ** 2) * 0.42
    light = np.array((255, 236, 214)) * core[:, None, None] + np.array((255, 160, 104)) * halo[:, None, None]
    part = frame[y0:y1, x0:x1]
    part[:] = (part + light * across[None, :, None] * alpha + 0.5).clip(0, 255).astype(np.uint8)


def sweep(frame: np.ndarray, sprite: Sprite, x: float, y: float, u: float, alpha: float) -> None:
    """A gleam that runs over the logo once."""
    if not 0.01 < u < 0.995 or alpha <= 0:
        return
    h, w = sprite.rgba.shape[:2]
    x0, y0 = round(x - sprite.dx), round(y - sprite.dy)
    if x0 < 0 or y0 < 0 or x0 + w > frame.shape[1] or y0 + h > frame.shape[0]:
        return
    lit = (sprite.rgba[..., :3].max(-1) > 120).astype(np.float32)
    at = (np.arange(w)[None] + (np.arange(h)[:, None] - h / 2) * 0.55) / w - (u * 1.3 - 0.15)
    gleam = np.exp(-(at / 0.035) ** 2) * lit * 105 * alpha * (1 - u * 0.4)
    part = frame[y0:y0 + h, x0:x0 + w]
    part[:] = (part + gleam[..., None]).clip(0, 255).astype(np.uint8)
