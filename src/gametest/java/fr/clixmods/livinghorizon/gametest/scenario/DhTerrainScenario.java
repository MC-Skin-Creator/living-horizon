package fr.clixmods.livinghorizon.gametest.scenario;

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

/**
 * Distant Horizons' terrain is drawn with the mod installed: from high up, with the game's own
 * terrain held to two chunks, the band between the game's chunks and the horizon is Distant
 * Horizons' alone. Its pixels are counted with the mod on, then with every part of it off; the
 * two must agree, and hold terrain.
 */
public final class DhTerrainScenario implements Scenario {
    @Override
    public String name() {
        return "dhterrain";
    }

    @Override
    public void run(ClientGameTestContext context) {
        if (!Platform.isModLoaded("distanthorizons")) {
            Scene.log("dhterrain skipped: Distant Horizons is not installed (run.sh dhterrain --with distanthorizons)");
            return;
        }
        context.runOnClient(minecraft -> {
            minecraft.options.renderDistance().set(2);
            minecraft.options.cloudStatus().set(CloudStatus.OFF);
        });
        try (TestSingleplayerContext world = context.worldBuilder()
                .setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("living horizon"))
                .create()) {
            Scene.command(world, "gamerule advance_time false");
            Scene.command(world, "time set noon");
            Scene.command(world, "weather clear");
            Scene.command(world, "gamemode spectator @a");
            Scene.command(world, "tp @a 0 180 0 0 20");
            for (int round = 0; round < 12; round++) {
                context.waitTicks(200);
                Scene.log("dhterrain after " + (round + 1) * 10 + " s: far pixels " + farPixels(Scene.screenshot(context, this, "on-" + round))
                        + ", path " + context.computeOnClient(minecraft -> FarDepth.gpuPath() ? "GPU device" : "OpenGL"));
            }
            Scene.configure(context, config -> {
                config.enabled = false;
                config.distantMobs = false;
                config.distantEntities = false;
                config.skyBirds = false;
            });
            context.waitTicks(60);
            Scene.log("dhterrain mod off: far pixels " + farPixels(Scene.screenshot(context, this, "off")));
        }
    }

    /** Pixels in the upper part of the picture that are not sky blue: the far terrain. */
    private static int farPixels(Path screenshot) {
        BufferedImage image;
        try {
            image = ImageIO.read(screenshot.toFile());
        } catch (IOException e) {
            throw new AssertionError("could not read " + screenshot, e);
        }
        int count = 0;
        for (int y = 0; y < image.getHeight() * 2 / 5; y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int rgb = image.getRGB(x, y);
                int red = (rgb >> 16) & 0xFF, green = (rgb >> 8) & 0xFF, blue = rgb & 0xFF;
                if (blue < red + 30 || blue < green) count++;
            }
        }
        return count;
    }
}
