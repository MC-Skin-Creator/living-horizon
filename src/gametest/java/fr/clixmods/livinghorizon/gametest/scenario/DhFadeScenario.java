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
import org.jspecify.annotations.Nullable;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * Distant Horizons' own fade, from the game's terrain into its own, left as it is by <i>DH Fade</i>:
 * from 30 blocks up, over a lake three blocks deep, at a render distance of two chunks. The lake and
 * the grass must look the same with the mod as without it, and the fade must not paint over the
 * distant cows and slimes. Before the fix the game's water, standing in front of Distant Horizons'
 * lake bed, was kept out of the fade with the mobs and ended in a hard edge. Needs
 * `--with distanthorizons`; without it, it says so and stops.
 */
public final class DhFadeScenario implements Scenario {
    private static final int GROUND = -60, UP = 30;
    /** A pixel whose red, green and blue differ by more than this in all, between two means, differs; a mob's by far more. */
    private static final double MOVED = 12, MOB = 40;
    private static final int PICTURES = 4;
    /**
     * The share of the ground that may differ from the picture with the fade left alone. On 26.4 with
     * Vulkan and Distant Horizons 3.4.1: 0.2 before the fix, next to nothing with <i>DH Fade</i> off.
     */
    private static final double SAME = 0.005;
    /** The share of their half of the upper right quarter the cows and the slimes cover at least: painted over, none. */
    private static final double COWS = 0.005, SLIMES = 0.002;

    @Override
    public String name() {
        return "dhfade";
    }

