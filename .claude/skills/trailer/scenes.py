"""What the shots are made of: where the camera is at any second, who is there and what they do.

Places are blocks of the filmed world, worked out on its relief (land.py) and looked at with the
offline camera (camera.py) before anything is filmed. A path is a function of the shot's second; the
director gets it frame by frame, so that what was looked at is what is filmed.
"""
from __future__ import annotations

import math
from dataclasses import dataclass, field
from typing import Callable

import numpy as np

Place = tuple[float, float, float]
View = tuple[Place, Place, float]  # from, at, field of view


def ease(t: float, start: float, end: float) -> float:
    """0 before start, 1 after end, at rest at both."""
    u = min(1.0, max(0.0, (t - start) / (end - start)))
    return u * u * u * (u * (6 * u - 15) + 10)


def mix(a, b, u: float):
    return tuple(p + (q - p) * u for p, q in zip(a, b))


def lens(a: float, b: float, u: float) -> float:
    """A zoom goes by its enlargement: as fast at its end as at its start."""
    la, lb = (math.log(math.tan(math.radians(f / 2))) for f in (a, b))
    return math.degrees(2 * math.atan(math.exp(la + (lb - la) * u)))


def smooth(points, rounds: int = 3) -> list[list[float]]:
    """A way without corners, through about the same places."""
    p = np.array(points, float)
    for _ in range(rounds):
        cut = np.empty((2 * len(p) - 2, p.shape[1]))
        cut[0::2], cut[1::2] = p[:-1] * 0.75 + p[1:] * 0.25, p[:-1] * 0.25 + p[1:] * 0.75
        p = np.vstack([p[:1], cut, p[-1:]])
    return np.round(p, 2).tolist()


def along(points, s: float) -> tuple[float, ...]:
    """Where one is, s blocks along a way."""
    p = np.array(points, float)
    lengths = np.r_[0, np.cumsum(np.hypot(p[1:, 0] - p[:-1, 0], p[1:, -1] - p[:-1, -1]))]
    i = int(np.clip(np.searchsorted(lengths, s) - 1, 0, len(p) - 2))
    return tuple(p[i] + (p[i + 1] - p[i]) * ((s - lengths[i]) / (lengths[i + 1] - lengths[i])))


@dataclass
class Group:
    """Mobs put in the world once, for every shot there: real ones, that live their own life."""
    tag: str
    type: str
    middle: tuple[float, float]
    radius: float
    count: int
    each: list[str] = field(default_factory=list)  # one more nbt for each, in turn
    nbt: str = ""
    gap: float = 2.6
    at: list | None = None  # their places, rather than spread over the ground round the middle
    ai: bool = True
    yaw: float | None = None
    floor: tuple[int, int] | None = None  # under a roof: between which heights their ground is


@dataclass
class Scene:
    path: Callable[[float], View]
    world: str = "overworld"
    pack: str = "photon"
    time: int | None = None
    args: dict = field(default_factory=dict)  # the rest of what Film.java reads
    options: dict = field(default_factory=dict)  # the shader pack's, for this scene alone: it is loaded again


# --- The Overworld ------------------------------------------------------------------------------

FLEECE = ['{Color:0b}'] * 11 + ['{Color:8b}', '{Color:0b}', '{Color:15b}', '{Color:0b}', '{Color:12b}', '{Color:7b}']
COATS = [2, 3 | 1 << 8, 1, 6, 4 | 1 << 8, 2 | 2 << 8, 0, 5 | 3 << 8, 3, 6 | 1 << 8, 1 | 2 << 8, 4]
HORSES = [f'{{Variant:{coat}}}' for coat in COATS]
WHITE = [6, 18]  # their ranks in a group of 24: the ones the eye finds first
STILL = '{attributes:[{id:"minecraft:movement_speed",base:0.0d}]}'

# In sight, head to foot, all along the village's close view; two or three together.
SQUARE = [[-1453.5, 65, 699.5], [-1455.5, 65, 699.5], [-1444.5, 63, 704.5], [-1446.5, 63, 704.5], [-1444.5, 63, 706.5], [-1411.5, 63, 677.5], [-1411.5, 63, 675.5],
          [-1434.5, 64, 676.5], [-1434.5, 64, 674.5], [-1436.5, 64, 675.5], [-1463.5, 64, 690.5], [-1463.5, 64, 692.5], [-1437.5, 69, 668.5], [-1435.5, 70, 668.5],
          [-1449.5, 65, 691.5], [-1448.5, 65, 690.5], [-1450.5, 65, 692.5], [-1449.5, 65, 702.5], [-1451.5, 65, 702.5], [-1443.5, 64, 675.5], [-1445.5, 64, 676.5],
          [-1445.5, 63, 711.5]]

