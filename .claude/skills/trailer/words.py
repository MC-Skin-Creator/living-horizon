"""What is written over the pictures, in the game's own letters: sentences, plates that stay on what
they name, the game's sliders, the mods' logos, the film's own. Sizes are in pixels of a picture 1440
high, where a letter's own pixels are always whole ones, and follow any other height."""
from __future__ import annotations

import io
import json
import math
import zipfile
from functools import lru_cache

import cv2
import numpy as np
from PIL import Image

# The logo's own colours, from its top to its foot.
DAWN = np.array([(0.0, 112, 134, 226), (0.4, 196, 152, 198), (0.6, 232, 156, 152), (0.8, 255, 157, 100), (1.0, 255, 192, 120)], float)
WHITE = (255, 255, 255)
# How many pixels wide a letter's pixel is: a sentence, a name, how far it is, small print, the game's widgets.
SAID, NAMED, FAR, PRINT, WIDGET = 8, 5, 4, 4, 5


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
        """Lays it over the frame, its anchor at x, y; crop keeps the part between two heights of the frame."""
        if alpha <= 0.003:
            return
        sprite, x, y = self.rgba, x - self.dx, y - self.dy
        ix, iy = math.floor(x + 0.02), math.floor(y + 0.02)
        fx, fy = x - ix, y - iy
        if fx > 0.02 or fy > 0.02:
            h, w = sprite.shape[:2]
            sprite = cv2.warpAffine(sprite, np.float32([[1, 0, fx], [0, 1, fy]]), (w + 1, h + 1))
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


def sized(rgba: np.ndarray, s: float) -> np.ndarray:
    """A picture drawn for a height of 1440, at another one: its pixels stay square."""
    if s == 1:
        return rgba
    h, w = round(rgba.shape[0] * s), round(rgba.shape[1] * s)
    return cv2.resize(rgba, (max(1, w), max(1, h)), interpolation=cv2.INTER_AREA if s < 1 else cv2.INTER_LINEAR)


@lru_cache(4096)
def text(words: str, pixel: int, colour: tuple | str = WHITE, s: float = 1.0, shadow: float = 1.0) -> Sprite:
    """A run of words, its anchor the left end of the line it stands on; "dawn" gives it the logo's colours, a row
    of pixels each. With the game's own shadow, one of its pixels away, and a faint one around for bright skies."""
    run = letters(words)
    rows = run.shape[0]
    if colour == "dawn":
        # From the capitals' top to the line.
        rgb = np.broadcast_to(dawn(np.clip((np.arange(rows) - (OVER - 7) + 0.5) / 7, 0, 1))[:, None], (*run.shape, 3))
    else:
        rgb = np.broadcast_to(np.array(colour, np.float32), (*run.shape, 3))
    # A margin of letters' pixels that is a whole number of pixels at any height the film is made in.
    pad = 8
    ink = np.pad(run, pad).astype(np.float32)
    lit = np.pad(rgb, ((pad, pad), (pad, pad), (0, 0)), mode="edge")
    under = np.roll(ink, (1, 1), (0, 1)) * (1 - ink)
    colours = lit * ink[..., None] + np.roll(lit, (1, 1), (0, 1)) / 4 * under[..., None]
    solid = np.maximum(ink, under)
    big = lambda a: np.repeat(np.repeat(a, pixel, 0), pixel, 1)
    colours, solid = big(colours), big(solid)
    around = cv2.GaussianBlur(solid, (0, 0), 2.4 * pixel) * 0.62 + cv2.GaussianBlur(solid, (0, 0), 0.9 * pixel) * 0.3
    alpha = solid + np.clip(around * shadow, 0, 0.75) * (1 - solid)
    return Sprite(sized(np.dstack([colours, alpha]), s), pad * pixel * s, (pad + OVER) * pixel * s)


def width(words: str, pixel: int, s: float = 1.0) -> float:
    return long(words) * pixel * s


