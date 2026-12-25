"""The land surveyed by the Survey script: heights, maps to look at, lines of sight. The cameras' paths
are worked out on it before anything is filmed."""
from __future__ import annotations

import json
import zipfile
from pathlib import Path

import numpy as np

VOID = -32768


class Land:
    def __init__(self, folder: Path):
        self.folder = Path(folder)
        index = json.loads((self.folder / "index.json").read_text(encoding="utf-8"))
        self.names, self.structures, self.min_y = index["names"], index["structures"], index["minY"]
        files = [(tuple(map(int, f.stem.split(".")[1:])), f) for f in self.folder.glob("r.*.bin")]
        xs, zs = [k[0] for k, _ in files], [k[1] for k, _ in files]
        self.x0, self.z0 = min(xs) * 512, min(zs) * 512
        shape = ((max(zs) - min(zs) + 1) * 512, (max(xs) - min(xs) + 1) * 512)
        self.top, self.floor, self.block, self.biome = (np.full(shape, VOID, np.int16) for _ in range(4))
        for (rx, rz), file in files:
            planes = np.fromfile(file, "<i2").reshape(4, 512, 512)
            z, x = rz * 512 - self.z0, rx * 512 - self.x0
            for plane, into in zip(planes, (self.top, self.floor, self.block, self.biome)):
                into[z:z + 512, x:x + 512] = plane

    def at(self, x: float, z: float) -> int:
        """The height of the first free block over the land there, trees and water included."""
        i, j = int(np.floor(z)) - self.z0, int(np.floor(x)) - self.x0
        if not (0 <= i < self.top.shape[0] and 0 <= j < self.top.shape[1]):
            return VOID
        return int(self.top[i, j])

    def name(self, x: float, z: float, plane: str = "block") -> str:
        i, j = int(np.floor(z)) - self.z0, int(np.floor(x)) - self.x0
        value = getattr(self, plane)[i, j]
        return "?" if value < 0 else self.names[value]

    def clear(self, a, b, margin: float = 1.0) -> tuple[bool, float]:
        """Whether nothing of the land stands between two places, and the least room there is under the line."""
        a, b = np.asarray(a, float), np.asarray(b, float)
        steps = max(2, int(np.hypot(*(b - a)[[0, 2]])))
        t = np.linspace(0, 1, steps)[1:-1]
        line = a + (b - a) * t[:, None]
        i, j = np.floor(line[:, 2]).astype(int) - self.z0, np.floor(line[:, 0]).astype(int) - self.x0
        inside = (i >= 0) & (i < self.top.shape[0]) & (j >= 0) & (j < self.top.shape[1])
        room = np.where(inside, line[:, 1] - self.top[i.clip(0, self.top.shape[0] - 1), j.clip(0, self.top.shape[1] - 1)], 1e9)
        # The last few blocks are the figure's own ground.
        least = float(room[: max(1, len(room) - 3)].min())
        return least > margin, least

    def picture(self, jar: Path, x0: int, z0: int, x1: int, z1: int, scale: float = 1.0, marks=(), grid: int = 0):
        """The land from above in its blocks' colours, lit from the north-west."""
        from PIL import Image, ImageDraw, ImageFont
        colours = self.colours(jar)
        i0, i1, j0, j1 = z0 - self.z0, z1 - self.z0, x0 - self.x0, x1 - self.x0
        pad = lambda plane: np.pad(plane, ((max(0, -i0), max(0, i1 - plane.shape[0])), (max(0, -j0), max(0, j1 - plane.shape[1]))),
                                   constant_values=VOID)[max(i0, 0):max(i0, 0) + i1 - i0, max(j0, 0):max(j0, 0) + j1 - j0]
        top, floor, block = pad(self.top).astype(float), pad(self.floor).astype(float), pad(self.block)
        known = block >= 0
        picture = np.zeros((*block.shape, 3))
        picture[known] = colours[block[known]]
        slope = (np.roll(top, 1, 0) - top) + (np.roll(top, 1, 1) - top)
        light = np.clip(1 - slope * 0.10, 0.45, 1.5) * np.clip(0.75 + (top - 60) / 500, 0.7, 1.35)
        picture = np.where(known[..., None], picture * light[..., None], 20).clip(0, 255).astype(np.uint8)
        image = Image.fromarray(picture)
        if scale != 1:
            image = image.resize((int(image.width * scale), int(image.height * scale)), Image.LANCZOS if scale < 1 else Image.NEAREST)
        draw, font = ImageDraw.Draw(image), ImageFont.truetype("arial.ttf", 13)
        if grid:
            for x in range(-(-x0 // grid) * grid, x1, grid):
                draw.line([((x - x0) * scale, 0), ((x - x0) * scale, image.height)], fill=(255, 255, 255, 60), width=1)
                draw.text(((x - x0) * scale + 2, 2), str(x), fill="white", font=font, stroke_width=2, stroke_fill="black")
            for z in range(-(-z0 // grid) * grid, z1, grid):
                draw.line([(0, (z - z0) * scale), (image.width, (z - z0) * scale)], fill=(255, 255, 255, 60), width=1)
                draw.text((2, (z - z0) * scale + 2), str(z), fill="yellow", font=font, stroke_width=2, stroke_fill="black")
        for x, z, text, colour in marks:
            u, v = (x - x0) * scale, (z - z0) * scale
            if 0 <= u < image.width and 0 <= v < image.height:
                draw.ellipse([u - 4, v - 4, u + 4, v + 4], outline="black", fill=colour)
                draw.text((u + 6, v - 7), text, fill=colour, font=font, stroke_width=2, stroke_fill="black")
        return image

    def colours(self, jar: Path) -> np.ndarray:
        """The mean colour of each block's top, tinted where the game tints it."""
        from PIL import Image
        tint = {"grass": (0.57, 0.74, 0.35), "leaves": (0.42, 0.62, 0.28), "fern": (0.5, 0.7, 0.32), "vine": (0.4, 0.6, 0.25), "lily": (0.2, 0.5, 0.2)}
        plain = ("cherry", "azalea", "pale", "poplar", "grass_block_side")
        out = np.full((len(self.names), 3), 120.0)
        with zipfile.ZipFile(jar) as bundle:
            files = set(bundle.namelist())
            for i, name in enumerate(self.names):
                kind = name.split(":")[-1]
                if kind in ("water", "bubble_column", "seagrass", "tall_seagrass", "kelp", "kelp_plant"):
                    out[i] = (44, 84, 160)
                    continue
                if kind == "lava":
                    out[i] = (230, 110, 20)
                    continue
                base = kind.removesuffix("_slab").removesuffix("_stairs").removesuffix("_wall").removesuffix("_fence")
                for texture in (f"{kind}_top", kind, f"{base}s", base, f"{base}_top", f"{base}_planks", base.replace("snow_block", "snow")):
                    path = f"assets/minecraft/textures/block/{texture}.png"
                    if path in files:
                        with bundle.open(path) as data:
                            pixels = np.asarray(Image.open(data).convert("RGBA")).reshape(-1, 4).astype(float)
                        solid = pixels[pixels[:, 3] > 30]
                        if len(solid):
                            out[i] = solid[:, :3].mean(0)
                        break
                for word, by in tint.items():
                    if word in kind and not any(p in kind for p in plain):
                        out[i] = np.array(by) * max(out[i].mean() * 1.5, 150)
                        break
        return out