# Two in three stay where they are, look round and talk; the others walk about.
VILLAGERS = [f'{{VillagerData:{{type:"minecraft:plains",profession:"minecraft:{profession}",level:{2 + i % 4}}}{"" if i % 3 == 2 else "," + STILL[1:-1]}}}'
             for i, profession in enumerate(("librarian", "farmer", "fletcher", "cleric", "armorer", "cartographer", "shepherd", "butcher") * 3)]

HERDS = [
    # The plain between the two rivers, as the opening flies over it and the lookout sees it.
    Group("sheep1", "sheep", (-1640, 655), 34, 64, FLEECE), Group("cows1", "cow", (-1702, 610), 28, 44),
    Group("sheep2", "sheep", (-1770, 560), 32, 56, FLEECE), Group("horses", "horse", (-1700, 470), 20, 24, HORSES, gap=3.4),
    Group("pigs1", "pig", (-1615, 580), 20, 26), Group("sheep3", "sheep", (-1622, 490), 26, 44, FLEECE),
    Group("cows2", "cow", (-1772, 400), 30, 44), Group("sheep4", "sheep", (-1628, 385), 28, 48, FLEECE),
    Group("pigs2", "pig", (-1700, 330), 26, 34), Group("sheep5", "sheep", (-1712, 262), 32, 48, FLEECE),
    Group("horses2", "horse", (-1772, 300), 20, 18, HORSES, gap=3.4), Group("donkeys", "donkey", (-1650, 300), 14, 9, gap=3.4),
    # Past the western river, half a kilometre from the last sunset.
    Group("sheep6", "sheep", (-1940, 560), 34, 50, FLEECE), Group("cows3", "cow", (-1950, 690), 34, 46),
    Group("horses3", "horse", (-1890, 630), 22, 18, HORSES, gap=3.4),
    # The meadow below the snows, and the cliffs over it.
    Group("sheep7", "sheep", (-1420, 50), 24, 26, FLEECE), Group("goats", "goat", (-1640, 120), 40, 22, gap=4),
    # The village's own people, and some more, where the shot sees them: it is meeting time.
    Group("villagers", "villager", (-1437, 690), 26, 22, VILLAGERS, at=SQUARE),
    Group("golem", "iron_golem", (-1440, 700), 8, 2, at=[[-1449.5, 64, 678.5], [-1440.5, 64, 707.5]]),
]

# The patrol, on the crest that stands against the rising sun.
CREST = smooth([(-1205, 0), (-1206, -10), (-1211, -15), (-1211, -22), (-1212, -31), (-1217, -35), (-1218, -43), (-1213, -53), (-1210, -62), (-1214, -67)])
PATROL_SLOTS = [[0, 0], [2.6, 0.9], [4.9, -0.8], [7.4, 0.6], [9.7, -0.9], [12.4, 0.8], [14.6, -0.6], [17.0, 0.5], [19.3, -0.7]]
BANNER = ('{PatrolLeader:1b,equipment:{mainhand:{id:"minecraft:crossbow"},head:{id:"minecraft:white_banner",components:{"minecraft:banner_patterns":['
          '{pattern:"minecraft:rhombus",color:"cyan"},{pattern:"minecraft:stripe_bottom",color:"light_gray"},{pattern:"minecraft:stripe_center",color:"gray"},'
          '{pattern:"minecraft:border",color:"light_gray"},{pattern:"minecraft:stripe_middle",color:"black"},{pattern:"minecraft:half_horizontal",color:"light_gray"},'
          '{pattern:"minecraft:circle",color:"light_gray"},{pattern:"minecraft:border",color:"black"}]}}}}')
PATROL = Group("patrol", "pillager", (0, 0), 0, 9, [BANNER] + ['{equipment:{mainhand:{id:"minecraft:crossbow"}}}'] * 8,
               at=[list(along(CREST, 27 - slot[0])) for slot in PATROL_SLOTS], ai=False)

DAISY = (-690.0, 64.0, 425.0)
COW = Group("daisy", "cow", (0, 0), 0, 1, nbt=STILL, at=[[*DAISY]], yaw=-62)


def opening(t: float) -> View:
    """One flight over the river and down among the herds, to the foot of the mountains."""
    return OPENING(t)


def curve(keys) -> Callable[[float], View]:
    """Through keys (second, from, at, field of view), on its way at both ends."""
    from camera import Track
    track = Track(keys, True, True)

    def path(t: float) -> View:
        pose = track.at(t)
        ahead = pose.axes()[2]
        return (pose.x, pose.y, pose.z), tuple(pose.place + ahead * 100), pose.fov
    return path


