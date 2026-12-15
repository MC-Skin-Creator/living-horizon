package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.ImpostorRenderer;
import fr.clixmods.livinghorizon.render.impostor.LiveTiles;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * A villager's octahedral picture seen from 3 degrees to the next round a quarter turn, as models
 * and as pictures, to see where the picture changes from one frame to the next (under a shader
 * pack: run.sh octaswitch --shaders <pack>). Screenshots {@code octaswitch-<angle>-<mode>}.
 *
 * <p>Logs how much the villager changes from one step to the next ({@code octaswitch steps}): the
 * pixels of its outline that came or went, and how much the colour of those it kept changed. A
 * picture jumping from one frame to the next shows as a step far above the others (its largest over
 * the median); one that turns smoothly, as its model does, keeps them alike. Under a shader pack it
 * logs the live tiles drawn ({@link LiveTiles}) and saves the live texture, {@code octaswitch-live.png}.
 */
public final class OctaSwitchScenario implements Scenario {
    /** Where the villager is on screen, at 16 blocks, at every step: x, y, width, height. */
    private static final int[] BOX = {380, 180, 95, 105};

    @Override
    public String name() {
        return "octaswitch";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.getInput().resizeWindow(854, 480);
        context.waitTicks(20);
        context.runOnClient(minecraft -> {
            minecraft.options.fov().set(70);
            minecraft.options.entityDistanceScaling().set(5.0);
            Scene.hideGui(minecraft, true);
        });
        Scene.configure(context, c -> pictures(c, true));
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.command(world, "time set noon");
            Scene.command(world, "weather clear");
            double ground = context.computeOnClient(minecraft -> minecraft.player.getY());
            Scene.command(world, String.format(Locale.ROOT, "summon villager 0.5 %.2f 0.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b,"
                    + "Rotation:[0f,0f],VillagerData:{profession:\"minecraft:farmer\",level:2,type:\"minecraft:plains\"}}", ground));
            double middle = ground + 0.95;
            for (boolean pictured : new boolean[]{true, false}) {
                Scene.configure(context, c -> pictures(c, pictured));
                Scene.command(world, "time set noon");
                orbit(world, 16, 0, ground, middle);
                context.waitTicks(pictured ? 300 : 40);
                List<Path> shots = new ArrayList<>();
                for (int angle = 0; angle <= 90; angle += 3) {
                    orbit(world, 16, angle, ground, middle);
                    context.waitTicks(3);
                    shots.add(Scene.screenshot(context, this, String.format(Locale.ROOT, "%03d-%s", angle, pictured ? "pictures" : "models")));
                    if (pictured) {
                        int at = angle;
                        context.runOnClient(minecraft -> Scene.log(String.format(Locale.ROOT,
                                "octaswitch %d: live %b, tiles drawn last frame %d, in use %d, drawn in all %d%s", at,
                                ImpostorAtlas.octahedralLive(), LiveTiles.drawnLastFrame(), LiveTiles.used(),
                                LiveTiles.drawnTotal(), LiveTiles.failed() ? ", failed" : "")));
                    }
                }
                steps(shots, pictured ? "pictures" : "models");
                if (pictured) {
                    saveLive(context);
                    outline(context);
                }
            }
            context.runOnClient(minecraft -> Scene.hideGui(minecraft, false));
        }
    }

    /**
     * How much the villager changed from each screenshot to the next, logged with the median, the
     * largest and their ratio: pixels of its outline that came or went, plus the change in colour of
     * those it kept, in whole pixels (a pixel gone from black to white counts one).
     */
    private static void steps(List<Path> shots, String mode) {
        double[] changes = new double[shots.size() - 1];
        StringBuilder each = new StringBuilder();
        try {
            BufferedImage before = ImageIO.read(shots.get(0).toFile());
            for (int i = 1; i < shots.size(); i++) {
                BufferedImage after = ImageIO.read(shots.get(i).toFile());
                int outline = 0;
                double colour = 0;
                for (int y = BOX[1]; y < BOX[1] + BOX[3]; y++) {
                    for (int x = BOX[0]; x < BOX[0] + BOX[2]; x++) {
                        int a = before.getRGB(x, y), b = after.getRGB(x, y);
                        boolean inA = figure(a), inB = figure(b);
                        if (inA != inB) outline++;
                        else if (inA) colour += (Math.abs((a >> 16 & 255) - (b >> 16 & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255))
                                + Math.abs((a & 255) - (b & 255))) / (3.0 * 255.0);
                    }
                }
                changes[i - 1] = outline + colour;
                each.append(String.format(Locale.ROOT, " %d:%d+%.0f", (i) * 3, outline, colour));
                before = after;
            }
        } catch (IOException e) {
            throw new AssertionError("Could not read the screenshots back", e);
        }
        double[] sorted = changes.clone();
        Arrays.sort(sorted);
        double median = sorted[sorted.length / 2], largest = sorted[sorted.length - 1];
        Scene.log(String.format(Locale.ROOT, "octaswitch steps %s: median %.1f, largest %.1f, ratio %.2f;%s", mode, median, largest,
                largest / Math.max(median, 1e-3), each));
    }

    /** A pixel of the villager: redder than the grass and the sky. */
    private static boolean figure(int rgb) {
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        return r > g + 6 && r > b;
    }

    /**
     * The picture's glow outline where the game lets one in ({@link ImpostorRenderer#OUTLINES}): under a
     * shader pack, through the cutout of the live tile it is drawn from. Logs its pixels round the villager,
     * and fails there when it has none. Without a pack the mod's shader draws it, and gives it no outline.
     */
    private void outline(ClientGameTestContext context) {
        Scene.configure(context, c -> c.outlineImpostors = true);
        context.waitTicks(10);
        Path shot = Scene.screenshot(context, this, "outline");
        Scene.configure(context, c -> c.outlineImpostors = false);
        int pixels = 0;
        try {
            BufferedImage image = ImageIO.read(shot.toFile());
            int margin = 10;
            for (int y = Math.max(0, BOX[1] - margin); y < Math.min(image.getHeight(), BOX[1] + BOX[3] + margin); y++) {
                for (int x = Math.max(0, BOX[0] - margin); x < Math.min(image.getWidth(), BOX[0] + BOX[2] + margin); x++) {
                    int rgb = image.getRGB(x, y), r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
                    // The outline's magenta: red and blue high, green well under both.
                    if (r > 180 && b > 180 && g < Math.min(r, b) - 70) pixels++;
                }
            }
        } catch (IOException e) {
            throw new AssertionError("Could not read the outline screenshot back", e);
        }
        boolean live = context.computeOnClient(minecraft -> ImpostorAtlas.octahedralLive());
        Scene.log(String.format(Locale.ROOT, "octaswitch outline: %d pixels round the picture (outlines %b, live %b)",
                pixels, ImpostorRenderer.OUTLINES, live));
        if (ImpostorRenderer.OUTLINES && live && pixels == 0) throw new AssertionError("The picture drawn from its live tile has no glow outline");
    }

    /** What the live texture holds now, saved upright next to the screenshots: nothing without a shader pack. */
    private static void saveLive(ClientGameTestContext context) {
        CompletableFuture<int[]> read = new CompletableFuture<>();
        context.runOnClient(minecraft -> LiveTiles.read(read::complete));
        context.waitTicks(5);
        try {
            int[] texels = read.get(10, TimeUnit.SECONDS);
            if (texels == null) {
                Scene.log("octaswitch: no live texture");
                return;
            }
            int size = LiveTiles.size();
            // Only the corner the tiles are taken in first.
            int shown = Math.min(size, 256);
            BufferedImage image = new BufferedImage(shown, shown, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < shown; y++) {
                for (int x = 0; x < shown; x++) {
                    // Read back RGBA, little-endian; the top of the figures at the bottom of the rows.
                    int texel = texels[(size - 1 - y) * size + x];
                    int r = texel & 255, g = texel >> 8 & 255, b = texel >> 16 & 255, a = texel >>> 24;
                    image.setRGB(x, y, a << 24 | r << 16 | g << 8 | b);
                }
            }
            Path path = FabricLoader.getInstance().getGameDir().resolve("screenshots").resolve("octaswitch-live.png");
            Files.createDirectories(path.getParent());
            ImageIO.write(image, "png", path.toFile());
            Scene.log("screenshot " + path);
        } catch (Exception e) {
            throw new AssertionError("Could not save the live texture", e);
        }
    }

    private static void orbit(TestSingleplayerContext world, int distance, int angle, double ground, double middle) {
        double a = Math.toRadians(angle);
        double x = 0.5 - distance * Math.sin(a), z = 0.5 + distance * Math.cos(a);
        float yaw = (float) Math.toDegrees(Math.atan2(-(0.5 - x), 0.5 - z));
        float pitch = (float) Math.toDegrees(Math.atan2(ground + 1.62 - middle, distance));
        Scene.command(world, String.format(Locale.ROOT, "tp @p %.3f %.2f %.3f %.2f %.2f", x, ground, z, yaw, pitch));
    }

    private static void pictures(FarConfig config, boolean pictured) {
        if (pictured) config.picturesIn(Simplification.OCTAHEDRAL);
        else config.impostors = Simplification.OFF;
        config.impostorOctaGrid = 8;
        config.debugAllPictured = pictured;
        config.impostorDistance = 0;
        config.impostorPixels = 0;
        config.hideOccludedMobs = false;
    }
}
