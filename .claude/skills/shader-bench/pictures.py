"""The shader bench's eyes: numbers and sheets worked out of a run's pictures."""
from __future__ import annotations

import html
import json
import math
import re
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "regression-bench"))
import bench  # noqa: E402
from scene import HEIGHT, PLAIN, STUDIO, STUDIO_STEP, STUDIO_X, STUDIO_Z, VIEWS  # noqa: E402


def load(path: Path):
    with Image.open(path) as image:
        return np.asarray(image.convert("RGB"), dtype=np.float32)


def differs(a, b, by: float = 12):
    return np.abs(a - b).max(axis=2) > by


def grown(mask, by: int):
    """A mask widened by so many pixels on every side."""
    image = Image.fromarray((mask * 255).astype(np.uint8)).filter(ImageFilter.MaxFilter(2 * by + 1))
    return np.asarray(image) > 0


def luma(a):
    return a @ np.array([0.2126, 0.7152, 0.0722], dtype=np.float32)


def places(width: int) -> list[tuple[str, int, int]]:
    """Each mob of the studio and the columns of the picture it stands in."""
    x0, z0 = VIEWS["studio"]["at"][0], VIEWS["studio"]["at"][2]
    focal = HEIGHT / 2 / math.tan(math.radians(VIEWS["studio"]["fov"] / 2)) / (STUDIO_Z + 0.5 - z0)
    found = []
    for n, name in enumerate([kind for kind, _ in STUDIO] + ["offline player"]):
        # Facing south (+z), east (+x) is on the left.
        middle = width / 2 - (STUDIO_X + n * STUDIO_STEP + 0.5 - x0) * focal
        found.append((name, max(0, int(middle - 1.9 * focal)), min(width, int(middle + 1.9 * focal))))
    return found


def against(here, off, game, mask) -> dict:
    """A state's drawing of some mobs: the share of their pixels it drew, and how far from the game's own."""
    told = {"seen": round(float(differs(here, off, 8)[mask].mean()), 3)}
    if game is not None:
        told["error"] = round(float(np.abs(here - game)[mask].mean()), 1)
        told["light"] = round(float(luma(here)[mask].mean() / max(1, luma(game)[mask].mean())), 2)
    return told


def measure(run: Path, pack: str) -> dict:
    """The numbers of a pack, from its pictures and those without shaders."""

    def shot(of: str, name: str, letter: str = "b"):
        path = run / of / f"{name}-{letter}.png"
        return load(path) if path.is_file() else None

    numbers: dict = {}
    for view, plan in VIEWS.items():
        plain_off, off = shot(PLAIN, f"{view}-off"), shot(pack, f"{view}-off")
        # Where the mobs stand: what they change without shaders, by the game's own drawing or the mod's.
        wanted = shot(PLAIN, f"{view}-{'game' if 'game' in plan['states'] else 'simplified'}")
        if off is None or plain_off is None or wanted is None:
            continue
        figures = differs(wanted, plain_off)
        if not figures.any():
            continue
        moving = grown(differs(off, shot(pack, f"{view}-off", "a"), 6), 2)
        # Away from the mobs and under the top of their row: above it, a pack's clouds go by.
        away = np.zeros_like(figures)
        away[np.where(figures.sum(axis=1) > 2)[0][0] + 10:] = True
        away &= ~grown(figures, 8) & ~moving
        told: dict = {"pixels": int(figures.sum())}
        game = shot(pack, f"{view}-game")
        for state in ("models", "simplified"):
            here = shot(pack, f"{view}-{state}")
            if here is None:
                continue
            told[state] = against(here, off, game, figures)
            told[state]["elsewhere"] = round(float((differs(here, off, 12) & away).sum() / max(1, away.sum())), 4)
            if view.startswith("studio"):
                kinds = {}
                for name, left, right in places(figures.shape[1]):
                    part = np.zeros_like(figures)
                    part[:, left:right] = figures[:, left:right]
                    if part.sum() >= 20:
                        kinds[name] = against(here, off, game, part)
                told[state]["kinds"] = kinds
        depth, plain_depth = shot(pack, f"{view}-depth"), shot(PLAIN, f"{view}-depth")
        if depth is not None and plain_depth is not None:
            a, b = inset(depth), inset(plain_depth)
            told["depth"] = {"changed": round(float(differs(a, b, 24).mean()), 3), "spread": round(float(luma(a).std()), 1)}
        numbers[view] = told
    return numbers