# Down on the land at first, no horizon to see; the eye rises as the far land comes.
OPENING = curve([(0, (-1440, 150, 915), (-1520, 56, 807.5), 60), (4.8, (-1478, 141, 868), (-1559, 70, 754), 62),
                 (7.4, (-1507, 132, 833), (-1662, 84, 600), 64), (9.6, (-1530, 122, 800), (-1680, 80, 560), 60), (14.4, (-1590, 100, 726), (-1700, 76, 500), 54),
                 (19.2, (-1640, 87, 640), (-1720, 80, 400), 50), (24, (-1692, 79.5, 520), (-1740, 86, 285), 48)])

BELL = (-1436.0, 66.0, 688.0)
SNAP = (1.75, 2.4)  # the eye goes there: from the fourth beat to the bar


def village(t: float) -> View:
    u = ease(t, *SNAP)
    return (mix((-1652, 124, 836), (-1628, 118.5, 815), t / 4.8), mix(mix((-1510, 82, 735), (-1478, 74, 712), t / 2.4), mix(BELL, (-1433, 66, 685), t / 4.8), u),
            lens(62 - 2 * t, 5.6 - 0.15 * t, u))


def pillagers(t: float) -> View:
    x, z = along(CREST, 27 + 3.2 * t - 8)
    return mix((-1455, 116.2, 17), (-1452, 116.6, 13), t / 4.8), mix((-1205, 146, -20 - t), (x, 166, z), ease(t, *SNAP)), lens(60 - t, 6.2, ease(t, *SNAP))


LOOKOUT = (-1735.5, 152.0, 134.5)  # the brow of a cliff, nothing between it and the whole plain
WILD = (-1700.0, 72.0, 470.0)


def lookout(t: float) -> View:
    x, y, z = LOOKOUT
    return mix((x + 1.9, y + 2.4, z - 3.2), (x + 1.35, y + 1.95, z - 2.1), ease(t, -0.8, 2.8)), mix((x + 0.6, y - 1.0, z + 14), (x + 1.4, y - 0.7, z + 14), t / 2.4), 62


def horses(t: float) -> View:
    x, y, z = LOOKOUT
    # Sheep, cows... there they are. Then a little nearer.
    at = mix(mix((-1775, 72, 545), (-1735, 72, 520), ease(t, -0.6, 0.7)), WILD, ease(t, 0.35, 1.25))
    return (x, y + 1.62, z), at, lens(7, 4.6, ease(t, 1.35, 2.1))


RIDE = [[-1760, 508], [-1600, 508]]


def ride(t: float) -> View:
    x = -1716 + 9 * t
    u = ease(t, 0.2, 4.6)
    return mix((x + 1.2, 72.5, 514.2), (x + 4.5, 74.6, 522), u), mix((x + 2.2, 72.9, 508), (x + 2, 74.6, 506), u), 50 + 10 * u


# Over the wooded island that stands on the way, by ten blocks and more.
SEAWARD = np.array([1.0, 0.055, 0.05])


def daisy(t: float, far: float = 3000) -> View:
    """From the cow's side to where nobody could see her; then the eye goes back."""
    away = 4.6 * math.exp(math.log(far / 4.6) * _flight(t))
    x, y, z = DAISY
    side = np.array([math.cos(0.5 * (1 - ease(t, 0, 3))), 0, math.sin(0.5 * (1 - ease(t, 0, 3)))])
    direction = side + (SEAWARD - np.array([1, 0, 0])) * min(1, away / 60)
    direction /= np.linalg.norm(direction)
    eye = (x + direction[0] * away, y + 1.25 + direction[1] * away, z + direction[2] * away)
    return tuple(eye), (x, y + 0.75, z), lens(52, math.degrees(2 * math.atan(2.2 / far)), ease(t, 7.0, 7.65))


def _flight(t: float) -> float:
    """How far along the way back, by its logarithm: off at the second beat, there at 6.7 s, at rest at both ends."""
    a, b, soft = 0.55, 6.75, 0.7
    v = 1 / (b - a - soft)
    if t <= a:
        return 0.0
    if t >= b:
        return 1.0
    s = t - a
    if s < soft:
        return v * s * s / (2 * soft)
    if t > b - soft:
        return 1 - v * (b - t) ** 2 / (2 * soft)
    return v * (s - soft / 2)


# Past the snowy tops, a finger's width over them: before a slope nobody would see them. Half towards the
# camera, half across, so that their wings and their faces show, coming down as fast as they come near: they
# stay at one height over the skyline.
GLIDE, GLIDE_SPEED = [[-1739.5, 258.8, 217.4], [-1552.7, 233.2, 285.4]], 23.9
GLIDE_AHEAD = 68.0
GLIDER_SLOTS = [[0, 0, 0], [2.6, 4.2, 1.5], [7.2, 4.4, -0.7]]  # blocks behind the first, to its right, above it


def glider(t: float) -> Place:
    return along(GLIDE, GLIDE_AHEAD + GLIDE_SPEED * t)


