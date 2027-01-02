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


def glances(eye: Place, t: float, stops) -> View:
    """From one place to several, never cut: each stop (when the eye leaves for it, when it is there, the place
    looked at and the lens, both functions of the second). Where the way is long the lens opens first, as wide
    as the way, then turns, then closes: one sees where it goes."""
    def towards(place) -> np.ndarray:
        d = np.asarray(place, float) - np.asarray(eye, float)
        return d / np.linalg.norm(d)

    way, fov = towards(stops[0][2](t)), stops[0][3](t)
    for leaves, there, place, wide in stops[1:]:
        if t <= leaves:
            break
        to, lasts = towards(place(t)), there - leaves
        turn = math.degrees(math.acos(min(1.0, float(way @ to))))
        open_to = max(fov, wide(t), min(56.0, 1.3 * turn))
        fov = lens(lens(fov, open_to, ease(t, leaves, leaves + 0.55 * lasts)), wide(t), ease(t, leaves + 0.4 * lasts, there))
        u = ease(t, leaves + 0.08 * lasts, leaves + 0.86 * lasts)
        way = way * (1 - u) + to * u
        way /= np.linalg.norm(way)
    return tuple(eye), tuple(np.asarray(eye, float) + way * 100), fov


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
    player: Callable[[float], View] | None = None  # where the player is, when not with the camera


# --- The Overworld ------------------------------------------------------------------------------

FLEECE = ['{Color:0b}'] * 11 + ['{Color:8b}', '{Color:0b}', '{Color:15b}', '{Color:0b}', '{Color:12b}', '{Color:7b}']
# Each of one colour: the white markings of a horse the mod draws speckle under Photon with Voxy (issue 585).
COATS = [2, 3, 1, 6, 4, 2, 0, 5, 3, 6, 1, 4]
HORSES = [f'{{Variant:{coat}}}' for coat in COATS]
STILL = '{attributes:[{id:"minecraft:movement_speed",base:0.0d}]}'

# In sight, head to foot, from the hill of cherry trees a mile away: on the terrace before the houses, behind
# the market's stalls, up the street.
SQUARE = [[-1476.5, 64, 675.5], [-1478.5, 63, 678.5], [-1478.5, 63, 680.5], [-1480.5, 63, 682.5], [-1485.5, 63, 684.5], [-1484.5, 64, 685.5], [-1484.5, 64, 687.5],
          [-1478.5, 65, 693.5], [-1480.5, 65, 695.5], [-1480.5, 64, 696.5], [-1477.5, 65, 696.5], [-1452.5, 65, 695.5], [-1452.5, 65, 693.5], [-1478.5, 64, 700.5],
          [-1479.5, 64, 702.5], [-1476.5, 64, 703.5], [-1477.5, 64, 705.5], [-1486.5, 63, 706.5], [-1486.5, 64, 707.5], [-1490.5, 63, 708.5], [-1477.5, 64, 707.5],
          [-1486.5, 64, 709.5], [-1482.5, 64, 710.5], [-1485.5, 64, 712.5], [-1476.5, 64, 712.5], [-1474.5, 64, 714.5], [-1442.5, 63, 713.5], [-1415.5, 64, 704.5],
          [-1414.5, 65, 702.5], [-1436.5, 68, 670.5], [-1436.5, 69, 667.5]]

# Two in three stay where they are, look round and talk; the others walk about.
VILLAGERS = [f'{{VillagerData:{{type:"minecraft:plains",profession:"minecraft:{profession}",level:{2 + i % 4}}}{"" if i % 3 == 2 else "," + STILL[1:-1]}}}'
             for i, profession in enumerate(("librarian", "farmer", "fletcher", "cleric", "armorer", "cartographer", "shepherd", "butcher") * 4)]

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
    # Under the three who fly off, at the end.
    Group("sheep8", "sheep", (-1668, 548), 24, 40, FLEECE), Group("pigs3", "pig", (-1656, 592), 15, 18),
    # The village's own people, and some more, where the shot sees them: it is meeting time.
    Group("villagers", "villager", (-1437, 690), 26, len(SQUARE), VILLAGERS, at=SQUARE),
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
COW = Group("daisy", "cow", (0, 0), 0, 1, nbt=STILL, at=[[*DAISY]], ai=False, yaw=-62)

# The one the spyglass finds: the herds round it walk away in an hour. Its copy would look round, so the scene
# holds its flank to the camera.
WILD = (-1689.4, 71.7, 466.5)
WILD_HORSE = Group("wild", "horse", (0, 0), 0, 1, ["{Variant:2}"], at=[[WILD[0], WILD[2]]], ai=False, yaw=112)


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


