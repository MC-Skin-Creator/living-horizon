---
name: server-plugin
description: Build, change, test and release Living Horizon's server plugins (plugins/ - Paper and its forks, Spigot and Folia; proxies need none), which share the same positions as the mod's own server so that a client with the mod sees a plugin server as a modded one - how they are laid out, the game-free core they share with the mod (PublisherCore, PositionsMessage), how to add a platform, how to keep them in step with a change to the message layout or to what the server shares, how to check one against a real server, and how they are released. Use for any change to plugins/, to PublisherCore or PositionsMessage, when an issue asks for another server platform, when a plugin server shares something wrong, or when the user asks which servers share positions.
---

# The server plugins

A client with the mod reads one channel, `livinghorizon:positions`: any server that sends the
right bytes there is "a server with the mod". The mod's own server does it from
`MinecraftServerMixin` (`PositionPublisher`); servers that cannot load the mod (Paper, Spigot, Folia and the
other Bukkit platforms) do it with a plugin from `plugins/`. **No client change is ever needed for
a plugin**: if one seems to be, the plugin sends something the mod's server does not.

`support.md` next to this file says which platform shares what, and how it was checked. A pull
request that changes a plugin's support updates its row.

## 1. How it is laid out

```
src/main/java/.../track/PublisherCore.java   what is shared, to whom, when; the world's file (plain Java)
src/main/java/.../track/PositionPublisher.java   the mod's server: the game's world for the core
plugins/settings.gradle.kts                  a Gradle build of its own, apart from the Stonecutter nodes
plugins/paper/build.gradle.kts               the plugin jar, with the mod's game-free sources compiled in
plugins/paper/src/main/java/.../plugin/     compiled against the oldest Spigot API
    LivingHorizonPlugin    entry point: the channel, the events, the save at the stop
    Publishing             when the core runs: the Bukkit scheduler, or Folia's (by name)
    BukkitServer           the platform's world for the core (PublisherCore.Server)
    GameData, SpigotData   the game's data the Bukkit API lacks, as each platform gives it
    SavedData, Nbt         that data read (bytes or text) and written as the text the game writes
    Channel                a message framed as the loaders' codecs read it: VarInt length, bytes
    SeedKeys, Platforms    the seed's keys from what a plugin knows; which platform runs
plugins/paper/src/paper/java/.../plugin/    compiled against the oldest Paper API, loaded on Paper only
    PaperData              Paper's serializers and profiles
    FoliaServer            Folia's world for the core, from snapshots each player's thread takes
    FoliaPublishing        the core on Folia's global thread, every PERIOD ticks
```

- **One core, two adapters.** `PublisherCore<P, E>` holds every rule of the mod's server: the
  players online and offline, their looks and mounts, the remembered mobs and when each is read,
  who is sent what and when (`ShareRules`, `PublishPhase`), the world's file
  (`livinghorizon-positions.dat`, `.bad`, `.vN`). A server hands it its players `P` and entities `E`
  through `PublisherCore.Server`. The mod's `PositionPublisher` reads the game's classes; the
  plugin's `BukkitServer` reads the platform's API. Behaviour lives in the core, never in an adapter.
- **Shared, never copied.** `plugins/paper/build.gradle.kts` lists the mod's sources it compiles in
  (`shared`) and the mod's tests it runs against them (`sharedTests`). Those files must stay plain
  Java (no `net.minecraft`, no loader, no Stonecutter comment): the plugin build fails otherwise.
  A class the core needs that touches the game is split, the game part left in the mod (as
  `MobKinds` and `CreatureTypes`), in a `refactor(...)` commit of its own.
- **Versions** come from `stonecutter.properties.toml`'s top-level keys (`mod.version`,
  `plugin.spigot_api`, `plugin.paper_api`, their `_newest`, `plugin.api_version`, `plugin.slf4j`,
  `plugin.jspecify`, `deps.junit`), read before its first table. Never a version in a build script.
