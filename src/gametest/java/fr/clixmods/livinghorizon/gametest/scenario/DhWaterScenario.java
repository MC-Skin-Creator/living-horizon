package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Simplification;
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
import java.util.function.Consumer;

/**
 * Water across the edge of the game's terrain and Distant Horizons' (issue #469): a still camera
 * looks over a lake that runs past the render distance, with distant mobs in view so that the
 * mod's depth work runs. The water must look the same with the mod as without it: before the fix
 * it flickered across Distant Horizons' fade, where the game's water fought with its depth. Needs
 * `--with distanthorizons`; without it, it says so and stops.
 */
public final class DhWaterScenario implements Scenario {
    private static final int GROUND = -60;
    /** A pixel whose red, green and blue differ by more than this in all, between two pictures, differs. */
    private static final int MOVED = 30;
    private static final int PAIRS = 6;
    private static final int PAN_STEPS = 20;
    /**
     * The share of the lake that may differ. Measured with Distant Horizons 3.3.4 on 26.3: 0.21 %
     * before the fix, in every pair, none after it, 0.04 % with Hide Behind Far Terrain off. On
     * 26.4 with Vulkan (lavapipe) and Distant Horizons 3.4.1, with the merge off the lake differs
     * by 0.07 % to 0.16 % from one run to the next (its animated water, the clouds, the horizon).
     */
    private static final double SAME = 0.003;

    @Override
    public String name() {
        return "dhwater";
    }