# Behind a player on the bank of a river, where the world ends two chunks away; the eye rises over them as
# the far land comes, crosses the river, and goes down among the herds.
BANK = (-1558.5, 68.0, 801.0)
OPENING = curve([(0, (-1553.6, 69.7, 811.6), (-1562.4, 68.9, 793), 58), (4.2, (-1554.1, 69.8, 810.5), (-1563, 69.1, 791.5), 58), (7.2, (-1554.8, 70.5, 808.6), (-1567.5, 70.6, 780), 58),
                 (9.6, (-1560.4, 79, 794.5), (-1622, 78, 684), 60), (12, (-1572.5, 91, 765), (-1665, 78, 590), 59), (14.4, (-1590, 100, 729), (-1695, 77, 510), 56),
                 (19.2, (-1636, 90, 645), (-1718, 79, 410), 51), (24, (-1686, 80.5, 540), (-1738, 85, 290), 48), (26.4, (-1703, 78.5, 492), (-1748, 88, 235), 48)])

BELL = (-1436.0, 66.0, 688.0)
SNAP = (1.75, 2.4)  # the eye goes there: from the fourth beat to the bar


def village(t: float) -> View:
    """From a hill of cherry trees, over a lake and a plain: a yellow speck under the cliffs, and then its people."""
    u = ease(t, 2.1, 3.6)
    return (mix((-2908, 200.5, 851), (-2901, 199.5, 850), t / 7.2), mix((-1700, 80, 750), mix((-1441, 68, 690), (-1441, 67.6, 688), t / 7.2), u),
            lens(55 - t, 1.24 - 0.02 * t, u))


def pillagers(t: float) -> View:
    x, z = along(CREST, 27 + 3.2 * t - 8)
    return mix((-1455, 116.2, 17), (-1452, 116.6, 13), t / 4.8), mix((-1205, 146, -20 - t), (x, 166, z), ease(t, *SNAP)), lens(60 - t, 6.2, ease(t, *SNAP))


LOOKOUT = (-1735.5, 152.0, 134.5)  # the brow of a cliff, nothing between it and the whole plain


def lookout(t: float) -> View:
    x, y, z = LOOKOUT
    return mix((x + 1.9, y + 2.4, z - 3.2), (x + 1.35, y + 1.95, z - 2.1), ease(t, -0.8, 2.8)), mix((x + 0.6, y - 1.0, z + 14), (x + 1.4, y - 0.7, z + 14), t / 2.4), 62


def horses(t: float) -> View:
    x, y, z = LOOKOUT
    # Sheep, cows... there it is. Then a little nearer.
    at = mix(mix((-1775, 72, 545), (-1735, 72, 520), ease(t, -0.6, 0.6)), WILD, ease(t, 0.2, 1.0))
    return (x, y + 1.62, z), at, lens(7, 3.0, ease(t, 0.9, 1.55))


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


def daisy_player(t: float) -> View:
    """Ahead of the camera on its way back, out of what it sees: the game's own land goes with them, and at a
    thousand blocks a second its water stands apart from the far terrain's. Never nearer to her than the camera."""
    ahead = ease(t, 2.3, 3.7)
    eye, at, _ = daisy(t + 0.45 * ahead)
    way = np.asarray(eye) - np.asarray(at)
    way = way / np.linalg.norm(way) * 75 * ahead
    return tuple(np.asarray(eye) + way), at, 70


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
GLIDE, GLIDE_SPEED = [[-1908.6, 282.0, 155.9], [-1552.7, 233.2, 285.4]], 23.9
GLIDE_AHEAD = 68.0
GLIDER_SLOTS = [[0, 0, 0], [2.6, 4.2, 1.5], [7.2, 4.4, -0.7]]  # blocks behind the first, to its right, above it


def glider(t: float) -> Place:
    return along(GLIDE, GLIDE_AHEAD + GLIDE_SPEED * t)


SHOWN_LATE = 0.204  # seconds the mod shows a flying player behind where the server has them, told at every tick
SUMMIT = (-1575.5, 308.13, -192.5)
BY_THE_FIRE = (-1596.6, 69.0, 423.4)