SHOWN_LATE = 0.286  # seconds the mod shows a flying player behind where the server has them, all along


def players(t: float) -> View:
    u = ease(t, *SNAP)
    x, y, z = glider(t - SHOWN_LATE)
    return mix((-1430, 170, 622), (-1434, 168, 616), t / 4.8), mix(mix((-1636, 158, 420), (-1640, 158, 424), t / 2.4), (x - 2.7, y - 0.9, z + 1.3), u), lens(60 - t, 1.95, u)


CAMP = (-1598.0, 69.0, 421.0)


def tent(x: int, z: int, wool: str, bed: str) -> list[str]:
    """Five blocks wide, four deep, open to the south, a bed inside."""
    y = 69
    return [f"fill {x + side * (2 - k)} {y + k} {z - 3} {x + side * (2 - k)} {y + k} {z} {wool}" for k in range(3) for side in ((-1, 1) if k < 2 else (1,))] + [
        f"fill {x - 1} {y} {z - 3} {x + 1} {y} {z - 3} {wool}", f"setblock {x} {y + 1} {z - 3} {wool}",
        f"setblock {x} {y} {z - 2} {bed}[facing=north,part=head]", f"setblock {x} {y} {z - 1} {bed}[facing=north,part=foot]"]


BUILT = {"overworld": [
    # A place to camp by the river: level ground, a fire, logs to sit round it, two tents.
    "fill -1607 68 408 -1588 68 433 grass_block", "fill -1607 69 408 -1588 75 433 air",
    "setblock -1598 69 421 campfire[lit=true]", "fill -1599 69 418 -1597 69 418 stripped_spruce_log[axis=x]", "fill -1601 69 420 -1601 69 422 stripped_spruce_log[axis=z]",
    *tent(-1604, 416, "orange_wool", "white_bed"), *tent(-1595, 414, "light_blue_wool", "blue_bed"),
    "setblock -1591 69 416 crafting_table", "setblock -1590 69 416 chest[facing=south]", "setblock -1590 69 418 barrel[facing=up]",
    "fill -1600 69 414 -1600 70 414 spruce_fence", "setblock -1600 71 414 lantern", "fill -1591 69 422 -1591 70 422 spruce_fence", "setblock -1591 71 422 lantern",
    "setblock -1602 69 424 short_grass", "setblock -1594 69 425 short_grass", "setblock -1605 69 421 fern", "setblock -1589 69 426 short_grass", "setblock -1597 69 427 poppy",
]}
CAMPERS = [("Kai", 3, (-1596.5, 422.5), 150), ("Makena", 4, (-1600.0, 423.5), -140), ("Noor", 5, (-1595.0, 419.5), 70), ("Efe", 11, (-1592.5, 418.5), 20), ("Zuri", 17, (-1602.5, 418.5), -60)]


def loaded(commands: list[str]) -> list[list[float]]:
    """The chunks a building stands in, by a place in each."""
    out = set()
    for command in commands:
        words = [word for word in command.split() if word.lstrip("-").isdigit()]
        for i in range(0, len(words), 3):
            out.add((int(words[i]) >> 4, int(words[i + 2]) >> 4))
    return [[x * 16 + 8, z * 16 + 8] for x, z in sorted(out)]


def camp(t: float) -> View:
    x, y, z = CAMP
    return mix((x + 7.0, y + 2.8, z + 10.6), (x + 3.7, y + 1.95, z + 6.6), ease(t, -3, 7)), mix((x - 0.8, y + 1.8, z - 2), (x - 0.4, y + 1.25, z - 1), ease(t, -3, 7)), 52


def compat(t: float) -> View:
    return mix((-1684, 86, 566), (-1694, 81, 522), t / 7.2), mix((-1732, 88, 300), (-1738, 86, 290), t / 7.2), 47


def outro(t: float) -> View:
    u = ease(t, -4, 12.6)
    return mix((-1448, 128, 548), (-1392, 190, 655), u), mix((-1800, 70, 520), (-1800, 118, 500), ease(t, -1, 7)), 66


def button(t: float) -> View:
    x, y, z = DAISY
    return (x + 1.35, y + 1.36, z + 0.62 + 0.02 * t), (x + 0.2, y + 1.12, z + 0.08), 54


# Over the sea as the sun comes up, in the middle of a flight of geese that goes a little faster.
ABOVE, WITH = np.array([-640.0, 104.0, 330.0]), 9.0


def birds(t: float) -> View:
    eye = ABOVE + np.array([WITH * t, 0.5 * t, 0])
    return tuple(eye), tuple(eye + np.array([100, 1.5 * t - 2, 5 - 2 * t])), 66


