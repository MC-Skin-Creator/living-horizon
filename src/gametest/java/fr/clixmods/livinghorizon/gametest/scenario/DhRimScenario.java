package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.compat.terrain.depth.FarDepth;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.platform.Platform;
import fr.clixmods.livinghorizon.render.impostor.PolygonStats;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CloudStatus;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;

/**
 * No rim round the figures the mod draws within the render distance, with Distant Horizons: cows 45
 * blocks away, nearer than where its fade starts, so that <i>DH Fade</i> on or off must give the same
 * picture to the pixel. Before the fix their pixels were emptied for the fade, which reads the depth
 * with a linear filter: on part of the outline a trace of the neighbour's depth made them ground at
 * the end of the world, painted over with its own picture. As models, then as pictures. Needs
 * `--with distanthorizons`; without it, it says so and stops.
 */
public final class DhRimScenario implements Scenario {
    /**
     * A pixel whose red, green or blue differs by more than this differs: the rim's did by 50 at least,
     * the line of the horizon by 14 at most, as Distant Horizons goes on building its terrain.
     */
    private static final int MOVED = 32;
    /** Blocks away: past half the game's entity distance, before Distant Horizons' fade. */
    private static final int AWAY = 45;
    private static final int COWS = 7;

    @Override
    public String name() {
        return "dhrim";
    }

    @Override
    public void run(ClientGameTestContext context) {
        if (!Platform.isModLoaded("distanthorizons")) {
            Scene.log("dhrim skipped: Distant Horizons is not installed (run.sh dhrim --with distanthorizons)");
            return;
        }
        context.runOnClient(minecraft -> {
            minecraft.options.entityDistanceScaling().set(0.5);
            minecraft.options.renderDistance().set(8);
            minecraft.options.cloudStatus().set(CloudStatus.OFF);
            minecraft.options.bobView().set(false);
            Scene.hideGui(minecraft, true);
        });
        Scene.configure(context, config -> {
            config.impostors = Simplification.OFF;
            config.impostorDistance = 32;
            config.impostorPixels = 0;
            config.onlyOverTerrain = false;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            for (int i = 0; i < COWS; i++) {
                Scene.summon(world, "cow", (i - COWS / 2) * 3.3, AWAY + i % 3 * 0.7, i * 45);
            }
            context.waitTicks(60);
            Scene.command(world, "tick freeze");
            context.runOnClient(minecraft -> minecraft.options.fov().set(30));
            context.waitTicks(200);
            Scene.log("dhrim path: " + context.computeOnClient(minecraft -> FarDepth.gpuPath() ? "GPU device" : "OpenGL"));
            Scene.verdict(this, () -> {
                int models = rim(context, "models", false);
                Scene.configure(context, config -> config.impostors = Simplification.OCTAHEDRAL);
                context.waitTicks(100);
                int pictures = rim(context, "pictures", true);
                if (models + pictures > 0) {
                    throw new AssertionError("Distant Horizons' fade paints over the edge of the mobs: " + models
                            + " pixels of the models, " + pictures + " of the pictures");
                }
            });
        } finally {
            context.runOnClient(minecraft -> {
                minecraft.options.entityDistanceScaling().set(1.0);
                minecraft.options.renderDistance().set(12);
                minecraft.options.fov().set(70);
                minecraft.options.cloudStatus().set(CloudStatus.FANCY);
                minecraft.options.bobView().set(true);
                Scene.hideGui(minecraft, false);
            });
        }
    }

    /** The pixels <i>DH Fade</i> changes round the cows, which its fade does not reach. */
    private int rim(ClientGameTestContext context, String label, boolean pictures) {
        int drawn = context.computeOnClient(minecraft -> pictures ? PolygonStats.impostors() : PolygonStats.models());
        String depth = context.computeOnClient(minecraft -> FarDepth.state());
        if (drawn < COWS || !depth.startsWith("on")) {
            throw new AssertionError("dhrim shows nothing: " + drawn + " " + label + " drawn by the mod, far depth " + depth);
        }
        BufferedImage on = picture(context, label), off;
        Scene.configure(context, config -> config.optDhFade = false);
        off = picture(context, label + "-nofade");
        Scene.configure(context, config -> config.optDhFade = true);
        BufferedImage again = picture(context, label + "-again");
        int rim = 0;
        // From a little under the horizon, which Distant Horizons goes on building, to the cows' feet.
        for (int y = on.getHeight() / 2 + 4; y < on.getHeight() * 3 / 5; y++) {
            for (int x = 0; x < on.getWidth(); x++) {
                int p = on.getRGB(x, y);
                if (differ(p, off.getRGB(x, y)) && !differ(p, again.getRGB(x, y))) rim++;
            }
        }
        Scene.log("dhrim " + label + ": " + drawn + " drawn, " + rim + " pixels changed by DH Fade");
        return rim;
    }

    private BufferedImage picture(ClientGameTestContext context, String label) {
        context.waitTicks(10);
        Path path = Scene.screenshotFrame(context, this, label);
        try {
            return ImageIO.read(path.toFile());
        } catch (IOException e) {
            throw new AssertionError("could not read " + path, e);
        }
    }

    private static boolean differ(int p, int q) {
        for (int shift = 0; shift <= 16; shift += 8) {
            if (Math.abs((p >> shift & 255) - (q >> shift & 255)) > MOVED) return true;
        }
        return false;
    }
}
