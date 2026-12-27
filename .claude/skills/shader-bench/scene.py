"""What the shader bench looks at: where the camera stands, which mobs are there, what is turned on."""
from __future__ import annotations

PLAIN = "none"  # without a shader pack: what every pack is compared with

# Larger than the regression bench's window: a mob 60 blocks away is a few dozen pixels.
WIDTH, HEIGHT = 1600, 900
# Ground enough for the mobs looked at, without a far terrain mod. No more: the game draws mobs
# farther as the render distance grows (at 20 it drew nearly all of the studio itself, at 50 %).
RENDER_DISTANCE = 10

# The studio: one row of mobs whose drawing differs most from one kind to the next (translucent, glowing,
# enchanted, charged), 60 blocks from the camera: past the game's entity distance at 50 %, so the mod
# draws them (but the iron golem, tall enough for the game), and the game itself does at 500 % with the
# mod off. Same place, same mob.
STUDIO_Z, STUDIO_X, STUDIO_STEP = 360, -272, 4
ARMOUR = ",".join(
    f'{slot}:{{id:"minecraft:diamond_{piece}",components:{{"minecraft:enchantments":{{"minecraft:protection":4}}}}}}'
    for slot, piece in (("head", "helmet"), ("chest", "chestplate"), ("legs", "leggings"), ("feet", "boots")))
STUDIO = [("cow", ""), ("sheep", "Color:14b"), ("villager", ""), ("iron_golem", ""), ("enderman", ""),
          ("slime", "Size:2"), ("blaze", ""), ("zombie", f"equipment:{{{ARMOUR}}}"), ("creeper", "powered:1b"),
          ("spider", ""), ("allay", "")]
# The last place of the row: a player who logged off.
PLAYER_X = STUDIO_X + STUDIO_STEP * len(STUDIO)

# What is taken at each place: x, y, z, yaw, pitch; the field of view; the states; the lines of the
# picture the sheets show.
VIEWS = {
    "studio": {"at": (-249.5, -58.4, 300.5, 0, 0), "fov": 30, "band": (440, 560),
               "states": ["game", "off", "models", "simplified", "depth"]},
    # The rows as a player sees them; the frame rate.
    "spot": {"at": (0.5, -58.4, 0.5, 0, 0), "fov": 70, "band": (330, 560), "states": ["off", "simplified", "depth"]},
    # Copies only (never sent by the server), one row before the hill, the others behind it.
    "far": {"at": (40.5, -58.4, 115.5, 0, 0), "fov": 30, "band": (330, 520), "states": ["off", "models", "simplified"]},
    # A crowd of golems right behind the mountain, none to be seen, and a few beside it.
    "mountain": {"at": (0.5, -36, -10, 180, 4), "fov": 50, "band": (300, 700), "states": ["off", "simplified", "depth"]},
    "studio-night": {"at": (-249.5, -58.4, 300.5, 0, 0), "fov": 30, "night": True, "band": (440, 560),
                     "states": ["game", "off", "models", "simplified"]},
}
# The states:
#   game: the mod off, Entity Distance 500 %: the game's own drawing, what the mod should look like;
#   off: the mod off, Entity Distance 50 %: the scene without those mobs;
#   models, simplified: the mod on, full models or simplified images; depth: the depth view over it.
# The mod off as its own benchmark does it: "Show Players" alone leaves the mobs.
OFF = {"enabled": "false", "distantMobs": "false", "distantEntities": "false"}
ON = {"enabled": "true", "distantMobs": "true", "distantEntities": "true"}
STATES = {
    "game": OFF | {"distance": "5.0"},
    "off": OFF | {"distance": "0.5"},
    "models": ON | {"distance": "0.5", "impostors": "OFF", "impostorPlayers": "OFF"},
    "simplified": ON | {"distance": "0.5", "impostors": "OCTAHEDRAL", "impostorPlayers": "OCTAHEDRAL"},
    "depth": ON | {"distance": "0.5", "impostors": "OCTAHEDRAL", "impostorPlayers": "OCTAHEDRAL", "depth": "3"},
}