- **One jar for every game version and platform**: built against the oldest APIs it runs on
  (Java 17), never a server class (no NMS, no paperweight), and compiled again against the newest
  (`checkNewestSpigot`, `checkNewestPaper`, part of `check`), so a method removed since fails the build.
- **Compiled against Spigot's API, Paper's part apart.** Paper only adds to Spigot's API, but it
  narrows some return types: `Player.getPlayerProfile()` returns Paper's own profile. Compiled
  against Paper's API, that call names Paper's type, and fails on Spigot with `NoSuchMethodError`;
  compiled against Spigot's, it runs on both. So `src/main` sees the Spigot API alone, and what
  only Paper has lives in `src/paper` (`PaperData`), loaded by name (`GameData.of`) on Paper only.
- **The game's data the API lacks** (a mount, what a mob or a player wears, a signed skin) comes
  through `GameData`: on Paper its serializers (`UnsafeValues.serializeEntity`,
  `ItemStack.serializeAsBytes`), read by `Nbt.read`; on Spigot the game's text
  (`Entity.getAsString()`, `ItemMeta.getAsComponentString()`, from 1.20.6; before, items alone with
  `ItemMeta.getAsString()`), read by `Nbt.parse`; the signed skin from CraftBukkit's
  `getProfile()`, Mojang's own class. Either way it is written as the game's own text, the same
  keys, so the client loads it as a modded server's. A method newer than the oldest API is looked
  up by name, once (`SpigotData`).