def inset(picture):
    """The depth view: the bottom right corner, two fifths of the window."""
    h, w = picture.shape[:2]
    iw, ih = w * 2 // 5, h * 2 // 5
    return picture[h - 8 - ih:h - 8, w - 8 - iw:w - 8]


def warnings(path: Path) -> list[str]:
    """What the log says of the mod, and OpenGL's errors, while a pack was on."""
    found = set(bench.log_lines(path))
    if path.is_file():
        for line in path.read_text("utf-8", "replace").splitlines():
            if re.search(r"OpenGL (debug message|error)|GL_INVALID|Failed to create shader|disabling shaders", line):
                found.add(re.sub(r"\d+", "N", re.sub(r"^\[[^\]]*\] ", "", line.strip()))[:240])
    return sorted(found)


def view_sheet(run: Path, view: str, packs: list[str], to: Path) -> None:
    """One place: a line per pack, a column per state, cut to the band where the mobs stand."""
    states, band, wide = VIEWS[view]["states"], VIEWS[view]["band"], 800
    font = ImageFont.load_default(16)
    tiles = []
    for pack in packs:
        row = []
        for state in states:
            path = run / pack / f"{view}-{state}-b.png"
            if not path.is_file():
                row.append(None)
                continue
            picture = load(path)
            part = inset(picture) if state == "depth" else picture
            top, bottom = (v * part.shape[0] // HEIGHT for v in band)
            image = Image.fromarray(part[top:bottom].astype(np.uint8))
            row.append(image.resize((wide, round(image.height * wide / image.width)), Image.LANCZOS))
        tiles.append(row)
    heights = [max([t.height for t in row if t] or [20]) for row in tiles]
    total = Image.new("RGB", (len(states) * (wide + 6), sum(h + 26 for h in heights) + 4), (24, 24, 28))
    draw = ImageDraw.Draw(total)
    y = 0
    for pack, row, height in zip(packs, tiles, heights):
        for n, tile in enumerate(row):
            draw.text((n * (wide + 6) + 4, y + 3), f"{pack}: {states[n]}", fill=(235, 235, 235), font=font)
            if tile:
                total.paste(tile, (n * (wide + 6), y + 24))
        y += height + 26
    to.parent.mkdir(exist_ok=True)
    total.save(to, quality=90)


def pack_sheet(run: Path, pack: str, to: Path) -> None:
    """One pack: every picture of it, whole."""
    font = ImageFont.load_default(15)
    wide, high = 640, 360
    columns = max(len(v["states"]) for v in VIEWS.values())
    total = Image.new("RGB", (columns * (wide + 4), len(VIEWS) * (high + 22)), (24, 24, 28))
    draw = ImageDraw.Draw(total)
    for line, (view, plan) in enumerate(VIEWS.items()):
        for n, state in enumerate(plan["states"]):
            path = run / pack / f"{view}-{state}-b.png"
            if not path.is_file():
                continue
            x, y = n * (wide + 4), line * (high + 22)
            draw.text((x + 4, y + 2), f"{view}: {state}", fill=(235, 235, 235), font=font)
            with Image.open(path) as image:
                total.paste(image.convert("RGB").resize((wide, high), Image.LANCZOS), (x, y + 20))
    to.parent.mkdir(exist_ok=True)
    total.save(to, quality=88)


def studio_sheet(run: Path, pack: str, to: Path) -> None:
    """One pack's studio, by day then by night, at full size: the game's drawing above the mod's."""
    shown = [(view, state) for view in ("studio", "studio-night") for state in ("game", "models", "simplified")]
    top, bottom = VIEWS["studio"]["band"]
    left, right, high = 200, 1500, bottom - top
    total = Image.new("RGB", (right - left, (high + 20) * len(shown)), (24, 24, 28))
    draw = ImageDraw.Draw(total)
    for n, (view, state) in enumerate(shown):
        path = run / pack / f"{view}-{state}-b.png"
        draw.text((4, n * (high + 20) + 1), f"{pack}, {view}: {state}", fill=(235, 235, 235), font=ImageFont.load_default(14))
        if path.is_file():
            with Image.open(path) as image:
                total.paste(image.convert("RGB").crop((left, top, right, bottom)), (0, n * (high + 20) + 20))
    to.parent.mkdir(exist_ok=True)
    total.save(to, quality=92)


COLUMNS = [("studio", "models", "seen"), ("studio", "models", "error"), ("studio", "simplified", "seen"),
           ("studio", "simplified", "error"), ("studio", "simplified", "light"), ("studio-night", "models", "light"),
           ("studio-night", "simplified", "light"), ("far", "simplified", "seen"), ("mountain", "simplified", "elsewhere"),
           ("spot", "simplified", "elsewhere"), ("studio", "depth", "changed")]


def report(run: Path) -> Path:
    played = json.loads((run / "run.json").read_text("utf-8"))
    about = json.loads((run / "_run.json").read_text("utf-8"))
    packs = [p for p in played if any((run / p).glob("*.png"))]
    summary = {}
    for pack, record in played.items():
        summary[pack] = {"numbers": measure(run, pack) if pack in packs else {}, "failed": record.get("failed"),
                         "fps": record.get("fps", {}), "warnings": warnings(run / f"{pack}.log"),
                         "states": record.get("states", {})}
        if pack in packs:
            pack_sheet(run, pack, run / "_review" / f"{pack}.jpg")
            studio_sheet(run, pack, run / "_review" / f"{pack}-studio.jpg")
    for view in VIEWS:
        view_sheet(run, view, packs, run / "_review" / f"_{view}.jpg")
    (run / "summary.json").write_text(json.dumps(summary, indent=2), "utf-8")

    def cell(pack: str, view: str, state: str, key: str) -> str:
        value = summary[pack]["numbers"].get(view, {}).get(state, {}).get(key)
        return "" if value is None else str(value) if key in ("error", "light") else f"{value:.1%}"

    lines = ["<tr><th>pack</th>" + "".join(f"<th>{v}<br>{s}<br>{k}</th>" for v, s, k in COLUMNS)
             + "<th>fps off</th><th>fps on</th><th>log</th></tr>"]
    for pack, told in summary.items():
        fps = told["fps"]
        note = f"<br>{html.escape(told['failed'])}" if told["failed"] else ""
        lines.append(f"<tr><td>{pack} <small>{html.escape(about['versions'].get(pack, ''))}</small>{note}</td>"
                     + "".join(f"<td>{cell(pack, *c)}</td>" for c in COLUMNS)
                     + "".join(f"<td>{fps.get(s, {}).get('mean', '')}</td>" for s in ("off", "simplified"))
                     + f"<td>{len(told['warnings'])}</td></tr>")
    body = "".join(f"<h2>{v}</h2><img src='_review/_{v}.jpg'>" for v in VIEWS)
    body += "".join(f"<h2>{p}</h2><pre>{html.escape(chr(10).join(summary[p]['warnings']))}</pre><img src='_review/{p}-studio.jpg'><img src='_review/{p}.jpg'>"
                    for p in packs)
    page = run / "report.html"
    page.write_text(
        "<!doctype html><meta charset=utf-8><title>Shader bench</title><style>body{font:14px sans-serif;background:#18181c;"
        "color:#eee}td,th{border:1px solid #444;padding:4px 8px;text-align:right}table{border-collapse:collapse}"
        "img{max-width:100%}pre{white-space:pre-wrap}</style>"
        f"<h1>{html.escape(about['tag'])}</h1><p>{html.escape(', '.join(about['mods']))}</p>"
        f"<table>{''.join(lines)}</table>{body}", "utf-8")
    return page
