# How well each creature mod is supported

One row per mod with an adapter in `compat/mob/mod/` (`MobCompats.KNOWN`), or checked without needing one. A pull request that
changes the support of one updates its row in the same pull request; one that adds a mod adds it.

Marks: ✅ checked in game by its scenario · 🟡 written and compiled, not checked in game here (a
loader or version the client game tests do not run, or a mod set that does not start) · ❌ not done.

| Mod | Adapter, roles | Where it matters | What it does | Scenario | Checked | README |
|---|---|---|---|---|---|---|
| Ambient Birds | `AmbientBirdsMobCompat`: copy | Fabric 1.21.2 to 1.21.10 | Its birds wheel far away, wings out and seen (`flight`, `prepareCopy`); stranded ones handed to their copy (generic) | `stranded` with it in `-Plh.mods` | 🟡 | yes |
| The Graveyard | `GraveyardMobCompat`: copy | every version | Its corvids wheel far away, flapping (`flight`, `prepareCopy`) | `graveyardbirds --with the-graveyard-fabric,villagerstradingplus,geckolib` | 🟡 on 1.21.11 Fabric refuses that mod set | yes |
| Cobblemon | `CobblemonMobCompat`: copy | Fabric and NeoForge 1.21.1 (all it ships that this mod runs on) | A Pokémon's species and aspects kept with its copy's data and set back once loaded, which its client-side load throws away (`saved`, `loaded`; from Cobblemon's own save when not kept) | none: 1.21.1, and it does not start in a dev client; checked by hand in a production Fabric 1.21.1 client | ✅ Fabric 1.21.1, 🟡 NeoForge 1.21.1 | no |
| Useless Reptile | `UselessReptileMobCompat`: copy | from 1.21.11 (Biscuit Roll); older ones are GeckoLib's | Its dragons' copies play walk, idle and blink (`animate`) | `uselessreptile --with useless-reptile,yacl` | ✅ | yes |
| GeckoLib | `GeckoLibMobCompat`: draw | GeckoLib 5, 1.21.5 to 1.21.8; the rest is generic (`ReusedStates`, `MobMotion.apply`) | The light its state needs, given around each figure (`drawing`) | `geckolib --with geckolib,untitled-duck-mod` | ✅ | yes |
| Ice and Fire | `IceAndFireMobCompat`: look | Forge 1.20.1 | Its flyers pictured from several heights (`picturedFromHeights`); its size refreshed in copies (generic) | none: the client game tests do not run on Forge | 🟡 | no |
| Lycanites Mobs | `LycanitesMobCompat`: draw | Forge 1.20.1 | Its queued models drawn into pictures and inside the far depth (`drawDeferred`) | none: Forge | 🟡 | no |
| FAUNA Engine (Book of Dragons) | `FaunaEngineMobCompat`: draw | Forge 1.20.1, NeoForge 1.21.1 | Told to draw each figure of the mod at once, not queued for after the far depth (`drawing`) | none: Forge and NeoForge; checked by hand on a NeoForge 1.21.1 server and client | ✅ NeoForge 1.21.1, 🟡 Forge 1.20.1 | no |
| Entity Culling | `EntityCullingMobCompat`: draw | every version | Told which entities the mod draws: no head shaking (`drawn`) | `headturn --with entityculling` | ✅ | no |
| Valkyrien Skies | `ValkyrienSkiesMobCompat`: draw | where it ships | What its ships carry is left to the game (`leftToGame`) | none | 🟡 | no |
| Ragdollified | `RagdollifiedMobCompat`: draw | every version it ships for (1.20.1, 1.21.1, 26.1 to 26.3) | A mob it hides behind its ragdoll, dead or knocked down, is not drawn by the mod either (`leftToGame`); what it is asked by version in `RagdollifiedBodies` | `ragdolls --with ragdollified,zarith` with `LH_LOADER=0.19.5` | ✅ 2.0.0 on Fabric 26.1 to 26.3; 🟡 the rest: older versions linked from their jars only, NeoForge, Forge, 1.20.1 and 1.21.1 not played | no |
| Entity Texture Features | `EntityTextureFeaturesMobCompat`: texture, draw | every version; its draw hook before 1.21.9 | The texture each mob wears in its picture's key (`wornTexture`); told which figure is drawn (`drawing`) | `entityfeatures --with entitytexturefeatures,entity-model-features --pack fresh-animations` | ✅ | no |
| Entity Model Features | `EntityModelFeaturesMobCompat`: look, draw | every version | Which of a pack's models a mob wears in its picture's key (`modelVariant`, `reloaded`); figures drawn seated read as riding by its packs (`animatesSeated`, through `EmfMathMixin`) | `entityfeatures`, as above | ✅ | no |
| Minecraft Comes Alive | `MinecraftComesAliveMobCompat`: look, offline look | 1.20.1 to 1.20.4, 1.21.1, 26.1 to 26.3 (all it ships) | The look of players who logged off kept and handed back (`seenLook`, `dressOffline`, `leftServer`), in their picture's key (`lookHash`); `MinecraftComesAliveLook` reads it on the server | `mca --with minecraft-comes-alive-reborn` (26.2: none for 1.21.11) | ✅ | no |
| Epic Fight | `EpicFightMobCompat`: puppet tick | NeoForge 1.21.1 (checked against 21.17) | Players who logged off animated by it (`beforePuppetTick`, `afterPuppetTick`) | none | 🟡 | no |
| Small Ships | none: its ships are vehicles by shape (`track/Vehicles`) | Fabric up to 1.21.4, NeoForge and Forge | Its seven ships keep a copy with their sails; one ship drawn whoever is aboard (`FarPlayer.share`). In 2.0.2 the cog, the dhow and the galleon stay models: they do not fit a picture (`MAX_GROW`), their box being far smaller than they are | `smallships,crew --with small-ships` on 1.21.4 | ✅ 2.0.0-b2.1 on Fabric 1.21.4; 2.0.2 by hand on NeoForge 1.21.1 | yes |

## Open pull requests that add one

| Pull request | Mod | How it fits |
|---|---|---|
| #436 | Alex's Mobs and other flyers left in the air | An adapter in the copy role: `prepareCopy` for a type no other adapter flies, and a new `copyFlight(Entity)` read by `MobMemory.flight` |
| #431 | Quark | No adapter: generic learning in `ImpostorKey`, behind `MobCompats.dressesTextures` |
