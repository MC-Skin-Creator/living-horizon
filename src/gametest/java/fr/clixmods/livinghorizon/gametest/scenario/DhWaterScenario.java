package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.compat.FarDepth;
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
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Water across the edge of the game's terrain and Distant Horizons' (issue #469): a still camera
 * looks over a lake that runs past the render distance, with distant mobs in view so that the
 * mod's depth work runs. The water must look the same with the mod as without it, and change no
 * more from one frame to the next. Needs `--with distanthorizons`; without it, it says so and stops.
 */
public final class DhWaterScenario implements Scenario {
    private static final int GROUND = -60;
    /** A pixel whose red, green and blue moved by more than this in all, between two frames, flickered. */
    private static final int MOVED = 30;
    private static final int FRAMES = 10;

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

            Shot with = measure(context, "mod", config -> { });
            Scene.log("dhwater path: " + context.computeOnClient(minecraft -> FarDepth.gpuPath() ? "GPU device" : "OpenGL"));
            Shot noFade = measure(context, "nofade", config -> config.optDhFade = false);
            Shot noMerge = measure(context, "nomerge", config -> config.depthOcclusion = false);
            Shot without = measure(context, "off", config -> config.enabled = false);
            Scene.log(String.format("dhwater flicker (share of the lake's pixels changing between frames): mod %.4f, DH Fade off %.4f, Hide Behind Far Terrain off %.4f, mod off %.4f",
                    with.flicker(), noFade.flicker(), noMerge.flicker(), without.flicker()));
            // The mod draws a few distant cows on the grass: anything more is the water drawn otherwise.
            double unlike = changed(with.first(), without.first());
            Scene.log(String.format("dhwater against the mod off: %.4f of the lake differs with the mod, %.4f with DH Fade off, %.4f with Hide Behind Far Terrain off",
                    unlike, changed(noFade.first(), without.first()), changed(noMerge.first(), without.first())));
            if (with.flicker() > without.flicker() * 2 + 0.002) {
                throw new AssertionError(String.format("The water flickers with the mod: %.4f of its pixels change between frames, %.4f without it", with.flicker(), without.flicker()));
            }
            if (unlike > 0.005) {
                throw new AssertionError(String.format("The water looks different with the mod: %.4f of the lake differs from the picture without it", unlike));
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

    /** What a still camera showed under some settings: the first frame, and the largest share of the lake that changed between two. */
    private record Shot(Path first, double flicker) {
    }

    /** Frames of a still camera under these settings. */
    private Shot measure(ClientGameTestContext context, String label, Consumer<FarConfig> change) {
        Scene.configure(context, config -> {
            config.enabled = true;
            config.optDhFade = true;
            config.depthOcclusion = true;
            change.accept(config);
        });
        context.waitTicks(40);
        List<Path> frames = new ArrayList<>();
        for (int i = 0; i < FRAMES; i++) {
            frames.add(Scene.screenshotFrame(context, this, label + "-" + i));
        }
        double worst = 0;
        for (int i = 1; i < frames.size(); i++) worst = Math.max(worst, changed(frames.get(i - 1), frames.get(i)));
        Scene.log(String.format("dhwater %s: at most %.4f of the lake changed between two frames", label, worst));
        return new Shot(frames.get(0), worst);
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
