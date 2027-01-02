"""The camera, as the game's director moves it (Track.java holds the same arithmetic): a path through
keys, where a point of the world falls on the picture, and what the land looks like from there."""
from __future__ import annotations

import math
from dataclasses import dataclass

import numpy as np


@dataclass(frozen=True)
class Pose:
    x: float
    y: float
    z: float
    yaw: float
    pitch: float
    roll: float
    fov: float

    @property
    def place(self) -> np.ndarray:
        return np.array([self.x, self.y, self.z])

    def axes(self) -> tuple[np.ndarray, np.ndarray, np.ndarray]:
        """Right, up, forward."""
        yaw, pitch, roll = (math.radians(v) for v in (self.yaw, self.pitch, self.roll))
        forward = np.array([-math.sin(yaw) * math.cos(pitch), -math.sin(pitch), math.cos(yaw) * math.cos(pitch)])
        right = np.array([-math.cos(yaw), 0.0, -math.sin(yaw)])
        up = np.cross(right, forward)
        c, s = math.cos(roll), math.sin(roll)
        return right * c + up * s, up * c - right * s, forward

    def focal(self, height: float) -> float:
        """Pixels a block takes, a block away."""
        return height / 2 / math.tan(math.radians(self.fov) / 2)

    def project(self, point, width: float, height: float) -> tuple[float, float, float]:
        """Where a point falls on the picture, from its top left corner, and how far ahead it is."""
        right, up, forward = self.axes()
        d = np.asarray(point, float) - self.place
        ahead = float(d @ forward)
        k = self.focal(height) / max(ahead, 1e-6)
        return width / 2 + float(d @ right) * k, height / 2 - float(d @ up) * k, ahead


def look(start, target, fov: float, roll: float = 0) -> Pose:
    dx, dy, dz = (np.asarray(target, float) - np.asarray(start, float)).tolist()
    return Pose(*map(float, start), math.degrees(math.atan2(dz, dx)) - 90, -math.degrees(math.atan2(dy, math.hypot(dx, dz))), roll, fov)


class Track:
    """Keys (second, from, at, fov[, roll]); see Track.java, which films the same curve."""

    def __init__(self, keys, moving_in: bool = False, moving_out: bool = False):
        self.t = [float(k[0]) for k in keys]
        self.v = np.array([[*k[1], *k[2], math.log(math.tan(math.radians(k[3] / 2))), k[4] if len(k) > 4 else 0.0] for k in keys], float)
        self.keys, self.moving_in, self.moving_out = keys, moving_in, moving_out
        n = len(keys)
        self.slopes = np.zeros_like(self.v)
        if n > 1:
            h = np.diff(self.t)[:, None]
            lines = np.diff(self.v, axis=0) / h
            if moving_in:
                self.slopes[0] = lines[0]
            if moving_out:
                self.slopes[-1] = lines[-1]
            for i in range(1, n - 1):
                before, after, h0, h1 = lines[i - 1], lines[i], h[i - 1, 0], h[i, 0]
                w0, w1 = 2 * h1 + h0, h1 + 2 * h0
                with np.errstate(divide="ignore", invalid="ignore"):
                    slope = (w0 + w1) / (w0 / before + w1 / after)
                self.slopes[i] = np.where(before * after > 0, slope, 0)

    def at(self, t: float) -> Pose:
        n = len(self.t)
        if n == 1:
            v = self.v[0]
        else:
            i = 0
            while i < n - 2 and t > self.t[i + 1]:
                i += 1
            span = self.t[i + 1] - self.t[i]
            u = (t - self.t[i]) / span
            a, b, sa, sb = self.v[i], self.v[i + 1], self.slopes[i], self.slopes[i + 1]
            if u <= 0:
                v = a + sa * (t - self.t[i])
            elif u >= 1:
                v = b + sb * (t - self.t[i + 1])
            else:
                u2, u3 = u * u, u * u * u
                v = (2 * u3 - 3 * u2 + 1) * a + (u3 - 2 * u2 + u) * span * sa + (3 * u2 - 2 * u3) * b + (u3 - u2) * span * sb
        return look(v[:3], v[3:6], math.degrees(2 * math.atan(math.exp(v[6]))), v[7])

    def json(self) -> dict:
        return {"keys": [[k[0], *map(float, k[1]), *map(float, k[2]), k[3], k[4] if len(k) > 4 else 0.0] for k in self.keys],
                "in": self.moving_in, "out": self.moving_out}


