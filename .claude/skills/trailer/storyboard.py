"""The trailer, shot by shot, at 60 frames a second.

Two clocks. The takes were filmed on beats of 36 frames (BEAT), and what happens in a shot is told in these, from where
its takes begin: its words, labels and sounds. The shots themselves are cut on the music's beats, a little longer (PULSE).
The filming takes its takes from here (which scene, from when, how long, what differs), the edit its cuts.
"""
from __future__ import annotations

from dataclasses import dataclass, field, replace

FPS, BEAT, BAR = 60, 36, 144

# The music: "otherside", by Lena Raine, in the game's own file, at 92 beats a minute. It starts softly; its drums come
# in on its ninth bar, and that is the frame the light brings life. From there on the bars of it that are heard: from
# which one, and how many. Nothing in it is heard twice: its break is kept for the End.
SONG, TEMPO = "records/otherside", 92
PULSE, LIGHT = 60 / TEMPO * FPS, 864
BARS = [(9, 12), (46, 8), (42, 3), (57, 18)]


def beats(first: float, last: float) -> tuple[int, int]:
    """A shot from one beat of the music to another, counted from the light: its first frame, and how many."""
    a, b = (round(LIGHT + beat * PULSE) for beat in (first, last))
    return a, b - a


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
    first: int  # of the film
    frames: int
    # The film each part of the shot shows: (frame of the shot it starts at, take). A wave carries one into the next.
    takes: list[tuple[int, str]]
    texts: list[Text] = field(default_factory=list)
    labels: list[Label] = field(default_factory=list)
    small: list[Small] = field(default_factory=list)
    sliders: list["Sliders"] = field(default_factory=list)
    extras: dict = field(default_factory=dict)
    skips: int = 0  # the frames of its takes left out before it, so that what it shows falls on a beat; under 0, its first one waits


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


# What is written in the film follows the site's own texts and its skill, `player-writing`: what the mod renders, how far
# and with what; never an image, a guess always called one, and of the game's settings the simulation distance alone:
# how far chunks are drawn is not this mod's.
TAGLINE = en_fr("Unlimited mob render distance.", "Distance d'affichage des mobs illimitée.")
# What the game is set to, all along: what it has least of. It is said in its own words, on its own slider.
SIMULATION = en_fr("Simulation Distance: 5 Chunks", "Distance de simulation : 5 chunks")
OFFLINE = en_fr("(offline)", "(hors ligne)")  # as the mod writes it after their names
GAME = [Slider(SIMULATION, 0.0)]

# One view, whatever draws it, a beat and a half each.
DRAWN_BY = [("voxy", "Voxy"), ("dh", "Distant Horizons"), ("photon", "Photon"), ("bsl", "BSL"), ("complementary", "Complementary"), ("solas", "Solas")]
TURNS = [round(k * 1.5 * PULSE) for k in range(len(DRAWN_BY))]
# The last chord goes on for a beat in the dark, and stops.
END, BLACK = beats(163, 164)

