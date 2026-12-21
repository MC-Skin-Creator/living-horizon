# Living Horizon for Minecraft 1.7.10

The port of Living Horizon to Minecraft 1.7.10 and Forge 10.13.4.1614, tracked in issue #453.
It is a Gradle project of its own, apart from the Stonecutter build at the root of the
repository, which never includes it: 1.7.10 has no Mojang mappings, no Loom, no built-in
Mixin, and draws with fixed-function OpenGL, so its sources cannot be shared through
Stonecutter.

It is not released yet: no release, platform or build matrix picks it up until the port is
ready.

## Build

```
cd legacy/1.7.10
./gradlew build
```

- [RetroFuturaGradle](https://github.com/GTNewHorizons/RetroFuturaGradle) (GT New Horizons),
  the maintained Gradle plugin for 1.7.10 mods, used as a build plugin from GTNH's Maven: it
  sets up Minecraft and Forge with MCP names and reobfuscates the jar to SRG names
  (`reobfJar`). No code of it is copied here.
- Gradle runs on **Java 25** (RetroFuturaGradle 2 is built for it); the mod is compiled for and
  the game runs on **Java 8**, found as a toolchain (installed, or downloaded through foojay).
- When Maven Central answers "429 Too Many Requests", add
  `-I ../../.github/scripts/central-mirror.gradle` (its Google mirror), as CI does.
- The jar is `build/libs/livinghorizon-forge-1.7.10-<version>.jar`; the `-dev` one is for the
  development game only.

The mod version is `mod.version` of the root `stonecutter.properties.toml`, and the
contributors of `mcmod.info` are those of `CREDITS.md`: both are read by `build.gradle.kts`,
never written here.

## Run

- `./gradlew runClient` / `runServer`: the development game, with MCP names.
- `./gradlew runObfClient` / `runObfServer`: Forge's production game with the reobfuscated jar
  in `run/obfuscated/mods/`, as players run it.
- Headless (Xvfb, software OpenGL): `.claude/skills/game-test/legacy-1.7.10.sh [server]` from
  the repository root, which starts the client or the dedicated server, checks the log for
  `Living Horizon <version> loaded` and screenshots the client's title screen. LWJGL 2 needs
  `xrandr` (package `x11-xserver-utils`). The dedicated server needs `run/obfuscated/eula.txt`
  with `eula=true`, written by whoever accepts Mojang's EULA.
- Scenarios: `legacy-1.7.10.sh <name>` starts the client with `-Dlh.scenario=<name>`
  (`client/Scenario`, inert without it): a flat creative world, mobs summoned, the player moved,
  `LHTEST` lines in the log and screenshots in `build/game-test/lh-<name>-*.png`. `mobs` checks
  the distant mobs and the settings screen, `players` the shared players (test players offered
  to the integrated server's publisher), `impostors` the simplified images (models and pictures
  side by side, and the atlas saved as `lh-impostors-atlas.png`), `birds` a flock crossing, `optionsbutton` the Options screen's button.

## What it does so far

- **Distant mobs** (`client/MobMemory`, `client/GhostRenderer`): an animal, villager, golem or
  water mob the server stops sending far from the player (`track/Reach`: alive, not dropped up
  close) is remembered as the game saves it, and a copy is drawn where it stood, as its model,
  up to *Mob Render Distance*, the *Max Mobs* nearest. A copy goes when the server sends its mob
  again (the same entity id) or when the player comes near and the mob is not there. Kept for
  the session, per dimension. Copies stand still.
- Drawn at the end of the frame (`RenderWorldLastEvent`): within the game's far plane (twice
  its render distance) with its projection and depth, so terrain hides them; past it with the
  projection pushed out, in the back of the depth range, behind all the game's terrain
  (`client/Depth`). The fog ends at twice the farthest copy.
- **Settings** (`Settings`, `config/livinghorizon.cfg`): *Show Mobs*, *Max Mobs*, *Mob Render
  Distance*, in the mod's settings screen (`client/ConfigScreen`, laid out as the newer versions'), opened by the *Living Horizon...* button
  of the game's Options screen (`client/OptionsButton`) and the mod list's *Config* button,
  in the 14 languages of the mod (`assets/livinghorizon/lang/*.lang`, checked by
  `LegacyLangTest`).

- **Distant and offline players** (`track/PositionPublisher`, `client/SharedPositions`,
  `client/FarPlayers`): a server with the mod (dedicated, or the one inside a client's game)
  shares where every player is a few times a second, their skin every few seconds, and where
  those who logged off were last, kept in the world's `livinghorizon-positions.dat`; all in
  `track/PositionsMessage`'s format, on the channel `lh:positions` (1.7.10 limits a channel's
  name to 20 characters: 1.7.10 servers and clients agree with each other only). A client draws
  the players the game does not, online ones walking to where the server says, those who logged
  off standing where they were. *Show Players*, *Offline Players*, *Player Render Distance*.

- **Simplified images** (`client/Impostors`): past *Simplification Distance*, or smaller than
  *Simplification Size* on screen (the main tree's shared `ImpostorThreshold`), a remembered mob
  or a far player is drawn as a picture of itself, one of eight views (`ImpostorViews`, shared)
  baked into an atlas framebuffer the first time its look is needed (its kind and what its save
  says of how it looks; a player's skin), with an orthographic camera turned round it, and drawn
  as a quad turned to the camera, in the world's light. *Simplified Mobs*, *Simplified Players*.

- **Distant Horizons** (3.4.0 and later ship for 1.7.10; `client/compat`): its terrain is put
  into the game's depth while the distant figures are drawn and taken out after, so its hills
  hide them (`DepthMerge`, a GLSL 1.20 pass; `DhDepthMath` holds the arithmetic). Written from
  its API and checked with `javap`, not yet in a game with it (see the far-terrain-mod skill's
  `support.md`).

- **Birds** (`client/Birds`): now and then a flock crosses the sky, in a V or a loose cloud,
  wings beating, on this client alone; within where the game's fog starts. *Show Birds*, *Bird
  Density*, *Bird Distance*. A first part of the newer versions' birds: one kind of flock, no
  species, no perching, no bats.

## Layout

- `fr.clixmods.livinghorizon.LivingHorizon`: the `@Mod`, loaded on both sides.
- `CommonProxy` (both sides, the dedicated server alone) and `client.ClientProxy`, chosen by
  `@SidedProxy`: nothing a dedicated server loads reaches a client class.
- `Tags`: generated by RetroFuturaGradle from `build.gradle.kts` (the version).

## Shared logic

`shared-sources.txt` lists the files of the main tree compiled into this port as they are, and
the tests run on it (`./gradlew test`, on Java 8): pure logic with no class of the game, kept
Java 8 there. Where a main class cannot be, this project holds a Java 8 copy under the same
name (`track/PositionsMessage`, whose records are plain classes here), and the main tree's test
runs on it too, so the messages are the same bytes on both sides. CI builds this port when one
of the listed files changes.

## Licence

The Living Horizon License of the repository (`LICENSE`) and its credits apply to this code as
to the rest. Never copy code from a 1.7.10 project whose licence does not allow it.
