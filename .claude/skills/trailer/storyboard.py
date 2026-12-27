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
    """Words on the picture, by language; *these* in the logo's colours. {start}, {end}: beats from the shot's start."""
    words: dict[str, str]
    start: float
    end: float
    where: str = "low"  # low, middle, high
    size: float = 1.0
    weight: int = 700


@dataclass
class Small:
    """A line of small print, {y} down the picture."""
    words: dict[str, str]
    start: float
    end: float
    y: float = 0.925
    size: float = 1.0


@dataclass
class Label:
    """What follows a mob on the picture: its name, and how far it really is from the camera."""
    mark: str
    words: dict[str, str]
    start: float
    end: float
    side: int = 1  # the words to the right of the stem, or -1 to its left
    distance: bool = True
    stem: float = 92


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

SHOTS = [
    # One flight, never cut, over one valley. The world comes to it in three times: the game's own
    # render distance, the far terrain of Voxy, then life.
    Shot("opening", at(1), 10 * BAR, [(0, "open_near"), (2 * BAR, "open_far"), (6 * BAR, "open_life")], [
        Text(en_fr("This is your render distance.", "Voici votre distance d'affichage."), 2, 7.6),
        Text(en_fr("Voxy and Distant Horizons go *further.*", "Voxy et Distant Horizons vont *plus loin.*"), 9.6, 15.6),
        Text(en_fr("But out there, *nothing lives.*", "Mais là-bas, *rien ne vit.*"), 17.4, 23),
    ], extras={"logo": {"start": 27.4, "end": 39.4, "y": 0.3, "wide": 0.6, "under": TAGLINE}, "dark": [(0, 1.5)]}),
    # Things to look for, each found where it is: far away. A wide view, then the eye goes there.
    Shot("village", at(11), 2 * BAR, [(0, "village")], [
        Text(en_fr("A village *on the horizon.*", "Un village *à l'horizon.*"), 0.4, 7.6)],
        [Label("village", en_fr("Village", "Village"), 0.8, 3.2, stem=150)]),
    Shot("pillagers", at(13), 2 * BAR, [(0, "pillagers")], [
        Text(en_fr("See pillagers *before they see you.*", "Voyez les pillards *avant qu'ils ne vous voient.*"), 0.4, 7.6)],
        [Label("pillagers", en_fr("Pillagers", "Pillards"), 0.8, 7.4, stem=130)]),
    Shot("spyglass", at(15), BAR, [(0, "lookout")], [
        Text(en_fr("Looking for a horse?", "Vous cherchez un cheval ?"), 0.4, 3.9)]),
    Shot("horses", at(16), BAR, [(0, "horses")], [],
         [Label("horse", en_fr("Horse", "Cheval"), 1.7, 3.95, stem=110)], extras={"spyglass": 0.0}),
    Shot("ride", at(17), 2 * BAR, [(0, "ride")]),
    # One cow, one shot, no cut: as far as one likes.
    Shot("daisy", at(19), 4 * BAR, [(0, "daisy")], [
        Text(en_fr("How far can you see?", "Jusqu'où voyez-vous ?"), 0.4, 5, "high"),
        Text(en_fr("*No limit.*", "*Sans limite.*"), 12.9, 15.4, "high", 1.75, 800)],
        [Label("daisy", en_fr("Daisy the cow", "Marguerite la vache"), 0.4, 12.0, distance=False, stem=120)],
        extras={"gauge": {"mark": "daisy", "start": 0.8, "end": 15.4, "most": 3000, "stops": [
            (68, en_fr("vanilla stops drawing her", "le jeu cesse de l'afficher"), -1), (192, en_fr("render distance", "distance d'affichage"), 1)]},
            "into": (14.8, 16)}),
    Shot("ghasts", at(23), 2 * BAR, [(0, "ghasts")], [
        Text(en_fr("The Nether", "Le Nether"), 0.5, 4.6, "middle", 2.2, 800)],
        [Label("ghast", en_fr("Ghast", "Ghast"), 4.4, 7.9)], extras={"from": (0, 1.6)}),
    Shot("piglins", at(25), 2 * BAR, [(0, "piglins")], [
        Text(en_fr("Every piglin, *across the lava.*", "Chaque piglin, *par-delà la lave.*"), 0.4, 7.6)],
         [Label("piglins", en_fr("Piglins", "Piglins"), 0.8, 7.6)]),
    Shot("islands", at(27), 2 * BAR, [(0, "islands")], [
        Text(en_fr("The End", "L'End"), 0.5, 5.4, "middle", 2.2, 800)], extras={"dark": [(0, 0.8)]}),
    Shot("endermen", at(29), 2 * BAR, [(0, "endermen")], [
        Text(en_fr("Endermen *on every island,*", "Des Endermen *sur chaque île,*"), 0.2, 3.9),
        Text(en_fr("even where *no one has ever been.*", "même là où *personne n'est jamais allé.*"), 4.0, 7.7)],
        [Label("first", en_fr("Enderman", "Enderman"), 0.2, 1.5), Label("second", en_fr("Enderman", "Enderman"), 2.1, 3.5),
         Label("third", en_fr("Enderman", "Enderman"), 4.2, 7.7)]),
    Shot("players", at(31), 2 * BAR, [(0, "players")], [
        Text(en_fr("Your friends, *at any distance.*", "Vos amis, *à n'importe quelle distance.*"), 0.4, 7.6)],
        [Label("player", {"en": "Alex", "fr": "Alex"}, 0.8, 7.6, stem=180)],
        [Small(en_fr("with the mod on the server too", "avec le mod aussi sur le serveur"), 1.4, 7.6)], extras={"follows": 4}),
    Shot("camp", at(33), 2 * BAR, [(0, "camp")], [
        Text(en_fr("Logged off? *They live on.*", "Déconnectés ? *Leur vie continue.*"), 0.4, 7.6)]),
    Shot("birds", at(35), BAR, [(0, "birds")], [
        Text(en_fr("Birds *fill the sky.*", "Des oiseaux *plein le ciel.*"), 0.2, 3.9)]),
    # One view, whatever draws it.
    Shot("compat", at(36), 3 * BAR, [(k * 2 * BEAT, f"compat_{name}") for k, name in enumerate(("voxy", "dh", "photon", "bsl", "complementary", "solas"))],
         extras={"cuts": True, "names": {"heading": en_fr("Works with", "Compatible avec"), "start": 0, "end": 12.2, "list": [
             (0, "Voxy"), (2, "Distant Horizons"), (4, "Photon"), (6, "BSL"), (8, "Complementary"), (10, "Solas")]}}),
    Shot("outro", at(39), 5 * BAR, [(0, "outro")], small=[
        Small(en_fr("Fabric  ·  Quilt  ·  NeoForge  ·  Forge", "Fabric  ·  Quilt  ·  NeoForge  ·  Forge"), 6, 18.4, 0.8, 1.5),
        Small(en_fr("Minecraft 1.20 to 26.4", "Minecraft 1.20 à 26.4"), 6.5, 18.4, 0.848, 1.5),
        Small(en_fr("Modrinth  ·  CurseForge  ·  Nexus Mods", "Modrinth  ·  CurseForge  ·  Nexus Mods"), 7, 18.4, 0.896, 1.5),
        Small(en_fr("Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.",
                    "Produit non officiel, ni approuvé par Mojang ou Microsoft, ni associé à eux."), 8, 18.4, 0.965, 0.62)],
        extras={"logo": {"start": 2, "end": 18.8, "y": 0.27, "wide": 0.66, "under": TAGLINE}, "dark": [(20, 17.6)]}),
    Shot("button", at(44), BAR, [(0, "button")], [], [], extras={"dark": [(0, 0.35), (4, 3.2)]}),
]

