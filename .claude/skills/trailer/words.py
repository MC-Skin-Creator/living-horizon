"""What is written over the pictures: sentences, labels that stay on what they name, the distance
gauge, the logo. Sizes are given for a picture 1440 high and follow any other."""
from __future__ import annotations

import math
from functools import lru_cache
from pathlib import Path

import cv2
import numpy as np
from PIL import Image, ImageDraw, ImageFont

FONTS = (Path.home() / "AppData/Local/Microsoft/Windows/Fonts", Path("C:/Windows/Fonts"))
FACE = "Manrope-VariableFont_wght.ttf"
# The logo's own colours, from its top to its foot.
DAWN = np.array([(0.0, 112, 134, 226), (0.4, 196, 152, 198), (0.6, 232, 156, 152), (0.8, 255, 157, 100), (1.0, 255, 192, 120)], float)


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


@lru_cache(None)
def font(weight: int, size: int) -> ImageFont.FreeTypeFont:
    for folder in FONTS:
        if (folder / FACE).exists():
            face = ImageFont.truetype(str(folder / FACE), size)
            face.set_variation_by_axes([weight])
            return face
    raise SystemExit(f"the font {FACE} is not installed")


class Sprite:
    """A picture with its own transparency, colours already multiplied by it; its middle or corner is where it is put."""

    def __init__(self, rgba: np.ndarray, dx: float = 0, dy: float = 0):
        self.rgba, self.dx, self.dy = rgba.astype(np.float32), dx, dy

    def onto(self, frame: np.ndarray, x: float, y: float, alpha: float = 1.0, crop: tuple[float, float] | None = None) -> None:
        """Lays it over the frame, its anchor at x, y; crop keeps the part between two heights of the frame."""
        if alpha <= 0.003:
            return
        sprite, x, y = self.rgba, x - self.dx, y - self.dy
        ix, iy = math.floor(x), math.floor(y)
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


@lru_cache(4096)
def text(words: str, size: float, weight: int = 700, colour: tuple | str = (255, 255, 255), shadow: float = 1.0) -> Sprite:
    """A run of words, its anchor the left end of its baseline; "dawn" gives it the logo's colours."""
    size = max(4, round(size))
    face = font(weight, size)
    ascent, descent = face.getmetrics()
    pad = round(size * 0.7)
    w, h = math.ceil(face.getlength(words)) + 2 * pad, ascent + descent + 2 * pad
    mask = Image.new("L", (w, h))
    ImageDraw.Draw(mask).text((pad, pad), words, font=face, fill=255)
    a = np.asarray(mask).astype(np.float32) / 255
    if colour == "dawn":
        # From the capitals' top to the baseline.
        u = (np.arange(h) - (pad + ascent - size * 0.74)) / (size * 0.76)
        rgb = np.broadcast_to(dawn(np.clip(u * 0.9 + 0.08, 0, 1))[:, None], (h, w, 3))
    else:
        rgb = np.broadcast_to(np.array(colour, np.float32), (h, w, 3))
    # Dark around the letters, close and wide: read over snow as over a night sky.
    near = cv2.GaussianBlur(a, (0, 0), size * 0.045 + 0.5)
    wide = cv2.GaussianBlur(a, (0, 0), size * 0.24 + 0.5)
    dark = np.clip((near * 0.42 + wide * 0.62) * shadow, 0, 0.8)
    alpha = a + dark * (1 - a)
    return Sprite(np.dstack([rgb * a[..., None], alpha]), pad, pad + ascent)


def wordmark(name: str, file: Path) -> None:
    """A name in the logo's colours, as a picture of its own."""
    rgba = text(name, 420, 800, "dawn", 0).rgba
    plain = rgba[..., :3] / np.maximum(rgba[..., 3:], 1e-3)
    Image.fromarray(np.dstack([plain, rgba[..., 3] * 255]).clip(0, 255).astype(np.uint8), "RGBA").save(file)


def width(words: str, size: float, weight: int = 700) -> float:
    return font(weight, max(4, round(size))).getlength(words)


