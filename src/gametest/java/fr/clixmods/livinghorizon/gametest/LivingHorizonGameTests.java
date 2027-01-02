package fr.clixmods.livinghorizon.gametest;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.scenario.BlinksScenario;
import fr.clixmods.livinghorizon.gametest.scenario.CrewScenario;
import fr.clixmods.livinghorizon.gametest.scenario.DebugPanelScenario;
import fr.clixmods.livinghorizon.gametest.scenario.DeadMobsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.DeadPlayersScenario;
import fr.clixmods.livinghorizon.gametest.scenario.GlanceScenario;
import fr.clixmods.livinghorizon.gametest.scenario.SeedTravelScenario;
import fr.clixmods.livinghorizon.gametest.scenario.VideoMemoryLeftScenario;
import fr.clixmods.livinghorizon.gametest.scenario.AutomaticMemoryScenario;
import fr.clixmods.livinghorizon.gametest.scenario.VideoMemoryScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ViewCrowdScenario;
import fr.clixmods.livinghorizon.gametest.scenario.BenchmarkScenario;
import fr.clixmods.livinghorizon.gametest.scenario.BenchmarkWorldScenario;
import fr.clixmods.livinghorizon.gametest.scenario.BirdCommandScenario;
import fr.clixmods.livinghorizon.gametest.scenario.BobbyScenario;
import fr.clixmods.livinghorizon.gametest.scenario.BirdsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.DedicatedServerScenario;
import fr.clixmods.livinghorizon.gametest.scenario.PluginServerScenario;
import fr.clixmods.livinghorizon.gametest.scenario.DepthRegionScenario;
import fr.clixmods.livinghorizon.gametest.scenario.DepthViewScenario;
import fr.clixmods.livinghorizon.gametest.scenario.DistancePreviewScenario;
import fr.clixmods.livinghorizon.gametest.scenario.EasterEggsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.EggFiguresScenario;
import fr.clixmods.livinghorizon.gametest.scenario.EntityDepthScenario;
import fr.clixmods.livinghorizon.gametest.scenario.EntityFeaturesScenario;
import fr.clixmods.livinghorizon.gametest.scenario.GeckoLibScenario;
import fr.clixmods.livinghorizon.gametest.scenario.GraveyardBirdsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.UselessReptileScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ModMobsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.DhFadeScenario;
import fr.clixmods.livinghorizon.gametest.scenario.DhClimbScenario;
import fr.clixmods.livinghorizon.gametest.scenario.DhFogScenario;
import fr.clixmods.livinghorizon.gametest.scenario.DhHiddenScenario;
import fr.clixmods.livinghorizon.gametest.scenario.DhHillScenario;
import fr.clixmods.livinghorizon.gametest.scenario.DhWaterScenario;
import fr.clixmods.livinghorizon.gametest.scenario.DhHeightScenario;
import fr.clixmods.livinghorizon.gametest.scenario.DhRegionScenario;
import fr.clixmods.livinghorizon.gametest.scenario.FarFogScenario;
import fr.clixmods.livinghorizon.gametest.scenario.FollowedMobsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.HandoverScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ShortRangeScenario;
import fr.clixmods.livinghorizon.gametest.scenario.SkyLightScenario;
import fr.clixmods.livinghorizon.gametest.scenario.SmallMobsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.SmallShipsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ComebackScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ShortViewScenario;
import fr.clixmods.livinghorizon.gametest.scenario.PopInScenario;
import fr.clixmods.livinghorizon.gametest.scenario.DragonScenario;
import fr.clixmods.livinghorizon.gametest.scenario.FlyersScenario;
import fr.clixmods.livinghorizon.gametest.scenario.GaitsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.McaScenario;
import fr.clixmods.livinghorizon.gametest.scenario.MobFileScenario;
import fr.clixmods.livinghorizon.gametest.scenario.StillMobsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.GlidersScenario;
import fr.clixmods.livinghorizon.gametest.scenario.HeadTurnScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ImpostorCrowdScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ImpostorEdgesScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ImpostorLongMobsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ImpostorScreenScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ImpostorViewsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ImpostorSharingScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ImpostorSizeScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ImpostorTurnScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ImpostorsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.PictureThreadScenario;
import fr.clixmods.livinghorizon.gametest.scenario.VillagerVariantsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.OctaFullScenario;
import fr.clixmods.livinghorizon.gametest.scenario.OctaOptionsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.OctaSwitchScenario;
import fr.clixmods.livinghorizon.gametest.scenario.LiveCrowdScenario;
import fr.clixmods.livinghorizon.gametest.scenario.NoModelsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ScopedModelsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.SpyglassViewScenario;
import fr.clixmods.livinghorizon.gametest.scenario.LiveFlickerScenario;
import fr.clixmods.livinghorizon.gametest.scenario.LiveReloadScenario;
import fr.clixmods.livinghorizon.gametest.scenario.BakeReplayScenario;
import fr.clixmods.livinghorizon.gametest.scenario.NightGlowScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ClosedTexturesScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ThreadAdaptersScenario;
import fr.clixmods.livinghorizon.gametest.scenario.OctaFrontScenario;
import fr.clixmods.livinghorizon.gametest.scenario.DissolveCostScenario;
import fr.clixmods.livinghorizon.gametest.scenario.DissolveScenario;
import fr.clixmods.livinghorizon.gametest.scenario.OctaOrbitScenario;
import fr.clixmods.livinghorizon.gametest.scenario.OctaWalkScenario;
import fr.clixmods.livinghorizon.gametest.scenario.OctaWalkTopScenario;
import fr.clixmods.livinghorizon.gametest.scenario.OctahedralScenario;
import fr.clixmods.livinghorizon.gametest.scenario.MixedPicturesScenario;
import fr.clixmods.livinghorizon.gametest.scenario.SimplificationModesScenario;
import fr.clixmods.livinghorizon.gametest.scenario.LanShareScenario;
import fr.clixmods.livinghorizon.gametest.scenario.EndReturnScenario;
import fr.clixmods.livinghorizon.gametest.scenario.PausedSettingsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.TargetFpsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.TrimmedCopiesScenario;
import fr.clixmods.livinghorizon.gametest.scenario.StackedGuessesScenario;
import fr.clixmods.livinghorizon.gametest.scenario.GuessMeetingScenario;
import fr.clixmods.livinghorizon.gametest.scenario.NoSeedScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ServerGhostsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.DuplicatesScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ReplacedMobsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.MannequinsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.MinecartsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.MoreEggsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.LightingScenario;
import fr.clixmods.livinghorizon.gametest.scenario.PhotonVoxyScenario;
import fr.clixmods.livinghorizon.gametest.scenario.VoxyHillScenario;
import fr.clixmods.livinghorizon.gametest.scenario.VoxyLinkScenario;
import fr.clixmods.livinghorizon.gametest.scenario.VoxyReloadScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ImpostorShadingScenario;
import fr.clixmods.livinghorizon.gametest.scenario.GiantCullScenario;
import fr.clixmods.livinghorizon.gametest.scenario.GiantZombieScenario;
import fr.clixmods.livinghorizon.gametest.scenario.OcclusionScenario;
import fr.clixmods.livinghorizon.gametest.scenario.OfflineTabListScenario;
import fr.clixmods.livinghorizon.gametest.scenario.OtherDimensionScenario;
import fr.clixmods.livinghorizon.gametest.scenario.LinksScenario;
import fr.clixmods.livinghorizon.gametest.scenario.DebugEntriesScenario;
import fr.clixmods.livinghorizon.gametest.scenario.FarfieldScenario;
import fr.clixmods.livinghorizon.gametest.scenario.LocatorBarScenario;
import fr.clixmods.livinghorizon.gametest.scenario.LodistanceScenario;
import fr.clixmods.livinghorizon.gametest.scenario.OptionsButtonScenario;
import fr.clixmods.livinghorizon.gametest.scenario.OptionsScreenScenario;
import fr.clixmods.livinghorizon.gametest.scenario.OutlinesScenario;
import fr.clixmods.livinghorizon.gametest.scenario.OverVoidScenario;
import fr.clixmods.livinghorizon.gametest.scenario.PerchersScenario;
import fr.clixmods.livinghorizon.gametest.scenario.PerfScenario;
import fr.clixmods.livinghorizon.gametest.scenario.BirdCostScenario;
import fr.clixmods.livinghorizon.gametest.scenario.PlayerPosturesScenario;
import fr.clixmods.livinghorizon.gametest.scenario.PlayerSizeScenario;
import fr.clixmods.livinghorizon.gametest.scenario.RememberedMobsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.RegressionScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ResizeScenario;
import fr.clixmods.livinghorizon.gametest.scenario.RestKeptScenario;
import fr.clixmods.livinghorizon.gametest.scenario.RestingCrowdScenario;
import fr.clixmods.livinghorizon.gametest.scenario.RestingCostScenario;
import fr.clixmods.livinghorizon.gametest.scenario.PublishCostScenario;
import fr.clixmods.livinghorizon.gametest.scenario.MobSaveCostScenario;
import fr.clixmods.livinghorizon.gametest.scenario.RestingImpostorsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.RestingLoopScenario;
import fr.clixmods.livinghorizon.gametest.scenario.RestingMountScenario;
import fr.clixmods.livinghorizon.gametest.scenario.RestingScenario;
import fr.clixmods.livinghorizon.gametest.scenario.RestingSocialScenario;
import fr.clixmods.livinghorizon.gametest.scenario.RestingTouchScenario;
import fr.clixmods.livinghorizon.gametest.scenario.RestingEdgeScenario;
import fr.clixmods.livinghorizon.gametest.scenario.SeedCrowdScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ScanProgressScenario;
import fr.clixmods.livinghorizon.gametest.scenario.SeedMobsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.SpyglassBuildScenario;
import fr.clixmods.livinghorizon.gametest.scenario.EndMobsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ServerWithoutModScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ShipsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.ShoreScenario;
import fr.clixmods.livinghorizon.gametest.scenario.SittingPetsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.SodiumControlsScenario;
import fr.clixmods.livinghorizon.gametest.scenario.TypedValuesScenario;
import fr.clixmods.livinghorizon.gametest.scenario.GuessedGroundScenario;
import fr.clixmods.livinghorizon.gametest.scenario.SodiumPagesScenario;
import fr.clixmods.livinghorizon.gametest.scenario.StrandedScenario;
import fr.clixmods.livinghorizon.gametest.scenario.UndergroundScenario;
import fr.clixmods.livinghorizon.gametest.scenario.UnloadScenario;
import fr.clixmods.livinghorizon.gametest.scenario.VehiclesScenario;
import fr.clixmods.livinghorizon.gametest.scenario.MobCategoriesScenario;
import fr.clixmods.livinghorizon.gametest.scenario.WalkingPicturesScenario;
import fr.clixmods.livinghorizon.gametest.scenario.WelcomeScenario;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The client game tests: the real game, with the mod, driven by a script that takes
 * screenshots. Run with {@code ./gradlew runClientGameTest} (under {@code xvfb-run} without
 * a display); see {@code .claude/skills/game-test/SKILL.md}.
 *
 * <p>Each scenario is one {@link Scenario} in {@link #SCENARIOS}. {@code -Plh.scenario=a,b}
 * runs only those; the default runs them all. A new check is a new scenario added here.
 */
public final class LivingHorizonGameTests implements FabricClientGameTest {
    private static final List<Scenario> SCENARIOS = List.of(
            new ImpostorsScenario(),
            new PictureThreadScenario(),
            new VillagerVariantsScenario(),
            new DebugPanelScenario(),
            new RestingCostScenario(),
            new PublishCostScenario(),
            new MobSaveCostScenario(),
            new OfflineTabListScenario(),
            new LocatorBarScenario(),
            new OptionsButtonScenario(),
            new OctahedralScenario(),
            new MixedPicturesScenario(),
            new OctaFrontScenario(),
            new DissolveScenario(Simplification.OCTAHEDRAL),
            new DissolveScenario(Simplification.CLASSIC),
            new DissolveCostScenario(Simplification.OCTAHEDRAL),
            new DissolveCostScenario(Simplification.CLASSIC),
            OctaFrontScenario.hard(),
            new OctaOrbitScenario(),
            new OctaWalkScenario(),
            new OctaWalkTopScenario(),
            new SimplificationModesScenario(),
            new BakeReplayScenario(),
            new ThreadAdaptersScenario(),
            new NightGlowScenario(),
            new ClosedTexturesScenario(),
            new OctaOptionsScenario(),
            new OctaSwitchScenario(),
            new LiveFlickerScenario(),
            new LiveCrowdScenario(),
            new NoModelsScenario(), new SpyglassViewScenario(), new ScopedModelsScenario(),
            new LiveReloadScenario(),
            new OctaFullScenario(),
            new VideoMemoryScenario(),
            new VideoMemoryLeftScenario(),
            new AutomaticMemoryScenario(),
            new TargetFpsScenario(),
            new PausedSettingsScenario(),
            OctaOptionsScenario.underShaders(),
            new BirdCostScenario(),
            new ImpostorSizeScenario(),
            new PlayerSizeScenario(),
            new PlayerPosturesScenario(),
            new ImpostorSharingScenario(),
            new ImpostorCrowdScenario(),
            new WalkingPicturesScenario(),
            new ImpostorEdgesScenario(),
            new ImpostorLongMobsScenario(),
            new ImpostorScreenScenario(),
            new ImpostorViewsScenario(),
            new ImpostorTurnScenario(),
            new LightingScenario(),
            new PhotonVoxyScenario(),
            new VoxyLinkScenario(),
            new VoxyHillScenario(),
            new VoxyReloadScenario(),
            new ImpostorShadingScenario(),
            new FarFogScenario(),
            new DhHiddenScenario(),
            new DhFogScenario(),
            new DhWaterScenario(),
            new DhFadeScenario(),
            new DhHeightScenario(),
            new DhClimbScenario(),
            new DhHillScenario(),
            new DhRegionScenario(),
            new RememberedMobsScenario(),
            new GlanceScenario(),
            new SeedMobsScenario(),
            new SpyglassBuildScenario(),
            new EndMobsScenario(),
            new ScanProgressScenario(),
            new SeedCrowdScenario(),
            new SeedTravelScenario(),
            new OverVoidScenario(),
            new MannequinsScenario(),
            new VehiclesScenario(),
            new MobCategoriesScenario(),
            new ShipsScenario(),
            new SmallShipsScenario(),
            new GlidersScenario(),
            new OutlinesScenario(),
            new RestingScenario(),
            new RestingMountScenario(),
            new RestingImpostorsScenario(),
            new McaScenario(),
            new RestingLoopScenario(),
            new RestingCrowdScenario(),
            new RestingTouchScenario(),
            new RestingEdgeScenario(),
            new RestingSocialScenario(),
            new ShoreScenario(),
            new RestKeptScenario(),
            new OptionsScreenScenario(),
            new DistancePreviewScenario(),
            new LinksScenario(),
            new WelcomeScenario(),
            new DebugEntriesScenario(),
            new SodiumPagesScenario(),
            new SodiumControlsScenario(),
            new TypedValuesScenario(),
            new GuessedGroundScenario(),
            new DepthViewScenario(),
            new DepthRegionScenario(),
            new EntityDepthScenario(),
            new ResizeScenario(),
            new OcclusionScenario(),
            new GiantCullScenario(),
            new GiantZombieScenario(),
            new LodistanceScenario(),
            new FarfieldScenario(),
            new UnloadScenario(),
            new UndergroundScenario(),
            new MobFileScenario(),
            new FollowedMobsScenario(),
            new BobbyScenario(),
            new SittingPetsScenario(),
            new HeadTurnScenario(),
            new EntityFeaturesScenario(),
            new GeckoLibScenario(),
            new UselessReptileScenario(),
            new ModMobsScenario(),
            new GraveyardBirdsScenario(),
            new GaitsScenario(),
            new StillMobsScenario(),
            new FlyersScenario(),
            new DragonScenario(),
            new StrandedScenario(),
            new EasterEggsScenario(),
            new MoreEggsScenario(),
            new SkyLightScenario(),
            new EggFiguresScenario(),
            new BirdsScenario(),
            new PerchersScenario(),
            new BirdCommandScenario(),
            new LanShareScenario(),
            new EndReturnScenario(),
            new TrimmedCopiesScenario(),
            new StackedGuessesScenario(),
            new GuessMeetingScenario(),
            new NoSeedScenario(),
            new ServerGhostsScenario(),
            new ReplacedMobsScenario(),
            new DuplicatesScenario(),
            new DedicatedServerScenario(),
            new PluginServerScenario(),
            new ServerWithoutModScenario(),
            new HandoverScenario(),
            new ShortRangeScenario(),
            new SmallMobsScenario(),
            new ComebackScenario(),
            new ShortViewScenario(),
            new PopInScenario(),
            new PerfScenario(),
            new ViewCrowdScenario(),
            new BenchmarkScenario(),
            new BenchmarkWorldScenario(),
            new RegressionScenario(),
            new BlinksScenario(),
            new MinecartsScenario(),
            new OtherDimensionScenario(),
            new DeadMobsScenario(),
            new DeadPlayersScenario(),
            new CrewScenario());

    @Override
    public void runTest(ClientGameTestContext context) {
        String wanted = System.getProperty("livinghorizon.scenario", "all").trim().toLowerCase(Locale.ROOT);
        Set<String> names = Arrays.stream(wanted.split(",")).map(String::trim).collect(Collectors.toSet());
        boolean all = names.isEmpty() || names.contains("all") || names.contains("");
        Set<String> known = SCENARIOS.stream().map(Scenario::name).collect(Collectors.toSet());
        for (String name : names) {
            if (!all && !known.contains(name)) {
                throw new AssertionError("Unknown scenario '" + name + "', known: " + known);
            }
        }
        Scene.shaderPack(context);
        Scene.resourcePacks(context);
        for (Scenario scenario : SCENARIOS) {
            if (!all && !names.contains(scenario.name())) continue;
            Scene.log("scenario " + scenario.name() + " starts");
            Scene.reset(context);
            scenario.run(context);
            Scene.log("scenario " + scenario.name() + " done");
        }
    }
}