SHOTS = [
    # One flight, never cut, over one valley. The world comes to it in three times: what the game draws near the
    # player, the blocks of Voxy, then the mobs, with the light and the drums.
    Shot("opening", *beats(-LIGHT / PULSE, 18), [(0, "open_near"), (3 * BAR, "open_far"), (6 * BAR, "open_life")], [
        Text(en_fr("Minecraft only simulates mobs *near you.*", "Minecraft ne simule que les mobs *près de toi.*"), 1.2, 10.9, 0.735),
        Text(en_fr("{Voxy} Voxy and {Distant Horizons} Distant Horizons render *more blocks.*", "{Voxy} Voxy et {Distant Horizons} Distant Horizons affichent *plus de blocs.*"), 13.6, 18.9),
        Text(en_fr("But *no mobs.*", "Mais *pas de mobs.*"), 19.6, 23.7),
        Text(en_fr("Same simulation distance. *Mobs as far as you want.*", "Même distance de simulation. *Des mobs aussi loin que tu veux.*"), 37.3, 43.3, 0.8),
    ], sliders=[Sliders(GAME, 2.2, 10.9), Sliders(GAME, 38, 43.3, 0.9)],
        extras={"logo": {"start": 28.35, "end": 36.9, "y": 0.29, "wide": 0.6, "under": TAGLINE}, "dark": [(0, 1.5)]}),
    # Things to look for, each found where it is: far away. A wide view, then the eye goes there.
    Shot("village", *beats(18, 28), [(0, "village")], [
        Text(en_fr("A village and its villagers, *1,500 blocks away.*", "Un village et ses villageois, *à 1 500 blocs.*"), 5.66, 10.85)],
        [Label("village", en_fr("Village", "Village"), 0.8, 3.6, stem=60)], skips=8),
    Shot("pillagers", *beats(28, 35), [(0, "pillagers")], [
        Text(en_fr("See a pillager patrol *before it sees you.*", "Repère une patrouille de pillards *avant qu'elle ne te voie.*"), 0.5, 7.6)],
        [Label("pillagers", en_fr("Pillagers", "Pillards"), 0.8, 7.6, stem=40)], skips=7),
    Shot("spyglass", *beats(35, 38), [(0, "lookout")], [
        Text(en_fr("Looking for a horse?", "Tu cherches un cheval ?"), 0.3, 3.3, "high")], skips=4),
    Shot("horses", *beats(38, 41), [(0, "horses")], [],
         [Label("horse", en_fr("Horse", "Cheval"), 1.7, 3.9, within=(0.3, 0.7))], extras={"spyglass": 0.4}, skips=24),
    Shot("ride", *beats(41, 48), [(0, "ride")]),
    # One cow, one shot, no cut: as far as one likes. The drums come back as the eye does, on "unlimited".
    Shot("daisy", *beats(48, 66), [(0, "daisy")], [
        Text(en_fr("How far can you see mobs?", "Jusqu'où vois-tu les mobs ?"), 0.4, 5, "high"),
        Text(en_fr("*It is unlimited.*", "*C'est illimité.*"), 13.04, 18.5, "high", 10),
        Text(en_fr("It only depends on how powerful your computer is.", "Ça dépend juste de la puissance de ta machine."), 13.8, 18.5, 0.745, 5)],
        [Label("daisy", en_fr("Daisy the cow", "Marguerite la vache"), 0.4, 11.7, distance=False)],
        sliders=[Sliders([Slider(en_fr("3,000 blocks", "3\u00a0000 blocs"), 0.75, 200, (15.9, 17.39, 1.0, en_fr("Unlimited", "Illimitée")),
                                 en_fr("Mob Render Distance", "Distance d'affichage des créatures"))], 14.4, 18.5, 0.885)],
        extras={"counter": {"mark": "daisy", "start": 0.8, "end": 14}, "into": (18.36, 19.56)}),
    Shot("ghasts", *beats(66, 73), [(0, "ghasts")], [
        Text(en_fr("The Nether", "Le Nether"), 1.4, 4.9, "high", 13)],
        [Label("ghast", en_fr("Ghast", "Ghast"), 4.4, 7.5)], extras={"from": (0, 1.6)}),
    Shot("piglins", *beats(73, 80), [(0, "piglins")], [
        # All in white: the yellow of the others is the lava's.
        Text(en_fr("Piglins on the other side of the lava.", "Des piglins de l'autre côté de la lave."), 0.5, 7.6)],
         [Label("piglins", en_fr("Piglins", "Piglins"), 0.8, 7.6)], skips=7),
    # One island, the next, one on the horizon: one take, never cut. The music holds its breath, until the last.
    Shot("endermen", *beats(80, 96), [(0, "endermen")], [
        Text(en_fr("The End", "L'End"), 2.2, 6.3, "high", 13),
        Text(en_fr("Endermen *on the far islands,*", "Des endermen *sur les îles lointaines,*"), 6.7, 11.5),
        Text(en_fr("even where nobody has been: *the mod guesses them.*", "même là où personne n'est allé : *le mod les devine.*"), 11.8, 19)],
        [Label("first", en_fr("Enderman", "Enderman"), 8.8, 10.9), Label("second", en_fr("Enderman", "Enderman"), 11.8, 13.9),
         Label("third", en_fr("Enderman", "Enderman"), 14.8, 19)], extras={"dark": [(1.86, 2.7)]}, skips=67),
    # Three of them in one picture, then each.
    Shot("players", *beats(96, 114), [(0, "players")], [
        Text(en_fr("Your friends rendered *at any distance.*", "Tes amis affichés *à n'importe quelle distance.*"), 0.4, 19.3)],
        [Label("camp", en_fr("Kai", "Kai"), 1, 9.1, stem=50), Label("summit", en_fr("Ari", "Ari"), 2, 5.0, stem=50),
         Label("summit", en_fr("Ari", "Ari"), 10.6, 14.1, stem=50), Label("sky", en_fr("Alex", "Alex"), 3, 5.0, stem=50),
         Label("sky", en_fr("Alex", "Alex"), 15.6, 19.3)],
        [Small(en_fr("if the server has the mod too", "si le serveur a aussi le mod"), 1.4, 19.3)], extras={"follows": 16}),
    Shot("camp", *beats(114, 121), [(0, "camp")], [
        Text(en_fr("Players who log off *stay in your world.*", "Les joueurs qui se déconnectent *restent sur ton monde.*"), 0.3, 7.4)],
        [Label(name.lower(), en_fr(name, name), start, 7.4, distance=False, stem=stem, more=OFFLINE)
         for name, start, stem in (("Makena", 0.6, 0), ("Noor", 1.0, 20), ("Sunny", 1.4, 90), ("Zuri", 1.8, 0))],
        [Small(en_fr("and wander around until the real player comes back", "et flânent jusqu'au retour du vrai joueur"), 1, 7.4)]),
    Shot("birds", *beats(121, 132), [(0, "birds")], [
        Text(en_fr("Living Horizon also adds *birds to the sky.*", "Living Horizon ajoute aussi *des oiseaux dans le ciel.*"), 0.6, 11.7)], small=[
        Small(en_fr("flocks, geese, birds of prey, gulls, ducks, and bats at night", "volées, oies, rapaces, mouettes, canards, et chauves-souris la nuit"), 1.8, 11.7)]),
    # And the mods whose mobs, looks or menus it goes along with.
    Shot("compat", *beats(132, 141), [(turn, f"compat_{name}") for turn, (name, _) in zip(TURNS, DRAWN_BY)],
         extras={"cuts": True, "names": {"heading": en_fr("Works with", "Fonctionne avec"), "start": 0, "end": 12.2, "list": [(turn / BEAT, said) for turn, (_, said) in zip(TURNS, DRAWN_BY)]},
                 "chips": {"start": 0.6, "end": 12.2, "rows": [["Iris", "Sodium", "GeckoLib", "Useless Reptile"], ["Entity Model Features", "Entity Texture Features"]]}}),
    Shot("outro", *beats(141, 163), [(0, "outro")], labels=[Label("first", en_fr("Alex", "Alex"), 1.4, 7.2, stem=30)], small=[
        Small(en_fr("Fabric  ·  Quilt  ·  NeoForge  ·  Forge", "Fabric  ·  Quilt  ·  NeoForge  ·  Forge"), 11.96, 22.3, 0.775, 4),
        Small(en_fr("Minecraft 1.20 to 26.4", "Minecraft 1.20 à 26.4"), 12.5, 22.3, 0.827, 4),
        Small(en_fr("Modrinth  ·  CurseForge  ·  Nexus Mods", "Modrinth  ·  CurseForge  ·  Nexus Mods"), 13.04, 22.3, 0.879, 4),
        Small(en_fr("Music: \"otherside\" by Lena Raine, courtesy of Mojang Studios.", "Musique : « otherside » de Lena Raine, avec l'aimable autorisation de Mojang Studios."), 14.13, 22.3, 0.94),
        Small(en_fr("Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.",
                    "Produit non officiel, ni approuvé par Mojang ou Microsoft, ni associé à eux."), 14.13, 22.3, 0.972)],
        extras={"logo": {"start": 7.61, "end": 22.6, "y": 0.2, "wide": 0.62, "under": TAGLINE}, "dark": [(23.9, 21.6)]}),
    Shot("button", END, BLACK + BAR, [(0, "button")], extras={"dark": [(0, 0.35), (4, 3.2)]}, skips=-BLACK),
]
# The shots filmed at the game's least, which say so in a corner.
SETTINGS = ("village", "pillagers", "ride", "daisy", "ghasts", "piglins", "endermen", "players", "birds")