@lru_cache(None)
def pieces(sentence: str, size: float, weight: int) -> tuple[list[tuple[Sprite, float]], float]:
    """The words of a sentence and where each starts; those between stars in the logo's colours."""
    found, x, bright = [], 0.0, False
    space = width("n n", size, weight) - 2 * width("n", size, weight)
    for word in sentence.split(" "):
        opens = word.startswith("*")
        bright = bright or opens
        plain = word.strip("*") if not word.endswith("*.") else word.strip("*").rstrip("*.") + "."
        plain = plain.replace("*", "")
        found.append((text(plain, size, weight, "dawn" if bright else (255, 255, 255)), x))
        if "*" in word[1:]:
            bright = False
        x += width(plain, size, weight) + space
    return found, x - space


WHERE = {"low": 0.862, "middle": 0.545, "high": 0.165}


def sentence(frame: np.ndarray, words: str, t: float, start: float, end: float, where: str = "low", size: float = 1.0,
             weight: int = 700, middle: float = 0.5) -> None:
    """Words that rise into place one after the other; seconds of the shot."""
    if not start - 0.02 <= t <= end:
        return
    s = frame.shape[0] / 1440
    run, total = pieces(words, 88 * size * s, weight)
    x0, base = frame.shape[1] * middle - total / 2, frame.shape[0] * WHERE[where]
    leaving = min(1.0, max(0.0, (end - t) / 0.22))
    for k, (sprite, x) in enumerate(run):
        come = out(t, start + 0.055 * k, 0.5)
        sprite.onto(frame, x0 + x, base + (1 - come) * 46 * s * size - (1 - leaving) * 14 * s, min(1, come * 1.4) * leaving)


def scrim(frame: np.ndarray, strength: float, where: str = "low") -> None:
    """The picture a little darker under the words, more towards its edge."""
    if strength <= 0.004:
        return
    h, w = frame.shape[:2]
    if where == "left":
        n = round(w * 0.3)
        ramp = np.linspace(1, 0, n, dtype=np.float32)
        frame[:, :n] = (frame[:, :n] * (1 - strength * ramp * ramp * (3 - 2 * ramp))[None, :, None] + 0.5).astype(np.uint8)
        return
    n = round(h * 0.36)
    ramp = np.linspace(0, 1, n, dtype=np.float32)
    ramp = 1 - strength * ramp * ramp * (3 - 2 * ramp)
    rows = slice(h - n, h) if where == "low" else slice(0, n)
    part = frame[rows]
    part[:] = (part * (ramp if where == "low" else ramp[::-1])[:, None, None] + 0.5).astype(np.uint8)


UNIT = {"en": ("block", "blocks", ","), "fr": ("bloc", "blocs", "\u202f")}


def blocks(distance: float, language: str) -> str:
    one, many, mark = UNIT[language]
    n = round(distance)
    return f"{n:,}".replace(",", mark if mark != "\u202f" else "\u00a0") + " " + (one if n <= 1 else many)


def label(frame: np.ndarray, words: str, u: float, v: float, distance: float | None, t: float, start: float, end: float,
          language: str, side: int = 1, stem: float = 92) -> None:
    """A pin on what is at u, v: a stem that grows, then its name and how far it is."""
    if not start <= t <= end or not (-0.2 * frame.shape[1] < u < 1.2 * frame.shape[1]):
        return
    s = frame.shape[0] / 1440
    grow, seen = out(t, start, 0.3), shown(t, start + 0.12, end, 0.35, 0.18)
    leaving = min(1.0, max(0.0, (end - t) / 0.18))
    top = v - stem * s * grow
    line(frame, (u, v), (u, top), 3.2 * s, leaving)
    dot(frame, u, v, 7.5 * s * grow, leaving)
    # Smaller than a sentence, and often over a bright cloud: more dark round them.
    name = text(words, 50 * s, 750, shadow=1.3)
    room, x = 20 * s, u
    long = width(words, 50 * s, 750)
    x = u + room if side > 0 else u - room - long
    slide = (1 - seen) * 26 * s * side
    name.onto(frame, x - slide, top + 34 * s, seen)
    if distance is not None:
        far = blocks(distance, language)
        at = x if side > 0 else u - room - width(far, 38 * s, 650)
        text(far, 38 * s, 650, (255, 230, 206), 1.6).onto(frame, at - slide, top + 82 * s, seen)


