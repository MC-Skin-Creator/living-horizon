package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.compat.terrain.depth.FarDepth;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.platform.Platform;
import fr.clixmods.livinghorizon.render.DepthFar;
import fr.clixmods.livinghorizon.render.Occlusion;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;

/**
 * Distant Horizons' depth on the game's GPU device (26.3, `--with distanthorizons`): merged and
 * kept out of its fade only in the rectangle round the distant figures ({@code optDepthRegion}),
 * where the whole screen was worked on before. Remembered mobs past the render distance, over
 * Distant Horizons' terrain:
 *
 * <ul>
 *   <li>the rectangle is a small part of the screen;</li>
 *   <li>outside the rectangle, Distant Horizons' picture is the same as without this mod's depth
 *       work, but for a thin line of its horizon (one pixel in a thousand at most); over the whole
 *       screen its fade painted its terrain over near blocks along the horizon;</li>
 *   <li>the depth hides as many mobs either way;</li>
 *   <li>turning away until every mob is off the screen does not turn the far depth off: the
 *       rectangle was empty there, which the game refuses.</li>
 * </ul>
 *
 * <p>Without Distant Horizons, or on a version without the GPU path, it says so and stops.
 */
public final class DhRegionScenario implements Scenario {
    private static final String[] MOBS = {"cow", "sheep", "pig", "horse", "villager", "wolf"};
    /** Where the player watches from, 260 blocks north of the row: past the render distance of 12 chunks. */
    private static final int WATCH = -260;

    @Override
    public String name() {
        return "dhregion";
    }

