package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.ambient.HighSaucer;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.phys.Vec3;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;

/**
 * Easter egg 22's light, with a shader pack or without: small on a wide view, larger zoomed in, as
 * anything that far is, never a square of the same few pixels.
 */
public final class SkyLightScenario implements Scenario {
    /** Pixels each side of the middle of the screen looked at; the green from which one is bright, at night. */
    private static final int AROUND = 40, BRIGHT = 120;
    /** Pixels across the light may be at most on a usual view, a star's size or so. */
    private static final int WIDEST = 5;

    @Override
    public String name() {
        return "skylight";
    }

    private static HighSaucer saucer() {
        return FarPlayerTracker.get().ambience().highSaucer();
    }

    @Override
    public void run(ClientGameTestContext context) {
        Scene.configure(context, config -> config.easterEggs = true);
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            // As large as a player's window: its size in pixels is what is looked at.
            context.getInput().resizeWindow(1600, 900);
            Scene.command(world, "time set midnight");
            context.waitTicks(20);
            context.runOnClient(minecraft -> saucer().summon(minecraft.level, minecraft.player, false));
            context.waitTicks(210);
            context.runOnClient(minecraft -> {
                Vec3 at = saucer().position();
                Vec3 eye = minecraft.player.getEyePosition();
                double dx = at.x - eye.x, dy = at.y - eye.y, dz = at.z - eye.z;
                minecraft.player.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
                minecraft.player.setXRot((float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
                Scene.hideGui(minecraft, true);
                minecraft.options.fov().set(70);
                Scene.log("skylight " + (int) at.distanceTo(eye) + " blocks away");
            });
            int wide = across(context, "wide");
            // As a player looks closer: through a spyglass.
            Scene.command(world, "item replace entity @a weapon.mainhand with minecraft:spyglass");
            context.waitTicks(10);
            context.getInput().holdKey(options -> options.keyUse);
            int zoomed = across(context, "spyglass");
            context.getInput().releaseKey(options -> options.keyUse);
            context.runOnClient(minecraft -> Scene.hideGui(minecraft, false));
            context.getInput().resizeWindow(854, 480);
            Scene.log("skylight bright spot, wide " + wide + " pixels across, through a spyglass " + zoomed);
            if (wide > WIDEST) throw new AssertionError("the light is a spot " + wide + " pixels across from afar");
            if (zoomed < 3 * Math.max(1, wide)) {
                throw new AssertionError("the light is " + wide + " pixels across, " + zoomed + " through a spyglass");
            }
        }
    }

    /** How wide the bright spot in the middle of the screen is, in pixels. */
    private int across(ClientGameTestContext context, String name) {
        // A shader pack takes a while to settle on a new view.
        context.waitTicks(20);
        Path shot = Scene.screenshotFrame(context, this, name);
        BufferedImage image;
        try {
            image = ImageIO.read(shot.toFile());
        } catch (IOException e) {
            throw new AssertionError("cannot read " + shot, e);
        }
        int left = Integer.MAX_VALUE, right = -1, cx = image.getWidth() / 2, cy = image.getHeight() / 2;
        for (int y = cy - AROUND; y < cy + AROUND; y++) {
            for (int x = cx - AROUND; x < cx + AROUND; x++) {
                if ((image.getRGB(x, y) >> 8 & 255) < BRIGHT) continue;
                left = Math.min(left, x);
                right = Math.max(right, x);
            }
        }
        return Math.max(0, right - left + 1);
    }
}