def small(frame: np.ndarray, words: str, t: float, start: float, end: float, y: float, size: float = 1.0) -> None:
    """A line of small print, in the middle."""
    seen = shown(t, start, end, 0.6, 0.3)
    if seen <= 0.003:
        return
    s = frame.shape[0] / 1440
    text(words, 36 * size * s, 600, (232, 236, 244)).onto(frame, frame.shape[1] / 2 - width(words, 36 * size * s, 600) / 2, frame.shape[0] * y + (1 - seen) * 12 * s, seen * 0.92)


def line(frame: np.ndarray, a, b, thick: float, alpha: float = 1.0, colour=(255, 255, 255)) -> None:
    """A straight, upright or level line, soft at its edges, with a dark rim."""
    x0, x1, y0, y1 = min(a[0], b[0]) - thick / 2, max(a[0], b[0]) + thick / 2, min(a[1], b[1]) - thick / 2, max(a[1], b[1]) + thick / 2
    pad = 3 + thick
    ix0, iy0, ix1, iy1 = math.floor(x0 - pad), math.floor(y0 - pad), math.ceil(x1 + pad), math.ceil(y1 + pad)
    ix0, iy0, ix1, iy1 = max(ix0, 0), max(iy0, 0), min(ix1, frame.shape[1]), min(iy1, frame.shape[0])
    if ix0 >= ix1 or iy0 >= iy1 or alpha <= 0.003:
        return
    x, y = np.arange(ix0, ix1) + 0.5, np.arange(iy0, iy1) + 0.5
    inside = lambda grow, soft: (np.clip(np.minimum(x - x0, x1 - x) / soft + 0.5 + grow / soft, 0, 1)[None]
                                 * np.clip(np.minimum(y - y0, y1 - y) / soft + 0.5 + grow / soft, 0, 1)[:, None])
    body, rim = inside(0, 1.0), inside(thick * 0.5, thick + 1) * 0.4
    cover = (body + rim * (1 - body)) * alpha
    part = frame[iy0:iy1, ix0:ix1]
    part[:] = (part * (1 - cover[..., None]) + np.array(colour, float) * (body * alpha)[..., None] + 0.5).clip(0, 255).astype(np.uint8)


def dot(frame: np.ndarray, u: float, v: float, radius: float, alpha: float = 1.0, colour=(255, 255, 255)) -> None:
    if radius < 0.3 or alpha <= 0.003:
        return
    r = math.ceil(radius * 1.8 + 2)
    x0, x1, y0, y1 = max(0, math.floor(u) - r), min(frame.shape[1], math.ceil(u) + r), max(0, math.floor(v) - r), min(frame.shape[0], math.ceil(v) + r)
    if x0 >= x1 or y0 >= y1:
        return
    d = np.hypot(np.arange(x0, x1) + 0.5 - u, (np.arange(y0, y1) + 0.5 - v)[:, None])
    body, rim = np.clip(radius - d + 0.5, 0, 1), np.clip((radius * 1.7 - d) / (radius * 0.7), 0, 1) * 0.35
    cover = (body + rim * (1 - body)) * alpha
    part = frame[y0:y1, x0:x1]
    part[:] = (part * (1 - cover[..., None]) + np.array(colour, float) * (body * alpha)[..., None] + 0.5).clip(0, 255).astype(np.uint8)


