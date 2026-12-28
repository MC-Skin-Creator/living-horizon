"""The trailer, shot by shot, on the music's grid: 60 frames a second, 36 frames a beat, 144 a bar.

A shot starts and ends on a beat. The filming takes its takes from here (which scene, from when, how
long, what differs) and the edit its cuts, words, labels and sounds: one clock for both.
"""
from __future__ import annotations

from dataclasses import dataclass, field

FPS, BEAT, BAR = 60, 36, 144


def at(bar: float, beat: float = 1) -> int:
    """The frame a beat of a bar falls on, both counted from 1."""
    return round(((bar - 1) * 4 + beat - 1) * BEAT)


@dataclass
class Text:
    """Words on the picture, by language; *these* in gold, {Voxy} that mod's logo. {start}, {end}: beats from the shot's start."""
    words: dict[str, str]
    start: float
    end: float
    where: str | float = "low"  # low, middle, high, or how far down the picture
    size: float = 6  # how wide a letter's pixel is, in pixels of a picture 1080 high


@dataclass
class Small:
    """A line of small print, {y} down the picture."""
    words: dict[str, str]
    start: float
    end: float
    y: float = 0.93
    size: float = 3


@dataclass
class Label:
    """What follows a mob on the picture: its name over it, and how far it really is from the camera."""
    mark: str
    words: dict[str, str]
    start: float
    end: float
    distance: bool = True
    stem: float = 0  # how high over it the name stands, on a line
    more: dict[str, str] = field(default_factory=dict)  # after the name, in grey
    within: tuple[float, float] = (0, 1)  # the part of the picture's width it stays in


@dataclass
class Slider:
    """One of the game's sliders, with its words: where its handle is, 0 to 1, or how it goes there."""
    words: dict[str, str]
    at: float = 0
    wide: int = 150
    # Dragged to: (beat it starts, beat it is there, where, what it then says).
    drag: tuple[float, float, float, dict[str, str]] | None = None
    name: dict[str, str] = field(default_factory=dict)  # the setting's, over it


@dataclass
class Sliders:
    """The game's sliders over the picture, side by side."""
    list: list[Slider]
    start: float
    end: float
    y: float = 0.86


@dataclass
class Shot:
    name: str
    first: int
    frames: int
    # The film each part of the shot shows: (frame of the shot it starts at, take). A wave carries one into the next.
    takes: list[tuple[int, str]]
    texts: list[Text] = field(default_factory=list)
    labels: list[Label] = field(default_factory=list)
    small: list[Small] = field(default_factory=list)
    sliders: list["Sliders"] = field(default_factory=list)
    extras: dict = field(default_factory=dict)


@dataclass
class Cue:
    """A sound at a beat of a shot: one of the game's, by its file, or one of mix.py's ("rush:0.65")."""
    shot: str
    beat: float
    sound: str
    gain: float = -12  # decibels
    pan: float = 0  # -1 left, 1 right
    far: float = 0  # 0 close by, 1 on the horizon: less treble, more echo
    rate: float = 1
    length: float | None = None  # seconds, again and again if it is shorter
    rises: float = 0
    falls: float = 0.05


@dataclass
class Film:
    """One take: its scene, the frame of the shot it starts at, how many it lasts, what differs from the scene."""
    scene: str
    start: int
    frames: int
    args: dict = field(default_factory=dict)
    pack: str | None = None


def en_fr(en: str, fr: str) -> dict[str, str]:
    return {"en": en, "fr": fr}


TAGLINE = en_fr("Life, as far as you can see.", "La vie, à perte de vue.")

# What the game itself is set to, all along: what it has least of. It is said in its own words, on its own sliders.
RENDER, SIMULATION = en_fr("Render Distance: 2 Chunks", "Distance d'affichage : 2 chunks"), en_fr("Simulation Distance: 5 Chunks", "Distance de simulation : 5 chunks")
OFFLINE = en_fr("(offline)", "(hors ligne)")  # as the mod writes it after their names
GAME = [Slider(RENDER, 0.0), Slider(SIMULATION, 0.0)]