    @Override
    public void run(ClientGameTestContext context) {
        if (!Platform.isModLoaded("distanthorizons")) {
            Scene.log("dhwater skipped: Distant Horizons is not installed (run.sh dhwater --with distanthorizons)");
            return;
        }
        context.runOnClient(minecraft -> {
            minecraft.options.cloudStatus().set(CloudStatus.OFF);
            minecraft.options.bobView().set(false);
        });
        Scene.configure(context, config -> {
            config.impostors = Simplification.OFF;
            config.hideOccludedMobs = false;
            config.onlyOverTerrain = false;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            // The chunks of the whole lake loaded on the server, then the lake, then fewer chunks
            // drawn by the game: Distant Horizons draws the far part of it.
            context.runOnClient(minecraft -> minecraft.options.renderDistance().set(12));
            context.waitTicks(200);
            // Within the chunks loaded at 12 chunks: a fill reaching past them does nothing.
            for (int x = -64; x < 64; x += 64) {
                Scene.command(world, "fill " + x + " " + (GROUND - 1) + " 24 " + (x + 63) + " " + (GROUND - 1) + " 183 water");
            }
            // Mobs on the grass past the render distance, beside the lake.
            for (int i = 0; i < 4; i++) {
                Scene.command(world, "summon cow " + (72 + i * 3) + " " + GROUND + " " + (120 + i * 8) + " {NoAI:1b}");
            }
            // On a pillar 15 blocks up, looking a little down over the lake.
            Scene.command(world, "fill 0 " + GROUND + " 0 0 " + (GROUND + 14) + " 0 glass");
            Scene.command(world, "tp @a 0.5 " + (GROUND + 15) + " 0.5 0 8");
            context.waitTicks(200);
            context.runOnClient(minecraft -> minecraft.options.renderDistance().set(5));
            // Distant Horizons builds the lake into its own terrain slowly here: it should be done
            // changing before frames are compared.
            context.waitTicks(1200);

            Scene.log("dhwater path: " + context.computeOnClient(minecraft -> FarDepth.gpuPath() ? "GPU device" : "OpenGL"));
            double with = against(context, "mod", config -> { });
            double noFade = against(context, "nofade", config -> config.optDhFade = false);
            double noMerge = against(context, "nomerge", config -> config.depthOcclusion = false);
            Scene.log(String.format("dhwater against the mod off: %.4f of the lake differs with the mod, %.4f with DH Fade off, %.4f with Hide Behind Far Terrain off",
                    with, noFade, noMerge));
            pan(context);
            // On the game's GPU device the world's pass is split round the entities, and the
            // merged depth given back after them, as the OpenGL path does: nothing is left in the
            // game's depth for its water or Distant Horizons' terrain (3.4.1) to read.
            long split = context.computeOnClient(minecraft -> {
                //? if >=26.3 {
                /*return fr.clixmods.livinghorizon.compat.terrain.depth.FarDepthGpu.splitFrames();
                *///?} else
                return 0L;
            });
            boolean gpu = context.computeOnClient(minecraft -> FarDepth.gpuPath());
            Scene.log("dhwater merges in a split pass: " + split);
            if (gpu && split == 0) {
                throw new AssertionError("The far terrain's depth was merged on the GPU device without splitting the world's pass");
            }
            if (with > SAME) {
                throw new AssertionError(String.format("The water looks different with the mod: %.4f of the lake differs from the picture without it", with));
            }
        } finally {
            context.runOnClient(minecraft -> {
                FarConfig config = FarConfig.get();
                config.enabled = true;
                config.optDhFade = true;
                config.depthOcclusion = true;
                minecraft.options.renderDistance().set(12);
                minecraft.options.bobView().set(true);
                minecraft.options.cloudStatus().set(CloudStatus.FANCY);
            });
        }
    }

    /**
     * The same view under these settings and with the mod off, frame after frame; the least
     * share of the lake that differed over the pairs. Distant Horizons rebuilds its terrain at its
     * own pace, which spoils a pair now and then; what the mod changes shows in every pair.
     */
    private double against(ClientGameTestContext context, String label, Consumer<FarConfig> change) {
        double least = 1;
        for (int i = 0; i < PAIRS; i++) {
            Scene.configure(context, config -> {
                config.enabled = true;
                config.optDhFade = true;
                config.depthOcclusion = true;
                change.accept(config);
            });
            Path on = Scene.screenshotFrame(context, this, label + "-" + i);
            Scene.configure(context, config -> config.enabled = false);
            Path off = Scene.screenshotFrame(context, this, label + "-off-" + i);
            least = Math.min(least, changed(on, off));
        }
        Scene.log(String.format("dhwater %s: at least %.4f of the lake differs from the mod off", label, least));
        return least;
    }

    /**
     * The camera turned slowly across the lake, each step shot with the mod and without it, for
     * the eye: the flicker shows as the view moves (`pan-mod-N`, `pan-off-N`).
     */
    private void pan(ClientGameTestContext context) {
        for (int i = 0; i < PAN_STEPS; i++) {
            float yaw = -12f + i * 1.2f;
            context.runOnClient(minecraft -> {
                minecraft.player.setYRot(yaw);
                minecraft.player.yRotO = yaw;
                minecraft.player.setYHeadRot(yaw);
                minecraft.player.setXRot(8f);
                minecraft.player.xRotO = 8f;
            });
            Scene.configure(context, config -> config.enabled = true);
            Scene.screenshotFrame(context, this, "pan-mod-" + i);
            Scene.configure(context, config -> config.enabled = false);
            Scene.screenshotFrame(context, this, "pan-off-" + i);
        }
        Scene.configure(context, config -> config.enabled = true);
    }

    /** The share of the screen's lower half (the lake, from the camera to the horizon) that differs between two pictures. */
    private static double changed(Path first, Path second) {
        try {
            BufferedImage a = ImageIO.read(first.toFile()), b = ImageIO.read(second.toFile());
            int moved = 0, all = 0;
            for (int y = a.getHeight() / 2; y < a.getHeight(); y++) {
                for (int x = 0; x < a.getWidth(); x++) {
                    int p = a.getRGB(x, y), q = b.getRGB(x, y);
                    int d = Math.abs((p >> 16 & 255) - (q >> 16 & 255)) + Math.abs((p >> 8 & 255) - (q >> 8 & 255)) + Math.abs((p & 255) - (q & 255));
                    if (d > MOVED) moved++;
                    all++;
                }
            }
            return moved / (double) all;
        } catch (IOException e) {
            throw new AssertionError("could not read " + first + " or " + second, e);
        }
    }
}