- **Folia has no main thread**: a player, an entity and its chunk may be read only on the thread of
  their region. So the core never reads them there: every publication, `FoliaServer` asks each
  player's own scheduler for a snapshot of them and of the mobs within the simulation distance
  around them (read with `BukkitServer`'s very methods, on that thread), and the core runs on the
  global region thread from the last snapshots. A mob's saved data is read on its thread too, a few
  per snapshot, and until then the core waits (`PublisherCore.Saved.LATER`: not shared yet, never
  shared with a variant left at 0). A mob remembered within a snapshot's circle and not in it is
  gone; anywhere else it is out of reach and kept. Teams are read where Folia lets them be, or not
  at all. Never call the Bukkit scheduler, `World.getEntities()` or an entity's getters from the
  global thread on Folia: they throw or race.

## 2. Keeping the plugins in step with the mod

- **The message layout** (`PositionsMessage`) is shared: a change reaches every plugin at once, and
  `PositionsMessageTest` (the exact bytes) runs in the plugin's build too. Nothing to do but run
  `./gradlew -p plugins build`.
- **Something new to share** (a field read from the world): it comes through a new method of
  `PublisherCore.Server`, which every adapter must then implement, in the same pull request: the
  mod's `PositionPublisher` and each plugin's server. Give it a default only when a platform truly
  cannot know it (the mobs foreseen from the seed, a mod's look), and say so in `support.md`.
- **A rule changed** (when to send, what to forget): in `PublisherCore`, once, with a case in
  `PublisherCoreTest`, which both builds run.
- **The world's file** is the same on every server: a world moved between a Fabric server and a
  Paper one keeps its offline players and mobs (`pluginserver` writes one in the mod's format and
  reads the plugin's back).

- **Proxies** (Velocity, BungeeCord) need no plugin: checked, they pass the channel through both
  ways. A proxy plugin would only be useful to share something across backends, and their players
  are in other worlds. Every backend answers at the proxy's address, so the core names the world
  (`PositionsMessage.WORLD`, kept in `livinghorizon-world.txt` beside the world's file) and the
  client keeps its memory under the address and that name (`docs/technical.md`, "Behind a proxy").

## 3. Adding a platform

1. Read its API for what `PublisherCore.Server` asks: players (position, yaw, pitch, gliding,
   vehicle, game mode, invisibility, profile textures, equipment), entities (id, type key,
   position, age, loaded chunks), saved data (entities and items as the game's NBT, or as SNBT),
   the plugin channel (register, send, who listens: `minecraft:register`), the scheduler, the
   world's folder, the scoreboard's teams.
2. Same API family (Spigot, Folia): fallbacks in `BukkitServer` and `Platforms`, one jar, so a
   server owner never picks the wrong one. Another family (Velocity, Sponge): a project of its own
   in `plugins/settings.gradle.kts`, with the same `shared` sources.
3. Its tests, part 4, and its row in `support.md`, the README's and `store/listing.md`'s list of
   servers, `docs/technical.md` ("Server plugins").
4. Its jar in the release: `release-targets.py --plugins` names the plugin targets publish.yml
   reads; `build.yml`'s `plugins` job and `targets.yml`'s build every project of `plugins/`.

## 4. Testing

- **Unit tests**: `./gradlew -p plugins build` runs the plugin's tests, the mod's shared tests
  against the plugin's copy, and `checkNewestApi`. A test of the plugin's own pieces never starts a
  server: saved data is written by hand (`NbtWriter`). With `-p plugins`, Gradle reads a relative
  `--init-script` from `plugins/`: give the Maven Central mirror's path in full
  (`--init-script $PWD/.github/scripts/central-mirror.gradle`), as `gradle.sh` does.
- **A real server**: `.claude/skills/game-test/run.sh pluginserver --paper --eula` (or `--spigot`, `--folia`)
  puts the server's jar for the node's game version in `build/game-test-server/<platform>/<version>/`
  (Paper's and Folia's latest stable builds; Spigot built once by BuildTools, several minutes), builds and
  installs the plugin, writes a flat offline world's settings with RCON, and the client game test
  starts the server, joins it with the mod, drives it over RCON (`gametest/Rcon`) and checks what
  the client is shared and what the world's file keeps (`PluginServerScenario`). The server's
  console is `server.log` in that folder. `--proxy velocity` or `--proxy bungeecord` puts that proxy
  in front (`build/game-test-server/<proxy>/`, offline, no forwarding) and the client joins it
  instead: the check that the channel goes through. Velocity 4 runs on Java 25, which `run.sh`
  takes from Gradle's toolchains.
  **`--eula` accepts the Minecraft EULA in that folder: pass it only once the user has said yes**,
  in this conversation or durably; without it the scenario stops and says so. `LH_NODE=<node>`
  runs another game version (the client game tests run from 1.21.4). A Spigot from 1.20.1 to 1.20.4
  shares mobs without their variant and no mount: check that by hand, the client game tests do not
  run there.
- **Other clients**: the client game tests are Fabric's. A NeoForge or Forge client against a
  plugin server is checked by hand (a production client, the server above started by hand),
  and `support.md` says which were.

## 5. Releasing

- `build.yml`'s `plugins` job runs on every pull request that changes code (a few minutes, no
  game), and with the full build uploads `livinghorizon-plugin` for the release to take.
- `targets.yml` builds it (or takes it) beside the mod's targets: the GitHub release and the
  testers' pre-release carry `livinghorizon-plugin-<version>.jar`.
- `publish.yml` publishes it with the mod's jars: Modrinth (the mod's project, loaders Paper,
  Purpur, Folia, Spigot and Bukkit, version `<version>+paper`), Nexus Mods ("Living Horizon (Paper plugin)"), CurseForge's
  Bukkit section once `CURSEFORGE_PLUGIN_ID` (a repository variable, the plugin's own project) is
  set, and Hangar (`hangar-publish.js`) once `HANGAR_TOKEN` (a secret: an API key with
  `create_version`) and `HANGAR_PROJECT` (a variable: the project's slug) are. The Hangar and
  CurseForge projects are made by hand, once; never invent a secret or an id.
- The plugin shares the mod's version and changelog: an entry about it is `part: server`.

## 6. Rules

- Nothing a plugin loads may reach the game's classes or a loader's: the API alone.
- The console's lines are not translated and say "Living Horizon: ..." as the mod's server does.
- A plugin sends nothing to a client that did not register the channel (`canSend`), and needs no
  client change. A client without the mod plays as on any server.
- Never copy code from a project whose licence forbids it (Paper's API is MIT, its server GPL:
  read it, link against the API only).