def players(t: float) -> View:
    """Three of them in one picture, then each: at the tents, on the mountain, in the sky."""
    x, y, z = glider(t - SHOWN_LATE)
    return glances(mix((-1430, 170, 622), (-1435, 168, 614), t / 12), t, [
        (0, 0, lambda t: mix((-1612, 158, 420), (-1616, 158, 424), t / 3), lambda t: 60 - t),
        (2.75, 3.65, lambda t: mix((-1598, 70.6, 421), (-1597.6, 70.4, 421.6), t / 6), lambda t: 4.6 - 0.12 * (t - 3.6)),
        (5.5, 6.65, lambda t: (SUMMIT[0], SUMMIT[1] + 0.6, SUMMIT[2]), lambda t: 1.5 - 0.05 * (t - 6.6)),
        (8.5, 9.65, lambda t: (x - 1.8, y - 1.0, z + 1.6), lambda t: 1.95)])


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
    # A needle of stone that stood in front of the village's houses, seen from the hill.
    "fill -1593 66 707 -1583 80 713 air", "fill -1593 65 707 -1583 65 713 grass_block replace stone",
    # The tall grass in front of the horse the spyglass finds.
    *[f"fill -1694 67 454 -1683 77 467 air replace {plant}" for plant in ("short_grass", "tall_grass", "fern", "large_fern")],
    # Dead leaves on Daisy's beach: seen from three kilometres, dark strokes round her. And one green block.
    "fill -732 60 405 -668 72 436 air replace leaf_litter", "fill -720 60 405 -700 66 436 sand replace grass_block",
]}
# Round the fire: two sit against the logs, one warms up, the last one comes back.
CAMPERS = [
    {"name": "Makena", "skin": 4, "at": [-1599.4, 421.6], "yaw": -90, "does": "SIT"},
    {"name": "Noor", "skin": 5, "at": [-1597.4, 419.5], "yaw": 0, "does": "SIT"},
    {"name": "Sunny", "skin": 16, "at": [-1595.6, 421.4], "yaw": 90, "does": "WARM", "by": [-1598, 69, 421]},
    {"name": "Zuri", "skin": 17, "at": [-1606.0, 425.0], "yaw": -100, "does": "WALK", "way": [[-1600.5, 423.5]]},
]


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


# The last sunset: the three of them, close enough to touch, fly off over the herds and into the sun. The eye
# goes with them for a second, then lets them go.
LEAVE, LEFT_AT, AWAY_SPEED = [[-1540.0, 88.6, 527.0], [-1600.0, 90.4, 527.6]], 6.0, 12.0
AWAY_SLOTS = [[0, -0.5, 0], [2.4, 3.6, 1.0], [3.4, -4.0, 1.7]]


def outro(t: float) -> View:
    gone = AWAY_SPEED * 1.5 * (1 - math.exp(-t / 1.5)) + 1.1 * t
    x, y, z = along(LEAVE, LEFT_AT + gone)
    up = ease(t, 0.6, 9)
    return (x + 7.5, y + 2.0 + 7.5 * up, z + 0.6 + 1.5 * up), (x - 100, y + 2.0 + 7.5 * up + mix((-9,), (3,), ease(t, 1.6, 6.4))[0], z - 2.6), 58


def glass(view: View) -> tuple[np.ndarray, np.ndarray, np.ndarray, np.ndarray]:
    """Where the eye is, and what a step ahead, the picture's half width to the right and its half height up are there."""
    eye, at, lens_ = view
    ahead = np.array(at, float) - np.array(eye)
    ahead /= np.linalg.norm(ahead)
    right = np.cross(ahead, (0, 1, 0))
    right /= np.linalg.norm(right)
    tall = math.tan(math.radians(lens_) / 2)
    return np.array(eye, float), ahead, right * tall * 16 / 9, np.cross(right, ahead) * tall