def flight(kind: str, ahead: float, up: float, right: float, count: int, faster: float, turned: float = 0, seed: int = 0) -> dict:
    """A flock by where its leader is from the camera halfway through, and how much faster it goes."""
    at = ABOVE + np.array([WITH * 1.2 + ahead, 0.6 + up, right])
    return {"kind": kind, "at": at.tolist(), "when": 1.2, "yaw": -90 + turned, "speed": WITH + faster, "count": count, "seed": seed or count}


FLOCKS = [flight("geese", 16, 5, 3, 11, 5), flight("geese", 70, 17, -44, 9, 4), flight("geese", 105, 24, 58, 13, 4, 3), flight("geese", 300, 44, -112, 7, 4, -4),
          flight("birds", 27, -3, 13, 12, 3, 12), flight("birds", 95, 3, -14, 14, 2, -15), flight("birds", 130, -12, -70, 13, 3, 8)]


# --- The Nether ---------------------------------------------------------------------------------

# Over the sea of lava, from the hamlet to the far end: each ghast in free air, in sight all along
# (build/trailer's previews walked the world's own blocks). Where it is halfway through, and its heading.
GHASTS = [
    (27.2, 52.2, 123.6, 29), (17.6, 61.2, 134.5, 63), (18.7, 70.2, 89.4, 345), (-16.3, 69.2, 102.8, 231), (29.8, 86.3, 66, 335), (51.4, 67.1, 50.9, 254),
    (40.8, 79.5, 51, 180), (39, 62.7, 37.4, 222), (-77.1, 52.8, 51.1, 175), (-36.7, 70.8, -12.3, 159), (-23.8, 90.8, -58.2, 337), (-61.2, 52.3, -8.7, 121),
    (-93.3, 39.3, -11.7, 210), (-85.6, 86.7, -79.3, 182), (-58.3, 48.5, -131.7, 7), (6.3, 82.4, -93.3, 219),
]
GHAST_SPEED = 2.2


def drift(x: float, y: float, z: float, heading: float) -> dict:
    """A ghast's way: straight on, rising and sinking a little."""
    d = np.array([-math.sin(math.radians(heading)), 0, math.cos(math.radians(heading))])
    return {"path": smooth([(np.array([x, y + rise, z]) + d * GHAST_SPEED * s).tolist() for s, rise in ((-7, 0.3), (-4.5, -0.5), (-2, 0.4), (0.5, -0.4), (3, 0.5), (6, -0.3))], 2),
            "speed": GHAST_SPEED, "from": GHAST_SPEED * (7 - 2.4), "slots": [[0, 0]]}


def ghasts(t: float) -> View:
    u = ease(t, -3.5, 7.5)
    return mix((46, 79, 208), (33, 69.5, 176), u), mix((20, 64, 60), (2, 63, 20), u), lens(58, 40, u)


# A slope under the crimson forest, across the lava: every place in sight, by gatherings round a block of gold.
PIGLINS = [
    [106.5, 50, 61.5], [104.5, 50, 59.5], [106.5, 51, 60.5], [105.5, 49, 63.5], [106.5, 50, 63.5], [104.5, 51, 58.5], [102.5, 49, 60.5], [129.5, 55, 56.5],
    [130.5, 56, 57.5], [132.5, 56, 56.5], [128.5, 55, 57.5], [130.5, 55, 59.5], [81.5, 50, 27.5], [81.5, 50, 31.5], [82.5, 50, 28.5], [78.5, 50, 30.5],
    [82.5, 51, 30.5], [107.5, 51, 51.5], [110.5, 51, 49.5], [106.5, 51, 52.5], [109.5, 51, 50.5], [107.5, 52, 53.5], [128.5, 56, 39.5], [126.5, 56, 41.5],
    [125.5, 55, 41.5], [129.5, 57, 39.5], [125.5, 55, 43.5], [124.5, 55, 44.5], [89.5, 49, 42.5], [90.5, 48, 44.5], [92.5, 49, 40.5], [93.5, 49, 44.5],
    [89.5, 49, 40.5], [88.5, 49, 41.5], [94.5, 49, 45.5], [125.5, 54, 61.5], [124.5, 53, 60.5], [124.5, 54, 59.5], [125.5, 54, 58.5], [122.5, 53, 58.5],
    [91.5, 50, 36.5], [92.5, 50, 37.5], [94.5, 50, 33.5], [91.5, 50, 34.5], [90.5, 50, 35.5], [119.5, 53, 50.5], [78.5, 50, 37.5], [96.5, 50, 28.5],
    [101.5, 50, 72.5], [97.5, 50, 49.5],
]
GOLD_BLOCKS = [(104, 50, 61), (130, 56, 55), (80, 50, 29), (107, 51, 49), (128, 56, 41), (91, 49, 42), (124, 53, 62), (93, 50, 35)]
# The set's lamps: blocks of light, which nobody sees, over the slope.
LAMPS = [
    [77, 52, 27], [77, 52, 37], [77, 52, 42], [77, 53, 32], [82, 52, 37], [82, 52, 42], [82, 53, 27], [82, 53, 32], [87, 51, 42], [87, 53, 37],
    [87, 54, 27], [87, 54, 32], [92, 51, 42], [92, 51, 47], [92, 53, 27], [92, 53, 32], [92, 53, 37], [97, 52, 42], [97, 52, 47], [97, 52, 52],
    [97, 52, 57], [97, 53, 27], [97, 53, 32], [102, 49, 42], [102, 52, 57], [102, 52, 62], [102, 53, 52], [102, 54, 47], [107, 52, 62], [107, 52, 67],
    [107, 53, 57], [107, 54, 47], [107, 54, 52], [112, 54, 47], [112, 54, 52], [112, 54, 57], [112, 54, 62], [112, 54, 67], [117, 54, 47], [117, 54, 52],
    [117, 54, 67], [117, 54, 72], [117, 55, 57], [117, 56, 42], [122, 54, 72], [122, 56, 42], [122, 56, 47], [122, 56, 52], [122, 56, 57], [122, 56, 62],
    [122, 57, 37], [127, 57, 57], [127, 57, 62], [127, 58, 42], [127, 58, 47], [127, 59, 37], [132, 46, 82], [132, 58, 57], [132, 58, 62], [132, 59, 42],
]