    @Override
    public void run(ClientGameTestContext context) {
        if (!Platform.isModLoaded("distanthorizons")) {
            Scene.log("dhfade skipped: Distant Horizons is not installed (run.sh dhfade --with distanthorizons)");
            return;
        }
        context.runOnClient(minecraft -> {
            minecraft.options.cloudStatus().set(CloudStatus.OFF);
            minecraft.options.bobView().set(false);
            Scene.hideGui(minecraft, true);
        });
        Scene.configure(context, config -> {
            config.impostors = Simplification.OFF;
            config.hideOccludedMobs = false;
            config.onlyOverTerrain = false;
            Scene.still(config, "cow", "slime");
            // Not among the mobs remembered by default.
            if (!config.mobTypes.contains("minecraft:slime")) config.mobTypes.add("minecraft:slime");
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            // The lake filled while its chunks are loaded, then fewer of them drawn by the game.
            context.runOnClient(minecraft -> minecraft.options.renderDistance().set(12));
            context.waitTicks(200);
            for (int z = 4; z < 132; z += 32) {
                Scene.command(world, "fill 1 " + (GROUND - 3) + " " + z + " 120 " + (GROUND - 1) + " " + (z + 31) + " water");
            }
            for (int i = 0; i < 12; i++) {
                Scene.command(world, "summon cow " + (-8 - i % 4 * 5) + " " + GROUND + " " + (56 + i / 4 * 10) + " {NoAI:1b}");
            }
            // Slimes' outer layer is drawn with the translucent things, after the cows. A peaceful world
            // takes them away at once.
            Scene.command(world, "difficulty easy");
            for (int i = 0; i < 4; i++) {
                Scene.command(world, "summon slime " + (-45 - i % 2 * 6) + " " + GROUND + " " + (56 + i / 2 * 12)
                        + " {NoAI:1b,Size:3,PersistenceRequired:1b}");
            }
            Scene.command(world, "fill 0 " + GROUND + " 0 0 " + (GROUND + UP - 1) + " 0 glass");
            Scene.command(world, "tp @a 0.5 " + (GROUND + UP) + " 0.5 0 35");
            Scene.configure(context, config -> Scene.farDepth(config, false));
            waitForLake(context, world);

            Scene.log("dhfade path: " + context.computeOnClient(minecraft -> FarDepth.gpuPath() ? "GPU device" : "OpenGL"));
            Share fade = against(context, "fade", config -> { });
            Share off = against(context, "nofade", config -> config.optDhFade = false);
            Share alone = against(context, "nomerge", config -> config.depthOcclusion = false);
            for (Share share : new Share[]{fade, alone}) {
                if (share.ground > SAME) {
                    throw new AssertionError(String.format("DH Fade changes how Distant Horizons fades the ground: %.4f of it differs from the picture with the fade left alone (%.4f with DH Fade off)",
                            share.ground, off.ground));
                }
                if (share.cows < COWS || share.slimes < SLIMES) {
                    throw new AssertionError(String.format("Distant Horizons' fade paints over the distant mobs: cows over %.4f of their place, slimes over %.4f",
                            share.cows, share.slimes));
                }
            }
        } finally {
            context.runOnClient(minecraft -> {
                minecraft.options.renderDistance().set(12);
                minecraft.options.bobView().set(true);
                minecraft.options.cloudStatus().set(CloudStatus.FANCY);
                Scene.hideGui(minecraft, false);
            });
        }
    }

    /**
     * Distant Horizons reads a chunk as the server saves it, which comes when it will, and never for one
     * unloaded just before: the lake's are saved now, until its water shows past the game's chunks.
     */
    private void waitForLake(ClientGameTestContext context, TestSingleplayerContext world) {
        for (int i = 0; i < 8; i++) {
            context.runOnClient(minecraft -> minecraft.options.renderDistance().set(12));
            context.waitTicks(100);
            // Changed, or it is not saved.
            for (int z = 4; z < 132; z += 32) {
                Scene.command(world, "fill 1 " + (GROUND - 4) + " " + z + " 120 " + (GROUND - 4) + " " + (z + 31) + (i % 2 == 0 ? " clay" : " dirt"));
            }
            world.getServer().runOnServer(server -> server.saveEverything(true, true, true));
            context.waitTicks(100);
            context.runOnClient(minecraft -> minecraft.options.renderDistance().set(2));
            context.waitTicks(200);
            double[][] picture = add(null, Scene.screenshotFrame(context, this, "lake"));
            if (water(picture, 0.25, 0.4) && water(picture, 0.25, 0.2) && water(picture, 0.4, 0.4) && water(picture, 0.4, 0.1)
                    && water(picture, 0.6, 0.4) && water(picture, 0.6, 0.1)) {
                // The rest of the lake, and the edges between its detail levels.
                context.waitTicks(200);
                return;
            }
        }
        throw new AssertionError("Distant Horizons did not draw the lake");
    }

    /** More blue than green there, in shares of the picture's height and width. */
    private static boolean water(double[][] picture, double down, double across) {
        double[] row = picture[(int) (picture.length * down)];
        int x = 3 * (int) (row.length / 3 * across);
        return row[x + 2] > row[x + 1];
    }

    /**
     * What differs from the picture with the fade left alone: the share of the lake and the grass, of
     * where the cows stand, and the slimes.
     */
    private record Share(double ground, double cows, double slimes) {
    }

    /**
     * The same view under these settings and with the depth and the fade left alone, each the mean of a
     * few pictures: the water moves, and the fade shows its movement less than the game's own water does.
     */
    private Share against(ClientGameTestContext context, String label, Consumer<FarConfig> change) {
        double[][] on = null, off = null;
        for (int i = 0; i < PICTURES; i++) {
            Scene.configure(context, config -> {
                Scene.farDepth(config, true);
                change.accept(config);
            });
            on = add(on, Scene.screenshotFrame(context, this, label + "-" + i));
            Scene.configure(context, config -> Scene.farDepth(config, false));
            off = add(off, Scene.screenshotFrame(context, this, label + "-off-" + i));
        }
        int ground = 0, grounds = 0, cows = 0, slimes = 0, stands = 0;
        // Not the horizon, where Distant Horizons goes on building its terrain between two pictures.
        for (int y = on.length / 6; y < on.length; y++) {
            for (int x = 0; x < on[y].length / 3; x++) {
                double d = 0;
                for (int c = 3 * x; c < 3 * x + 3; c++) d += Math.abs(on[y][c] - off[y][c]) / PICTURES;
                // The mobs stand in the upper right quarter, on grass: the cows, then the slimes.
                if (x >= on[y].length / 6 && y < on.length / 2) {
                    stands++;
                    if (d > MOB) {
                        if (x < on[y].length / 4) cows++;
                        else slimes++;
                    }
                } else {
                    grounds++;
                    if (d > MOVED) ground++;
                }
            }
        }
        Share share = new Share(ground / (double) grounds, 2.0 * cows / stands, 2.0 * slimes / stands);
        Scene.log(String.format("dhfade %s: %.4f of the ground differs from the fade left alone, the cows over %.4f of theirs, the slimes %.4f", label, share.ground, share.cows, share.slimes));
        return share;
    }

    /** A picture's reds, greens and blues added to these, row by row. */
    private static double[][] add(double @Nullable [][] sum, Path picture) {
        try {
            BufferedImage image = ImageIO.read(picture.toFile());
            if (sum == null) sum = new double[image.getHeight()][3 * image.getWidth()];
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int p = image.getRGB(x, y);
                    sum[y][3 * x] += p >> 16 & 255;
                    sum[y][3 * x + 1] += p >> 8 & 255;
                    sum[y][3 * x + 2] += p & 255;
                }
            }
            return sum;
        } catch (IOException e) {
            throw new AssertionError("could not read " + picture, e);
        }
    }
}