@lru_cache(None)
def pieces(sentence: str, pixel: int, s: float) -> tuple[list[tuple[Sprite, float]], float]:
    """The words of a sentence and where each starts; those between stars in the logo's colours."""
    found, x, bright = [], 0, False
    for word in sentence.split(" "):
        bright = bright or word.startswith("*")
        plain = word.replace("*", "")
        if plain:
            found.append((text(plain, pixel, "dawn" if bright else WHITE, s), x * pixel * s))
            x += long(plain) + 1 + SPACES[" "]
        if "*" in word[1:]:
            bright = False
    return found, (x - 1 - SPACES[" "]) * pixel * s


def fitting(sentence: str, pixel: int, room: float) -> int:
    """The size asked for, or the largest whole one the line fits its room with, of a picture 2560 wide."""
    return max(3, min(pixel, int(2560 * room / max(1, long(sentence.replace("*", ""))))))


WHERE = {"low": 0.862, "middle": 0.545, "high": 0.165}


def sentence(frame: np.ndarray, words: str, t: float, start: float, end: float, where: str | float = "low", size: float = 1.0, middle: float = 0.5) -> None:
    """Words that rise into place one after the other; seconds of the shot."""
    if not start - 0.02 <= t <= end:
        return
    s = frame.shape[0] / 1440
    pixel = fitting(words, round(SAID * size), 0.9)
    run, total = pieces(words, pixel, s)
    x0, base = round(frame.shape[1] * middle - total / 2), round(frame.shape[0] * WHERE.get(where, where))
    leaving = min(1.0, max(0.0, (end - t) / 0.22))
    for k, (sprite, x) in enumerate(run):
        come = out(t, start + 0.055 * k, 0.5)
        rise = (1 - come) * 6 * pixel * s
        sprite.onto(frame, x0 + x, base + (rise if come < 0.999 else 0) - (1 - leaving) * 14 * s, min(1, come * 1.4) * leaving)


def scrim(frame: np.ndarray, strength: float, where: str = "low") -> None:
    """The picture a little darker under the words, more towards its edge."""
    if strength <= 0.004:
        return
    h, w = frame.shape[:2]
    if where == "left":
        n = round(w * 0.42)
        ramp = np.linspace(1, 0, n, dtype=np.float32)
        frame[:, :n] = (frame[:, :n] * (1 - strength * ramp * ramp * (3 - 2 * ramp))[None, :, None] + 0.5).astype(np.uint8)
        return
    n = round(h * 0.36)
    ramp = np.linspace(0, 1, n, dtype=np.float32)
    ramp = 1 - strength * ramp * ramp * (3 - 2 * ramp)
    rows = slice(h - n, h) if where == "low" else slice(0, n)
    part = frame[rows]
    part[:] = (part * (ramp if where == "low" else ramp[::-1])[:, None, None] + 0.5).astype(np.uint8)


UNIT = {"en": ("block", "blocks", ","), "fr": ("bloc", "blocs", "\u00a0")}


def blocks(distance: float, language: str) -> str:
    one, many, mark = UNIT[language]
    n = round(distance)
    return f"{n:,}".replace(",", mark) + " " + (one if n <= 1 else many)