def worn(hand: str, *pieces: str) -> str:
    slot = {"helmet": "head", "chestplate": "chest", "leggings": "legs", "boots": "feet"}
    items = {"mainhand": hand, **{slot[piece]: f"golden_{piece}" for piece in pieces}}
    return "{equipment:{" + ",".join(f'{place}:{{id:"minecraft:{item}"}}' for place, item in items.items()) + "}}"


GOLD = [worn("golden_sword", "chestplate"), worn("crossbow", "helmet"), worn("crossbow"), worn("golden_sword", "chestplate", "leggings", "boots"), "{IsBaby:1b}",
        worn("golden_sword", "helmet", "chestplate"), worn("crossbow", "chestplate", "leggings"), worn("golden_sword")]
BUILT["the_nether"] = [f"setblock {x} {y} {z} gold_block" for x, y, z in GOLD_BLOCKS] + [f"setblock {x} {y} {z} light[level=15] keep" for x, y, z in LAMPS]


def piglins(t: float) -> View:
    u = ease(t, *SNAP)
    return mix((-28.5, 81, 18.5), (-24.5, 79.5, 24.5), t / 4.8), mix((66, 53, 58), mix((104.5, 53.2, 54), (104, 53.2, 49), t / 4.8), u), lens(57 - t, 11.4, u)


# --- The End ------------------------------------------------------------------------------------

# Out of the chorus plants of one island, in free air all along, over the void to the next ones.
ISLANDS = curve([(0, (1222, 70, 110), (1206, 64, -40), 66), (1.6, (1212, 80, 82), (1206, 61, -90), 65),
                 (3.2, (1213, 92, 46), (1206, 55, -150), 63), (4.8, (1224, 106, 8), (1204, 48, -210), 60)])
# Real ones where this client holds the land; past it are those the mod guesses, on every island.
ENDERMEN = [Group("enders0", "enderman", (1214, 86), 24, 18, gap=5), Group("enders1", "enderman", (1150, -70), 95, 64, gap=6), Group("enders2", "enderman", (1330, -60), 90, 48, gap=6)]


def islands(t: float) -> View:
    return ISLANDS(t)


# From one place over the void, three islands: which way (yaw, pitch) and through what lens. The mobs of
# the last two are the mod's own guesses, on land no one has walked: where they stand comes from the seed.
EYRIE = (1260.5, 138.5, -19.5)
STOPS = [(0, (122.2, 25.4), 16.6, 15.2), (1.2, (242.2, 18.0), 12.8, 12.0), (2.4, (163.4, 11.6), 5.7, 9.4)]


def endermen(t: float) -> View:
    """The eye is on the next island as the beat falls, and rests there."""
    (yaw, pitch), fov = STOPS[0][1], lens(STOPS[0][2], STOPS[0][3], min(1, t / 1.2))
    for start, way, near, wide in STOPS[1:]:
        u = ease(t, start - 0.38, start + 0.04)
        yaw, pitch = mix((yaw, pitch), way, u)
        # Wider as it turns, as an eye that looks for its way.
        fov = lens(fov, lens(near, wide, ease(t, start, 5.4) if start > 2 else min(1, max(0, t - start) / 1.2)), u)
        fov = math.degrees(2 * math.atan(math.tan(math.radians(fov / 2)) * (1 + 1.5 * math.sin(math.pi * u) ** 2)))
    yaw += 0.35 * (t - 2.4)
    a, b = math.radians(yaw), math.radians(pitch)
    x, y, z = EYRIE
    return EYRIE, (x - 100 * math.sin(a) * math.cos(b), y - 100 * math.sin(b), z + 100 * math.cos(a) * math.cos(b)), fov


