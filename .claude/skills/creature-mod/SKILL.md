---
name: creature-mod
description: Add or assess support for a mod whose mobs, entities or player looks Living Horizon draws far away (GeckoLib, Useless Reptile, Ice and Fire, Lycanites, Cobblemon, Alex's Mobs, Entity Texture Features and Entity Model Features, Minecraft Comes Alive, Epic Fight, Entity Culling, Valkyrien Skies, Ambient Birds, The Graveyard, any new one) - the recurring reasons another mod's mob looks wrong far away and where each is handled, how to write its adapter (roles, the shared reflective lookup, one line in the registry), the performance rules, the tests, and where to tell players. Use when an issue asks for compatibility with a mod that adds or changes mobs, entities or players, when a new version of one breaks something far away, or when the user asks how well such a mod is supported.
---

# Supporting a creature mod

Living Horizon draws other mods' mobs, entities and players far away from **copies**: entities
made from saved data, in no world, never ticked, drawn through their renderer outside the game's
own draw of an entity, and often as **pictures** (impostors). Almost every problem another mod's
creature has far away comes from one of those three facts. Part 2 lists the causes met so far and
where each is handled; read it before anything else, since most new mods hit one of them.

Everything about one mod is one adapter in `compat/mob/mod/`, listed on one line of
`MobCompats.KNOWN`. Nothing outside `compat/` names a creature mod. `support.md` next to this
file says how well each one is supported; a pull request that changes that updates its row.

## 1. Before writing anything

- **The jar.** Check it as for a far-terrain mod (the `far-terrain-mod` skill, part 1): in an empty
  scratchpad folder, decompiled there, nothing run from it, nothing copied into this repository
  whatever its licence; it is reached by reflection only.
- **Reproduce.** Run the game with it (`game-test` skill, `--with <modrinth project>`; a jar from
  elsewhere in `build/game-test-mods/<version>-with/<name>/`). Look at the mob up close, then far
  away as a model (*Simplified Mobs* off), as a picture (the impostor screen,
  `/livinghorizon impostors`), walking, flying, after a restart (its copy made from the file), and
  for a mod that changes players, a player who logged off. Write the scenario now, it is the test
  of part 5.
- **Read how it draws and animates**, in the decompiled classes: where its animation is chosen
  (the entity's tick, the server, the renderer), what its renderer reads (the entity, the state,
  data the server sends), what it hooks in the game's draw of an entity, what it saves.

## 2. The causes that come back

| Symptom far away | Cause | Handled by | Seen with |
|---|---|---|---|
| T-pose, frozen pose, idle while walking | **A copy never ticks**: the animation chosen in the tick, or on the server | `MobCopyCompat.animate`, every tick its animation moves it; `MobMotion.apply` gives a copy the motion of its step (GeckoLib 4) | Useless Reptile, GeckoLib 4 |
| Wrong state: perched in the sky, invisible, a newborn's size | **A copy never ticks**: a state set in the tick (fade-in, flight state), a size worked out there | `MobCopyCompat.prepareCopy`, once as the copy is made; `EntityNbt.load` refreshes every copy's box | Ambient Birds, The Graveyard, Ice and Fire |
| Lost on the client: the server's data, a variant, a pet's sitting | **The client never saves it** (sent by the server only, or sized by a load the client never does) | `prepareCopy`; generic: `EntityNbt.fitHold` (a hold), `MobMemory.onUnload` (sitting), `EntityNbt.save` (a lead) | The Graveyard, Shippy Ships, Cobblemon (#432) |
| Walks when it should fly | Its flight is not known by type | `MobCopyCompat.flight(type)`: `MobFlight.WHEEL`, `SOAR`... | Ambient Birds, The Graveyard |
| Head shaking, missing light, nothing drawn, drawn through the far terrain | **Drawn outside the game's draw**: the mod's hooks on that draw never run | `MobDrawCompat`: `drawn` (told it is drawn), `drawing` (around each figure, before 1.21.9), `drawDeferred` (a queue drawn later) | Entity Culling, ETF, GeckoLib 5, Lycanites, FAUNA (#443) |
| Drawn in the wrong place | Its mod places the entity itself (a shipyard) | `MobDrawCompat.leftToGame` | Valkyrien Skies |
| Drawn though its mod hides it | Its mod cancels the game's draw of it only | `MobDrawCompat.leftToGame` | Ragdollified |
| A crash in the state, all drawn as one mob | Its renderer has no state of its own, or draws the entity it was last handed | generic: `render/ReusedStates` (1.21.2 to 1.21.8) | GeckoLib 4 and 5 |
| Drawn black far away | Its renderer keeps its own light, read as it extracts | generic: `EntityRendererLightMixin` | Immersive Aircraft |
| Gone while part of it is in view | Its model is bigger than its hitbox | generic: `render/CullBox` | modded bosses |
| Every far one in one texture or model as a picture; a walk baked from another mob | **Two looks no synched value tells apart** | `MobTextureCompat.wornTexture`; `MobLookCompat.lookHash`, `modelVariant`, `reloaded`; generic: `ImpostorKey`'s `RESTLESS` learning, `ImpostorAtlas.walking` | ETF, EMF, MCA, Quark (#431) |
| Picture seen from below looks flat | It flies over the player | `MobLookCompat.picturedFromHeights` | Ice and Fire |
| A close-up of part of it in its picture, or no picture | Its model reaches far past its box | generic: `MAX_GROW`, `ImpostorPixels.centred` | Ice and Fire, Shippy Ships |
| A player who logged off in the wrong look, or frozen | The mod knows a player's look, or animates them, only while online or in the level | `OfflinePlayerLookCompat` (`seenLook`, `dressOffline`, `leftServer`); `OfflinePlayerTickCompat` | MCA, Epic Fight |
| Hangs still far away | It makes mobs on the client alone, which stop where no chunk is held | generic: `MobMemory.strand` | Ambient Birds |
| A head alone, or its body in pieces | **A chain of entities**: parts that are not mobs, links strolling apart, what the head hands its parts | generic: `track/Segments`, by shape | Alex's Mobs (#435) |
| Vanishes far away | Not alive (a vehicle), or its save throws ("is not drawn far away: its save failed") | generic: `track/Vehicles` by shape, the log | Immersive Aircraft, Shippy Ships |

What is "generic" works for any mod: it was found with one, but names none. Extend it there rather
than in an adapter when the cause is not the mod's own (a renderer pattern, a save the client
cannot make). What is the mod's own goes into its adapter.

## 3. The adapter

1. **A class in `compat/mob/mod/`**, named after the mod, `final class <Mod>MobCompat extends ReflectiveMobCompat
   implements <roles>`, public, with a public no-argument constructor that reaches nothing of
   the mod: `super("<Mod name>", "<what is lost without it>")`.
2. **Its roles**, only those it needs, each a small interface of hooks about one thing:
   `MobCopyCompat` (copies), `MobDrawCompat` (a figure drawn outside the game's draw), `MobLookCompat` and
   `MobTextureCompat` (what tells two pictures apart), `OfflinePlayerLookCompat` and `OfflinePlayerTickCompat`
   (players who logged off). A hook it does not override does nothing.
3. **`link()`** looks up its classes and members, once, by reflection: `Class.forName`,
   `MethodHandles.publicLookup()` (a `MethodHandle` per member, never `getMethod` per call).
   Throw for a version this mod does not know (said once in the log, adapter off); return false
   for a version that needs nothing (an older one drawn otherwise), said nowhere. A part that changed
   from one version of the mod to the next is a `VersionTable` (`compat/`; `far-terrain-mod` skill,
   part 4: one class per range of versions, newest first, tested with stand-ins), never an `if` or
   a `catch` in a hook. `cover(type)` the
   mod's own entity class, so that the hooks that take an entity are only asked for its entities;
   without it they are asked for all.
4. **The hooks**: one that takes an entity starts with `if (!working()) return`; one that takes
   none with `if (!ready()) return`. A call into the mod that throws: `fail(error)`, which turns
   the adapter off with one log line. Losing only part of it (ETF's textures and its draw hook are
   apart) is a field set to null and `warn(error)`.
5. **One line in `MobCompats.KNOWN`**: its name, how it is found
   (`() -> Platform.isModLoaded("<mod id>")`, or its classes for a mod found that way), its
   constructor. The order of the list is the order hooks are asked.
6. **Stonecutter branches** for the mod stay in its adapter. A hook that exists on some versions
   only (`drawing`, before 1.21.9) is overridden in a `//? if` block.
7. **A hook none has yet**: one default method in its role, with how answers combine (first not 0,
   any true, each handed the last), and one method in `MobCompats`. A new role: one interface
   and one line in `MobCompatRegistry.ROLES`. Add a hook only for a mod that uses it.

### Performance

The hooks that take an entity run for every figure every frame, or every copy every tick:
thousands of times.

- Never a map lookup, an allocation, a string built or a reflective lookup per call. The registry
  resolves the adapters per class once (`ClassValue`); a hook with no installed mod costs a
  length check.
- `covers` narrow: the mod's own class, not every entity.
- A cache per kind in the adapter (`ClassValue`, an `IdentityHashMap` by renderer read on one
  thread) rather than per entity.
- Measure with the `perf` and `seedcrowd` scenarios before and after (`game-test` skill), with
  the mod and without.

### Rules that always hold

- Nothing a dedicated server loads reaches an adapter (`MinecraftComesAliveLook`, which reads MCA on the server, is
  not one). CLAUDE.md, *Never change another mod's rendering*: draw our figures, never its.
- Behaviour without the mod is unchanged: its adapter is never made.

## 4. Tests, docs, texts

| Item | Where |
|---|---|
| A game test scenario with the mod (`--with`), saying it checks nothing without it | `src/gametest`, its `run.sh` line in the class's comment |
| A unit test for what the adapter answers without its mod (type ids, flights) | `MobCompatAdaptersTest` |
| `MobCompatRegistryTest` and `ReflectiveMobCompatTest` still green | `src/test` |
| A row in the adapters' table of `docs/technical.md` (*Other mods' creatures*), and its section where it draws differently | `docs/technical.md` |
| A line in CLAUDE.md's debugging checklist: the symptom, the cause, the adapter, the scenario | `CLAUDE.md` |
| Its row in `support.md` | this skill |
| A changelog entry in every language, with where it works | `changelog/unreleased/` |
| Once checked in game: its row in the README's *Compatibility* table (`readme-writing` skill) | `README.md` |

A mod on Forge 1.20.1 only, where the client game tests do not run, is checked by starting its
client by hand (CLAUDE.md's Ice and Fire line says how) and marked 🟡 until it is.
