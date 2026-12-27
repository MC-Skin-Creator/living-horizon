# How well each far-terrain mod is supported

The checklist of `SKILL.md`, filled in. A pull request that changes the support of one of these
mods updates its column in the same pull request.

Marks: ✅ done (for Voxy and Distant Horizons: shipped and in players' hands; Voxy's
marks rested on players' games until its versions were played headless) · 🟡 written, not checked in game · ❌ not
done · — does not apply.

Lodistance: as in PR #311. Far View: as in PR #310. Farfield: as in PR #451, checked in the headless game on Fabric 1.21.11. Ecstatic: as in PR #309, not merged yet; none
of it checked in game but the depth view's *Whole World* picture (without Ecstatic).

## 1. Link

| Item | Voxy | Distant Horizons | Lodistance | Far View | Ecstatic | Farfield |
|---|---|---|---|---|---|---|
| Found by reflection, off for the session when something is missing | ✅ `VoxyLink` | ✅ `DistantHorizonsLink` | ✅ `LodistanceLink` | 🟡 `FarViewLink` | 🟡 `EcstaticLink` | ✅ `FarfieldLink` (its client API), `FarfieldWorld` (its internals) |
| Line in `/livinghorizon lod` | ✅ | ✅ | ✅ | 🟡 | 🟡 (says whether its far plane is matched) | ✅ linked |
| Its versions told apart | ✅ (0.1.0 to 0.2.21, a `VersionTable` per part, linked to every jar published; `voxyhill` and `voxyreload` played with versions from 0.2.4 to 0.2.21, on 1.21.8, 1.21.10, 1.21.11, 26.1, 26.2 and 26.3, and 0.1.1 and 0.1.5 by hand on 1.20.4: PR #569; its shader pipeline looked up only with Iris, #467) | ✅ (2.3 to 3.5.0, a `VersionTable` per part, linked to every jar published; its hill played with versions from 2.3.6 to 3.5.0, on 1.20.1, 1.21.1, 1.21.4, 1.21.5, 1.21.11, 26.1, 26.2 and 26.3; on 26.2 with Iris installed only, since it draws no terrain there otherwise without a graphics card; 3.0 to 3.2 through Blaze3D read from its renderer, as the depth layout of 3.1 to 3.3.1) | ❌ 0.8.7 only | 🟡 0.1.5 and 0.1.6 (no far mobs, no *Seamless*) to 0.1.7 | ❌ 1.4.1 only; its fog falloff falls back to its default | ❌ 1.3.2 only (API 1, from 1.2.0) |
| A version not known hides no mob | ✅ same base | ✅ `ReflectiveFarWorldTest` | ✅ same base | ✅ same base | ✅ same base | ✅ same base |
| Counters on our mixins into it | ✅ `renderOpaque` | ✅ its fades | — no mixin into it | — no mixin into it | — no mixin into it | — no mixin into it |
| Loaders and versions | several | several | Fabric 26.3 only (all it ships) | Forge and NeoForge 1.20.1 to 1.21.4 (all it ships) | NeoForge 1.21.1 only (all it ships) | Fabric 1.20.1 to 26.3, NeoForge 1.21.1 to 26.3, Forge 1.20.1 (all it ships); checked on Fabric 1.21.11 |

## 2. Its world

| Item | Voxy | Distant Horizons | Lodistance | Far View | Ecstatic | Farfield |
|---|---|---|---|---|---|---|
| Height, block, water of a column | ✅ | ✅ | 🟡 | 🟡 `FarViewWorldTest` | 🟡 height only, water under 63 as it draws it, no block | ✅ wall 25 blocks over the field (`farfield` scenario) |
| Biome | ✅ | ✅ | ❌ it keeps none | ❌ it keeps none | 🟡 its biome per sample, through the server's registry | ❌ not read yet (its sections keep one) |
| Mobs guessed from its biomes, on a server that shares no seed (`RecordedLand`) | 🟡 same code | ✅ 3.5.0 on 1.21.11 (`noseed`, its far depth off: with it on, no distant mob shows there, `dhhill` neither, headless with 3.4.1 and 3.5.0); its API names every biome `worldgen/biome`, so the id is read from what it wraps (`DistantHorizonsWorld.biomeId`) | ❌ no biome | ❌ no biome | — single player only | ❌ no biome read |
| Blocks of a column (walking) | ✅ | ✅ (top block only) | 🟡 up to three runs | 🟡 top block; ground and leaves under trees | 🟡 top block only (the default `slice`) | 🟡 top block only (the default `slice`) |
| First block along a ray | ✅ | ✅ | 🟡 | 🟡 `FarViewWorldTest` | 🟡 | ✅ the wall at 259.5 blocks of 260 |
| Drawn and clear distances | ✅ | ✅ | 🟡 | 🟡 its distance and haze settings | 🟡 its outermost ring, its fog ramp | 🟡 its farthest terrain drawn, from its API; clear to 0.6 of it |
| Area not built yet read again later | ✅ 20 s pause | ✅ cache emptied | ❌ regions not in memory read as nothing | 🟡 its grid copied every second | 🟡 nothing kept: each read asks its files again | 🟡 nothing kept: each read asks its store again |
| World or dimension left without a freeze | ✅, reloaded or turned off in a world too (`voxyreload`) | ✅ (#248) | 🟡 reads take no lock | 🟡 reads take no lock and never call it | 🟡 no wait on it; a closed file is never read (it frees its memory) | 🟡 reads take no lock; its world asked again twice a second |
| The player's dimension in single player | ✅ | ✅ | 🟡 its world follows the client's level | 🟡 its grid follows the client's level | — overworld only, single player only (all it draws) | 🟡 `LodWorldProvider.current`, its own choice |
| Parallel reads | ✅ | ✅ | 🟡 | 🟡 a copy of its grid, read without locks | 🟡 its files' own locks | 🟡 its store's reads are thread-safe, each decoded section ours |
| Terrain far off kept at a lower detail | — | ✅ its coarser database sections read, from 3.5.0 in the holes of the finer ones too, as coarse as that version keeps them (`DistantHorizonsSections`) | — | — | — | 🟡 read at the finest level that holds it, down to 16-block voxels; its seed preview past that |

## 3. Depth

| Item | Voxy | Distant Horizons | Lodistance | Far View | Ecstatic | Farfield |
|---|---|---|---|---|---|---|
| Without a shader pack | ✅ Voxy writes it itself | ✅ merged | ✅ with Sodium (12 of 12 cows hidden) · 🟡 without Sodium (it drew nothing in the game tests) | 🟡 Far View writes it itself with the game's projection · with *Seamless*, lines of sight only | 🟡 nothing merged: it draws after the entities, tested against their depth; its far plane taken by the game's (`DepthMathTest`) | ✅ merged from its shared depth (12 of 12 cows hidden, 0 without) |
| Translucent step from 26.1 | ✅ | ✅ | 🟡 same code | — 1.21.4 at most | — 1.21.1 only | 🟡 same code, its copy valid all frame |
| Iris's shadow pass left out | ✅ | ✅ | — not under a pack yet | — 1.21.4 at most | — 1.21.1 only | 🟡 same code |
| Under a shader pack | ✅ Photon; Complementary (`voxyhill --shaders`) | ✅ Iris, Oculus; on 26.3 and 26.4, with OpenGL and Vulkan, the depth Iris 1.12 draws its terrain into (`ShaderPacks.farTerrainDepthView`), translucent step too, the pack's picture unchanged (`dhhill`: Complementary; on 26.4 Bliss, and Photon with its TAAU on and off, too) | ❌ left alone, says why | 🟡 it draws in Iris's terrain phase, the game's projection | ❌ it advises against packs for now | 🟡 the depth it fills for the pack (`IrisLod`), merged; too slow to check headless |
| A pack's render scale | ✅ | ✅ | ❌ | ❌ not looked at | ❌ | 🟡 same code |
| Vulkan, 26.3's GPU path | — OpenGL only | ✅ · 🟡 the world's pass split round the entities, the depth given back after them (`SplitPass`), checked on 26.3 and 26.4 with 3.4.1 on an RTX 5050: mobs whole on the ground from 60 to 360 blocks up (`dhclimb`), hidden by its hills (`dhhill`); 3.5.0 on 26.4 headless only, with Complementary too | ❌ | — 1.21.4 at most | — 1.21.1, OpenGL only | — it draws nothing with Vulkan |
| View bobbing | ✅ | ✅ `DistantHorizonsFrame.inverse` | ✅ its depth does not depend on it | 🟡 the game's own projection | 🟡 its projection and the game's are bobbed the same way | 🟡 its whole inverse view-projection (`DepthMathTest`) |
| Far planes over the whole range (`DepthMathTest`) | ✅ | ✅ | ✅ moved both ways past half the far plane | — nothing converted · ❌ *Seamless* | 🟡 the game's is its own while it draws | ✅ |
| *Skip Hidden Mobs* | ✅ | ✅ | ✅ | 🟡 queries; lines of sight with *Seamless* | ❌ its terrain is drawn after the queries; the depth test still hides them | ✅ the queries read the merged depth |
| Debug depth view | ✅ | ✅ | ✅ | 🟡 the game's depth | 🟡 its fourth picture, *Whole World*, copied once the world is drawn (checked in game without Ecstatic) | 🟡 its terrain not shown in the corner picture yet |
| Its picture unchanged | ✅ | ✅ | ✅ screenshots identical | 🟡 nothing of it written | 🟡 nothing of it written; the game's far plane changed to its own | ✅ only its copy read; never `requestGameDepth` |
| Window resize | ✅ | ✅ | 🟡 same code | — nothing of ours | — nothing of ours bound to its buffers | 🟡 its copy follows the main target |
| *Lazy Far Depth* | ✅ | ✅ | ✅ same code | — nothing merged | — nothing merged | 🟡 same code |

## 4. Its rendering over our figures

| Item | Voxy | Distant Horizons | Lodistance | Far View | Ecstatic | Farfield |
|---|---|---|---|---|---|---|
| Fade or composite after the entities | — | ✅ `optDhFade` · 🟡 3.4.1's composite into the world's pass (26.4): laid in before the merge, again after *Improved Fog*'s sky | — draws before the entities | — draws before the entities; its mob boxes are left to it (`drawsMob`) | — its terrain is drawn after them, but depth tested | — none |
| A pack's shadows through its depth | ✅ `optVoxyShadows` | — | — | — | — | — none |

## 5. Fog

| Item | Voxy | Distant Horizons | Lodistance | Far View | Ecstatic | Farfield |
|---|---|---|---|---|---|---|
| Distant mobs fogged like its terrain | ✅ `FarFog` | ✅ `DistantHorizonsFog` | 🟡 its ramp alone, without the game's atmospheric fog (`LodistanceTerrain`'s fog); within the game's render distance mobs are a little clearer than the game's terrain | 🟡 its haze is the game's terrain fog, which the entities share | 🟡 its ramp, exactly (`EcstaticLink.fog`), without a shader pack | ✅ it moves the game's fog, the entities' with it |

## 6. What the player sees

| Item | Voxy | Distant Horizons | Lodistance | Far View | Ecstatic | Farfield |
|---|---|---|---|---|---|---|
| *Only Over Terrain* | ✅ | ✅ | 🟡 | 🟡 | 🟡 | 🟡 its ground read |
| Distant mobs walk | ✅ | ✅ | 🟡 | 🟡 | 🟡 | 🟡 top block only |
| Birds find coasts, lakes, fields | ✅ | ✅ | 🟡 blocks only, no biome | 🟡 blocks only, no biome | 🟡 biomes and water, no blocks | 🟡 water and blocks, no biome |
| Easter eggs that read the far world | ✅ | ✅ | 🟡 | 🟡 | 🟡 | 🟡 through `FarWorld` |

## 7. Tests, docs, texts

| Item | Voxy | Distant Horizons | Lodistance | Far View | Ecstatic | Farfield |
|---|---|---|---|---|---|---|
| Game test scenario | ✅ `voxyhill`, `voxyreload` (Mesa told 4.6) | ✅ `dhfog` | ✅ `lodistance`, part of it run | ❌ Forge and NeoForge only: no client game tests there | ❌ no client game tests on NeoForge 1.21.1 | ✅ `farfield` (Mesa told 4.6) |
| `DepthMathTest` case | ✅ | ✅ | ✅ | — nothing converted | 🟡 its far plane against the game's | ✅ |
| `docs/technical.md`, CLAUDE.md checklist | ✅ | ✅ | ✅ | ✅ | 🟡 | ✅ |
| Tooltips in every language, changelog | ✅ | ✅ | ✅ | ✅ | 🟡 | ✅ |

## 8. Telling the players

| Item | Voxy | Distant Horizons | Lodistance | Far View | Ecstatic | Farfield |
|---|---|---|---|---|---|---|
| README: *Compatibility*, *Requirements*, *Getting started*, FAQ | ✅ | ✅ | ✅ | ❌ waits for a check in game | 🟡 *Compatibility*, *Requirements*, *Getting started*, FAQ, before a check in game, at the author's request | ❌ once checked on a graphics card |
| Store description and platform relations | ✅ | ✅ | ✅ (to paste by hand) | ❌ | 🟡 (to paste by hand) | ❌ |
| `suggests` in the metadata | ✅ | ✅ | ✅ Fabric | ❌ | 🟡 NeoForge | ❌ |

## Left to do

- **Farfield**: shader packs on a graphics card (the depth it fills for the pack is merged, not
  checked in game: headless with Complementary the game is too slow); its biome; walking on more than its top block; another loader and version by hand; then the
  README and the store.

- **Lodistance**: run the `lodistance` scenario again with Sodium (its ground checks, the
  last depth change and the fog have not run in game); shader packs; Vulkan; areas
  not in its memory; its renderer without Sodium, which drew nothing in the game tests (its hook
  misses 26.3's indirect chunk path).
- **Far View**: everything in game, by hand on `1.21.4-neoforge` (the client game tests need the
  Fabric API): mobs on its terrain and behind its hills, with and without a shader pack, its
  mob boxes alone; its *Seamless* option hides a mob only whole, by lines of sight (moving its
  squeezed depth to the real one around the entities, as for Lodistance, would hide it pixel by
  pixel); no biome; then the README and the store.
- **Ecstatic**: start the `1.21.1-neoforge` client with it (no client game tests there): distant
  mobs behind and in front of its hills, its fog on them, the depth view's *Whole World*,
  `/livinghorizon lod`: the README already lists it. Shader packs once its Iris support lands.
- **Voxy**: its older versions on a graphics card (the bench's `voxy-…` profiles); Photon with them.