OFF = {"distantMobs": False, "distantEntities": False, "offlinePlayers": False, "skyBirds": False, "enabled": False}

# The shader packs, by the short name a scene gives.
PACKS = {"photon": "photon_v1.4.zip", "complementary": "ComplementaryReimagined_r5.10.zip", "unbound": "ComplementaryUnbound_r5.10.zip", "bsl": "BSL_v10.1.8.zip",
         "solas": "Solas Shader V3.9.zip", "none": "none", "distanthorizons": "photon_v1.4.zip"}
# What a pack is set to for the film: how far one sees, before anything. Its own settings screen has them all.
OPTIONS = {
    "ComplementaryReimagined_r5.10.zip": {
        "NETHER_VIEW_LIMIT": "99999.0", "NETHER_STORM": "false", "LIGHT_COLOR_MULTS": "true", "LIGHT_NETHER_I": "2.00",
        "LIGHT_NETHER_G": "1.60", "LIGHT_NETHER_B": "2.00", "AMBIENT_MULT": "200",
        # On 26.3 it asks for the ice caves of 26.4 there, and Voxy draws its islands without the pack.
        "SULFUR_CAVE_FOG": "false"},
    "BSL_v10.1.8.zip": {"CLOUD_BASE": "1", "CLOUD_DENSITY": "2", "CLOUD_HEIGHT": "288", "DESATURATION_FACTOR": "2.0", "DIRTY_LENS": "true", "FOG_DENSITY_LOD": "0.25", "OUTLINE": "4"},
}

# Who is put in each world once, before anything is filmed there.
CAST: dict[str, list[Group]] = {"overworld": [*HERDS, PATROL, COW], "the_nether": [
    *[Group(f"ghast{k}", "ghast", (0, 0), 0, 1, at=[list(place[:3])], ai=False) for k, place in enumerate(GHASTS)],
    Group("piglins", "piglin", (0, 0), 0, len(PIGLINS), GOLD, at=PIGLINS)], "the_end": ENDERMEN}

# Photon's weather goes by the day of the world: that one is clear to the horizon, its clouds high above.
CLEAR = 92 * 24000

