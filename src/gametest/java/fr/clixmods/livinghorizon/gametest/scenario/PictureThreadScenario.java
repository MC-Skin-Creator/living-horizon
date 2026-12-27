package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.impostor.BakeThread;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.ImpostorKey;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;

/**
 * The colours of the pictures the picture thread draws (issue #466): pale mobs (sheep, chickens,
 * pigs, iron golems) baked with *Picture Thread* on, and the share of their pixels in the atlas that
 * hold red alone. With Ixeris (`run.sh picturethread --with ixeris`) the thread's context used to be
 * made on the main thread, sharing nothing with the game's: it read its own depth texture instead
 * of the mobs', and every picture came out red.
 */
public final class PictureThreadScenario implements Scenario {
    private static final String[] MOBS = {"sheep", "chicken", "pig", "iron_golem"};
    /** The atlas screen's background, which is no figure's. */
    private static final int BACKGROUND = 0x7090B0;

    @Override
    public String name() {
        return "picturethread";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.entityDistanceScaling().set(0.5));
        Scene.configure(context, config -> {
            config.impostors = Simplification.OFF;
            config.impostorDistance = 32;
            config.impostorPixels = 0;
            config.hideOccludedMobs = false;
            config.debugBakeThread = true;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.row(world, MOBS, 3, 60, 3.0);
            context.waitTicks(60);
            Scene.configure(context, config -> config.impostors = Simplification.OCTAHEDRAL);
            context.runOnClient(minecraft -> {
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    if (entity instanceof LivingEntity) ImpostorAtlas.request(ImpostorKey.of(entity), entity);
                }
            });
            context.waitTicks(80);
            context.runOnClient(minecraft -> Scene.log("picturethread baked=" + ImpostorAtlas.sheets()
                    + " waiting=" + ImpostorAtlas.waiting() + " taken by the thread=" + BakeThread.taken()));
            Scene.screenshot(context, this, "world");
            Path atlas = Scene.screenshotAtlas(context, this);

            int[] counts = redOnly(atlas);
            int figure = counts[0], red = counts[1];
            Scene.log("picturethread figure pixels=" + figure + " red alone=" + red);
            if (figure < 500) throw new AssertionError("Too few pictures in the atlas to judge their colours: " + figure);
            // Pale mobs: only a chicken's wattle is red alone. All red, the thread read no mob's texture.
            if (red > figure / 10) {
                throw new AssertionError("The pictures are red: " + red + " of " + figure + " pixels hold red alone");
            }
        }
    }

    /** The pixels of the atlas that are a figure's, and those of them with red alone. */
    private static int[] redOnly(Path screenshot) {
        BufferedImage image;
        try {
            image = ImageIO.read(screenshot.toFile());
        } catch (IOException e) {
            throw new AssertionError("could not read " + screenshot, e);
        }
        int figure = 0, red = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int rgb = image.getRGB(x, y) & 0xFFFFFF;
                int r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
                int br = BACKGROUND >> 16 & 0xFF, bg = BACKGROUND >> 8 & 0xFF, bb = BACKGROUND & 0xFF;
                if (Math.abs(r - br) + Math.abs(g - bg) + Math.abs(b - bb) < 24) continue;
                figure++;
                if (r > 40 && g < r / 4 && b < r / 4) red++;
            }
        }
        return new int[] {figure, red};
    }
}