def flown(view: Callable[[float], View], start: Place, speed: float, places: list[tuple[float, float, float]], every: float = 0.2) -> list[list[float]]:
    """
    The way through the air of somebody who leaves `start` at that speed and, seen by that camera, goes by these
    places of the picture: (second, across, down), across and down from 0 to 1.
    """
    eye, ahead, right, up = glass(view(0))
    off = np.array(start) - eye
    places = [(0, *(0.5 + sign * (off @ side) / (side @ side) / (off @ ahead) / 2 for side, sign in ((right, 1), (up, -1)))), *places]
    seconds = np.arange(0, places[-1][0] + every / 2, every)
    across, down = (np.interp(seconds, [p[0] for p in places], [p[k] for p in places]) for k in (1, 2))
    for line in (across, down):  # no corner in it
        line[:] = np.convolve(np.pad(line, 4, mode="reflect", reflect_type="odd"), np.ones(9) / 9, mode="valid")
    way = [np.array(start, float)]
    for t, u, v in zip(seconds[1:], across[1:], down[1:]):
        eye, ahead, right, up = glass(view(t))
        ray = ahead + right * (2 * u - 1) + up * (1 - 2 * v)
        # As far along that line of sight as they are after one more step.
        flat, gap = ray[[0, 2]], (eye - way[-1])[[0, 2]]
        b, c = flat @ gap, gap @ gap - (speed * every) ** 2
        way.append(eye + ray * (-b + math.sqrt(max(0.0, b * b - flat @ flat * c))) / (flat @ flat))
    first, second = way[0], way[1]
    return [[round(float(q), 3) for q in p] for p in [first - (second - first) * 10, *way]]


# Up from the plain, across the sun, then small and dark on the bright sky beside it, for as long as one looks.
AWAY = flown(outro, along(LEAVE, LEFT_AT), AWAY_SPEED, [
    (1, 0.470, 0.590), (2, 0.468, 0.535), (3, 0.463, 0.490), (4, 0.455, 0.454), (5, 0.445, 0.427), (6, 0.434, 0.408), (7, 0.421, 0.396),
    (8, 0.408, 0.389), (10, 0.388, 0.383), (12, 0.375, 0.380), (15, 0.362, 0.379)])
AWAY_FROM = 10 * 0.2 * AWAY_SPEED


def button(t: float) -> View:
    x, y, z = DAISY
    return (x + 1.35, y + 1.36, z + 0.62 + 0.02 * t), (x + 0.2, y + 1.12, z + 0.08), 54


# Over the sea as the sun comes up, among flights that come from behind and go on ahead.
ABOVE, WITH = np.array([-640.0, 104.0, 330.0]), 9.0


def birds(t: float) -> View:
    eye = ABOVE + np.array([WITH * t, 0.5 * t, 0])
    return tuple(eye), tuple(eye + np.array([100, 1.1 * t - 2, 5 - 1.4 * t])), 66


def flight(kind: str, when: float, ahead: float, up: float, right: float, count: int, faster: float, turned: float = 0, seed: int = 0) -> dict:
    """A flock by where its leader is from the camera at a second of the shot, and how much faster it goes."""
    at = ABOVE + np.array([WITH * when + ahead, 0.5 * when + up, right])
    return {"kind": kind, "at": at.tolist(), "when": when, "yaw": -90 + turned, "speed": WITH + faster, "count": count, "seed": seed or count}


FLOCKS = [flight("geese", 1.2, 16, 5, 3, 11, 5), flight("geese", 1.2, 70, 17, -44, 9, 4), flight("geese", 1.2, 105, 24, 58, 13, 4, 3), flight("geese", 1.2, 300, 44, -112, 7, 4, -4),
          flight("birds", 1.2, 95, 3, -14, 14, 2, -15), flight("birds", 1.2, 130, -12, -70, 13, 3, 8),
          # Then a cloud of small ones from the right, close by, and a second V over the left shoulder.
          flight("birds", 3.4, 15, -1.5, 7, 14, 6, -9, 3), flight("birds", 3.9, 30, 2, 17, 12, 5, -6, 5), flight("geese", 5.0, 14, 6.5, -8, 9, 5, 2, 2)]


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
# One line of sight from the end of that flight: the next island, one far behind it, one on the horizon. The last
# two Endermen are the mod's own guesses, on land no one has walked: where they stand comes from the seed.
EYRIE = (1238.0, 104.0, -10.0)
FIRST, SECOND, THIRD = (1206.5, 59.0, -124.5), (1044.5, 59.0, -597.5), (810.5, 60.0, -1443.5)
# Real ones on the islands nearby, the first of the three among them, who does not walk off; past those are the
# ones the mod guesses, on every island.
ENDERMEN = [Group("enders0", "enderman", (1214, 86), 24, 18, gap=5), Group("enders1", "enderman", (1150, -70), 95, 64, gap=6), Group("enders2", "enderman", (1330, -60), 90, 48, gap=6),
            Group("first", "enderman", (0, 0), 0, 8, [STILL], at=[[FIRST[0], FIRST[2]], [1194.5, -130.5], [1210.5, -143.5], [1191.5, -115.5], [1223.5, -130.5],
                                                                  [1213.5, -128.5], [1201.5, -139.5], [1199.5, -117.5]])]


