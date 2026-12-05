package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.compat.EmfLink;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Figures drawn far away play Entity Model Features' animations every frame (issue #331).
 *
 * <p>EMF plays an entity's animations once in {@code distance / 20} frames and keeps the last
 * pose in between: hundreds of blocks away the figures slid along with their limbs still, then
 * snapped. A pack of its own gives the cow a nodding head (EMF only animates what a pack
 * declares), and cows past the game's entity distance must be played by EMF every frame. Run
 * with {@code --with entity-model-features,entitytexturefeatures}; without EMF it does nothing.
 */
public final class EmfScenario implements Scenario {
    private static final String PACK = "lh-emf-test";

    @Override
    public String name() {
        return "emf";
    }

    @Override
    public void run(ClientGameTestContext context) {
        boolean loaded = FabricLoader.getInstance().isModLoaded("entity_model_features");
        Scene.log("emf loaded " + loaded);
        if (!loaded) return;
        context.runOnClient(minecraft -> {
            writePack(minecraft.getResourcePackDirectory().resolve(PACK));
            // The game stops drawing a cow at about 35 blocks here: past it the mod draws them.
            minecraft.options.entityDistanceScaling().set(0.5);
            // EMF scales its skipping by the field of view over 70: at 150 blocks and 40 degrees
            // it plays a cow once in 4 frames, where this test makes sure it plays every one.
            minecraft.options.fov().set(40);
        });
        Scene.packs(context, List.of("file/" + PACK), true);
        Scene.configure(context, config -> {
            config.hideOccludedMobs = false;
            config.impostors = false;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.row(world, new String[]{"cow"}, 5, 150, 6);
            context.waitTicks(40);
            long before = context.computeOnClient(minecraft -> EmfLink.played());
            context.waitTicks(60);
            long played = context.computeOnClient(minecraft -> EmfLink.played()) - before;
            Scene.log("emf figures played instead of skipped in 60 ticks: " + played);
            Scene.screenshot(context, this, "cows");
            if (played == 0) {
                throw new AssertionError("EMF never asked whether to skip a far cow's animations: the hook or the pack is not in place");
            }
        } finally {
            Scene.packs(context, List.of("file/" + PACK), false);
        }
    }

    /** A cow nodding its head: EMF's own format, written here rather than taken from a pack. */
    private static void writePack(Path root) {
        try {
            Path cem = root.resolve("assets/minecraft/optifine/cem");
            Files.createDirectories(cem);
            Files.writeString(root.resolve("pack.mcmeta"), EntityFeaturesScenario.mcmeta("Living Horizon test: nodding cows"));
            Files.writeString(cem.resolve("cow.jem"), """
                    {
                      "textureSize": [64, 32],
                      "models": [
                        {
                          "part": "head",
                          "id": "head",
                          "attach": true,
                          "animations": [
                            {"head.rx": "sin(age * 1.0) * 0.8"}
                          ]
                        }
                      ]
                    }
                    """);
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }
}