def label(frame: np.ndarray, words: str, u: float, v: float, distance: float | None, t: float, start: float, end: float,
          language: str, side: int = 1, stem: float = 92) -> None:
    """A pin on what is at u, v: a stem that grows, then a plate as the game's name tags have, with a name and how far it is."""
    if not start <= t <= end or not (-0.2 * frame.shape[1] < u < 1.2 * frame.shape[1]):
        return
    s = frame.shape[0] / 1440
    grow, seen = out(t, start, 0.3), shown(t, start + 0.12, end, 0.35, 0.18)
    leaving = min(1.0, max(0.0, (end - t) / 0.18))
    top = v - stem * s * grow
    line(frame, (u, v), (u, top), 4 * s, leaving)
    far = blocks(distance, language) if distance is not None else ""
    wide = max(width(words, NAMED, s), width(far, FAR, s) if far else 0)
    room, tall = 14 * s, (NAMED * 7 + (FAR * 7 + 20 if far else 0)) * s
    left = u + (18 * s if side > 0 else -18 * s - wide - 2 * room) - (1 - seen) * 26 * s * side
    plate(frame, left, top - 6 * s, left + wide + 2 * room, top - 6 * s + tall + 2 * room, 0.42 * seen)
    x = lambda one: left + room + (0 if side > 0 else wide - one)
    text(words, NAMED, WHITE, s, 0.35).onto(frame, x(width(words, NAMED, s)), top - 6 * s + room + NAMED * 7 * s, seen)
    if far:
        text(far, FAR, (255, 214, 160), s, 0.35).onto(frame, x(width(far, FAR, s)), top - 6 * s + room + tall, seen)
    square(frame, u, v, 15 * s * grow, leaving)


def plate(frame: np.ndarray, x0: float, y0: float, x1: float, y1: float, alpha: float) -> None:
    """The dark glass behind a name."""
    box(frame, x0, y0, x1, y1, (0, 0, 0), alpha)


def box(frame: np.ndarray, x0: float, y0: float, x1: float, y1: float, colour, alpha: float) -> None:
    """A rectangle whose edges fall between pixels as they come."""
    ix0, iy0, ix1, iy1 = max(0, math.floor(x0)), max(0, math.floor(y0)), min(frame.shape[1], math.ceil(x1)), min(frame.shape[0], math.ceil(y1))
    if ix0 >= ix1 or iy0 >= iy1 or alpha <= 0.003:
        return
    x, y = np.arange(ix0, ix1), np.arange(iy0, iy1)
    cover = (np.clip(np.minimum(x + 1, x1) - np.maximum(x, x0), 0, 1)[None] * np.clip(np.minimum(y + 1, y1) - np.maximum(y, y0), 0, 1)[:, None] * alpha)[..., None]
    part = frame[iy0:iy1, ix0:ix1]
    part[:] = (part * (1 - cover) + np.array(colour, float) * cover + 0.5).clip(0, 255).astype(np.uint8)


def small(frame: np.ndarray, words: str, t: float, start: float, end: float, y: float, size: float = 1.0, x: float | None = None) -> None:
    """A line of small print, in the middle or from a place on."""
    seen = shown(t, start, end, 0.6, 0.3)
    if seen <= 0.003:
        return
    s, pixel = frame.shape[0] / 1440, max(2, round(PRINT * size))
    left = round(frame.shape[1] / 2 - width(words, pixel, s) / 2) if x is None else round(frame.shape[1] * x)
    come = (1 - seen) * 12 * s if seen < 0.999 else 0
    text(words, pixel, (236, 240, 248), s).onto(frame, left, round(frame.shape[0] * y) + come, seen * 0.95)


def line(frame: np.ndarray, a, b, thick: float, alpha: float = 1.0, colour=WHITE) -> None:
    """A straight, upright or level line, with the game's shadow beside it."""
    x0, x1, y0, y1 = min(a[0], b[0]) - thick / 2, max(a[0], b[0]) + thick / 2, min(a[1], b[1]), max(a[1], b[1])
    box(frame, x0 + thick, y0 + thick, x1 + thick, y1 + thick, (0, 0, 0), 0.45 * alpha)
    box(frame, x0, y0, x1, y1, colour, alpha)


def square(frame: np.ndarray, u: float, v: float, side: float, alpha: float = 1.0, colour=WHITE) -> None:
    """The point a stem stands on: one large pixel."""
    r = side / 2
    box(frame, u - r + side / 4, v - r + side / 4, u + r + side / 4, v + r + side / 4, (0, 0, 0), 0.45 * alpha)
    box(frame, u - r, v - r, u + r, v + r, colour, alpha)


