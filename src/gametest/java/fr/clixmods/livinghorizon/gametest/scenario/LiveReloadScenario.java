package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.LiveTiles;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.util.Locale;

/**
 * Octahedral pictures under a shader pack through reloads of the resources, as F3+T does
 * ({@code run.sh livereload --shaders <pack>}). A reload throws every picture away the frame after it
 * ends; before 1.21.6 that comes between the live tiles ({@link LiveTiles}) and the world, and a page's
 * name the tiles' render types left in the game's shader textures was bound by Iris for the sky: the
 * game crashed in the driver. Reloads twice with the tiles drawn, then checks they are drawn again.
 * Screenshots {@code livereload-<step>}.
 */
public final class LiveReloadScenario implements Scenario {
    @Override
    public String name() {
        return "livereload";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> {
            minecraft.options.fov().set(70);
            minecraft.options.entityDistanceScaling().set(5.0);
            Scene.hideGui(minecraft, true);
        });
        Scene.configure(context, config -> {
            config.picturesIn(Simplification.OCTAHEDRAL);
            config.debugAllPictured = true;
            config.impostorDistance = 0;
            config.impostorPixels = 0;
            config.hideOccludedMobs = false;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            double ground = context.computeOnClient(minecraft -> minecraft.player.getY());
            Scene.command(world, String.format(Locale.ROOT, "summon villager 0.5 %.2f 16.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b,"
                    + "Rotation:[180f,0f],VillagerData:{profession:\"minecraft:farmer\",level:2,type:\"minecraft:plains\"}}", ground));
            Scene.command(world, String.format(Locale.ROOT, "tp @p 0.5 %.2f 0.5 0 2", ground));
            context.waitTicks(300);
            boolean live = context.computeOnClient(minecraft -> ImpostorAtlas.octahedralLive());
            log(context, "before");
            Scene.screenshot(context, this, "before");
            for (int reload = 1; reload <= 2; reload++) {
                context.runOnClient(minecraft -> minecraft.reloadResourcePacks());
                context.waitFor(minecraft -> minecraft.getOverlay() == null, 2400);
                long drawn = context.computeOnClient(minecraft -> LiveTiles.drawnTotal());
                // The pictures baked again, and their tiles drawn from them.
                context.waitTicks(200);
                log(context, "reload " + reload);
                Scene.screenshot(context, this, "reload-" + reload);
                boolean again = context.computeOnClient(minecraft -> LiveTiles.drawnTotal() > drawn && !LiveTiles.failed());
                if (live && !again) throw new AssertionError("The live tiles were not drawn again after reload " + reload);
            }
            context.runOnClient(minecraft -> Scene.hideGui(minecraft, false));
        }
    }

    private static void log(ClientGameTestContext context, String step) {
        context.runOnClient(minecraft -> Scene.log(String.format(Locale.ROOT,
                "livereload %s: live %b, tiles drawn last frame %d, in use %d, drawn in all %d, failed %b", step,
                ImpostorAtlas.octahedralLive(), LiveTiles.drawnLastFrame(), LiveTiles.used(), LiveTiles.drawnTotal(),
                LiveTiles.failed())));
    }
}
