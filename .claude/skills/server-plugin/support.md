# Which servers share positions

One row per server platform, one per thing a server with the mod shares. A pull request that
changes a plugin's support updates its row.

Gliding, the seed and a player's skin are written and unit-tested but not driven by the scenario
(an offline-mode server has no skins); what `paperserver` checks is marked ✅ below.

Marks: ✅ checked against a real server by its scenario · 🟡 written and built, not run against
that server here · ❌ not done · — not possible there.

## Platforms

| Platform | Jar | Game versions | Checked | Notes |
|---|---|---|---|---|
| Fabric, Quilt, NeoForge, Forge server | the mod | the mod's nodes | ✅ `dedicated`, `lanshare` | the reference: `PositionPublisher` |
| Paper | `livinghorizon-plugin` | 1.20.1 and later (`api-version: 1.20`) | ✅ `paperserver` on Paper 1.21.11 (build 133) | compiled against 1.20.1 and 26.3's API |
| Purpur, Pufferfish, Leaf | `livinghorizon-plugin` | as Paper | 🟡 | Paper's API, unchanged |
| Spigot, CraftBukkit | — | | ❌ | the plugin says it needs Paper and stops (issue #156, milestone 2) |
| Folia | — | | ❌ | region schedulers (milestone 3) |
| Velocity, BungeeCord | — | | ❌ | to decide: each backend shares its own players (milestone 4) |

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

## Clients against a plugin server

| Client | Registers the channel with a non-modded server | Checked |
|---|---|---|
| Fabric (Fabric API) | yes, `minecraft:register` | ✅ `paperserver` (Fabric 1.21.11) |
| Quilt (on the Fabric API) | as Fabric | 🟡 |
| NeoForge | expected (its vanilla-connection mode registers optional payloads) | 🟡 to check by hand |
| Forge | to check | 🟡 to check by hand |