SNAP = 1.75 / 0.6  # the beat an eye starts to go far away; it is there on the fourth
RUSH = "rush:0.65"

SOUNDS = [
    Cue("opening", 8, "wave:1.5", -11), Cue("opening", 24, "wave:1.5", -7),
    Cue("opening", 25.3, "mob/sheep/say1", -13, -0.4, 0.45), Cue("opening", 26.5, "mob/cow/say2", -13, 0.35, 0.45), Cue("opening", 28.9, "mob/sheep/say3", -15, 0.5, 0.5),
    Cue("opening", 31.1, "mob/horse/idle2", -16, -0.3, 0.5), Cue("opening", 33.6, "mob/cow/say4", -15, -0.5, 0.45), Cue("opening", 36.3, "mob/sheep/say2", -14, 0.2, 0.4),
    Cue("village", SNAP, RUSH, -13), Cue("village", 4, "block/bell/bell_use01", -10, 0, 0.35), Cue("village", 5.3, "mob/villager/idle1", -13, -0.3, 0.3),
    Cue("village", 6.7, "mob/villager/yes2", -14, 0.35, 0.3),
    Cue("pillagers", 0.1, "event/raid/raidhorn_02", -14, 0.2, 0.5), Cue("pillagers", SNAP, RUSH, -13), Cue("pillagers", 5, "mob/pillager/idle2", -13, 0.1, 0.35),
    Cue("spyglass", 1.75, "item/spyglass/use", -7),
    Cue("horses", 0.2, "mob/sheep/say2", -17, -0.3, 0.5), Cue("horses", 2.0, "mob/horse/idle1", -12, 0.1, 0.35),
    *[Cue("ride", 0.25 * k, f"mob/horse/gallop{1 + k * 3 % 4}", -17 + 2.5 * (k % 4 == 0), (-0.5, 0.3, -0.1, 0.55)[k % 4], 0.1, 0.94 + 0.04 * (k * 5 % 4)) for k in range(32)],
    Cue("ride", 2.1, "mob/horse/breathe2", -13, 0.3, 0.1), Cue("ride", 5.2, "mob/horse/idle3", -13, -0.4, 0.2),
    Cue("daisy", 0.4, "mob/cow/say1", -8), Cue("daisy", 11.67, RUSH, -10), Cue("daisy", 13.2, "mob/cow/say3", -10, 0, 0.35),
    Cue("daisy", 12.9, "portal/trigger", -13, length=2.6, rises=0.8, falls=0.6),
    Cue("ghasts", 0, "portal/travel", -17, length=2.2, falls=1.6), Cue("ghasts", 1.3, "mob/ghast/moan3", -11, -0.35, 0.5), Cue("ghasts", 4.6, "mob/ghast/moan5", -9, 0.2, 0.35),
    Cue("ghasts", 0, "liquid/lava", -20, length=9.4, rises=0.5, falls=0.6),
    Cue("piglins", 0.6, "mob/piglin/idle1", -14, -0.4, 0.3), Cue("piglins", 1.9, "mob/piglin/idle3", -14, 0.3, 0.3), Cue("piglins", 3.4, "mob/piglin/jealous2", -14, -0.1, 0.3),
    Cue("piglins", 5.0, "mob/piglin/celebrate1", -13, 0.4, 0.3), Cue("piglins", 6.6, "mob/piglin/idle5", -15, -0.3, 0.3),
    Cue("islands", 0.1, "ambient/weather/end_flash1", -13, 0, 0.3),
    # The eye goes from one island to the next in the wink of their own teleport.
    Cue("endermen", 0.5, "mob/endermen/idle2", -13, -0.3, 0.35), Cue("endermen", 1.7, "mob/endermen/portal", -12, 0.3, 0.3), Cue("endermen", 3.7, "mob/endermen/portal2", -12, -0.3, 0.3),
    Cue("endermen", 4.9, "mob/endermen/idle4", -13, 0.2, 0.4),
    Cue("players", 0, "item/elytra/elytra_loop", -17, length=4.7, rises=0.4, falls=0.5), Cue("players", SNAP, RUSH, -13),
    *[Cue("camp", beat, f"block/campfire/crackle{1 + k % 6}", -12, 0.15, 0.05) for k, beat in enumerate((0.1, 1.2, 2.5, 3.5, 4.8, 5.9, 7.0))],
    Cue("birds", 0.1, "mob/parrot/fly2", -14, -0.4, 0.2), Cue("birds", 1.3, "mob/parrot/fly5", -14, 0.3, 0.2), Cue("birds", 2.6, "mob/parrot/fly7", -15, 0.6, 0.3),
    *[Cue("compat", 2 * k, "item/spyglass/stop", -14) for k in range(6)],
    Cue("button", 1.0, "mob/cow/say1", -5),
]