SHOTS = [
    # One flight, never cut, over one valley. The world comes to it in three times: the game's own
    # render distance, the far terrain of Voxy, then life.
    Shot("opening", at(1), 11 * BAR, [(0, "open_near"), (3 * BAR, "open_far"), (6 * BAR, "open_life")], [
        Text(en_fr("This is your render distance.", "Voici votre distance d'affichage."), 1.2, 10.9, 0.735),
        Text(en_fr("{Voxy} Voxy and {Distant Horizons} Distant Horizons go *further.*", "{Voxy} Voxy et {Distant Horizons} Distant Horizons vont *plus loin.*"), 13.6, 19),
        Text(en_fr("But out there, *nothing lives.*", "Mais là-bas, *rien ne vit.*"), 19.6, 23.7),
        Text(en_fr("Same settings. *Living Horizon takes over.*", "Mêmes réglages. *Living Horizon prend le relais.*"), 37.4, 43.7, 0.8),
    ], sliders=[Sliders(GAME, 2.2, 10.9), Sliders(GAME, 38.2, 43.7, 0.9)],
        extras={"logo": {"start": 27.6, "end": 36.8, "y": 0.29, "wide": 0.6, "under": TAGLINE}, "dark": [(0, 1.5)]}),
    # Things to look for, each found where it is: far away. A wide view, then the eye goes there.
    Shot("village", at(12), 3 * BAR, [(0, "village")], [
        Text(en_fr("A village, *1,500 blocks away.*", "Un village, *à 1 500 blocs.*"), 5.6, 11.7)],
        [Label("village", en_fr("Village", "Village"), 0.8, 3.6, stem=60)]),
    Shot("pillagers", at(15), 2 * BAR, [(0, "pillagers")], [
        Text(en_fr("See pillagers *before they see you.*", "Voyez les pillards *avant qu'ils ne vous voient.*"), 0.4, 7.7)],
        [Label("pillagers", en_fr("Pillagers", "Pillards"), 0.8, 7.5, stem=40)]),
    Shot("spyglass", at(17), BAR, [(0, "lookout")], [
        Text(en_fr("Looking for a horse?", "Vous cherchez un cheval ?"), 0.4, 3.9, "high")]),
    Shot("horses", at(18), BAR, [(0, "horses")], [],
         [Label("horse", en_fr("Horse", "Cheval"), 1.7, 3.95, within=(0.3, 0.7))], extras={"spyglass": 0.0}),
    Shot("ride", at(19), 2 * BAR, [(0, "ride")]),
    # One cow, one shot, no cut: as far as one likes.
    Shot("daisy", at(21), 5 * BAR, [(0, "daisy")], [
        Text(en_fr("How far can you see?", "Jusqu'où voyez-vous ?"), 0.4, 5, "high"),
        Text(en_fr("*No limit.*", "*Sans limite.*"), 12.9, 18.9, "high", 10),
        Text(en_fr("You set the distance to suit your PC.", "Vous réglez la distance, selon votre PC."), 14.2, 18.9, 0.745, 5)],
        [Label("daisy", en_fr("Daisy the cow", "Marguerite la vache"), 0.4, 11.7, distance=False)],
        sliders=[Sliders([Slider(en_fr("3,000 blocks", "3\u00a0000 blocs"), 0.75, 200, (15.8, 17.2, 1.0, en_fr("Unlimited", "Illimitée")),
                                 en_fr("Mob Render Distance", "Distance d'affichage des créatures"))], 14.4, 18.9, 0.885)],
        extras={"counter": {"mark": "daisy", "start": 0.8, "end": 14}, "into": (18.8, 20)}),
    Shot("ghasts", at(26), 2 * BAR, [(0, "ghasts")], [
        Text(en_fr("The Nether", "Le Nether"), 1.4, 4.9, "high", 13)],
        [Label("ghast", en_fr("Ghast", "Ghast"), 4.4, 7.9)], extras={"from": (0, 1.6)}),
    Shot("piglins", at(28), 2 * BAR, [(0, "piglins")], [
        # All in white: the yellow of the others is the lava's.
        Text(en_fr("Every piglin, across the lava.", "Chaque piglin, par-delà la lave."), 0.4, 7.6)],
         [Label("piglins", en_fr("Piglins", "Piglins"), 0.8, 7.6)]),
    # One island, the next, one on the horizon: one take, never cut.
    Shot("endermen", at(30), 5 * BAR, [(0, "endermen")], [
        Text(en_fr("The End", "L'End"), 0.5, 6.4, "high", 13),
        Text(en_fr("Endermen *on every island,*", "Des Endermen *sur chaque île,*"), 8.9, 13.7),
        Text(en_fr("even where *no one has ever been.*", "même là où *personne n'est jamais allé.*"), 14.9, 19.7)],
        [Label("first", en_fr("Enderman", "Enderman"), 8.8, 10.9), Label("second", en_fr("Enderman", "Enderman"), 11.8, 13.9),
         Label("third", en_fr("Enderman", "Enderman"), 14.8, 19.7)], extras={"dark": [(0, 0.8)]}),
    # Three of them in one picture, then each.
    Shot("players", at(35), 5 * BAR, [(0, "players")], [
        Text(en_fr("Your friends, *at any distance.*", "Vos amis, *à n'importe quelle distance.*"), 0.4, 19.7)],
        [Label("camp", en_fr("Kai", "Kai"), 1, 9.1, stem=50), Label("summit", en_fr("Ari", "Ari"), 2, 5.0, stem=50),
         Label("summit", en_fr("Ari", "Ari"), 10.6, 14.1, stem=50), Label("sky", en_fr("Alex", "Alex"), 3, 5.0, stem=50),
         Label("sky", en_fr("Alex", "Alex"), 15.6, 19.7)],
        [Small(en_fr("with the mod on the server too", "avec le mod aussi sur le serveur"), 1.4, 19.7)], extras={"follows": 16}),
    Shot("camp", at(40), 2 * BAR, [(0, "camp")], [
        Text(en_fr("Logged off? *They live on.*", "Déconnectés ? *Leur vie continue.*"), 0.4, 7.6)],
        [Label(name.lower(), en_fr(name, name), start, 7.6, distance=False, stem=stem, more=OFFLINE)
         for name, start, stem in (("Makena", 0.6, 0), ("Noor", 1.0, 20), ("Sunny", 1.4, 90), ("Zuri", 1.8, 0))]),
    Shot("birds", at(42), 3 * BAR, [(0, "birds")], [
        Text(en_fr("Birds *fill the sky.*", "Des oiseaux *plein le ciel.*"), 0.6, 11.6)]),
    # One view, whatever draws it; and the mods whose mobs, looks or menus it goes along with.
    Shot("compat", at(45), 3 * BAR, [(k * 2 * BEAT, f"compat_{name}") for k, name in enumerate(("voxy", "dh", "photon", "bsl", "complementary", "solas"))],
         extras={"cuts": True, "names": {"heading": en_fr("Works with", "Compatible avec"), "start": 0, "end": 12.2, "list": [
             (0, "Voxy"), (2, "Distant Horizons"), (4, "Photon"), (6, "BSL"), (8, "Complementary"), (10, "Solas")]},
             "chips": {"start": 1, "end": 12.2, "rows": [["Iris", "Sodium", "GeckoLib", "Useless Reptile"], ["Entity Model Features", "Entity Texture Features"]]}}),
    Shot("outro", at(48), 6 * BAR, [(0, "outro")], labels=[Label("first", en_fr("Alex", "Alex"), 1.4, 7.4, stem=30)], small=[
        Small(en_fr("Fabric  ·  Quilt  ·  NeoForge  ·  Forge", "Fabric  ·  Quilt  ·  NeoForge  ·  Forge"), 11, 22.4, 0.79, 4),
        Small(en_fr("Minecraft 1.20 to 26.4", "Minecraft 1.20 à 26.4"), 11.5, 22.4, 0.842, 4),
        Small(en_fr("Modrinth  ·  CurseForge  ·  Nexus Mods", "Modrinth  ·  CurseForge  ·  Nexus Mods"), 12, 22.4, 0.894, 4),
        Small(en_fr("Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.",
                    "Produit non officiel, ni approuvé par Mojang ou Microsoft, ni associé à eux."), 13, 22.4, 0.965)],
        extras={"logo": {"start": 6.4, "end": 22.8, "y": 0.2, "wide": 0.62, "under": TAGLINE}, "dark": [(24, 21.6)]}),
    Shot("button", at(54), BAR, [(0, "button")], [], [], extras={"dark": [(0, 0.35), (4, 3.2)]}),
]
# The shots filmed at the game's least, which say so in a corner.
SETTINGS = ("village", "pillagers", "ride", "daisy", "ghasts", "piglins", "endermen", "players", "birds")

