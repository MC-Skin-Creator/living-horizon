package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.compat.terrain.depth.FarDepth;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.platform.Platform;
import fr.clixmods.livinghorizon.Simplification;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CloudStatus;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;

/**
 * Climbing over mobs standing on Distant Horizons' ground, seen through a spyglass (`--sodium
 * --with distanthorizons`): merged or not, its depth hides nothing of them, since they stand on
 * it. The higher the player, the closer the mobs' depth is to the ground's: with a fixed margin
 * between the two, they sank into the ground from 100 blocks up and were gone from 300. Counts
 * the pigs' pixels with *Hide Behind Far Terrain* on and off at each height.
 */
public final class DhClimbScenario implements Scenario {
    private static final int GROUND = -60;
    private static final int[] HEIGHTS = {60, 120, 185, 260, 360};
    /** The share of the pigs' pixels that must be left once the depth is merged. */
    private static final double LEFT_AT_LEAST = 0.97;

    @Override
    public String name() {
        return "dhclimb";
    }

    @Override
    public void run(ClientGameTestContext context) {
        if (!Platform.isModLoaded("distanthorizons") || !Platform.isModLoaded("sodium")) {
            Scene.log("dhclimb skipped: needs Sodium and Distant Horizons (run.sh dhclimb --sodium --with distanthorizons)");
            return;
        }
        context.runOnClient(minecraft -> {
            minecraft.options.cloudStatus().set(CloudStatus.OFF);
            minecraft.options.bobView().set(false);
        });
        Scene.configure(context, config -> {
            config.onlyOverTerrain = false;
            Scene.still(config, "pig");
            config.optLazyDepth = false;
            // Models at every height: a picture is drawn in front of the ground it stands on.
            config.impostors = Simplification.OFF;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            context.runOnClient(minecraft -> minecraft.options.renderDistance().set(4));
            for (int x = -4; x <= 4; x += 4) {
                for (int z = -4; z <= 4; z += 4) {
                    Scene.command(world, "summon pig " + x + " " + GROUND + " " + z
                            + " {NoAI:1b,Silent:1b,PersistenceRequired:1b}");
                }
            }
            Scene.command(world, "item replace entity @a weapon.mainhand with spyglass");
            for (int high : HEIGHTS) {
                // Beside the pigs, looking down at them: straight above, the block stood on hides them.
                Scene.command(world, "setblock 0 " + (GROUND + high - 1) + " -8 barrier");
                Scene.command(world, "tp @a 0.5 " + (GROUND + high) + " -7.5 facing 0.5 " + GROUND + " 0.5");
                context.waitTicks(high == HEIGHTS[0] ? 600 : 100);
                context.getInput().holdKey(options -> options.keyUse);
                context.waitTicks(40);
                int merged = pigs(context, high, true);
                String depth = context.computeOnClient(minecraft -> FarDepth.state());
                int alone = pigs(context, high, false);
                context.getInput().releaseKey(options -> options.keyUse);
                Scene.log(String.format("dhclimb %d blocks up: %d pig pixels with the far depth, %d without; far depth: %s",
                        high, merged, alone, depth));
                if (alone < 50) throw new AssertionError("dhclimb: no pigs to see " + high + " blocks up");
                if (merged < alone * LEFT_AT_LEAST) {
                    throw new AssertionError(String.format("dhclimb: %d of the pigs' %d pixels sank into the ground %d blocks up",
                            alone - merged, alone, high));
                }
            }
        } finally {
            Scene.configure(context, config -> {
                config.optLazyDepth = true;
                config.depthOcclusion = true;
                config.impostors = Simplification.OCTAHEDRAL;
            });
            context.runOnClient(minecraft -> {
                minecraft.options.renderDistance().set(12);
                minecraft.options.bobView().set(true);
                minecraft.options.cloudStatus().set(CloudStatus.FANCY);
            });
        }
    }

    private int pigs(ClientGameTestContext context, int high, boolean merged) {
        Scene.configure(context, config -> config.depthOcclusion = merged);
        context.waitTicks(10);
        Path shot = Scene.screenshotFrame(context, this, "high-" + high + (merged ? "-merged" : "-alone"));
        BufferedImage image;
        try {
            image = ImageIO.read(shot.toFile());
        } catch (IOException e) {
            throw new AssertionError("cannot read " + shot, e);
        }
        int pink = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int rgb = image.getRGB(x, y), r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
                // Pink, on grass: the hotbar and the spyglass' frame have none.
                if (r > 120 && r > g + 30 && b > g - 10 && b > 70) pink++;
            }
        }
        return pink;
    }
}
