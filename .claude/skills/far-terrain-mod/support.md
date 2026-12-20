# How well each far-terrain mod is supported

The checklist of `SKILL.md`, filled in. A pull request that changes the support of one of these
mods updates its column in the same pull request.

Marks: ✅ done (for Voxy and Distant Horizons: shipped and in players' hands; Voxy cannot run
in the game tests, so its marks rest on players' games) · 🟡 written, not checked in game · ❌ not
done · — does not apply.

Lodistance: as in PR #311. Far View: as in PR #310. Farfield: as in PR #451, checked in the headless game on Fabric 1.21.11. Ecstatic: as in PR #309, not merged yet; none
of it checked in game but the depth view's *Whole World* picture (without Ecstatic). OmniGen:
as in PR #528, checked by hand in the headless `1.21.1-neoforge` client (llvmpipe, no shader pack).

## 1. Link

| Item | Voxy | Distant Horizons | Lodistance | Far View | Ecstatic | Farfield | OmniGen |
|---|---|---|---|---|---|---|---|
| Found by reflection, off for the session when something is missing | ✅ `VoxyLink` | ✅ `DhLink` | ✅ `LodistanceLink` | 🟡 `FarViewLink` | 🟡 `EcstaticLink` | ✅ `FarfieldLink` (its client API), `FarfieldSource` (its internals) | 🟡 `OmniGenLink`, `OmniGenSource` |
| Line in `/livinghorizon lod` | ✅ | ✅ | ✅ | 🟡 | 🟡 (says whether its far plane is matched) | ✅ linked | ✅ (compares its far plane with the game's) |
| Fallbacks across its versions | ✅ (0.2.18's rename; its shader pipeline looked up only with Iris, #467) | ✅ (2.3 to 3.3.4) | ❌ 0.8.7 only | 🟡 0.1.5 and 0.1.6 (no far mobs, no *Seamless*) to 0.1.7 | ❌ 1.4.1 only; its fog falloff falls back to its default | ❌ 1.3.2 only (API 1, from 1.2.0) | ❌ 0.3.40.3 only; no far plane, fog or surface map: each a fallback |
| Counters on our mixins into it | ✅ `renderOpaque` | ✅ its fades | — no mixin into it | — no mixin into it | — no mixin into it | — no mixin into it | — no mixin into it |
| Loaders and versions | several | several | Fabric 26.3 only (all it ships) | Forge and NeoForge 1.20.1 to 1.21.4 (all it ships) | NeoForge 1.21.1 only (all it ships) | Fabric 1.20.1 to 26.3, NeoForge 1.21.1 to 26.3, Forge 1.20.1 (all it ships); checked on Fabric 1.21.11 | NeoForge 1.21.1 only (all it ships) |

## 2. Its world

| Item | Voxy | Distant Horizons | Lodistance | Far View | Ecstatic | Farfield | OmniGen |
|---|---|---|---|---|---|---|---|
| Height, block, water of a column | ✅ | ✅ | 🟡 | 🟡 `FarViewSourceTest` | 🟡 height only, water under 63 as it draws it, no block | ✅ wall 25 blocks over the field (`farfield` scenario) | ✅ its runs of blocks (`OmniGenSourceTest`; 7 cows standing on its ground); its surface map's top block for chunks it put to sleep |
| Biome | ✅ | ✅ | ❌ it keeps none | ❌ it keeps none | 🟡 its biome per sample, through the server's registry | ❌ not read yet (its sections keep one) | ❌ it keeps none in its voxels |
| Blocks of a column (walking) | ✅ | ✅ (top block only) | 🟡 up to three runs | 🟡 top block; ground and leaves under trees | 🟡 top block only (the default `slice`) | 🟡 top block only (the default `slice`) | 🟡 every run of the chunks it keeps awake; top block elsewhere |
| First block along a ray | ✅ | ✅ | 🟡 | 🟡 `FarViewSourceTest` | 🟡 | ✅ the wall at 259.5 blocks of 260 | 🟡 |
| Drawn and clear distances | ✅ | ✅ | 🟡 | 🟡 its distance and haze settings | 🟡 its outermost ring, its fog ramp | 🟡 its farthest terrain drawn, from its API; clear to 0.6 of it | 🟡 its view distance; clear to a fifth of its fog ramp |
| Area not built yet read again later | ✅ 20 s pause | ✅ cache emptied | ❌ regions not in memory read as nothing | 🟡 its grid copied every second | 🟡 nothing kept: each read asks its files again | 🟡 nothing kept: each read asks its store again | 🟡 nothing kept: each read asks its cache again |
| World or dimension left without a freeze | ✅ | ✅ (#248) | 🟡 reads take no lock | 🟡 reads take no lock and never call it | 🟡 no wait on it; a closed file is never read (it frees its memory) | 🟡 reads take no lock; its world asked again twice a second | 🟡 reads take no lock but ours round its surface map; it empties its cache itself |
| The player's dimension in single player | ✅ | ✅ | 🟡 its world follows the client's level | 🟡 its grid follows the client's level | — overworld only, single player only (all it draws) | 🟡 `LodWorldProvider.current`, its own choice | 🟡 its cache follows the client's level; nothing in a level with a ceiling |
| Parallel reads | ✅ | ✅ | 🟡 | 🟡 a copy of its grid, read without locks | 🟡 its files' own locks | 🟡 its store's reads are thread-safe, each decoded section ours | 🟡 its cache is a concurrent map; our reads of its surface map take turns |
| Terrain far off kept at a lower detail | — | ✅ its coarser database sections read (`DhSource.coarser`) | — | — | — | 🟡 read at the finest level that holds it, down to 16-block voxels; its seed preview past that | 🟡 coarser cells read as they are; its surface map past them |

## 3. Depth

| Item | Voxy | Distant Horizons | Lodistance | Far View | Ecstatic | Farfield | OmniGen |
|---|---|---|---|---|---|---|---|
| Without a shader pack | ✅ Voxy writes it itself | ✅ merged | ✅ with Sodium (12 of 12 cows hidden) · 🟡 without Sodium (it drew nothing in the game tests) | 🟡 Far View writes it itself with the game's projection · with *Seamless*, lines of sight only | 🟡 nothing merged: it draws after the entities, tested against their depth; its far plane taken by the game's (`DepthMathTest`) | ✅ merged from its shared depth (12 of 12 cows hidden, 0 without) | ✅ OmniGen writes it itself, before the entities, with the game's projection pushed out to its plane (7 cows hidden behind its hill 63 blocks off, seen from the north) |
| Translucent step from 26.1 | ✅ | ✅ | 🟡 same code | — 1.21.4 at most | — 1.21.1 only | 🟡 same code, its copy valid all frame | — 1.21.1 only |
| Iris's shadow pass left out | ✅ | ✅ | — not under a pack yet | — 1.21.4 at most | — 1.21.1 only | 🟡 same code | — 1.21.1 only |
| Under a shader pack | ✅ Photon | ✅ Iris, Oculus; on 26.3 and 26.4, with OpenGL and Vulkan, the depth Iris 1.12 draws its terrain into (`ShaderPacks.farTerrainDepthView`), translucent step too, the pack's picture unchanged (`dhhill`: Complementary; on 26.4 Bliss, and Photon with its TAAU on and off, too) | ❌ left alone, says why | 🟡 it draws in Iris's terrain phase, the game's projection | ❌ it advises against packs for now | 🟡 the depth it fills for the pack (`IrisLod`), merged; too slow to check headless | ❌ it draws with a far plane of its own there, not matched |
| A pack's render scale | ✅ | ✅ | ❌ | ❌ not looked at | ❌ | 🟡 same code | ❌ |
| Vulkan, 26.3's GPU path | — OpenGL only | ✅ · 🟡 the world's pass split round the entities, the depth given back after them (`SplitPass`), checked on 26.3 and 26.4 with 3.4.1 on an RTX 5050: mobs whole on the ground from 60 to 360 blocks up (`dhclimb`), hidden by its hills (`dhhill`) | ❌ | — 1.21.4 at most | — 1.21.1, OpenGL only | — it draws nothing with Vulkan | — 1.21.1, OpenGL only |
| View bobbing | ✅ | ✅ `DhFrame.inverse` | ✅ its depth does not depend on it | 🟡 the game's own projection | 🟡 its projection and the game's are bobbed the same way | 🟡 its whole inverse view-projection (`DepthMathTest`) | 🟡 the game's own projection |
| Far planes over the whole range (`DepthMathTest`) | ✅ | ✅ | ✅ moved both ways past half the far plane | — nothing converted · ❌ *Seamless* | 🟡 the game's is its own while it draws | ✅ | — nothing converted |
| *Skip Hidden Mobs* | ✅ | ✅ | ✅ | 🟡 queries; lines of sight with *Seamless* | ❌ its terrain is drawn after the queries; the depth test still hides them | ✅ the queries read the merged depth | 🟡 the queries read the game's depth, its terrain in it |
| Debug depth view | ✅ | ✅ | ✅ | 🟡 the game's depth | 🟡 its fourth picture, *Whole World*, copied once the world is drawn (checked in game without Ecstatic) | 🟡 its terrain not shown in the corner picture yet | 🟡 the game's depth |
| Its picture unchanged | ✅ | ✅ | ✅ screenshots identical | 🟡 nothing of it written | 🟡 nothing of it written; the game's far plane changed to its own | ✅ only its copy read; never `requestGameDepth` | 🟡 nothing of it written; the game's far plane is already its own |
| Window resize | ✅ | ✅ | 🟡 same code | — nothing of ours | — nothing of ours bound to its buffers | 🟡 its copy follows the main target | — nothing of ours |
| *Lazy Far Depth* | ✅ | ✅ | ✅ same code | — nothing merged | — nothing merged | 🟡 same code | — nothing merged |

## 4. Its rendering over our figures

| Item | Voxy | Distant Horizons | Lodistance | Far View | Ecstatic | Farfield | OmniGen |
|---|---|---|---|---|---|---|---|
| Fade or composite after the entities | — | ✅ `optDhFade` · 🟡 3.4.1's composite into the world's pass (26.4): laid in before the merge, again after *Improved Fog*'s sky | — draws before the entities | — draws before the entities; its mob boxes are left to it (`drawsMob`) | — its terrain is drawn after them, but depth tested | — none | — draws before the entities |
| A pack's shadows through its depth | ✅ `optVoxyShadows` | — | — | — | — | — none | — |

## 5. Fog

| Item | Voxy | Distant Horizons | Lodistance | Far View | Ecstatic | Farfield | OmniGen |
|---|---|---|---|---|---|---|---|
| Distant mobs fogged like its terrain | ✅ `FarFog` | ✅ `DhFog` | 🟡 its ramp alone, without the game's atmospheric fog (`LodistanceTerrain`'s fog); within the game's render distance mobs are a little clearer than the game's terrain | 🟡 its haze is the game's terrain fog, which the entities share | 🟡 its ramp, exactly (`EcstaticLink.fog`), without a shader pack | ✅ it moves the game's fog, the entities' with it | 🟡 its ramp (`OmniGenLink.fog`, read in game: 282..512 blocks), not compared on screen |

## 6. What the player sees

| Item | Voxy | Distant Horizons | Lodistance | Far View | Ecstatic | Farfield | OmniGen |
|---|---|---|---|---|---|---|---|
| *Only Over Terrain* | ✅ | ✅ | 🟡 | 🟡 | 🟡 | 🟡 its ground read | 🟡 |
| Distant mobs walk | ✅ | ✅ | 🟡 | 🟡 | 🟡 | 🟡 top block only | 🟡 |
| Birds find coasts, lakes, fields | ✅ | ✅ | 🟡 blocks only, no biome | 🟡 blocks only, no biome | 🟡 biomes and water, no blocks | 🟡 water and blocks, no biome | 🟡 water and blocks, no biome |
| Easter eggs that read the far world | ✅ | ✅ | 🟡 | 🟡 | 🟡 | 🟡 through `LodWorld` | 🟡 through `LodWorld` |

## 7. Tests, docs, texts

| Item | Voxy | Distant Horizons | Lodistance | Far View | Ecstatic | Farfield | OmniGen |
|---|---|---|---|---|---|---|---|
| Game test scenario | ❌ cannot run on llvmpipe (GLSL 4.60) | ✅ `dhfog` | ✅ `lodistance`, part of it run | ❌ Forge and NeoForge only: no client game tests there | ❌ no client game tests on NeoForge 1.21.1; checked by hand in its client | ✅ `farfield` (Mesa told 4.6) | ❌ no client game tests on NeoForge 1.21.1; checked by hand in its client |
| `DepthMathTest` case | ✅ | ✅ | ✅ | — nothing converted | 🟡 its far plane against the game's | ✅ | — nothing converted |
| `docs/technical.md`, CLAUDE.md checklist | ✅ | ✅ | ✅ | ✅ | 🟡 | ✅ | 🟡 |
| Tooltips in every language, changelog | ✅ | ✅ | ✅ | ✅ | 🟡 | ✅ | 🟡 |

## 8. Telling the players

| Item | Voxy | Distant Horizons | Lodistance | Far View | Ecstatic | Farfield | OmniGen |
|---|---|---|---|---|---|---|---|
| README: *Compatibility*, *Requirements*, *Getting started*, FAQ | ✅ | ✅ | ✅ | ❌ waits for a check in game | 🟡 *Compatibility*, *Requirements*, *Getting started*, FAQ, before a check in game, at the author's request | ❌ once checked on a graphics card | ❌ waits for a check in game |
| Store description and platform relations | ✅ | ✅ | ✅ (to paste by hand) | ❌ | 🟡 (to paste by hand) | ❌ | ❌ |
| `suggests` in the metadata | ✅ | ✅ | ✅ Fabric | ❌ | 🟡 NeoForge | ❌ | ❌ |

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
- **OmniGen**: its fog on distant mobs compared on screen, walking on its ground, its far ring;
  some mobs read "over the void" in game (16 of a few hundred). Its hook into `getDepthFar`
  answers before ours: a distant player past its plane (2048 blocks by default) is cut off. Under a shader pack it draws with a far plane of its own: give the
  game's projection its plane there as well, or merge its terrain's depth. Its biome (from its
  biome tints) for the birds. Then the README and the store.
- **Voxy**: a game test, once something can run it.