SNAP = 1.75 / 0.6  # the beat an eye starts to go far away; it is there on the fourth
RUSH = "rush:0.65"

SOUNDS = [
    Cue("opening", 12, "wave:1.5", -11), Cue("opening", 24, "wave:2.2", -6),
    Cue("opening", 25.3, "mob/sheep/say1", -13, -0.4, 0.45), Cue("opening", 26.5, "mob/cow/say2", -13, 0.35, 0.45), Cue("opening", 28.9, "mob/sheep/say3", -15, 0.5, 0.5),
    Cue("opening", 31.1, "mob/horse/idle2", -16, -0.3, 0.5), Cue("opening", 33.6, "mob/cow/say4", -15, -0.5, 0.45), Cue("opening", 36.3, "mob/sheep/say2", -14, 0.2, 0.4),
    Cue("opening", 38.9, "mob/horse/idle1", -15, 0.4, 0.4), Cue("opening", 41.4, "mob/sheep/say1", -15, -0.3, 0.4), Cue("opening", 2.2, "random/click", -24), Cue("opening", 38.2, "random/click", -24),
    Cue("village", 2.1 / 0.6, "rush:1.3", -13), Cue("village", 5.9, "block/bell/bell_use01", -10, 0, 0.35), Cue("village", 7.4, "mob/villager/idle1", -13, -0.3, 0.3),
    Cue("village", 9.3, "mob/villager/yes2", -14, 0.35, 0.3), Cue("village", 10.8, "mob/villager/idle2", -15, -0.1, 0.35),
    Cue("pillagers", 0.1, "event/raid/raidhorn_02", -14, 0.2, 0.5), Cue("pillagers", SNAP, RUSH, -13), Cue("pillagers", 5, "mob/pillager/idle2", -13, 0.1, 0.35),
    Cue("spyglass", 1.75, "item/spyglass/use", -7),
    Cue("horses", 0.2, "mob/sheep/say2", -17, -0.3, 0.5), Cue("horses", 2.0, "mob/horse/idle1", -12, 0.1, 0.35),
    *[Cue("ride", 0.25 * k, f"mob/horse/gallop{1 + k * 3 % 4}", -17 + 2.5 * (k % 4 == 0), (-0.5, 0.3, -0.1, 0.55)[k % 4], 0.1, 0.94 + 0.04 * (k * 5 % 4)) for k in range(32)],
    Cue("ride", 2.1, "mob/horse/breathe2", -13, 0.3, 0.1), Cue("ride", 5.2, "mob/horse/idle3", -13, -0.4, 0.2),
    Cue("daisy", 0.4, "mob/cow/say1", -8), Cue("daisy", 11.67, RUSH, -10), Cue("daisy", 13.2, "mob/cow/say3", -10, 0, 0.35), Cue("daisy", 17.2, "random/click", -20),
    Cue("daisy", 16.9, "portal/trigger", -13, length=2.6, rises=0.8, falls=0.6),
    Cue("ghasts", 0, "portal/travel", -17, length=2.2, falls=1.6), Cue("ghasts", 1.3, "mob/ghast/moan3", -11, -0.35, 0.5), Cue("ghasts", 4.6, "mob/ghast/moan5", -9, 0.2, 0.35),
    Cue("ghasts", 0, "liquid/lava", -20, length=9.4, rises=0.5, falls=0.6),
    Cue("piglins", 0.6, "mob/piglin/idle1", -14, -0.4, 0.3), Cue("piglins", 1.9, "mob/piglin/idle3", -14, 0.3, 0.3), Cue("piglins", 3.4, "mob/piglin/jealous2", -14, -0.1, 0.3),
    Cue("piglins", 5.0, "mob/piglin/celebrate1", -13, 0.4, 0.3), Cue("piglins", 6.6, "mob/piglin/idle5", -15, -0.3, 0.3),
    Cue("endermen", 0.1, "ambient/weather/end_flash1", -13, 0, 0.3), Cue("endermen", 4.6 / 0.6, "rush:0.75", -13), Cue("endermen", 6.5 / 0.6, "rush:0.65", -13), Cue("endermen", 8.3 / 0.6, "rush:0.65", -13),
    Cue("endermen", 9.4, "mob/endermen/idle2", -13, -0.3, 0.3), Cue("endermen", 12.4, "mob/endermen/idle4", -14, 0.2, 0.4), Cue("endermen", 16.2, "mob/endermen/idle1", -15, 0, 0.5),
    Cue("players", 0, "item/elytra/elytra_loop", -21, 0.2, 0.4, length=12, rises=0.8, falls=0.8), Cue("players", 2.75 / 0.6, "rush:0.8", -13), Cue("players", 5.5 / 0.6, "rush:1", -13),
    Cue("players", 8.5 / 0.6, "rush:1", -13), Cue("players", 6.6, "block/campfire/crackle2", -15, 0, 0.2), Cue("players", 7.9, "block/campfire/crackle4", -15, 0.1, 0.2),
    *[Cue("camp", beat, f"block/campfire/crackle{1 + k % 6}", -12, 0.15, 0.05) for k, beat in enumerate((0.1, 1.2, 2.5, 3.5, 4.8, 5.9, 7.0))],
    *[Cue("birds", beat, f"mob/parrot/fly{n}", gain, pan, 0.2) for beat, n, gain, pan in ((0.1, 2, -14, -0.4), (1.3, 5, -14, 0.3), (2.6, 7, -15, 0.6), (4.6, 3, -14, 0.5), (5.5, 6, -14, 0.1),
                                                                                       (6.6, 2, -15, 0.4), (7.7, 5, -13, -0.5), (8.8, 7, -14, -0.2), (10.1, 4, -15, 0.2))],
    *[Cue("compat", 2 * k, "item/spyglass/stop", -14) for k in range(6)],
    Cue("outro", 0, "item/elytra/elytra_loop", -13, 0, 0.1, length=7, rises=0.05, falls=5.5),
    Cue("button", 1.0, "mob/cow/say1", -5),
]

