package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.compat.terrain.depth.FarDepth;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.platform.Platform;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CloudStatus;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;

/**
 * High over the ground with Sodium and Distant Horizons (`--sodium --with distanthorizons`):
 * Sodium draws the sections within its render distance up or down only, so 120 blocks above the
 * ground at 4 chunks it draws none of it, while its chunks stay loaded, and Distant Horizons
 * draws it alone. Its depth must be merged there: left out as the game's chunks, the ground read
 * as sky in the depth view and distant mobs showed through it. Looking straight down, the depth
 * view shows ground, not sky. Without Sodium or Distant Horizons, it says so and stops.
 */
public final class DhHeightScenario implements Scenario {
    private static final int GROUND = -60;
    /** Blocks above the ground: around Sodium's 64 at 4 chunks, then well past it. */
    private static final int[] HEIGHTS = {120, 56, 62, 66, 70, 76, 84};
    /** The share of the depth view that may read as sky: a line of a few pixels already shows. */
    private static final double SKY_AT_MOST = 0.001;

    @Override
    public String name() {
        return "dhheight";
    }

    @Override
    public void run(ClientGameTestContext context) {
        if (!Platform.isModLoaded("distanthorizons") || !Platform.isModLoaded("sodium")) {
            Scene.log("dhheight skipped: needs Sodium and Distant Horizons (run.sh dhheight --sodium --with distanthorizons)");
            return;
        }
        context.runOnClient(minecraft -> {
            minecraft.options.cloudStatus().set(CloudStatus.OFF);
            minecraft.options.bobView().set(false);
        });
        Scene.configure(context, config -> {
            config.onlyOverTerrain = false;
            // The merge every frame, with no distant figure needed.
            config.optLazyDepth = false;
            config.debugDepthView = 2;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            context.runOnClient(minecraft -> minecraft.options.renderDistance().set(4));
            context.waitTicks(200);
            if (!context.computeOnClient(minecraft -> FarDepth.gpuPath())) {
                Scene.log("dhheight skipped: Distant Horizons' depth goes through OpenGL here, not the game's GPU device");
                return;
            }
            // Around the height where Sodium stops drawing the ground below (64 blocks at 4 chunks),
            // where a wrong guess left a line of pixels with no depth, then well past it.
            for (int high : HEIGHTS) {
                // A glass block to stand on, looking straight down.
                Scene.command(world, "setblock 0 " + (GROUND + high - 1) + " 0 glass");
                Scene.command(world, "tp @a 0.5 " + (GROUND + high) + " 0.5 0 90");
                context.waitTicks(high == HEIGHTS[0] ? 600 : 100);
                Path shot = Scene.screenshotFrame(context, this, "high-" + high);
                int[] view = view(shot);
                double sky = view[0] / (double) view[2];
                Scene.log(String.format("dhheight %d blocks up: %.4f of the depth view is sky, %d ground pixels; far depth: %s",
                        high, sky, view[1], context.computeOnClient(minecraft -> FarDepth.state())));
                if (sky > SKY_AT_MOST) {
                    throw new AssertionError(String.format("dhheight: %.4f of the depth view reads as sky %d blocks over the ground",
                            sky, high));
                }
            }
        } finally {
            Scene.configure(context, config -> {
                config.optLazyDepth = true;
                config.debugDepthView = 0;
            });
            context.runOnClient(minecraft -> {
                minecraft.options.renderDistance().set(12);
                minecraft.options.bobView().set(true);
                minecraft.options.cloudStatus().set(CloudStatus.FANCY);
            });
        }
    }

    /** The depth view's corner, as {@code depthview} reads it: {@code {sky, ground, all}}. */
    private static int[] view(Path shot) {
        BufferedImage image;
        try {
            image = ImageIO.read(shot.toFile());
        } catch (IOException e) {
            throw new AssertionError("cannot read " + shot, e);
        }
        int w = image.getWidth() * 2 / 5, h = image.getHeight() * 2 / 5;
        int x0 = image.getWidth() - w - 8, y0 = image.getHeight() - h - 8;
        int sky = 0, ground = 0;
        for (int y = y0; y < y0 + h; y++) {
            for (int x = x0; x < x0 + w; x++) {
                int rgb = image.getRGB(x, y), r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
                if (Math.abs(r - 20) < 6 && Math.abs(g - 31) < 6 && Math.abs(b - 82) < 6) sky++;
                else if (Math.abs(r - g) < 4 && Math.abs(g - b) < 4) ground++;
            }
        }
        return new int[]{sky, ground, w * h};
    }
}