def gauge(frame: np.ndarray, distance: float, stops: list[tuple[float, str, int]], most: float, t: float, start: float, end: float, language: str) -> None:
    """How far one is, on a line from the first block to the last, each ten times as far as the one before
    a step on; the stops are passed one after the other and stay lit."""
    seen = shown(t, start, end, 0.6, 0.25)
    if seen <= 0.003:
        return
    s, (h, w) = frame.shape[0] / 1440, frame.shape[:2]
    left, right, y = w * 0.2, w * 0.8, h * 0.905
    place = lambda d: left + (right - left) * math.log(max(d, 4) / 4) / math.log(most / 4)
    line(frame, (left, y), (left + (right - left) * out(t, start, 0.8), y), 4 * s, 0.32 * seen)
    now = place(min(distance, most))
    if now - left > 1:
        bar(frame, left, now, y, 8 * s, seen)
    dot(frame, now, y, 13 * s, seen)
    size = 33 * s
    for far, words, side in stops:
        x, passed = place(far), distance >= far
        line(frame, (x, y - 15 * s), (x, y + (62 if passed else 15) * s), 3.5 * s, seen * (1 if passed else 0.45))
        # Said as it is passed, to the side with room for it.
        if passed:
            text(words, size, 650).onto(frame, x + 14 * s if side > 0 else x - 14 * s - width(words, size, 650), y + 60 * s, seen)
    figure = blocks(distance, language)
    size = 104 * s
    text(figure, size, 750).onto(frame, w / 2 - width(blocks(round(distance), language), size, 750) / 2, y - 62 * s, seen)


def bar(frame: np.ndarray, x0: float, x1: float, y: float, thick: float, alpha: float) -> None:
    """The way already gone, from the logo's blue to its orange."""
    a, b, c, d = round(x0), round(x1), round(y - thick / 2), round(y + thick / 2)
    if a >= b:
        return
    colours = dawn(np.linspace(0, 1, b - a))[None]
    part = frame[c:d, a:b]
    part[:] = (part * (1 - alpha) + colours * alpha + 0.5).clip(0, 255).astype(np.uint8)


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
        _under(frame, under, t, start + later, end, h * y + tall / 2 + 128 * s, s)


def _under(frame, words, t, start, end, base, s) -> None:
    run, total = pieces(words, 66 * s, 650)
    leaving = min(1.0, max(0.0, (end - t) / 0.3))
    for k, (sprite, x) in enumerate(run):
        come = out(t, start + 0.06 * k, 0.55)
        sprite.onto(frame, frame.shape[1] / 2 - total / 2 + x, base + (1 - come) * 34 * s, min(1, come * 1.4) * leaving)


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


def names(frame: np.ndarray, heading: str, listed: list[str], now: int, since: float, t: float, start: float, end: float) -> None:
    """A list down the left side, the one on screen lit: what draws the picture now."""
    seen = shown(t, start, end, 0.4, 0.25)
    if seen <= 0.003:
        return
    s, h = frame.shape[0] / 1440, frame.shape[0]
    scrim(frame, 0.5 * seen, "left")
    step, x = 84 * s, 150 * s
    y0 = h * 0.5 - step * (len(listed) - 1) / 2 + 18 * s
    text(heading, 40 * s, 650, (214, 222, 236)).onto(frame, x, y0 - 100 * s, seen)
    for i, words in enumerate(listed):
        lit = out(since, 0, 0.3) if i == now else (1 - out(since, 0, 0.3) if i == now - 1 else 0)
        come = out(t, start + 0.05 * i, 0.45)
        if lit > 0.01:
            c, d = round(y0 + i * step - 37 * s), round(y0 + i * step + 9 * s)
            part = frame[c:d, round(x - 34 * s):round(x - 26 * s)]
            part[:] = (part * (1 - lit * seen) + dawn(np.linspace(0, 1, d - c))[:, None] * lit * seen + 0.5).clip(0, 255).astype(np.uint8)
        shift = (1 - come) * -30 * s + lit * 10 * s
        if lit < 0.99:
            text(words, 56 * s, 700, (206, 212, 226)).onto(frame, x + shift, y0 + i * step, seen * come * 0.7 * (1 - lit))
        if lit > 0.01:
            text(words, 56 * s, 700).onto(frame, x + shift, y0 + i * step, seen * come * lit)