NO_LIFE = {"settings": {"enabled": False, "distantMobs": False, "distantEntities": False, "offlinePlayers": False, "skyBirds": False}}
WAVE = 84  # frames a wave takes to reach the horizon
WAVES = {"open_life": 132}  # the one that brings life takes its time
# None of the game's own mobs near the camera: what lives comes with the light.
EMPTY = {**NO_LIFE, "entities": 0}

TAKES = {
    # In a game without Voxy (`game --far none`): Photon draws the fog of the render distance only there.
    "open_near": Film("opening", 0, 3 * BAR + WAVE, {**EMPTY, "voxy": False}),
    "open_far": Film("opening", 3 * BAR, 3 * BAR + WAVES["open_life"], EMPTY),
    "open_far_depth": Film("opening", 3 * BAR, WAVE, {"depth": [[0, WAVE]]}),
    "open_life": Film("opening", 6 * BAR, 5 * BAR, {"depth": [[0, WAVES["open_life"]]], "entities": 0}),
    **{name: Film(name, 0, frames) for name, frames in (
        ("village", 3 * BAR), ("pillagers", 2 * BAR), ("lookout", BAR), ("horses", BAR), ("ride", 2 * BAR), ("daisy", 5 * BAR), ("ghasts", 2 * BAR),
        ("piglins", 2 * BAR), ("endermen", 5 * BAR), ("players", 5 * BAR), ("camp", 2 * BAR), ("birds", 3 * BAR), ("outro", 6 * BAR), ("button", BAR))},
    # No pack at all, so the game's own clouds, over the mountains, and Voxy's fog off in its settings: it hides them.
    "compat_voxy": Film("compat", 0, 72, {"cloudsAt": 400, "voxyFog": False}, pack="none"),
    # Its land comes up a little at a time.
    "compat_dh": Film("compat", 72, 72, {"settle": 45}, pack="distanthorizons"),
    "compat_photon": Film("compat", 144, 72, pack="photon"),
    "compat_bsl": Film("compat", 216, 72, pack="bsl"),
    "compat_complementary": Film("compat", 288, 72, pack="complementary"),
    "compat_solas": Film("compat", 360, 72, pack="solas"),
}