SCENES = {
    "opening": Scene(opening, time=CLEAR + 1700, args={"clouds": 140}),
    "village": Scene(village, time=10400, args={"clouds": 300, "marks": {"village": [*BELL[:1], 74, BELL[2]]}}),
    "pillagers": Scene(pillagers, time=600, args={"clouds": 60, "marks": {"pillagers": {"group": "patrol", "rank": 4, "up": 2.6}}, "movers": [
        {"group": "patrol", "path": CREST, "speed": 3.2, "from": 27, "slots": PATROL_SLOTS}]}),
    "lookout": Scene(lookout, time=3600, args={"clouds": 400, "actors": [
        {"name": "Steve", "skin": 15, "path": [[LOOKOUT[0], LOOKOUT[2]], [LOOKOUT[0], LOOKOUT[2] + 1]], "speed": 0, "pitch": 9, "raise": 1.05,
         "gear": {"mainhand": "minecraft:spyglass"}}]}),
    "horses": Scene(horses, time=3600, args={"clouds": 403, "marks": {"horse": {"group": "horses", "ranks": WHITE, "near": [WILD[0], WILD[2]], "up": 1.9}}}),
    "ride": Scene(ride, time=4200, args={"clouds": 420, "actors": [
        {"name": "Steve", "skin": 15, "path": RIDE, "speed": 9, "from": 46, "pitch": 4, "mount": {"coats": [COATS[0]]}}],
        "horses": {"path": RIDE, "speed": 9, "from": 46, "coats": COATS[1:], "slots": [[-4.6, -2.4], [3.4, -2.2], [-1.4, -4.6], [6.6, -4.4], [4.4, -7.2], [-6.4, -6.6], [10, -1.4], [9.2, -6.8], [1.4, -9.6]]}}),
    "daisy": Scene(daisy, time=CLEAR + 6000, args={
        "clouds": 500, "marks": {"daisy": {"group": "daisy", "rank": 0, "up": 1.45}}, "settings": {"stillMobTypes": ["minecraft:cow"]},
        # She looks about as cows do, then after whoever leaves, and that is how she is remembered.
        "movers": [{"group": "daisy", "path": [[*DAISY], [DAISY[0] + 1, DAISY[1], DAISY[2] + 0.5]], "speed": 0, "since": 1.9, "slots": [[0, 0, 0]]}]}),
    "ghasts": Scene(ghasts, "the_nether", "complementary", args={"clouds": 560, "movers": [{"group": f"ghast{k}", **drift(*place)} for k, place in enumerate(GHASTS)],
                                                                 "marks": {"ghast": {"group": "ghast10", "rank": 0, "up": 4.4}, "near": {"group": "ghast2", "rank": 0, "up": 4.4}}},
                    options={"NETHER_COLOR_MODE": "0", "BLOOM_FOG": "false", "BLOOM_STRENGTH": "0.18", "LIGHT_NETHER_G": "1.40"}),
    # Two of the ghasts would hang before the slope: they are over the lava for this one.
    "piglins": Scene(piglins, "the_nether", "complementary", args={"clouds": 580, "marks": {"piglins": [104, 58.5, 51]}, "movers": [
        {"group": f"ghast{k}", **drift(*{5: (58.1, 74, 98.3, 70), 7: (30.8, 81.5, 97.9, 285)}.get(k, place))} for k, place in enumerate(GHASTS)]}),
    "islands": Scene(islands, "the_end", "complementary", args={"clouds": 600, "settings": {"seedMobs": True}}),
    "endermen": Scene(endermen, "the_end", "complementary", args={"clouds": 610, "settings": {"seedMobs": True}, "marks": {
        "first": {"group": "enders1", "rank": 13, "up": 3.1}, "second": {"copy": "b7970766-df58-3861-a1b5-0eb9cb2a0001", "up": 3.1},
        "third": {"copy": "445adcfb-4a60-3395-bd6b-92dc9ac40000", "up": 3.1}}}),
    "players": Scene(players, time=CLEAR + 3000, args={"clouds": 640, "marks": {"player": {"online": 0, "up": 0.6}}, "online": [
        {"name": name, "skin": skin, "path": GLIDE, "speed": GLIDE_SPEED, "from": GLIDE_AHEAD, "slot": slot, "pitch": 8, "glides": True, "gear": {"chest": "minecraft:elytra"}}
        for (name, skin), slot in zip((("Alex", 0), ("Sunny", 16), ("Efe", 2)), GLIDER_SLOTS)]}),
    "camp": Scene(camp, time=12930, args={"clouds": 700, "names": True, "settings": {"offlineNames": True, "offlineTag": True, "offlineRoam": 9}, "live": 60, "resting": [
        {"name": name, "skin": skin, "at": place, "yaw": yaw} for name, skin, place, yaw in CAMPERS]}),
    "birds": Scene(birds, time=500, args={"clouds": 760, "settings": {"birdDensity": 0}, "flocks": FLOCKS}),
    # The light Complementary needs in the Nether and the End washes the day out.
    "compat": Scene(compat, time=CLEAR + 3000, args={"clouds": 800}, options={"AMBIENT_MULT": "100"}),
    "outro": Scene(outro, time=CLEAR + 12350, args={"clouds": 900}),
    "button": Scene(button, time=CLEAR + 2600, args={"clouds": 520}),
}


def spread(land, group: Group, seed: int, taken: list) -> list[list[float]]:
    """A group's places round its middle, on open and level ground, a step apart."""
    if group.at is not None:
        return group.at
    rng, out = np.random.default_rng(seed), []
    for _ in range(group.count * 200):
        if len(out) == group.count:
            break
        a, q = rng.uniform(0, 2 * math.pi), group.radius * math.sqrt(rng.uniform())
        x, z = group.middle[0] + q * math.cos(a), group.middle[1] + q * math.sin(a)
        if open_ground(land, x, z) and all((x - p[0]) ** 2 + (z - p[1]) ** 2 > group.gap ** 2 for p in out + taken):
            out.append([round(x, 2), round(z, 2)])
    if len(out) < group.count:
        print(f"{group.tag}: {len(out)} places for {group.count}")
    taken += out
    return out


BARE = {"grass_block", "short_grass", "tall_grass", "dandelion", "poppy", "oxeye_daisy", "azure_bluet", "cornflower", "dirt", "coarse_dirt", "podzol",
        "fern", "bush", "wildflowers", "dirt_path", "gravel", "stone", "andesite", "snow", "snow_block", "tuff", "calcite", "sand", "end_stone"}


def open_ground(land, x: float, z: float) -> bool:
    i, j = math.floor(z) - land.z0, math.floor(x) - land.x0
    if not (1 <= i < land.floor.shape[0] - 1 and 1 <= j < land.floor.shape[1] - 1):
        return False
    around = np.s_[i - 1:i + 2, j - 1:j + 2]
    height, block = land.floor[around], land.block[around]
    return bool((block >= 0).all() and height.max() - height.min() <= 1 and all(land.names[b].split(":")[-1] in BARE for b in block.ravel()))