def rays(pose: Pose, width: int, height: int) -> np.ndarray:
    """The direction each pixel looks in, one block long ahead."""
    right, up, forward = pose.axes()
    f = pose.focal(height)
    x = (np.arange(width) + 0.5 - width / 2) / f
    y = (height / 2 - np.arange(height) - 0.5) / f
    return (forward + x[None, :, None] * right + y[:, None, None] * up).astype(np.float32)


class Preview:
    """The land surveyed, as the camera would see it: heights and colours only, good enough to frame
    with. From the camera, the land is read along lines of growing distance; the highest slope met so
    far on each says what a ray at that height meets first."""

    def __init__(self, land, colours: np.ndarray):
        self.x0, self.z0 = land.x0, land.z0
        self.top = land.top.astype(np.float32)
        self.top[land.block < 0] = -1000
        top = self.top
        light = np.clip(1 - ((np.roll(top, 1, 0) - top) + (np.roll(top, 1, 1) - top)).clip(-20, 20) * 0.06, 0.5, 1.45)
        self.colour = (colours[land.block.clip(0)] * light[..., None]).clip(0, 255).astype(np.uint8)

    def __call__(self, pose: Pose, width: int = 480, height: int = 270, far: float = 3000, boxes=(), haze: float = 2600,
                 sky=((196, 214, 232), (70, 120, 200)), sun: float = 1.0) -> np.ndarray:
        d = rays(pose, width, height)
        flat = np.hypot(d[..., 0], d[..., 2])
        slope, azimuth = d[..., 1] / np.maximum(flat, 1e-6), np.arctan2(-d[..., 0], d[..., 2])
        middle = math.radians(pose.yaw)
        azimuth = (azimuth - middle + np.pi) % (2 * np.pi) - np.pi
        low, high = float(azimuth.min()), float(azimuth.max())
        lines = int(width * 1.3)
        angles = middle + low + (np.arange(lines) + 0.5) / lines * (high - low)
        steps = 0.6 * 1.0065 ** np.arange(int(math.log(far / 0.6) / math.log(1.0065)))
        x, z = pose.x - np.sin(angles)[:, None] * steps, pose.z + np.cos(angles)[:, None] * steps
        j, i = np.floor(x).astype(np.int32) - self.x0, np.floor(z).astype(np.int32) - self.z0
        inside = (i >= 0) & (i < self.top.shape[0]) & (j >= 0) & (j < self.top.shape[1])
        i, j = np.where(inside, i, 0), np.where(inside, j, 0)
        h = np.where(inside, self.top[i, j], -1000)
        crest = np.maximum.accumulate((h - pose.y) / steps, axis=1).clip(-900, 900).astype(np.float64)
        line = ((azimuth - low) / (high - low) * lines).astype(np.int32).clip(0, lines - 1)
        count = len(steps)
        found = np.searchsorted((crest + np.arange(lines)[:, None] * 2000).ravel(), (slope.clip(-899, 899) + line * 2000.0).ravel()).reshape(height, width) - line * count
        hit = found < count
        at = found.clip(0, count - 1)
        depth = np.where(hit, steps[at] / np.maximum(flat, 1e-6), np.inf)
        lift = np.clip(d[..., 1] / np.linalg.norm(d, axis=-1), 0, 1)[..., None] ** 0.6
        picture = np.array(sky[0]) * (1 - lift) + np.array(sky[1]) * lift
        ground = self.colour[i[line, at], j[line, at]] * sun
        under = np.clip((h[line, at] - (pose.y + slope * steps[at])) / (1.5 + steps[at] * 0.01), 0, 1)[..., None]
        fog = (1 - np.exp(-((steps[at] / haze) ** 1.3)))[..., None]
        picture = np.where(hit[..., None], ground * (1 - 0.35 * under) * (1 - fog) + np.array(sky[0]) * fog, picture)
        for bx, by, bz, wide, tall, colour in boxes:
            u, v, ahead = pose.project((bx, by, bz), width, height)
            if ahead < 0.5:
                continue
            k = pose.focal(height) / ahead
            a, b = int(max(0, math.floor(u - wide / 2 * k))), int(min(width, math.ceil(u + wide / 2 * k)))
            c, e = int(max(0, math.floor(v - tall * k))), int(min(height, math.ceil(v)))
            if a < b and c < e:
                picture[c:e, a:b][depth[c:e, a:b] > ahead - 1.5] = colour
        return picture.clip(0, 255).astype(np.uint8)