# How far away the land of a take is comes from another one of the same moment: the mod reads the far
# terrain's depth, and that take was filmed without the mod.
DEPTHS = {"open_far": "open_far_depth"}

# Light and colour given in the edit, by take; "then" says what they become, each time between two frames of it.
LOOKS: dict[str, dict] = {
    # One hand for the three: each is seen through the next.
    **dict.fromkeys(("open_near", "open_far", "open_life"), {"clear": 0.4, "lift": 1.12, "contrast": 0.35, "colour": 1.12, "green": 32}),
    # Fifteen hundred blocks of morning air, once the lens goes through them.
    "village": {"light": 1.05, "contrast": 0.3, "colour": 1.05, "then": [(126, 216, {"air": (0.12, 0.12, 0.13), "gain": (1.06, 1.05, 1.05), "contrast": 0.4, "colour": 1.08})]},
    "horses": {"clear": 0.5, "lift": 1.2, "contrast": 0.2},
    "pillagers": {"contrast": 0.15, "colour": 1.06},
    "lookout": {"clear": 0.4, "lift": 1.12, "contrast": 0.35, "colour": 1.12},
    "ride": {"contrast": 0.25, "colour": 1.08},
    # The haze over the camp; against the sky, where there is no ground to find it on, a plain hand.
    "players": {"clear": 0.35, "lift": 1.1, "contrast": 0.35, "colour": 1.12, "then": [
        (165, 219, {"clear": 0.3, "lift": 1.15, "contrast": 0.25, "colour": 1.05}), (330, 390, {"contrast": 0.55, "colour": 1.12})]},
    "camp": {"light": 1.15, "gamma": 1.08, "contrast": 0.2},
    # A little of the gold of the evening taken off the herds.
    "outro": {"light": 1.04, "contrast": 0.2, "colour": 0.95},
    # The packs one after the other, each as clear as the next.
    "compat_voxy": {"light": 0.95, "gamma": 1.12, "contrast": 0.35, "colour": 1.35},
    "compat_dh": {"clear": 0.4, "lift": 1.12, "contrast": 0.35, "colour": 1.12, "green": 22},
    "compat_photon": {"clear": 0.4, "lift": 1.12, "contrast": 0.35, "colour": 1.12},
    "compat_bsl": {"clear": 0.35, "lift": 1.12, "contrast": 0.35, "colour": 1.12},
    "compat_complementary": {"clear": 0.4, "lift": 1.12, "contrast": 0.4, "colour": 1.1},
    "compat_solas": {"clear": 0.5, "lift": 1.1, "contrast": 0.45, "colour": 1.12},
    # Out of the dark for the first island, then a mile of haze between the eye and the last one.
    "endermen": {"light": 1.1, "contrast": 0.35, "colour": 1.08, "then": [(498, 543, {"clear": 0.3, "lift": 1.15, "contrast": 0.3, "colour": 1.1})]},
    # One lava for both.
    "ghasts": {"light": 0.84, "gain": (1.11, 0.87, 1.24), "gamma": 1.35, "contrast": 0.5},
    "piglins": {"light": 0.84, "gain": (1.11, 0.87, 1.24), "gamma": 1.35, "contrast": 0.5, "then": [
        (108, 144, {"light": 1.18, "gain": (1.05, 0.97, 1.22), "gamma": 1.27, "contrast": 0.36})]},
    # Three kilometres of it, once the lens goes there: the sand and the cow have the colours they had up close.
    "daisy": {"then": [(420, 448, {"air": (0.13, 0.15, 0.19), "gain": (1.08, 1.07, 1.05), "contrast": 0.3, "colour": 1.1})]},
}
# "clear" takes the haze off where it is, as thick as it is there, and "lift" gives the light it took. "green" is
# how far a green may stand out from the two other colours before it is held back: Voxy and Distant Horizons
# draw sugar cane and bamboo in one that glows.
PLAIN = {"clear": 0, "lift": 1, "air": (0, 0, 0), "gain": (1, 1, 1), "light": 1, "gamma": 1, "contrast": 0, "warm": 0, "colour": 1, "green": 255}