SNAP = 1.75 / 0.6  # the beat an eye starts to go far away; it is there on the fourth
RUSH = "rush:0.65"

SOUNDS = [
    Cue("opening", 12, "wave:1.5", -11), Cue("opening", 24, "wave:2.2", -6),
    Cue("opening", 25.3, "mob/sheep/say1", -13, -0.4, 0.45), Cue("opening", 26.5, "mob/cow/say2", -13, 0.35, 0.45), Cue("opening", 28.9, "mob/sheep/say3", -15, 0.5, 0.5),
    Cue("opening", 31.1, "mob/horse/idle2", -16, -0.3, 0.5), Cue("opening", 33.6, "mob/cow/say4", -15, -0.5, 0.45), Cue("opening", 36.3, "mob/sheep/say2", -14, 0.2, 0.4),
    Cue("opening", 38.9, "mob/horse/idle1", -15, 0.4, 0.4), Cue("opening", 41.4, "mob/sheep/say1", -15, -0.3, 0.4), Cue("opening", 2.2, "random/click", -24), Cue("opening", 38, "random/click", -24),
    Cue("village", 2.1 / 0.6, "rush:1.3", -13), Cue("village", 5.9, "block/bell/bell_use01", -10, 0, 0.35), Cue("village", 7.4, "mob/villager/idle1", -13, -0.3, 0.3),
    Cue("village", 9.0, "mob/villager/yes2", -14, 0.35, 0.3), Cue("village", 10.2, "mob/villager/idle2", -15, -0.1, 0.35),
    Cue("pillagers", 0.2, "event/raid/raidhorn_02", -14, 0.2, 0.5), Cue("pillagers", SNAP, RUSH, -13), Cue("pillagers", 5, "mob/pillager/idle2", -13, 0.1, 0.35),
    Cue("spyglass", 1.75, "item/spyglass/use", -7),
    Cue("horses", 0.7, "mob/sheep/say2", -17, -0.3, 0.5), Cue("horses", 2.0, "mob/horse/idle1", -12, 0.1, 0.35),
    # Four strides to a beat of the music.
    *[Cue("ride", k * PULSE / 4 / BEAT, f"mob/horse/gallop{1 + k * 3 % 4}", -17 + 2.5 * (k % 4 == 0), (-0.5, 0.3, -0.1, 0.55)[k % 4], 0.1, 0.94 + 0.04 * (k * 5 % 4)) for k in range(28)],
    Cue("ride", 2.1, "mob/horse/breathe2", -13, 0.3, 0.1), Cue("ride", 5.2, "mob/horse/idle3", -13, -0.4, 0.2),
    Cue("daisy", 0.4, "mob/cow/say1", -8), Cue("daisy", 11.67, RUSH, -10), Cue("daisy", 14.13, "mob/cow/say3", -10, 0, 0.35), Cue("daisy", 17.39, "random/click", -20),
    Cue("daisy", 16.46, "portal/trigger", -13, length=2.6, rises=0.8, falls=0.6),
    Cue("ghasts", 0, "portal/travel", -17, length=2.2, falls=1.6), Cue("ghasts", 1.3, "mob/ghast/moan3", -11, -0.35, 0.5), Cue("ghasts", 4.6, "mob/ghast/moan5", -9, 0.2, 0.35),
    Cue("ghasts", 0, "liquid/lava", -20, length=9.1, rises=0.5, falls=0.6),
    Cue("piglins", 0.6, "mob/piglin/idle1", -14, -0.4, 0.3), Cue("piglins", 1.9, "mob/piglin/idle3", -14, 0.3, 0.3), Cue("piglins", 3.4, "mob/piglin/jealous2", -14, -0.1, 0.3),
    Cue("piglins", 5.0, "mob/piglin/celebrate1", -13, 0.4, 0.3), Cue("piglins", 6.6, "mob/piglin/idle5", -15, -0.3, 0.3),
    Cue("endermen", 1.9, "ambient/weather/end_flash1", -13, 0, 0.3), Cue("endermen", 4.6 / 0.6, "rush:0.75", -13), Cue("endermen", 6.5 / 0.6, "rush:0.65", -13), Cue("endermen", 8.3 / 0.6, "rush:0.65", -13),
    Cue("endermen", (67 + 8 * PULSE) / BEAT, f"swell:{4 * PULSE / FPS}", -14),
    Cue("endermen", 9.4, "mob/endermen/idle2", -13, -0.3, 0.3), Cue("endermen", 12.4, "mob/endermen/idle4", -14, 0.2, 0.4), Cue("endermen", 16.2, "mob/endermen/idle1", -15, 0, 0.5),
    Cue("players", 0, "item/elytra/elytra_loop", -21, 0.2, 0.4, length=11.7, rises=0.8, falls=0.8), Cue("players", 2.75 / 0.6, "rush:0.8", -13), Cue("players", 5.5 / 0.6, "rush:1", -13),
    Cue("players", 8.5 / 0.6, "rush:1", -13), Cue("players", 6.6, "block/campfire/crackle2", -15, 0, 0.2), Cue("players", 7.9, "block/campfire/crackle4", -15, 0.1, 0.2),
    *[Cue("camp", beat, f"block/campfire/crackle{1 + k % 6}", -12, 0.15, 0.05) for k, beat in enumerate((0.1, 1.2, 2.5, 3.5, 4.8, 5.9, 7.0))],
    *[Cue("birds", beat, f"mob/parrot/fly{n}", gain, pan, 0.2) for beat, n, gain, pan in ((0.1, 2, -14, -0.4), (1.3, 5, -14, 0.3), (2.6, 7, -15, 0.6), (4.6, 3, -14, 0.5), (5.5, 6, -14, 0.1),
                                                                                       (6.6, 2, -15, 0.4), (7.7, 5, -13, -0.5), (8.8, 7, -14, -0.2), (10.1, 4, -15, 0.2))],
    *[Cue("compat", turn / BEAT, "item/spyglass/stop", -14) for turn in TURNS],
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
    "compat_voxy": Film("compat", TURNS[0], 72, {"cloudsAt": 400, "voxyFog": False}, pack="none"),
    # Its land comes up a little at a time.
    "compat_dh": Film("compat", TURNS[1], 72, {"settle": 45}, pack="distanthorizons"),
    "compat_photon": Film("compat", TURNS[2], 72, pack="photon itself"),
    "compat_bsl": Film("compat", TURNS[3], 72, pack="bsl"),
    "compat_complementary": Film("compat", TURNS[4], 72, pack="complementary"),
    "compat_solas": Film("compat", TURNS[5], 72, pack="solas"),
}
# For the pages of the mod (pages.py), never in the film. None of them shows an easter egg: where the film's take hides
# one, they have a take of their own.
PLAIN_TAKES = {take: f"{take}_plain" for take in ("horses", "birds")}
TAKES |= {plain: replace(TAKES[take], args={**TAKES[take].args, "eggs": []}) for take, plain in PLAIN_TAKES.items()}
# And the same four seconds twice, with the mod and without, from a camera held where the scene has it at that second.
# Without it is the game as it is: its own mobs near the camera stay.
HELD = {"opening": 19.0, "village": 5.6, "pillagers": 3.4, "ghasts": 4.2, "endermen": 5.9, "camp": 2.6, "birds": 2.4}
for _name, _at in HELD.items():
    TAKES |= {f"{_name}_with": Film(_name, round(_at * FPS), 4 * FPS, {"held": _at, "eggs": []}),
              f"{_name}_without": Film(_name, round(_at * FPS), 4 * FPS, {"held": _at, "eggs": [], **NO_LIFE, "resting": [], "flocks": [], "marks": {}})}

