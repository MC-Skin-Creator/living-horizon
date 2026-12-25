<p align="center"><img src="src/main/resources/assets/livinghorizon/icon.png" alt="Living Horizon" width="256"></p>

# Living Horizon

**See mobs and players on Distant Horizons and Voxy terrain, far past your render distance.**
Those mods draw the land far away, without its mobs. **Living Horizon** adds the mobs, players,
boats and vehicles.

It also works without them: mobs then show up to your render distance, where Minecraft alone
can hide them sooner.

- **It is only visual.** Far mobs are copies. You cannot hit them, and mob farms do not change.
- **It works in single player and on servers.** Distant players need the mod on the server too.
  On a server without it, you only see the mobs you already met.

> ⚠️ **This is a beta, so expect bugs.** I mainly play on 1.21.11 with Voxy, and it works
> there. I have not tested every loader and game version. Found a bug? Tell me on the
> [issues](https://github.com/MC-Skin-Creator/living-horizon/issues) page or on the
> [Discord](https://discord.gg/THSV9dexNj). Thanks to anyone who helps!

## Features

### Mobs on the horizon

Mobs show on the game's terrain and **on the LOD terrain of Distant Horizons and Voxy**, up to
512 blocks away by default. Raise *Mob Render Distance* to see them farther. Most mobs and
vehicles from other mods work too. Choose which ones in *Mobs & Entities...*.

Land nobody has explored yet has mobs too. The mod guesses them from the world's seed, so a
guessed mob may not be there when you arrive. This works in single player, and on a server
with the mod. *Guess Nearby Mobs* shows them farther around you.

### Players at any distance

Other players stay visible up to 4000 blocks away by default, or at any distance, with their
gear and their mount. This needs the mod on the server.

**Players who logged off live on.** When a player logs off, a copy with their name appears
where they left. It walks around, sits, opens chests and sleeps at night, until the player
comes back.

### Birds in the sky

Birds fly over the land and are visible from far away: flocks, geese, birds of prey, gulls,
ducks, bats... They land on trees, buildings, fields and beaches.

## Performance

Showing more entities costs frame rate. The mod keeps that cost low. You can also lower your
simulation distance and still see mobs far away.

### No AI far away

Distant mobs have no AI. They play ready-made animations that fit the ground around them.
Players who logged off and birds have a small AI only when you are close.

Players who logged off are only visual. The world does not know they exist: they cannot block
or push you, and mobs ignore them.

### Simplified Entities

Far away, the mod draws a flat picture instead of a 3D model. Many games do this for their level
of detail (LOD) and call it an **impostor**. It costs much less to draw, so you can show many
more entities.

Mobs, vehicles, players and birds each have their own setting: *Simplified Mobs*, *Simplified
Entities*, *Simplified Players* and *Simplified Birds*. *Classic* takes pictures from eight
sides. *Octahedral* takes them from all round and from above. Birds are *Classic* only.

A *Preset* (*Potato*, *Low*, *Normal*, *High*, *Ultra*) sets how many mobs and birds are shown,
and how far. Keep *Simplified Mobs* on if you raise *Mob Render Distance* or *Max Mobs*.

**Careful:** *Max Mobs* and *Mob Render Distance* both on *Unlimited* can crash the game.

### Everything runs on your computer

The server only shares positions. So two players can see the same far mob doing different
things.

## Multiplayer

Everything works in single player. On a server, some features need the mod on the server:

| Feature | Single player | World opened to LAN | Server with the mod | Server without the mod |
|---|---|---|---|---|
| Mobs on the horizon | ✓ | ✓ | ✓ | Only the mobs you met |
| Players at any distance | — | ✓ | ✓ | ✗ |
| Players who logged off | ✓ | ✓ | ✓, even those who left before you joined | Only those you saw leave |
| Birds | ✓ | ✓ | ✓ | ✓ |

- **Server**: put the same jar in the server's `mods/` folder (with the Fabric API on Fabric
  and Quilt). Nothing else to set up.
- **LAN**: nothing to do.
- Players without the mod can still join.
- The server shares every player's position with the players who have the mod. Tell your
  players.
- Players in spectator mode or invisible are never shared.

### Server settings

The server writes `config/livinghorizon-server.json` the first time it starts. Edit it to
choose what it shares. Changes apply after a few seconds, without a restart.

| Setting | Default | What it does |
|---|---|---|
| `sharePlayers` | `true` | Shares players online past the view distance |
| `playerRange` | `0` | How far a player is shared, in blocks. `0` is any distance |
| `teamsOnly` | `false` | Shares players with their own team only (`/team`) |
| `hideSpectators` | `true` | Never shares players in spectator mode |
| `hideInvisible` | `true` | Never shares invisible players |
| `hiddenPlayers` | `[]` | Names never shared, such as `["Steve"]` |
| `hiddenDimensions` | `[]` | Dimensions where nothing is shared, such as `["minecraft:the_nether"]` |
| `shareOfflinePlayers` | `true` | Shares players who logged off where they left |
| `offlineInTabList` | `true` | Lets players with the mod list those who logged off in their player list (Tab) |
| `shareMobs` | `true` | Shares the remembered mobs past the view distance |
| `seedMobs` | `true` | Shares the mobs of land nobody has explored yet, guessed from the seed |
| `seedMobRange` | `512` | How far from a player those mobs are shared, in blocks, up to `2048` |
| `shareSeed` | `false` | Sends the world's seed to the players with the mod, so their game guesses those mobs anywhere. Whoever has the seed knows the whole world |

These settings only change what the server sends. Within the view distance, players see
each other as usual. What a player's game saw on its own stays in its memory.

## Getting started

1. Install the file for your game version and loader (see *Requirements*). Far-terrain mods
   such as Distant Horizons and Voxy are optional.
2. Keep the default settings. *Restore Defaults* puts them back.

Open the settings from the Options screen, Mod Menu, Sodium's *Video Settings* (Sodium 0.8
and later) or `/livinghorizon config`.