def counter(frame: np.ndarray, distance: float, t: float, start: float, end: float, language: str) -> None:
    """How far one is, in large figures."""
    seen = shown(t, start, end, 0.6, 0.25)
    if seen <= 0.003:
        return
    s, (h, w) = frame.shape[0] / 1440, frame.shape[:2]
    figure = blocks(distance, language)
    # The figures change every frame: each at its own place, so that none of them trembles.
    digits, unit = figure.rsplit(" ", 1)
    pixel = 13
    total = width(figure, pixel, s)
    x = round(w / 2 - total / 2)
    for letter in digits:
        text(letter, pixel, WHITE, s).onto(frame, x, round(h * 0.93), seen) if letter not in SPACES else None
        x += advance(letter) * pixel * s
    text(unit, pixel, "dawn", s).onto(frame, x + SPACES[" "] * pixel * s, round(h * 0.93), seen)


# --- The game's sliders -------------------------------------------------------------------------


def nine(name: str, wide: int, tall: int, left: int, top: int, right: int, bottom: int) -> np.ndarray:
    """One of the game's widgets at another size, as the game stretches it: its edges stay as they are."""
    a = texture(f"gui/sprites/widget/{name}")
    h, w = a.shape[:2]
    xs = np.r_[np.arange(left), left + np.arange(wide - left - right) % (w - left - right), np.arange(w - right, w)]
    ys = np.r_[np.arange(top), top + np.arange(tall - top - bottom) % (h - top - bottom), np.arange(h - bottom, h)]
    return a[ys][:, xs]


@lru_cache(256)
def slider(caption: str, wide: int, at: float, s: float, lit: bool = False, pixel: int = WIDGET) -> Sprite:
    """A slider of the game's video settings, its handle at 0 to 1; its anchor is its middle."""
    over = "_highlighted" if lit else ""
    a = nine("slider", wide, 20, 1, 1, 1, 1).copy()
    x = round(at * (wide - 8))
    handle = nine(f"slider_handle{over}", 8, 20, 2, 2, 2, 3)
    solid = handle[..., 3:] > 127
    a[:, x:x + 8] = np.where(solid, handle, a[:, x:x + 8])
    rgba = a.astype(np.float32)
    # The words over the handle, as in the game: white, their shadow a pixel away.
    run = letters(caption)
    x0, y0 = (wide - run.shape[1]) // 2, 6 - (OVER - 7)
    for dx, colour in ((1, 63), (0, 255)):
        rows, cols = np.nonzero(run)
        rgba[rows + y0 + dx, np.clip(cols + x0 + dx, 0, wide - 1)] = (colour, colour, colour, 255)
    rgba[..., 3] /= 255
    rgba[..., :3] *= rgba[..., 3:]
    big = np.repeat(np.repeat(rgba, pixel, 0), pixel, 1)
    pad = 8 * pixel
    big = np.pad(big, ((pad, pad), (pad, pad), (0, 0)))
    big[..., 3] += cv2.GaussianBlur(big[..., 3], (0, 0), 14) * 0.5 * (1 - big[..., 3])
    return Sprite(sized(big, s), big.shape[1] * s / 2, big.shape[0] * s / 2)


def sliders(frame: np.ndarray, listed: list[dict], y: float, t: float, start: float, end: float, language: str) -> None:
    """The game's sliders, side by side: each its words and, by the second, where its handle is."""
    seen = shown(t, start, end, 0.5, 0.3)
    if seen <= 0.003:
        return
    s = frame.shape[0] / 1440
    total = sum(one["wide"] for one in listed) + 10 * (len(listed) - 1)
    x = -total / 2
    for one in listed:
        caption, at, lit = one["shows"](t, language)
        middle = frame.shape[1] / 2 + (x + one["wide"] / 2) * WIDGET * s
        slider(caption, one["wide"], round(at * (one["wide"] - 8)) / (one["wide"] - 8), s, lit).onto(
            frame, round(middle), round(frame.shape[0] * y) + (round((1 - seen) * 30 * s) if seen < 0.999 else 0), seen)
        x += one["wide"] + 10