    @Override
    public void run(ClientGameTestContext context) {
        if (!Platform.isModLoaded("distanthorizons")) {
            Scene.log("dhregion skipped: Distant Horizons is not installed (run.sh dhregion --with distanthorizons)");
            return;
        }
        context.runOnClient(minecraft -> {
            minecraft.options.entityDistanceScaling().set(0.5);
            minecraft.options.renderDistance().set(12);
            minecraft.options.cloudStatus().set(CloudStatus.OFF);
        });
        Scene.configure(context, config -> {
            config.onlyOverTerrain = false;
            Scene.still(config, MOBS);
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.row(world, MOBS, 2, 40, 5.0);
            context.waitTicks(100);
            Scene.command(world, "tp @a 0 ~ " + WATCH + " 0 0");
            context.waitTicks(40);
            // Ten blocks ahead, a wall hiding the east half of the row, as in DepthRegionScenario.
            Scene.command(world, "fill 0 -60 " + (WATCH + 10) + " 60 -50 " + (WATCH + 10) + " stone");
            context.runOnClient(minecraft -> minecraft.options.fov().set(30));
            context.waitTicks(400);
            if (!context.computeOnClient(minecraft -> FarDepth.gpuPath())) {
                Scene.log("dhregion skipped: Distant Horizons' depth goes through OpenGL here, not the game's GPU device");
                return;
            }
            if (!context.computeOnClient(minecraft -> DepthFar.openGl())) {
                Scene.log("dhregion skipped: Vulkan works on the whole screen (start it with LH_GRAPHICS=opengl)");
                return;
            }
            int shown = context.computeOnClient(minecraft -> FarPlayerTracker.get().mobs().shown().size());
            Scene.log("dhregion " + shown + " copies, far depth: " + context.computeOnClient(minecraft -> FarDepth.state()));

            context.waitTicks(20);
            int[] region = context.computeOnClient(minecraft -> {
                int[] r = FarDepth.gpuRegion();
                return r == null ? null : new int[]{r[0], r[1], r[2], r[3],
                        minecraft.getMainRenderTarget().width, minecraft.getMainRenderTarget().height};
            });
            int hiddenOn = context.computeOnClient(minecraft -> Occlusion.hiddenCount());
            Scene.log("dhregion rectangle " + Arrays.toString(region) + ", hidden " + hiddenOn + " of " + shown);
            if (region == null) throw new AssertionError("dhregion: the whole screen was worked on");
            if ((long) region[2] * region[3] * 4 > (long) region[4] * region[5]) {
                throw new AssertionError("dhregion: the rectangle " + Arrays.toString(region) + " is not a small part of the screen");
            }
            // Each shot against Distant Horizons alone taken between two of its own: its terrain
            // goes on loading, and a pixel that changed meanwhile says nothing.
            Path on = Scene.screenshot(context, this, "rectangle");
            Path withoutOn = without(context);
            context.waitTicks(20);
            Path onAgain = Scene.screenshot(context, this, "rectangle-again");
            // The rectangle follows the mobs, who walk between the shots: compare outside both.
            int[] later = context.computeOnClient(minecraft -> FarDepth.gpuRegion());
            if (later != null) region = union(region, later);

            Scene.configure(context, config -> config.optDepthRegion = false);
            context.waitTicks(20);
            if (context.computeOnClient(minecraft -> FarDepth.gpuRegion()) != null) {
                throw new AssertionError("dhregion: a rectangle with the setting off");
            }
            int hiddenOff = context.computeOnClient(minecraft -> Occlusion.hiddenCount());
            Path off = Scene.screenshot(context, this, "whole");
            Path withoutOff = without(context);
            context.waitTicks(20);
            Path offAgain = Scene.screenshot(context, this, "whole-again");

            int rectangle = changedOutside(on, onAgain, withoutOn, region), whole = changedOutside(off, offAgain, withoutOff, region);
            Scene.log("dhregion pixels changed outside the rectangle against Distant Horizons alone: " + rectangle
                    + " with the rectangle, " + whole + " over the whole screen; hidden " + hiddenOn + " in the rectangle, "
                    + hiddenOff + " over the whole screen");
            // A thin line of the horizon still differs from Distant Horizons alone (its fog's colour,
            // with the mod's depth work off); its fade painted over near blocks was hundreds more.
            if (rectangle * 1000 > region[4] * (region[5] / 2 + 16)) {
                throw new AssertionError("dhregion: Distant Horizons' picture changed outside the rectangle: " + rectangle + " pixels");
            }
            if (hiddenOn != hiddenOff) {
                throw new AssertionError("dhregion: " + hiddenOn + " mobs hidden in the rectangle, " + hiddenOff + " over the whole screen");
            }
            turnAway(context, world);
        } finally {
            Scene.configure(context, config -> {
                config.optDepthRegion = true;
                config.depthOcclusion = true;
                config.optDhFade = true;
            });
            context.runOnClient(minecraft -> {
                minecraft.options.entityDistanceScaling().set(1.0);
                minecraft.options.fov().set(70);
                minecraft.options.cloudStatus().set(CloudStatus.FANCY);
            });
        }
    }

    /** Turns from the mobs a degree at a time, through where they are kept but off the screen, and back. */
    private static void turnAway(ClientGameTestContext context, TestSingleplayerContext world) {
        Scene.configure(context, config -> config.optDepthRegion = true);
        for (int yaw = 0; yaw <= 60; yaw++) {
            Scene.command(world, "tp @a 0 ~ " + WATCH + " " + yaw + " 0");
            context.waitTicks(2);
        }
        Scene.command(world, "tp @a 0 ~ " + WATCH + " 0 0");
        context.waitTicks(20);
        String state = context.computeOnClient(minecraft -> FarDepth.state());
        Scene.log("dhregion far depth after turning away and back: " + state);
        if (!state.startsWith("on")) throw new AssertionError("dhregion: the far depth is gone after turning away: " + state);
    }

    /**
     * Distant Horizons' picture as without this mod (neither its depth merged nor its fade
     * masked), then the mod's depth work on again.
     */
    private Path without(ClientGameTestContext context) {
        Scene.configure(context, config -> {
            config.depthOcclusion = false;
            config.optDhFade = false;
        });
        context.waitTicks(20);
        Path shot = Scene.screenshot(context, this, "without");
        Scene.configure(context, config -> {
            config.depthOcclusion = true;
            config.optDhFade = true;
        });
        return shot;
    }

    /**
     * Pixels outside the rectangle ({@code x, y, width, height} from the bottom left of a picture
     * {@code region[4]} by {@code region[5]}, a few pixels wider) where {@code shot} differs from
     * {@code reference} by more than four steps, from a little above the horizon down, where
     * Distant Horizons' terrain is (the clouds move between two shots). Only where {@code shot}
     * and {@code again}, taken before and after the reference, agree: the horizon shimmers and
     * Distant Horizons' terrain goes on loading.
     */
    private static int changedOutside(Path shot, Path again, Path reference, int[] region) {
        try {
            BufferedImage a = ImageIO.read(shot.toFile()), b = ImageIO.read(again.toFile());
            BufferedImage r = ImageIO.read(reference.toFile());
            double sx = (double) a.getWidth() / region[4], sy = (double) a.getHeight() / region[5];
            int left = (int) Math.floor(region[0] * sx) - 2, right = (int) Math.ceil((region[0] + region[2]) * sx) + 2;
            int top = (int) Math.floor((region[5] - region[1] - region[3]) * sy) - 2;
            int bottom = (int) Math.ceil((region[5] - region[1]) * sy) + 2;
            int changed = 0;
            for (int y = a.getHeight() / 2 - 16; y < a.getHeight(); y++) {
                for (int x = 0; x < a.getWidth(); x++) {
                    if (x >= left && x < right && y >= top && y < bottom) continue;
                    if (difference(a.getRGB(x, y), b.getRGB(x, y)) > 1) continue;
                    if (difference(a.getRGB(x, y), r.getRGB(x, y)) > 4) changed++;
                }
            }
            return changed;
        } catch (IOException e) {
            throw new AssertionError("dhregion: could not read the screenshots", e);
        }
    }

    /** The smallest rectangle holding {@code a} and {@code b}, with {@code a}'s screen size. */
    private static int[] union(int[] a, int[] b) {
        int x = Math.min(a[0], b[0]), y = Math.min(a[1], b[1]);
        int right = Math.max(a[0] + a[2], b[0] + b[2]), top = Math.max(a[1] + a[3], b[1] + b[3]);
        return new int[]{x, y, right - x, top - y, a[4], a[5]};
    }

    private static int difference(int p, int q) {
        int difference = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            difference = Math.max(difference, Math.abs((p >> shift & 0xFF) - (q >> shift & 0xFF)));
        }
        return difference;
    }
}