## Useful commands

| Command | What it does |
|---|---|
| `/livinghorizon config` | Opens the settings |
| `/livinghorizon scan` | Scans the mobs around you again if needed. Single player only, and done on its own the first time you open a world. |

## Requirements

- Minecraft 1.20 to 1.21.11 and 26.1 to 26.4.1.
- Fabric or Quilt (with [Fabric API](https://modrinth.com/mod/fabric-api)), NeoForge or Forge. On 26.4, not on Quilt yet.
- A far-terrain mod, optional: [Distant Horizons](https://modrinth.com/mod/distanthorizons),
  [Voxy](https://modrinth.com/mod/voxy), [Lodistance](https://www.curseforge.com/minecraft/mc-mods/lodistance),
  [Ecstatic](https://modrinth.com/mod/ecstatic), [Farfield](https://modrinth.com/mod/farfield-lakio)
  or [Far View](https://www.curseforge.com/minecraft/mc-mods/far-view).
- [Mod Menu](https://modrinth.com/mod/modmenu): optional, on Fabric and Quilt.

Download from the [releases](https://github.com/MC-Skin-Creator/living-horizon/releases)
page, one file per game version and loader:

| Minecraft | Fabric, Quilt | NeoForge | Forge |
|---|---|---|---|
| 1.20, 1.20.1 | ✓ | | 1.20.1 |
| 1.20.2 | ✓ | | ✓ |
| 1.20.3, 1.20.4 | ✓ | | 1.20.4 |
| 1.20.5, 1.20.6 | ✓ | 1.20.6 | 1.20.6 |
| 1.21, 1.21.1 | ✓ | 1.21.1 | 1.21.1 |
| 1.21.2, 1.21.3 | ✓ | 1.21.3 | 1.21.3 |
| 1.21.4, 1.21.5 | ✓ | ✓ | ✓ |
| 1.21.6 to 1.21.8 | ✓ | 1.21.8 | 1.21.8 |
| 1.21.9, 1.21.10 | ✓ | 1.21.10 | 1.21.10 |
| 1.21.11 | ✓ | ✓ | ✓ |
| 26.1 to 26.1.2 | ✓ | ✓ | 26.1.2 |
| 26.2, 26.3 | ✓ | ✓ | ✓ |
| 26.4, 26.4.1 | Fabric | ✓ | ✓ |

## Compatibility

| Mod | Notes |
|---|---|
| [Distant Horizons](https://modrinth.com/mod/distanthorizons) | From 2.3 on. Mobs and players are visible on its terrain. |
| [Voxy](https://modrinth.com/mod/voxy) | Mobs and players are visible on its terrain. |
| [Lodistance](https://www.curseforge.com/minecraft/mc-mods/lodistance) | Fabric, 26.3. Mobs and players are visible on its terrain, with OpenGL and without shaders. |
| [Ecstatic](https://modrinth.com/mod/ecstatic) | NeoForge, 1.21.1, single player. Mobs are visible on its terrain, without shaders. |
| [Farfield](https://modrinth.com/mod/farfield-lakio) | Mobs and players are visible on its terrain, without shaders. Little tested yet. |
| [Far View](https://www.curseforge.com/minecraft/mc-mods/far-view) | Forge and NeoForge, 1.20.1 to 1.21.4. Mobs are visible on its terrain. Little tested yet. |
| [Bobby](https://modrinth.com/mod/bobby) | Mobs and players are visible on the terrain it keeps past the server's view distance. |
| [Iris](https://modrinth.com/mod/iris) | Shader packs work, such as the two below. |
| [Photon](https://modrinth.com/shader/photon-shader) | Shader pack. Checked: it works. |
| [Complementary Unbound](https://modrinth.com/shader/complementary-unbound) | Shader pack. Checked: it works. |
| [Sodium](https://modrinth.com/mod/sodium) | From 0.8, the settings are also in Sodium's *Video Settings*. |
| [GeckoLib](https://modrinth.com/mod/geckolib) | Its mobs are shown far away, animated, and as simplified pictures. |
| [Immersive Aircraft](https://modrinth.com/mod/immersive-aircraft) | Its aircraft stay visible far away, where you left them. |
| [Ambient Birds](https://modrinth.com/mod/ambient-birds) | Its birds keep flying far away. |
| [The Graveyard](https://modrinth.com/mod/the-graveyard-fabric) | Its crows, ravens and magpies keep flying far away. |
| [Useless Reptile](https://modrinth.com/mod/useless-reptile) | Its dragons stay animated far away. |

Mobs from other mods should work. Mods not tested yet are listed under the
[`mod compatibility`](https://github.com/MC-Skin-Creator/living-horizon/labels/mod%20compatibility)
label.

## FAQ

### How it works

<details>
<summary>Why do mobs disappear in the distance in Minecraft?</summary>

The server only sends mobs up to a certain distance, and the game hides small ones even sooner.
The game's *Entity Distance* setting changes that, but not past your render distance. Living
Horizon keeps showing them where terrain is drawn.

</details>

<details>
<summary>Do Distant Horizons and Voxy show mobs?</summary>

No, they draw the terrain. Living Horizon shows mobs and players on it.

</details>

<details>
<summary>Is it only visual? Does it break mob farms?</summary>

It is only visual, no AI. The real mobs work as without the mod, so farms, spawning and the
mob cap do not change. You cannot hit a distant mob.

</details>

<details>
<summary>Are the distant mobs real, or placed at random?</summary>

Most are real mobs, where your game or the server last saw them. One that died or despawned
since can still show until you come near it. Then it is forgotten.

In land nobody has explored yet, they are guessed from the world's seed. *Show Guessed Mobs*
turns those off.

</details>

<details>
<summary>How is it different from a higher simulation or entity distance?</summary>

A higher simulation distance makes the server run more real mobs, which costs a lot, and the
server still only sends them so far. Living Horizon draws copies that the server does not
run. They play ready-made animations, and far away they become flat pictures (*Simplified
Entities*).

</details>

<details>
<summary>How far does it show mobs and players?</summary>

Mobs: 512 blocks by default, up to *Unlimited* with *Mob Render Distance*. Players, boats and
vehicles: 4000 blocks by default, up to *Unlimited* with *Player Render Distance* and *Entity
Render Distance*.

</details>

### Compatibility

<details>
<summary>Does it work with my mod?</summary>

Most likely. *Compatibility* lists the mods it works with. Living Horizon only adds its own
figures: it does not change how other mods draw the world. Mods not tested yet are listed under the
[`mod compatibility`](https://github.com/MC-Skin-Creator/living-horizon/labels/mod%20compatibility)
label. If something breaks, open an
[issue](https://github.com/MC-Skin-Creator/living-horizon/issues) with the mod's name and
version.

</details>

<details>
<summary>Do mobs from other mods show far away?</summary>

Yes, as long as they use Minecraft's own entity system. If a mod's entities work too
differently, ask me to add support for it, in an
[issue](https://github.com/MC-Skin-Creator/living-horizon/issues) or on the
[Discord](https://discord.gg/THSV9dexNj) :)

</details>

<details>
<summary>Do I need Distant Horizons or Voxy?</summary>

No. Without a far-terrain mod, distant mobs show up to your render distance. To see them past it,
you need one of these mods.

</details>

### Performance and settings

<details>
<summary>Will it lower my frame rate?</summary>

Drawing more entities costs frame rate. If your game slows down, keep *Simplified Mobs* and
*Simplified Entities* on and pick a lower *Preset*. *Max Mobs* and *Mob Render Distance* both on *Unlimited* can
crash the game.

</details>

<details>
<summary>Can I choose what is shown?</summary>

Yes. *Show Mobs*, *Show Players*, *Offline Players* and *Show Birds* turn each part on or
off. *Mobs & Entities...* chooses mob by mob.

</details>

<details>
<summary>Does it change my world or load chunks?</summary>

No. It changes nothing in your world and loads no chunk. It keeps what it remembers in files
of its own: in the `config` folder, and in `livinghorizon-positions.dat` in the world folder
for what the server shares. Removing the mod leaves your world as it was.

On a server, the mod only sends positions to the players who have it.

</details>

### Multiplayer

<details>
<summary>Does the server need the mod?</summary>

No. Almost everything works in single player, and you can join any server with it. But
players at any distance need the mod on the server, and the server then shares more mobs and
players who logged off. See *Multiplayer*.

</details>

<details>
<summary>Does it work on Paper or Spigot servers?</summary>

You can play on them with the mod, as on any server without it. The server side runs on
Fabric, Quilt, NeoForge and Forge only, so a Paper or Spigot server shares nothing. A
plugin for Paper is discussed in
[#156](https://github.com/MC-Skin-Creator/living-horizon/issues/156).

</details>

<details>
<summary>I see no distant mobs or players. Why?</summary>

- Distant players need the mod on the server. Its owner may also limit who is shared (see
  *Server settings*).
- On a server without the mod, only the mobs you met show.

</details>

<details>
<summary>Can it be used to cheat? Is it allowed on servers?</summary>

It only shows other players where the server allows it. Distant players only show on a
server that has the mod, and its owner chooses what it shares: how far, with teammates
only, and which players and dimensions stay hidden. `"sharePlayers": false` turns it off
(see *Server settings*). Invisible players and players in spectator mode are never shared.
Sneaking players are, for now
([#269](https://github.com/MC-Skin-Creator/living-horizon/issues/269)).

On other servers, you only see what your own game saw. The mod sends nothing to the server.
Each server has its own rules about mods, though: ask its staff.

</details>

### Downloads and license

<details>
<summary>Is there a Bedrock version?</summary>

No. Living Horizon is a mod for Minecraft Java Edition.

</details>

<details>
<summary>My game version is not supported. Will it be?</summary>

Tell me on the [Discord](https://discord.gg/THSV9dexNj) which version and loader you play.
It helps me choose what comes next.

</details>

<details>
<summary>Can I put it in a modpack?</summary>

Yes. Use the official file and credit it.

</details>

<details>
<summary>What if the project is abandoned?</summary>

The license plans for it. Once the project is declared abandoned (this repository archived,
or the README saying so), its license turns into the GPL: anyone may carry the project on,
with credit. See section 5 of the [LICENSE](LICENSE).

</details>

### AI

<details>
<summary>Was it made with AI?</summary>

Yes. I am a full-stack developer, specialised in video games, and it is my job. I have made
mods since 2017: Call of Duty: Black Ops III maps such as
[Nuketown Zombies Legacy](https://steamcommunity.com/sharedfiles/filedetails/?id=2180904327),
with over a million downloads on the Steam Workshop (see my
[portfolio](https://clixmods.github.io/)). The ideas and the techniques come from game
development: impostors, LODs and ready-made animations are tricks games have used for years.
AI writes much of the code. I decide how the mod works, test it in the game and fix what
goes wrong. Without AI, a project this size would have taken me too long to make at all.

</details>

<details>
<summary>Is it on Modrinth? Why is it unlisted there?</summary>

It is on Modrinth, but unlisted: it does not show in Modrinth's search. Since August 2026,
[Modrinth's rules](https://modrinth.com/legal/rules) do not allow a project made mainly
with AI to be public, so its staff unlisted it. CurseForge, Nexus Mods and the
[releases](https://github.com/MC-Skin-Creator/living-horizon/releases) page have the same
files.

Unlisted does not mean unsafe. It is about how the mod is made, not about what it does:

- The code is public: anyone can read it in this repository.
- GitHub builds every release from this code, and its build logs are public.
- The mod has no code of its own that connects to the internet. Player skins come from
  Mojang through the game, and the Discord link opens only when you click it.

</details>

## Made with AI

AI is part of this project's workflow: Living Horizon is made with [Claude](https://claude.ai).

You can use AI to contribute too, no problem. Just keep thinking about what it writes.
Claude works best here: it reads `CLAUDE.md` and the skills in `.claude/skills/`, which
describe how the project works.

## More

- Something wrong? Open an [issue](https://github.com/MC-Skin-Creator/living-horizon/issues)
  with your game version, loader and a screenshot.
- Questions, news and help: join the [Discord](https://discord.gg/THSV9dexNj).
- [docs/technical.md](docs/technical.md): every setting, the debug tools and how the mod
  works in the code.
- Build: `./gradlew :1.21.11:build` for one target, `./gradlew buildAndCollect` for every jar.
- License: source-available under the [Living Horizon License](LICENSE), copyright 2026
  clixmods. The unchanged jar may be redistributed with credit; forks are not allowed.
- Credits: made by clixmods. Contributors: ISessen, JonesJugHead, deanxbox, KIRILLAND78. Testers: largitalian. Full list in [CREDITS.md](CREDITS.md).
- Contributing: pull requests to this repository only, see [CONTRIBUTING.md](CONTRIBUTING.md).

Minecraft is a trademark of Mojang Studios. This project is not affiliated with or
endorsed by Mojang Studios or Microsoft.