# --- Logos --------------------------------------------------------------------------------------


@lru_cache(None)
def icon(file: str, inside: str, tall: int) -> Sprite | None:
    """A mod's own logo, from its own file, or a picture; its anchor is its middle."""
    try:
        data = zipfile.ZipFile(file).read(inside) if inside else open(file, "rb").read()
    except (OSError, KeyError):
        return None
    image = Image.open(io.BytesIO(data)).convert("RGBA")
    a = premultiplied(image)
    wide = max(1, round(a.shape[1] * tall / a.shape[0]))
    # Small ones are drawn by the pixel and stay so.
    a = cv2.resize(a, (wide, tall), interpolation=cv2.INTER_AREA if a.shape[0] >= tall else cv2.INTER_NEAREST if a.shape[0] <= 64 else cv2.INTER_CUBIC)
    a = np.clip(a, 0, (255, 255, 255, 1)).astype(np.float32)
    pad = max(4, tall // 5)
    a = np.pad(a, ((pad, pad), (pad, pad), (0, 0)))
    a[..., 3] += cv2.GaussianBlur(a[..., 3], (0, 0), tall / 16) * 0.55 * (1 - a[..., 3])
    return Sprite(a, a.shape[1] / 2, a.shape[0] / 2)


def badges(frame: np.ndarray, listed: list[tuple[str, tuple[str, str]]], y: float, t: float, start: float, end: float,
           tall: int = 190, step: int = 620, middle: float = 0.5) -> None:
    """Logos in a row, each with its name under it, one after the other: how tall they are, and from one to the next."""
    s, (h, w) = frame.shape[0] / 1440, frame.shape[:2]
    pixel = 6 if tall > 150 else 3
    for k, (name, (file, inside)) in enumerate(listed):
        seen = shown(t, start + min(0.18, 0.7 / len(listed)) * k, end, 0.5, 0.25)
        if seen <= 0.003:
            continue
        picture = icon(file, inside, round(tall * s))
        x = w * middle + (k - (len(listed) - 1) / 2) * step * s
        rise = (1 - seen) * 40 * s if seen < 0.999 else 0
        if picture:
            picture.onto(frame, round(x), round(h * y) + rise, seen)
        # A long name takes two lines.
        first, _, last = name.rpartition(" ")
        rows = [name] if width(name, pixel) < step * 0.94 or not first else [first, last]
        for i, row in enumerate(rows):
            text(row, pixel, WHITE, s).onto(frame, round(x - width(row, pixel, s) / 2), round(h * y + (tall / 2 + 14 + pixel * (10 + 10 * i)) * s) + rise, seen)


def names(frame: np.ndarray, heading: str, listed: list[tuple[str, tuple[str, str]]], now: int, since: float, t: float, start: float, end: float) -> None:
    """A list down the left side, each with its logo, the one on screen lit: what draws the picture now."""
    seen = shown(t, start, end, 0.4, 0.25)
    if seen <= 0.003:
        return
    s, h = frame.shape[0] / 1440, frame.shape[0]
    scrim(frame, 0.62 * seen, "left")
    step, x, size = 128 * s, 130 * s, round(92 * s)
    y0 = h * 0.53 - step * (len(listed) - 1) / 2
    text(heading, 5, (214, 222, 236), s).onto(frame, round(x), round(y0 - 108 * s), seen)
    for i, (words, (file, inside)) in enumerate(listed):
        lit = out(since, 0, 0.3) if i == now else (1 - out(since, 0, 0.3) if i == now - 1 else 0)
        come = out(t, start + 0.05 * i, 0.45)
        y = y0 + i * step
        shift = (1 - come) * -30 * s + lit * 14 * s
        if lit > 0.01:
            c, d = round(y - 46 * s), round(y + 46 * s)
            part = frame[c:d, round(x - 40 * s):round(x - 30 * s)]
            part[:] = (part * (1 - lit * seen) + dawn((np.arange(d - c) // max(1, round(8 * s))) * 8 * s / (d - c))[:, None] * lit * seen + 0.5).clip(0, 255).astype(np.uint8)
        picture = icon(file, inside, size)
        dim = 0.5 + 0.5 * lit
        if picture:
            picture.onto(frame, round(x + size / 2 + shift), round(y), seen * come * dim)
        text(words, 7, WHITE if lit > 0.5 else (206, 212, 226), s).onto(frame, round(x + size + 34 * s + shift), round(y + 7 * 7 * s / 2), seen * come * (0.62 + 0.38 * lit))


@lru_cache(None)
def logo(path: str, wide: int) -> Sprite:
    image = Image.open(path).convert("RGBA")
    image = Image.fromarray((premultiplied(image) * np.array([1, 1, 1, 255], np.float32)).clip(0, 255).astype(np.uint8), "RGBA")
    image = image.resize((wide, round(image.height * wide / image.width)), Image.LANCZOS)
    a = np.asarray(image).astype(np.float32)
    a[..., 3] /= 255
    pad = wide // 24
    a = np.pad(a, ((pad, pad), (pad, pad), (0, 0)))
    dark = cv2.GaussianBlur(a[..., 3], (0, 0), wide / 110) * 0.55
    a[..., 3] = a[..., 3] + dark * (1 - a[..., 3])
    return Sprite(a, a.shape[1] / 2, a.shape[0] / 2)


def wordmark(name: str, file) -> None:
    """A name in the logo's colours, as a picture of its own."""
    rgba = text(name, 40, "dawn", 1.0, 0).rgba
    plain = rgba[..., :3] / np.maximum(rgba[..., 3:], 1e-3)
    Image.fromarray(np.dstack([plain, rgba[..., 3] * 255]).clip(0, 255).astype(np.uint8), "RGBA").save(file)


def title(frame: np.ndarray, path: str, t: float, start: float, end: float, y: float = 0.37, wide: float = 0.62, under: str = "", later: float = 0.9) -> None:
    """The logo comes up from a line of light, as from behind the horizon; then a few words under it."""
    if not start <= t <= end:
        return
    h, w = frame.shape[:2]
    s = h / 1440
    sprite = logo(path, round(w * wide) // 2 * 2)
    tall = sprite.rgba.shape[0] - 2 * (round(w * wide) // 2 * 2 // 24)
    leaving = min(1.0, max(0.0, (end - t) / 0.35))
    come = out(t, start + 0.12, 0.95)
    floor = h * y + tall / 2 + 10 * s
    glow = out(t, start, 0.35) * (1 - out(t, start + 0.7, 1.1))
    if glow > 0.004:
        reach = w * wide * (0.12 + 0.46 * out(t, start, 0.7))
        streak(frame, w / 2, floor, reach, 30 * s, glow * leaving)
    sprite.onto(frame, w / 2, h * y + (1 - come) * tall * 1.12, leaving * min(1, come * 3), None if come > 0.999 else (0, floor + (come > 0.98) * h))
    sweep(frame, sprite, w / 2, h * y, out(t, start + 0.75, 1.3), leaving * (come > 0.97))
    if under and t >= start + later:
        run, total = pieces(under, 6, s)
        going = min(1.0, max(0.0, (end - t) / 0.3))
        base = round(h * y + tall / 2 + 112 * s)
        for k, (word, x) in enumerate(run):
            up = out(t, start + later + 0.06 * k, 0.55)
            word.onto(frame, round(w / 2 - total / 2) + x, base + ((1 - up) * 34 * s if up < 0.999 else 0), min(1, up * 1.4) * going)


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
