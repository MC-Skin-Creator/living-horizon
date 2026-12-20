package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;

/**
 * What glows in the dark keeps glowing once simplified: at midnight, a blaze and an allay, which give
 * themselves light, a spider's and an enderman's eyes, as models, then as octahedral pictures, then as
 * classic ones. Counts the pixels of each one's own bright colour; a cow beside them stays dark.
 */
public final class NightGlowScenario implements Scenario {
    private static final String[] MOBS = {"blaze", "allay", "spider", "enderman", "cow"};
    private static final double AWAY = 40, APART = 4;

    @Override
    public String name() {
        return "nightglow";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.entityDistanceScaling().set(0.5));
        Scene.configure(context, config -> {
            config.impostors = Simplification.OFF;
            config.impostorDistance = 24;
            config.impostorPixels = 0;
            config.hideOccludedMobs = false;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.command(world, "difficulty easy");
            Scene.command(world, "time set midnight");
            for (int i = 0; i < MOBS.length; i++) {
                Scene.command(world, "summon minecraft:" + MOBS[i] + " " + (i - (MOBS.length - 1) / 2.0) * APART + " -60 " + AWAY
                        + " {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f]}");
            }
            context.waitTicks(40);
            context.runOnClient(minecraft -> minecraft.options.fov().set(30));
            // Baked by this run's picture thread, which makes the glow layers, not read back from another scenario's.
            context.runOnClient(minecraft -> ImpostorAtlas.regenerate());
            int[] models = bright(Scene.screenshot(context, this, "models"));
            int[] octahedral = simplified(context, Simplification.OCTAHEDRAL);
            int[] classic = simplified(context, Simplification.CLASSIC);
            StringBuilder lost = new StringBuilder();
            for (int i = 0; i < MOBS.length; i++) {
                Scene.log("nightglow " + MOBS[i] + " bright pixels: model=" + models[i] + " octahedral=" + octahedral[i] + " classic=" + classic[i]);
                boolean glows = i < MOBS.length - 1;
                if (glows && models[i] == 0) lost.append(MOBS[i]).append(" model; ");
                if (glows && octahedral[i] < models[i] * 0.4) lost.append(MOBS[i]).append(" octahedral; ");
                if (glows && classic[i] < models[i] * 0.4) lost.append(MOBS[i]).append(" classic; ");
                if (!glows && (octahedral[i] > models[i] || classic[i] > models[i])) lost.append(MOBS[i]).append(" lit up; ");
            }
            if (!lost.isEmpty()) throw new AssertionError("nightglow: not as bright as the models at night: " + lost);
        }
    }

    private int[] simplified(ClientGameTestContext context, Simplification mode) {
        Scene.configure(context, config -> config.impostors = mode);
        context.waitTicks(40);
        for (int i = 0; i < 20 && context.computeOnClient(minecraft -> ImpostorAtlas.waiting()) > 0; i++) context.waitTicks(20);
        context.waitTicks(20);
        return bright(Scene.screenshot(context, this, mode.name().toLowerCase(java.util.Locale.ROOT)));
    }

    /** The pixels of each mob's own glowing colour, in the strip of the picture it stands in. */
    private static int[] bright(Path path) {
        BufferedImage image;
        try {
            image = ImageIO.read(path.toFile());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        double perBlock = image.getHeight() / (2 * AWAY * Math.tan(Math.toRadians(15)));
        int[] counts = new int[MOBS.length];
        for (int i = 0; i < MOBS.length; i++) {
            // Looking south, east (+x) is on the left.
            int middle = (int) (image.getWidth() / 2.0 - (i - (MOBS.length - 1) / 2.0) * APART * perBlock), half = (int) (APART / 2 * perBlock);
            for (int y = image.getHeight() / 4; y < image.getHeight() * 3 / 4; y++) {
                for (int x = Math.max(0, middle - half); x < Math.min(image.getWidth(), middle + half); x++) {
                    int rgb = image.getRGB(x, y), r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
                    if (switch (MOBS[i]) {
                        case "blaze" -> r > 140 && g > 80 && b < r - 50;
                        case "allay" -> b > 140 && b > r + 40;
                        case "spider" -> r > 100 && g < 60 && b < 60;
                        case "enderman" -> r > 100 && b > 100 && g < r - 25;
                        default -> Math.max(r, Math.max(g, b)) > 140;
                    }) counts[i]++;
                }
            }
        }
        return counts;
    }
}