def endermen(t: float) -> View:
    """Rising out of the chorus plants, then nearer and nearer, without a cut."""
    rise = ISLANDS(min(t, 4.8))
    eye = mix(rise[0], EYRIE, ease(t, 3.6, 6.2)) if t < 4.8 else mix((1224, 106, 8), EYRIE, ease(t, 3.6, 6.2))
    ahead = np.asarray(rise[1], float) - np.asarray(rise[0], float)
    return glances(eye, t, [
        (0, 0, lambda t: tuple(np.asarray(eye) + ahead), lambda t: rise[2]),
        (4.6, 5.45, lambda t: (FIRST[0], FIRST[1] + 1.6, FIRST[2]), lambda t: 12.5 - 0.4 * (t - 5.4)),
        (6.5, 7.25, lambda t: (SECOND[0], SECOND[1] + 1.0, SECOND[2]), lambda t: 2.5 - 0.07 * (t - 7.2)),
        (8.3, 9.05, lambda t: (THIRD[0], THIRD[1] + 0.8, THIRD[2]), lambda t: 1.24 - 0.02 * (t - 9))])


OFF = {"distantMobs": False, "distantEntities": False, "offlinePlayers": False, "skyBirds": False, "enabled": False}

# The shader packs, by the short name a scene gives.
PACKS = {"photon": "photon_v1.4 for the film.zip", "photon itself": "photon_v1.4.zip", "complementary": "ComplementaryReimagined_r5.10.zip", "unbound": "ComplementaryUnbound_r5.10.zip", "bsl": "BSL_v10.1.8.zip",
         "solas": "Solas Shader V3.9.zip", "none": "none", "distanthorizons": "photon_v1.4 for the film.zip"}
# As in the game's own trailers: light everywhere, in the shade too, plain colours, square white clouds and nothing else
# in the sky, turquoise water, and far land a little paler than near. Measured on theirs: by day the darkest tenth of a
# picture is at 50 to 128 of 255, its middle at 115 to 185, its lightest tenth at 200 to 230.
TRAILER_LOOK = {
    # The tones: a curve that leaves the shade its light, what the ground gives back, and no black under the trees.
    "tonemap": "tonemap_reinhard_jodie", "GRADE_BRIGHTNESS": "2.30", "GRADE_SATURATION": "1.20", "GRADE_GREEN_SAT_BOOST": "-0.15", "GRADE_GREEN_HUE_SHIFT": "6.0",
    "BOUNCED_LIGHT_I": "3.00", "CAVE_LIGHTING_I": "4.00", "VIGNETTE": "false",
    # The shadows: drawn on the pixels of the blocks, sharp near and far, and tried often enough to have no grain.
    "PIXELATED_SHADOWS": "true", "PIXELATED_SHADOWS_RESOLUTION": "16", "SHADOW_PENUMBRA_SCALE": "0.4", "SHADOW_PCF_STEPS_MIN": "32", "SHADOW_PCF_STEPS_MAX": "32",
    "SHADOW_SSRT_STEPS": "64", "shadowMapResolution": "4096", "shadowDistance": "64.0", "CLOUD_SHADOWS": "false",
    # The sharpness: nothing that blurs, a glow round what shines and no veil over the rest.
    "FXAA": "false", "BLOOM_INTENSITY": "0.35",
    # A light line along the edges of the blocks and the mobs, one of their pixels wide.
    "EDGE_HIGHLIGHT": "true", "EDGE_HIGHLIGHT_SCALE": "16.0",
    # The sky: over the summits, square, white under too. Drawn whole at every frame, or a pattern of dots shows.
    "VANILLA_SUN": "true", "BLOCKY_CLOUDS": "true", "BLOCKY_CLOUDS_ALTITUDE": "340.0", "BLOCKY_CLOUDS_THICKNESS": "8.0", "BLOCKY_CLOUDS_ROUNDNESS": "0.10",
    "BLOCKY_CLOUDS_SHARPNESS": "0.50", "BLOCKY_CLOUDS_PRIMARY_STEPS": "40", "BLOCKY_CLOUDS_LIGHTING_STEPS": "8", "BLOCKY_CLOUDS_BRIGHTNESS": "2.00",
    "BLOCKY_CLOUDS_BOTTOMLIGHT": "0.30", "BLOCKY_CLOUDS_ATMOSPHERIC_SCATTERING": "false", "CLOUDS_TEMPORAL_UPSCALING": "1", "CLOUDS_CUMULUS": "false",
    "CLOUDS_CUMULUS_CONGESTUS": "false", "CLOUDS_ALTOCUMULUS": "false", "CLOUDS_CIRRUS": "false", "CLOUDS_NOCTILUCENT": "false",
    # The air and the water.
    "OVERWORLD_FOG_INTENSITY": "0.50", "AIR_FOG_MIE_DENSITY_NOON": "0.0003",
    "WATER_SCATTERING": "0.05", "WATER_ABSORPTION_R": "0.25", "WATER_ABSORPTION_G": "0.08", "WATER_ABSORPTION_B": "0.04",
}
# How many times a frame is drawn, the clock stopped: it is the plain mean of them, each a little beside the last, which
# leaves its edges smooth, its shadows without a grain and nothing of the frame before.
AGAIN = 6
# What a pack is set to for the film: how far one sees, before anything. Its own settings screen has them all.
OPTIONS = {
    "photon_v1.4 for the film.zip": TRAILER_LOOK,
    "photon_v1.4.zip": TRAILER_LOOK,
    "ComplementaryReimagined_r5.10.zip": {
        # The clouds over the mountains, not through them.
        "CLOUD_ALT1": "400", "CLOUD_ALT2": "500",
        "NETHER_VIEW_LIMIT": "99999.0", "NETHER_STORM": "false", "LIGHT_COLOR_MULTS": "true", "LIGHT_NETHER_I": "2.00",
        "LIGHT_NETHER_G": "1.60", "LIGHT_NETHER_B": "2.00", "AMBIENT_MULT": "200",
        # On 26.3 it asks for the ice caves of 26.4 there, and Voxy draws its islands without the pack.
        "SULFUR_CAVE_FOG": "false"},
    "BSL_v10.1.8.zip": {"CLOUD_BASE": "1", "CLOUD_DENSITY": "2", "CLOUD_HEIGHT": "288", "DESATURATION_FACTOR": "2.0", "DIRTY_LENS": "true", "FOG_DENSITY_LOD": "0.25", "OUTLINE": "4"},
}

