"""A world read from its own files, without the game: every block of a few regions, and what the camera
would see of them. For what a relief cannot say: the Nether under its roof, a floating island's sides.
"""
from __future__ import annotations

import concurrent.futures
import math
import struct
import zlib
from pathlib import Path

import numpy as np

from camera import Pose, rays

NUMBERS = {1: ">b", 2: ">h", 3: ">i", 4: ">q", 5: ">f", 6: ">d"}


def nbt(data: bytes):
    """The game's tags, as Python's own things; arrays as numpy's."""
    at = 3 + struct.unpack_from(">H", data, 1)[0]

    def text() -> str:
        nonlocal at
        size = struct.unpack_from(">H", data, at)[0]
        at += 2 + size
        return data[at - size:at].decode("utf-8", "replace")

    def value(kind: int):
        nonlocal at
        if kind in NUMBERS:
            form = NUMBERS[kind]
            at += struct.calcsize(form)
            return struct.unpack_from(form, data, at - struct.calcsize(form))[0]
        if kind == 8:
            return text()
        if kind in (7, 11, 12):
            count, form = struct.unpack_from(">i", data, at)[0], {7: ">i1", 11: ">i4", 12: ">i8"}[kind]
            size = count * int(form[-1])
            at += 4 + size
            return np.frombuffer(data, form, count, at - size)
        if kind == 9:
            inner, count = data[at], struct.unpack_from(">i", data, at + 1)[0]
            at += 5
            return [value(inner) for _ in range(count)]
        out = {}
        while data[at]:
            inner = data[at]
            at += 1
            name = text()
            out[name] = value(inner)
        at += 1
        return out

    return value(10)


def chunks(file: Path):
    """Every chunk a region file holds, fully generated or not."""
    raw = file.read_bytes()
    for i in range(1024 if len(raw) >= 8192 else 0):
        offset = int.from_bytes(raw[4 * i:4 * i + 3], "big") * 4096
        if offset and offset + 5 <= len(raw):
            size, how = struct.unpack_from(">IB", raw, offset)
            packed = raw[offset + 5:offset + 4 + size]
            if how in (1, 2, 3):
                yield nbt(packed if how == 3 else zlib.decompress(packed, 47))


def named(state) -> str:
    """A state's block: its name alone when it has no properties, the plain word or in a tag of its own among others."""
    return state if isinstance(state, str) else next(str(state[key]) for key in ("Name", "id", "name", "") if key in state)


def region(file: Path, low: int, high: int) -> tuple[list[str], np.ndarray]:
    """A region's blocks between two heights, [y, z, x], and their names; 0 where nothing is known."""
    names, out = {"?": 0}, np.zeros((high - low, 512, 512), np.uint16)
    for chunk in chunks(file):
        if not chunk.get("Status", "").endswith("full"):
            continue
        x, z = (chunk["xPos"] & 31) * 16, (chunk["zPos"] & 31) * 16
        for section in chunk.get("sections", []):
            y, states = section["Y"] * 16 - low, section.get("block_states")
            if not states or y <= -16 or y >= high - low:
                continue
            palette = np.array([names.setdefault(named(state), len(names)) for state in states["palette"]], np.uint16)
            if len(palette) == 1 or "data" not in states:
                cube = np.full((16, 16, 16), palette[0], np.uint16)
            else:
                bits = max(4, (len(palette) - 1).bit_length())
                each = 64 // bits
                words = states["data"].astype(np.uint64)
                places = (words[:, None] >> (np.arange(each, dtype=np.uint64) * np.uint64(bits))) & np.uint64((1 << bits) - 1)
                cube = palette[places.ravel()[:4096].astype(np.int64)].reshape(16, 16, 16)
            a, b = max(y, 0), min(y + 16, high - low)
            out[a:b, z:z + 16, x:x + 16] = cube[a - y:b - y]
    return list(names), out


THIN = ("air", "cave_air", "void_air", "?", "fire", "soul_fire", "chain", "vine", "sprouts", "roots", "fungus", "torch", "lantern", "carpet", "rod", "_fence", "bars", "ladder",
        "button", "pressure_plate", "portal", "barrier", "light")