NO_LIFE = {"settings": {"enabled": False, "distantMobs": False, "distantEntities": False, "offlinePlayers": False, "skyBirds": False}}
WAVE = 84  # frames a wave takes to reach the horizon

TAKES = {
    # In a game without Voxy (`game --far none`): Photon draws the fog of the render distance only there.
    "open_near": Film("opening", 0, 2 * BAR + WAVE, {**NO_LIFE, "voxy": False}),
    "open_far": Film("opening", 2 * BAR, 4 * BAR + WAVE, NO_LIFE),
    "open_far_depth": Film("opening", 2 * BAR, WAVE, {"depth": [[0, WAVE]]}),
    "open_life": Film("opening", 6 * BAR, 4 * BAR, {"depth": [[0, WAVE]]}),
    **{name: Film(name, 0, frames) for name, frames in (
        ("village", 2 * BAR), ("pillagers", 2 * BAR), ("lookout", BAR), ("horses", BAR), ("ride", 2 * BAR), ("daisy", 4 * BAR), ("ghasts", 2 * BAR),
        ("piglins", 2 * BAR), ("islands", 2 * BAR), ("endermen", 2 * BAR), ("players", 2 * BAR), ("camp", 2 * BAR), ("birds", BAR), ("outro", 5 * BAR),
        ("button", BAR))},
    "compat_voxy": Film("compat", 0, 72, pack="none"),
    "compat_dh": Film("compat", 72, 72, pack="distanthorizons"),
    "compat_photon": Film("compat", 144, 72, pack="photon"),
    "compat_bsl": Film("compat", 216, 72, pack="bsl"),
    "compat_complementary": Film("compat", 288, 72, pack="complementary"),
    "compat_solas": Film("compat", 360, 72, pack="solas"),
}