# Who is put in each world once, before anything is filmed there.
CAST: dict[str, list[Group]] = {"overworld": [*HERDS, PATROL, COW, WILD_HORSE], "the_nether": [
    *[Group(f"ghast{k}", "ghast", (0, 0), 0, 1, at=[list(place[:3])], ai=False) for k, place in enumerate(GHASTS)],
    Group("piglins", "piglin", (0, 0), 0, len(PIGLINS), GOLD, at=PIGLINS)], "the_end": ENDERMEN}

# Photon's weather goes by the day of the world: that one is clear to the horizon, its clouds high above.
CLEAR = 92 * 24000


def air(haze: float) -> dict[str, str]:
    """How much of Photon's own haze is left, for a shot of what is far away; and no dark corners."""
    return {"OVERWORLD_FOG_INTENSITY": f"{haze:.2f}", "VIGNETTE": "false"}


# The Nether in a paler light than its own red, in which a ghast is white and the rock crimson; and lava that is orange, not burnt to yellow.
NETHER = {"NETHER_S": "0.25", "NETHER_I": "2.80", "NETHER_FOG_INTENSITY": "0.08", "EMISSION_STRENGTH": "0.20", "GRADE_BRIGHTNESS": "2.00", "GRADE_CONTRAST": "1.10", "GRADE_SATURATION": "1.05"}

# The End: pale yellow stone in a white light, violet in the shade alone, and nothing glowing in the air before mobs that are black.
THE_END = {"END_LIGHT_R": "1.00", "END_LIGHT_G": "0.90", "END_LIGHT_B": "0.74", "END_LIGHT_I": "1.30", "END_AMBIENT_R": "0.72", "END_AMBIENT_G": "0.50", "END_AMBIENT_B": "1.00",
           "END_AMBIENT_I": "0.70", "END_GLOW": "false", "GRADE_CONTRAST": "1.15"}

# The clear air of a morning and an evening, the haze of both far thinner than the pack's.
CLEAR_AIR = {"AIR_FOG_MIE_DENSITY_MORNING": "0.0012", "AIR_FOG_MIE_DENSITY_EVENING": "0.0006"}


