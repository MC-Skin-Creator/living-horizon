---
name: server-plugin
description: Build, change, test and release Living Horizon's server plugins (plugins/ - Paper and its forks today; Spigot, Folia and the proxies next), which share the same positions as the mod's own server so that a client with the mod sees a plugin server as a modded one - how they are laid out, the game-free core they share with the mod (PublisherCore, PositionsMessage), how to add a platform, how to keep them in step with a change to the message layout or to what the server shares, how to check one against a real server, and how they are released. Use for any change to plugins/, to PublisherCore or PositionsMessage, when an issue asks for another server platform, when a plugin server shares something wrong, or when the user asks which servers share positions.
---

# The server plugins

A client with the mod reads one channel, `livinghorizon:positions`: any server that sends the
right bytes there is "a server with the mod". The mod's own server does it from
`MinecraftServerMixin` (`PositionPublisher`); servers that cannot load the mod (Paper and the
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
plugins/paper/src/main/java/.../plugin/
    LivingHorizonPlugin    entry point: the channel, the events, the timer, the save at the stop
    BukkitServer           the platform's world for the core (PublisherCore.Server)
    SavedData, Nbt         Paper's serialized entities and items as the text the game writes
    Channel                a message framed as the loaders' codecs read it: VarInt length, bytes
    SeedKeys, Platforms    the seed's keys from what a plugin knows; which platform runs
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
  `plugin.paper_api`, `plugin.paper_api_newest`, `plugin.api_version`, `plugin.jspecify`,
  `deps.junit`), read before its first table. Never a version in a build script.
- **One jar for every game version**: built against the oldest API it runs on
  (`plugin.paper_api`, Java 17), never a server class (no NMS, no paperweight), and compiled again
  against the newest (`checkNewestApi`, part of `check`), so a method removed since fails the build.
  What the API lacks comes from the game's saved data, which Paper serializes
  (`UnsafeValues.serializeEntity`, `ItemStack.serializeAsBytes`), read by `Nbt` and written as the
  game's own text: the same keys, the same SNBT, so the client loads it as a modded server's.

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
  Paper one keeps its offline players and mobs (`paperserver` writes one in the mod's format and
  reads the plugin's back).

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
- **A real server**: `.claude/skills/game-test/run.sh paperserver --paper --eula` downloads Paper's
  latest stable build for the node's game version into `build/game-test-paper/<version>/`, builds
  and installs the plugin, writes a flat offline world's settings with RCON, and the client game
  test starts the server, joins it with the mod, drives it over RCON (`gametest/Rcon`) and checks
  what the client is shared and what the world's file keeps (`PaperServerScenario`). The server's
  console is `build/game-test-paper/<version>/server.log`.
  **`--eula` accepts the Minecraft EULA in that folder: pass it only once the user has said yes**,
  in this conversation or durably; without it the scenario stops and says so. `LH_NODE=<node>`
  runs another game version (Paper builds exist from 1.20.1; the client game tests from 1.21.4).
- **Other clients**: the client game tests are Fabric's. A NeoForge or Forge client against a
  plugin server is checked by hand (a production client, the server above started by hand),
  and `support.md` says which were.

## 5. Releasing

- `build.yml`'s `plugins` job runs on every pull request that changes code (a few minutes, no
  game), and with the full build uploads `livinghorizon-plugin` for the release to take.
- `targets.yml` builds it (or takes it) beside the mod's targets: the GitHub release and the
  testers' pre-release carry `livinghorizon-plugin-<version>.jar`.
- `publish.yml` publishes it with the mod's jars: Modrinth (the mod's project, loaders Paper and
  Purpur, version `<version>+paper`), Nexus Mods ("Living Horizon (Paper plugin)"), CurseForge's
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