# How far away the land of a take is comes from another one of the same moment: the mod reads the far
# terrain's depth, and that take was filmed without the mod.
DEPTHS = {"open_far": "open_far_depth"}

# Light and colour given in the edit, by take; "then" says what they become, each time between two frames of it.
# Under a high sun, from high up, the air is pale all over: a darker dark, a lighter light.
NOON = {"air": (0.13, 0.13, 0.13), "light": 1.12, "gamma": 0.97}
LOOKS: dict[str, dict] = {
    # The film's light and colours are its shader pack's (TRAILER_LOOK, scenes.py): little is added to them here.
    **{take: NOON for take in ("open_near", "open_far", "open_life", "opening_with", "opening_without", "players")},
    "lookout": {"air": (0.10, 0.10, 0.10), "light": 1.08},
    "horses": {"air": (0.10, 0.10, 0.10), "light": 1.16},
    # The air of three kilometres goes as the lens gets there.
    "daisy": {"then": [(424, 458, {"air": (0.16, 0.175, 0.205), "light": 1.04, "contrast": 0.2, "colour": 0.98})]},
    # The other packs, each as its author drew it, only as clear as the next.
    "compat_voxy": {"light": 0.95, "gamma": 1.12, "contrast": 0.35, "colour": 1.35},
    "compat_bsl": {"clear": 0.35, "lift": 1.12, "contrast": 0.35, "colour": 1.12},
    "compat_complementary": {"clear": 0.4, "lift": 1.12, "contrast": 0.4, "colour": 1.1},
    "compat_solas": {"clear": 0.5, "lift": 1.1, "contrast": 0.45, "colour": 1.12},
}
LOOKS |= {plain: LOOKS[take] for take, plain in PLAIN_TAKES.items() if take in LOOKS}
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
    """Every shot follows the one before, every take covers what is shown of it, and the music goes as far as they do."""
    due = 0
    for shot in SHOTS:
        assert shot.first == due, f"{shot.name} starts at {shot.first}, not {due}"
        due += shot.frames
        for i, (start, take) in enumerate(shot.takes):
            film, last = TAKES[take], i + 1 == len(shot.takes)
            end = shot.skips + shot.frames if last else shot.takes[i + 1][0]
            if not last and not shot.extras.get("cuts"):
                end += WAVES.get(shot.takes[i + 1][1], WAVE)  # still under the wave
            assert film.start <= start and film.start + film.frames >= end, f"{take} is too short by {end - film.start - film.frames} frames"
    assert beats(0, 4 * sum(bars for _, bars in BARS))[1] == END + BLACK - LIGHT, "the music does not stop with the picture"


if __name__ == "__main__":
    check()
    for shot in SHOTS:
        beat = (shot.first - LIGHT) / PULSE
        print(f"{shot.first / FPS:7.2f} s  beat {beat:6.1f}  {shot.frames / FPS:5.2f} s  {shot.name:10} " + " / ".join(text.words["en"] for text in shot.texts))
    print(f"{FRAMES} frames, {FRAMES / FPS:.1f} s")