SCENES = {
    "opening": Scene(opening, time=CLEAR + 1700, args={"clouds": 140, "actors": [
        {"name": "Steve", "skin": 15, "path": [[BANK[0], BANK[2]], [BANK[0] - 0.45, BANK[2] - 1]], "speed": 0, "pitch": 1}]}),
    # Nothing before the lens: its villagers are 1,500 blocks away, where depth is short of digits.
    "village": Scene(village, time=CLEAR + 10400, args={"clouds": 300, "near": 4, "marks": {"village": [*BELL[:1], 74, BELL[2]]}},
                     # Nothing but land in the picture, no sky to be the light of it: more contrast, and its depth kept finer still.
                     options={**air(0.1), "FILM_NEAR": "4.0", "GRADE_BRIGHTNESS": "1.60", "GRADE_CONTRAST": "1.50", "GRADE_SATURATION": "1.00"}),
    "pillagers": Scene(pillagers, time=600, args={"clouds": 60, "again": 2, "marks": {"pillagers": {"group": "patrol", "rank": 4, "up": 2.6}}, "movers": [
        {"group": "patrol", "path": CREST, "speed": 3.2, "from": 27, "slots": PATROL_SLOTS}]}, options=CLEAR_AIR),
    "lookout": Scene(lookout, time=3600, args={"clouds": 400, "again": 2, "actors": [
        {"name": "Steve", "skin": 15, "path": [[LOOKOUT[0], LOOKOUT[2]], [LOOKOUT[0], LOOKOUT[2] + 1]], "speed": 0, "pitch": 9, "raise": 1.05,
         "gear": {"mainhand": "minecraft:spyglass"}}]}),
    "horses": Scene(horses, time=3600, args={"clouds": 403, "eggs": [{"egg": 4, "at": [-1720.5, 71, 492.5]}], "marks": {"horse": {"group": "wild", "rank": 0, "up": 1.9}},
        "poses": {"horse": [0, 112, 128]}}, options=air(0.2)),
    # Low among the herds, here as in the opening: the game draws none of its own, or each would turn or
    # nod at once as it took over from the mod's copy.
    "ride": Scene(ride, time=4200, args={"clouds": 420, "again": 2, "entities": 0, "eggs": [{"egg": 1, "at": [-1654, 71, 248], "yaw": 70, "age": 320, "when": 0}], "actors": [
        {"name": "Steve", "skin": 15, "path": RIDE, "speed": 9, "from": 46, "pitch": 4, "mount": {"coats": [COATS[0]]}}],
        "horses": {"path": RIDE, "speed": 9, "from": 46, "coats": COATS[1:], "slots": [[-4.6, -2.4], [3.4, -2.2], [-1.4, -4.6], [6.6, -4.4], [4.4, -7.2], [-6.4, -6.6], [10, -1.4], [9.2, -6.8], [1.4, -9.6]]}}),
    # The camera leaves so fast that Voxy is a moment late with the water that comes in at the sides: it shows the
    # edges of its pieces, black strokes. Every frame drawn five times has all of it.
    "daisy": Scene(daisy, time=CLEAR + 6000, args={
        # Before the lens goes back to her there is nothing near it: her feet sank in the sand as she came.
        "clouds": 500, "again": 4, "near": 8, "nearFrom": 6.8, "marks": {"daisy": {"group": "daisy", "rank": 0, "up": 1.45}}, "settings": {"stillMobTypes": ["minecraft:cow"]},
        # She shows her face, then looks after whoever leaves. While she is too far to be seen turning she
        # takes the pose she is found in: still, her flank and her face to us.
        "poses": {"daisy": [5.2, -42, -79]},
        "movers": [{"group": "daisy", "path": [[*DAISY], [DAISY[0] + 0.35, DAISY[1], DAISY[2] + 1]], "speed": 0, "slots": [[0, 0, 0]]},
                   {"group": "daisy", "path": [[*DAISY], [DAISY[0] + 1, DAISY[1], DAISY[2] + 0.5]], "speed": 0, "since": 1.9, "slots": [[0, 0, 0]]}]}, player=daisy_player, options=air(0)),
    "ghasts": Scene(ghasts, "the_nether", args={"clouds": 560, "movers": [{"group": f"ghast{k}", **drift(*place)} for k, place in enumerate(GHASTS)],
                                                "marks": {"ghast": {"group": "ghast10", "rank": 0, "up": 4.4}, "near": {"group": "ghast2", "rank": 0, "up": 4.4}}}, options=NETHER),
    # Two of the ghasts would hang before the slope: they are over the lava for this one.
    "piglins": Scene(piglins, "the_nether", args={"clouds": 580, "marks": {"piglins": [104, 58.5, 51]}, "movers": [
        {"group": f"ghast{k}", **drift(*{5: (58.1, 74, 98.3, 70), 7: (30.8, 81.5, 97.9, 285)}.get(k, place))} for k, place in enumerate(GHASTS)]},
                     options=NETHER),
    "endermen": Scene(endermen, "the_end", args={"clouds": 600, "settings": {"seedMobs": True, "maxDistantMobs": 9000}, "marks": {
        "first": {"group": "first", "up": 3.1}, "second": {"copy": "c11d8f30-1bf8-387a-b76c-0a1c1e250001", "up": 3.1},
        "third": {"copy": "d9b87cb8-fa13-3fed-80fe-fe1ec4fe0000", "up": 3.1}}}, options=THE_END),
    # Drawn four times, a frame keeps nothing of where the gliders were in the one before.
    "players": Scene(players, time=CLEAR + 3000, args={
        "clouds": 640, "again": 3, "marks": {"camp": {"online": 3, "up": 2.3}, "summit": {"online": 4, "up": 2.3}, "sky": {"online": 0, "up": 0.6}}, "online": [
            *[{"name": name, "skin": skin, "path": GLIDE, "speed": GLIDE_SPEED, "from": GLIDE_AHEAD, "slot": slot, "pitch": 8, "glides": True, "gear": {"chest": "minecraft:elytra"}}
              for (name, skin), slot in zip((("Alex", 0), ("Sunny", 16), ("Efe", 2)), GLIDER_SLOTS)],
            {"name": "Kai", "skin": 3, "path": [[*BY_THE_FIRE], [BY_THE_FIRE[0] + 1, BY_THE_FIRE[1], BY_THE_FIRE[2] + 1.15]], "speed": 0},
            {"name": "Ari", "skin": 10, "path": [[*SUMMIT], [SUMMIT[0] + 0.18, SUMMIT[1], SUMMIT[2] + 1]], "speed": 0, "pitch": 6, "gear": {"mainhand": "minecraft:iron_pickaxe"}}]}),
    "camp": Scene(camp, time=11900, args={"clouds": 700, "settings": {"offlineNames": False, "offlineRoam": 9}, "live": 6, "resting": CAMPERS,
        # Their names are written in the edit, in each language.
        "marks": {one["name"].lower(): {"resting": one["name"], "up": 1.55 if one["does"] == "SIT" else 2.05} for one in CAMPERS}},
                  options={**air(0.1), **CLEAR_AIR, "GRADE_BRIGHTNESS": "3.00", "GRADE_CONTRAST": "1.10", "GRADE_SATURATION": "0.98"}),
    "birds": Scene(birds, time=500, args={"clouds": 760, "settings": {"birdDensity": 0}, "flocks": FLOCKS, "eggs": [{"egg": 17, "at": [-439, 63, 235], "yaw": -120, "age": 260, "when": 1.2}]}, options=CLEAR_AIR),
    # The light Complementary needs in the Nether and the End washes the day out.
    "compat": Scene(compat, time=CLEAR + 3000, args={"clouds": 800}, options={"AMBIENT_MULT": "100", "ATM_FOG_MULT": "0.50"}),
    "outro": Scene(outro, time=CLEAR + 12200, args={"clouds": 900, "eggs": [{"egg": 23, "at": [-2969, 145, 890], "yaw": 180, "age": 300, "when": 0, "size": 45}], "marks": {"first": {"online": 0, "up": 0.6}}, "online": [
        {"name": name, "skin": skin, "path": AWAY, "speed": AWAY_SPEED, "from": AWAY_FROM + AWAY_SPEED * SHOWN_LATE, "slot": slot, "glides": True, "gear": {"chest": "minecraft:elytra"}}
        for (name, skin), slot in zip((("Alex", 0), ("Sunny", 16), ("Efe", 2)), AWAY_SLOTS)]},
                   # Straight into the sun, whose light through the grass turned it the yellow of a highlighter.
                   options={**air(0.2), "SSS_SHEEN": "false", "SSS_INTENSITY": "0.50"}),
    # So close that the pack's shadows would show their steps on her muzzle: finer ones, over less ground.
    # Her body takes a second to follow her head.
    "button": Scene(button, time=CLEAR + 2600, args={"clouds": 520, "lead": 2.5, "movers": [
        {"group": "daisy", "path": [[*DAISY], [DAISY[0] + 1, DAISY[1], DAISY[2] + 1]], "speed": 0, "slots": [[0, 0, 0]]}]},
                    options={"shadowMapResolution": "4096", "shadowDistance": "64.0"}),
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