# How far away the land of a take is comes from another one of the same moment: the mod reads the far
# terrain's depth, and that take was filmed without the mod.
DEPTHS = {"open_far": "open_far_depth"}

# Light and colour given in the edit, by take; "then" is what they become between two frames of it.
LOOKS: dict[str, dict] = {
    "village": {"light": 1.05, "contrast": 0.5, "colour": 1.06},
    "islands": {"light": 1.2, "contrast": 0.35},
    # The lens goes through four hundred blocks of morning air.
    "players": {"then": (108, 144, {"contrast": 0.55, "colour": 1.16})},
    "camp": {"light": 1.3, "contrast": 0.35, "colour": 1.04},
    # The packs one after the other, each as clear as the next.
    "compat_voxy": {"contrast": 0.4, "colour": 1.15},
    "compat_complementary": {"contrast": 0.5, "colour": 1.1},
    "compat_solas": {"contrast": 0.55, "colour": 1.05},
    # Half a kilometre of haze between the eye and the last island.
    "endermen": {"light": 1.55, "contrast": 0.9, "colour": 0.82},
    # Three kilometres of it, once the lens goes there: most of the blue air is taken off, and the sand and the
    # cow have the colours they had up close.
    "daisy": {"then": (420, 448, {"air": (0.404, 0.492, 0.59), "gain": (1.226, 1.371, 2.03), "contrast": 0.3, "colour": 1.05})},
}
PLAIN = {"air": (0, 0, 0), "gain": (1, 1, 1), "light": 1, "gamma": 1, "contrast": 0, "warm": 0, "colour": 1}


def look(take: str, i: int) -> dict:
    """Light and colour of one frame of a take."""
    given = {**PLAIN, **LOOKS.get(take, {})}
    a, b, then = given.pop("then", (0, 1, {}))
    u = min(1, max(0, (i - a) / (b - a)))

    def at(old, new):
        return tuple(map(at, old, new)) if isinstance(old, tuple) else old + (new - old) * u
    return {name: at(value, then.get(name, value)) for name, value in given.items()}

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
                end += WAVE  # still under the wave
            assert film.start <= start and film.start + film.frames >= end, f"{take} is too short"


if __name__ == "__main__":
    check()
    for shot in SHOTS:
        print(f"{shot.first / FPS:7.2f} s  bar {shot.first // BAR + 1:2}  {shot.frames / FPS:5.2f} s  {shot.name:10} "
              + " / ".join(text.words["en"] for text in shot.texts))
    print(f"{FRAMES} frames, {FRAMES / FPS:.1f} s")