class World:
    def __init__(self, folder: Path, rx: tuple[int, int], rz: tuple[int, int], low: int, high: int, jobs: int = 6):
        """Regions rx[0] to rx[1] by rz[0] to rz[1], both ends in, between two heights."""
        self.x0, self.z0, self.low, self.high = rx[0] * 512, rz[0] * 512, low, high
        self.names, order = ["?"], {"?": 0}
        self.blocks = np.zeros((high - low, (rz[1] - rz[0] + 1) * 512, (rx[1] - rx[0] + 1) * 512), np.uint8)
        wanted = [(x, z, Path(folder) / f"r.{x}.{z}.mca") for x in range(rx[0], rx[1] + 1) for z in range(rz[0], rz[1] + 1)]
        wanted = [one for one in wanted if one[2].exists()]
        with concurrent.futures.ProcessPoolExecutor(jobs) as pool:
            for (x, z, _), (names, cube) in zip(wanted, pool.map(region, [w[2] for w in wanted], [low] * len(wanted), [high] * len(wanted))):
                into = np.array([order.setdefault(name, len(order)) for name in names])
                assert len(order) < 256, "too many kinds of blocks"
                self.blocks[:, z * 512 - self.z0:(z + 1) * 512 - self.z0, x * 512 - self.x0:(x + 1) * 512 - self.x0] = into[cube]
        self.names = list(order)
        self.solid = np.array([not any(name.split(":")[-1] == thin or thin[0] == "_" and name.endswith(thin) or name.split(":")[-1].endswith("_" + thin) for thin in THIN)
                               for name in self.names])

    def at(self, x: float, y: float, z: float) -> str:
        i, k, j = math.floor(y) - self.low, math.floor(z) - self.z0, math.floor(x) - self.x0
        inside = 0 <= i < self.blocks.shape[0] and 0 <= k < self.blocks.shape[1] and 0 <= j < self.blocks.shape[2]
        return self.names[self.blocks[i, k, j]] if inside else "?"

    def floors(self, low: int, high: int) -> np.ndarray:
        """The highest ground to stand on between two heights, at every place: solid, not lava, three blocks of air over it. -1000: none."""
        lava = np.array([name.endswith(("lava", "water", "magma_block")) for name in self.names])
        part = self.blocks[low - self.low:high + 4 - self.low]
        free = (~self.solid[part]) & (part > 0)
        ground = self.solid[part] & ~lava[part]
        stand = ground[:-3] & free[1:-2] & free[2:-1] & free[3:]
        top = stand.shape[0] - 1 - stand[::-1].argmax(0)
        return np.where(stand.any(0), top + low + 1, -1000).astype(np.int16)

    def map(self, colours: np.ndarray, under: int) -> tuple[np.ndarray, np.ndarray]:
        """What one sees from above looking down from a height, under the roof: colours, and heights."""
        part = self.solid[self.blocks[:under - self.low]]
        # From that height down: first the free air one is in, then the first thing under it.
        top = part.shape[0] - 1 - part[::-1].argmax(0)
        inside = part[-1]
        z, x = np.indices(top.shape)
        heights = np.where(part.any(0), top + self.low + 1, -1000)
        picture = colours[self.blocks[top, z, x]].astype(float)
        light = np.clip(1 - ((np.roll(heights, 1, 0) - heights) + (np.roll(heights, 1, 1) - heights)).clip(-12, 12) * 0.05, 0.5, 1.5)
        picture *= (light * np.clip(0.55 + (heights - self.low) / 160, 0.5, 1.3))[..., None]
        picture[inside] *= 0.25
        picture[self.blocks[:under - self.low].max(0) == 0] = 0
        return picture.clip(0, 255).astype(np.uint8), heights

    def crop(self, x0: int, x1: int, z0: int, z1: int) -> None:
        """Keeps a part of the land, and works out how far each place of it is from the nearest block."""
        from scipy.ndimage import distance_transform_cdt
        self.blocks = self.blocks[:, z0 - self.z0:z1 - self.z0, x0 - self.x0:x1 - self.x0].copy()
        self.x0, self.z0 = x0, z0
        self.leap = np.minimum(distance_transform_cdt(~self.solid[self.blocks], "chessboard"), 60).astype(np.uint8)

    def room(self, at) -> int:
        """How many blocks of free air there are all round a place."""
        return int(self.leap[math.floor(at[1]) - self.low, math.floor(at[2]) - self.z0, math.floor(at[0]) - self.x0])

    def view(self, pose: Pose, width: int = 640, height: int = 360, far: float = 700, boxes=(), sky=(46, 30, 60), haze: float = 420) -> np.ndarray:
        """What the camera sees of a cropped land: rays leap over the free air. Boxes (x, y, z, wide, tall, colour) stand for the mobs."""
        d = rays(pose, width, height).reshape(-1, 3).astype(np.float64)
        long = np.linalg.norm(d, axis=1)
        d /= long[:, None]
        p = np.array([pose.x - self.x0, pose.y - self.low, pose.z - self.z0])
        shape = np.array([self.blocks.shape[2], self.blocks.shape[0], self.blocks.shape[1]])
        n = len(d)
        t, depth, kind, side = np.zeros(n), np.full(n, np.inf), np.zeros(n, np.int64), np.zeros(n, np.int64)
        alive = np.arange(n)
        for _ in range(900):
            if not len(alive):
                break
            q = p + d[alive] * t[alive, None]
            c = np.floor(q).astype(np.int64)
            inside = ((c >= 0) & (c < shape)).all(1)
            free = np.zeros(len(alive))
            free[inside] = self.leap[c[inside, 1], c[inside, 2], c[inside, 0]]
            hit = inside & (free == 0)
            done, cell = alive[hit], c[hit]
            depth[done], kind[done] = t[done], self.blocks[cell[:, 1], cell[:, 2], cell[:, 0]]
            into = q[hit] - cell
            side[done] = np.where(d[done] > 0, into, 1 - into).argmin(1)
            t[alive] += np.where(inside, np.maximum(free - 1, 0.35), 8.0)
            alive = alive[~hit & (t[alive] < far)]
        shade = np.where((side == 1) & (d[:, 1] > 0), 0.45, np.array([0.72, 1.0, 0.86])[side])
        glow = np.array([name.endswith(("lava", "glowstone", "shroomlight", "magma_block", "fire", "end_rod")) for name in self.names])[kind]
        fog = 1 - np.exp(-(np.where(np.isinf(depth), far, depth) / haze) ** 1.3)
        colour = self.colours[kind] * np.where(glow, 1.35, shade)[:, None]
        picture = np.where(np.isinf(depth)[:, None], np.array(sky, float), colour * (1 - fog)[:, None] + np.array(sky) * fog[:, None])
        picture, ahead = picture.reshape(height, width, 3), (depth / long).reshape(height, width)
        for bx, by, bz, wide, tall, tint in boxes:
            u, v, away = pose.project((bx, by, bz), width, height)
            if away < 0.5:
                continue
            k = pose.focal(height) / away
            a, b = int(max(0, math.floor(u - wide / 2 * k))), int(min(width, math.ceil(u + wide / 2 * k)))
            c, e = int(max(0, math.floor(v - tall * k))), int(min(height, math.ceil(v)))
            if a < b and c < e:
                picture[c:e, a:b][ahead[c:e, a:b] > away - 1] = tint
        return picture.clip(0, 255).astype(np.uint8)

    def clear(self, a, b) -> float:
        """How far one sees from a towards b before something solid; the whole way if nothing is in it."""
        a, b = np.asarray(a, float), np.asarray(b, float)
        whole = float(np.linalg.norm(b - a))
        points = a + (b - a) * (np.arange(0, whole, 0.25) / whole)[:, None]
        i, k, j = np.floor(points[:, 1]).astype(int) - self.low, np.floor(points[:, 2]).astype(int) - self.z0, np.floor(points[:, 0]).astype(int) - self.x0
        inside = (i >= 0) & (i < self.blocks.shape[0]) & (k >= 0) & (k < self.blocks.shape[1]) & (j >= 0) & (j < self.blocks.shape[2])
        block = np.zeros(len(points), int)
        block[inside] = self.blocks[i[inside], k[inside], j[inside]]
        hit = np.flatnonzero(self.solid[block])
        return float(hit[0] * 0.25) if len(hit) else whole


# What a film sees of the dimensions a relief cannot tell: x, z, and the heights.
SEEN = {"the_nether": (-210, 260, -270, 270, 0, 128), "the_end": (860, 1536, -512, 300, 0, 144)}


def seen(dimension: str, save: Path, kept: Path) -> World:
    """That part of a dimension; read from the world once, then kept beside the survey."""
    import pickle
    folder = save / "dimensions" / "minecraft" / dimension / "region"
    if kept.exists() and kept.stat().st_mtime > max(file.stat().st_mtime for file in folder.glob("*.mca")):
        return pickle.loads(kept.read_bytes())
    import trailer
    from land import Land
    x0, x1, z0, z1, low, high = SEEN[dimension]
    world = World(folder, (x0 >> 9, (x1 - 1) >> 9), (z0 >> 9, (z1 - 1) >> 9), low, high)
    world.crop(x0, x1, z0, z1)
    world.colours = np.asarray(Land.colours(world, trailer.GAME_JAR), float)
    kept.write_bytes(pickle.dumps(world, 5))
    return world
