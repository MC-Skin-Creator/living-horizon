# Which servers share positions

One row per server platform, one per thing a server with the mod shares. A pull request that
changes a plugin's support updates its row.

Gliding, the seed and a player's skin are written and unit-tested but not driven by the scenario
(an offline-mode server has no skins); what `pluginserver` checks is marked ✅ below.

Marks: ✅ checked against a real server by its scenario · 🟡 written and built, not run against
that server here · ❌ not done · — not possible there.

## Platforms

| Platform | Jar | Game versions | Checked | Notes |
|---|---|---|---|---|
| Fabric, Quilt, NeoForge, Forge server | the mod | the mod's nodes | ✅ `dedicated`, `lanshare` | the reference: `PositionPublisher` |
| Paper | `livinghorizon-plugin` | 1.20.1 and later (`api-version: 1.20`) | ✅ `pluginserver` on Paper 1.21.11 (build 133) and 26.3 (build 278) | compiled against 1.20.1 and 26.3's API |
| Purpur, Pufferfish, Leaf | `livinghorizon-plugin` | as Paper | 🟡 | Paper's API, unchanged |
| Spigot, CraftBukkit | `livinghorizon-plugin` | 1.20.1 and later | ✅ `pluginserver` on Spigot 1.21.11 (BuildTools) | before 1.20.6: no entity's data (below) |
| Folia | `livinghorizon-plugin` | 1.20.1 and later (`folia-supported`) | ✅ `pluginserver` on Folia 1.21.11 | from snapshots on each player's region thread (below) |
| Velocity, BungeeCord (proxies) | none needed | | ✅ `pluginserver --proxy velocity` / `bungeecord` in front of Paper 1.21.11 | each backend runs the mod or the plugin; the proxy passes the channel through (below) |

## What a Paper server shares

| What | Mod's server | Paper plugin | How the plugin gets it |
|---|---|---|---|
| Players online: place, yaw, dimension, riding, gliding and pitch | ✅ | ✅ | the API |
| How they look: skin, what they wear and hold | ✅ | ✅ | profile's `textures`, items through `serializeAsBytes` |
| What they ride, and the mount they log off on | ✅ | ✅ | `serializeEntity`, without the platform's keys |
| Players who logged off, where they left | ✅ | ✅ | the world's file, the same as the mod's |
| Players the world saved before the server first shared | ✅ (`WorldPlayers`) | ❌ | follow-up: `WorldPlayers` on plain Java |
| Remembered mobs, with variant and what they wear | ✅ | ✅ | `serializeEntity` |
| The world's seed (`shareSeed`) | ✅ | 🟡 main overworld (by `level-type`) and the End | no generator nor biome provider of a plugin |
| Mobs of unexplored land, worked out on the server (`seedMobs`) | ✅ (`SeedMobs`) | — | needs the game's generator; clients still foresee them from the shared seed |
| Minecraft Comes Alive's look of offline players | ✅ | — | a mod |
| The owner's settings (`livinghorizon-server.json`) | `config/` | `plugins/LivingHorizon/` | the same file and keys |

## What a Spigot server shares

The same as Paper, with the game's data as text instead of Paper's serializers (`SpigotData`).

| What | Spigot 1.20.6 and later | Spigot 1.20.1 to 1.20.4 |
|---|---|---|
| Players online, offline players, the world's file, the seed | ✅ (`pluginserver`, 1.21.11) | 🟡 the same code |
| What players wear and hold | ✅ `ItemMeta.getAsComponentString()` | 🟡 `ItemMeta.getAsString()`, the old item layout |
| Their skin | 🟡 signed, from CraftBukkit's profile; rebuilt unsigned from its address if that fails | 🟡 the same |
| Remembered mobs | ✅ with variant and what they wear, `Entity.getAsString()` | 🟡 without variant nor what they wear: no entity's data |
| The mount a player logs off on | ✅ | — no entity's data |

## Clients against a plugin server

| Client | Registers the channel with a non-modded server | Checked |
|---|---|---|
| Fabric (Fabric API) | yes, `minecraft:register` | ✅ `pluginserver` on Paper and Spigot (Fabric 1.21.11) |
| Quilt (on the Fabric API) | as Fabric | 🟡 |
| NeoForge | expected (its vanilla-connection mode registers optional payloads) | 🟡 to check by hand |
| Forge | to check | 🟡 to check by hand |

## What a Folia server shares

The same as Paper, from snapshots each player's region thread takes every publication
(`FoliaServer`), a fifth of a second late.

| What | Folia | How |
|---|---|---|
| Players online, offline players, looks, mounts, the world's file, the seed | ✅ (`pluginserver`, 1.21.11) | each player's snapshot, on their thread |
| Remembered mobs | ✅ those within the simulation distance of a player (160 blocks at most) | taken around each player; a mob is shared once its saved data is read |
| A mob forgotten when it is gone | within a player's snapshot only | elsewhere it is out of reach, kept |
| Teams (`teamsOnly`) | 🟡 where Folia lets the scoreboard be read | none otherwise |

## Behind a proxy

| What | Velocity 4.4.1 | BungeeCord | Notes |
|---|---|---|---|
| The client's registration reaches the backend, the backend's messages reach the client | ✅ | ✅ | `pluginserver --paper --proxy <proxy>` |
| After a switch to another backend | 🟡 | 🟡 | both proxies send the client's registrations to the new backend; not driven by a scenario |
| Players of the other backends | — | — | in other worlds: never shared |
| The client tells the backends apart | ✅ | 🟡 | each server names its world (`PositionsMessage.WORLD`); the client keeps its memory under the proxy's address and that name. `pluginserver --proxy velocity` checks it; before 1.20.2 a backend without the mod keeps the last one's name |