def look(take: str, i: int) -> dict:
    """Light and colour of one frame of a take."""
    def between(old, new, u: float):
        return tuple(between(a, b, u) for a, b in zip(old, new)) if isinstance(old, tuple) else old + (new - old) * u
    given = {**PLAIN, **LOOKS.get(take, {})}
    for a, b, then in given.pop("then", ()):
        # What is not named again goes back to plain.
        u = min(1, max(0, (i - a) / (b - a)))
        given = {name: between(value, then.get(name, PLAIN[name]), u) for name, value in given.items()}
    return given


FRAMES = max(shot.first + shot.frames for shot in SHOTS)


def check() -> None:
    """Every shot follows the one before, on a beat; every take covers what is shown of it."""
    due = 0
    for shot in SHOTS:
        assert shot.first == due, f"{shot.name} starts at {shot.first}, not {due}"
        assert shot.first % (BEAT // 2) == 0 and shot.frames % (BEAT // 2) == 0, shot.name
        due += shot.frames
        for i, (start, take) in enumerate(shot.takes):
            film = TAKES[take]
            end = shot.takes[i + 1][0] if i + 1 < len(shot.takes) else shot.frames
            if i + 1 < len(shot.takes) and not shot.extras.get("cuts"):
                end += WAVES.get(shot.takes[i + 1][1], WAVE)  # still under the wave
            assert film.start <= start and film.start + film.frames >= end, f"{take} is too short"


if __name__ == "__main__":
    check()
    for shot in SHOTS:
        print(f"{shot.first / FPS:7.2f} s  bar {shot.first // BAR + 1:2}  {shot.frames / FPS:5.2f} s  {shot.name:10} "
              + " / ".join(text.words["en"] for text in shot.texts))
    print(f"{FRAMES} frames, {FRAMES / FPS:.1f} s")
