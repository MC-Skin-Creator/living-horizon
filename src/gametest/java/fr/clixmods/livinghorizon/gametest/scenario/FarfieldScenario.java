package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.compat.terrain.depth.FarDepth;
import fr.clixmods.livinghorizon.compat.Links;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorld;
import fr.clixmods.livinghorizon.compat.terrain.depth.OcclusionQueries;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.platform.Platform;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.phys.Vec3;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Distant mobs behind Farfield's terrain (its jar in {@code -Plh.mods}, {@code --with farfield}).
 * A stone wall and a row of cows behind it; the player walks away until the wall is Farfield's.
 * With <i>Hide Behind Far Terrain</i> on, every cow is behind the wall and hidden; off, they show
 * through it, since Farfield clears its depth before the entities. Its world is read too: the
 * wall's height over the ground, and the wall straight ahead. Where Farfield draws nothing (a
 * graphics driver without what it needs) the depth is not checked, and it says why. Without
 * Farfield it says so. Under a shader pack on llvmpipe (Complementary) the game is too slow for it:
 * Farfield's server takes a few dozen chunks and none of the wall; run it on a graphics card.
 */
public final class FarfieldScenario implements Scenario {
    private static final String[] MOBS = {"cow"};
    private static final int COUNT = 12;

    @Override
    public String name() {
        return "farfield";
    }

    private static <T> T await(CompletableFuture<T> future) {
        try {
            return future.get(30, TimeUnit.SECONDS);
        } catch (InterruptedException | ExecutionException | TimeoutException e) {
            throw new AssertionError("reading Farfield's world failed", e);
        }
    }

    private static String link(ClientGameTestContext context) {
        return context.computeOnClient(minecraft -> Links.report().stream()
                .filter(link -> link.mod().equals("Farfield")).findFirst().map(Links.Report::status).orElse("missing"));
    }

    @Override
    public void run(ClientGameTestContext context) {
        if (!Platform.isModLoaded("farfield")) {
            Scene.log("farfield skipped: Farfield is not installed (its jar in -Plh.mods)");
            return;
        }
        context.runOnClient(minecraft -> {
            minecraft.options.entityDistanceScaling().set(0.5);
            minecraft.options.renderDistance().set(8);
        });
        Scene.configure(context, config -> {
            config.impostors = Simplification.OFF;
            config.onlyOverTerrain = false;
            config.depthOcclusion = true;
            config.hideOccludedMobs = true;
            config.optOcclusionQueries = true;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            // The chunks ahead loaded first (slow under a shader pack), then the wall 60 blocks ahead,
            // the cows 20 blocks behind it.
            context.waitTicks(200);
            Scene.command(world, "execute at @p run fill ~-40 ~-1 ~60 ~40 ~24 ~62 stone");
            Scene.row(world, MOBS, COUNT, 80, 5.0);
            context.waitTicks(60);
            // Farfield builds its terrain from the saved chunks too: the wall is in them.
            Scene.command(world, "save-all flush");
            Scene.command(world, "farfield import");
            context.waitTicks(300);
            // Walk away: the wall is Farfield's past the render distance, the cows the mod's copies.
            Scene.command(world, "tp @a 0 ~ -200 0 0");
            context.waitTicks(400);
            Scene.screenshot(context, this, "after-20s");
            context.waitTicks(800);
            for (Links.Report link : context.computeOnClient(minecraft -> Links.report())) {
                Scene.log("farfield link " + link.mod() + ": " + link.status());
            }
            Scene.log("farfield source: " + context.computeOnClient(minecraft -> FarWorld.status() + " " + FarWorld.details()));
            // Its world, read directly: the top of the wall, the ground behind it, the wall ahead.
            // Slower under a shader pack: its world is read again until the wall is in it, two minutes at most.
            int wallTop = Integer.MIN_VALUE, fieldTop = Integer.MIN_VALUE;
            double ahead = Double.NaN;
            for (int attempt = 0; attempt < 12; attempt++) {
                if (attempt > 0) context.waitTicks(200);
                wallTop = await(context.computeOnClient(minecraft -> FarWorld.surface(0, 61)))
                        .map(FarWorld.Surface::y).orElse(Integer.MIN_VALUE);
                fieldTop = await(context.computeOnClient(minecraft -> FarWorld.surface(0, 100)))
                        .map(FarWorld.Surface::y).orElse(Integer.MIN_VALUE);
                ahead = await(context.computeOnClient(minecraft ->
                        FarWorld.probe(minecraft.player.getEyePosition(), new Vec3(0, 0, 1), 1024)));
                if (wallTop - fieldTop == 25 && Math.abs(ahead - 260) < 3) break;
            }
            Scene.log("farfield ground: wall top " + wallTop + ", field " + fieldTop + ", wall ahead at " + ahead
                    + "; " + context.computeOnClient(minecraft -> FarWorld.details()));
            if (wallTop - fieldTop != 25) throw new AssertionError("Farfield's wall " + wallTop + " over ground " + fieldTop + ", not 25 blocks");
            if (!(Math.abs(ahead - 260) < 3)) throw new AssertionError("Farfield's wall seen " + ahead + " blocks ahead, not 260");

            String depth = context.computeOnClient(minecraft -> FarDepth.state());
            Scene.log("farfield depth: " + depth);
            int shown = context.computeOnClient(minecraft -> FarPlayerTracker.get().mobs().shown().size());
            Scene.log("farfield remembered shown=" + shown);
            if (shown < COUNT) throw new AssertionError("Only " + shown + " of " + COUNT + " cows remembered");
            Scene.screenshot(context, this, "far");
            Scene.configure(context, config -> config.debugDepthView = 1);
            Scene.screenshot(context, this, "far-depth");
            Scene.configure(context, config -> config.debugDepthView = 0);
            if (depth.contains("has drawn no terrain yet")) {
                Scene.log("farfield depth not checked: Farfield shares no depth here (" + link(context) + ")");
                return;
            }

            context.waitTicks(40);
            int merged = context.computeOnClient(minecraft -> OcclusionQueries.culled());
            Scene.log("farfield merged: " + merged + " hidden");
            Scene.configure(context, config -> config.depthOcclusion = false);
            context.waitTicks(40);
            int alone = context.computeOnClient(minecraft -> OcclusionQueries.culled());
            Scene.log("farfield Farfield's depth alone: " + alone + " hidden");
            Scene.configure(context, config -> config.hideOccludedMobs = false);
            context.waitTicks(20);
            Scene.screenshot(context, this, "alone-drawn");
            Scene.configure(context, config -> config.depthOcclusion = true);
            context.waitTicks(20);
            Scene.screenshot(context, this, "merged-drawn");
            if (merged != COUNT) throw new AssertionError("Behind Farfield's wall " + merged + " cows hidden, not " + COUNT);
            if (alone != 0) throw new AssertionError("Without the merge " + alone + " cows hidden: Farfield's depth is in the game's");
        } finally {
            Scene.configure(context, config -> {
                config.depthOcclusion = true;
                config.debugDepthView = 0;
            });
            context.runOnClient(minecraft -> {
                minecraft.options.entityDistanceScaling().set(1.0);
                minecraft.options.renderDistance().set(12);
            });
        }
    }
}
