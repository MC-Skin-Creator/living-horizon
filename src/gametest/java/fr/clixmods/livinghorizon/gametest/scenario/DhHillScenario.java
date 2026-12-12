package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.compat.FarDepth;
import fr.clixmods.livinghorizon.compat.OcclusionQueries;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.platform.Platform;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CloudStatus;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * Mobs before and behind a hill of Distant Horizons' own terrain, past the render distance
 * (`--sodium --with distanthorizons`, and with a shader pack: `--shaders`). Those in front, on the
 * left of the picture, are drawn; those behind, on the right, are not, though they show through it
 * with *Hide Behind Far Terrain* off. And the mod changes nothing else of the picture: with its
 * mobs off, merging the depth or not gives the same one.
 */
public final class DhHillScenario implements Scenario {
    private static final int GROUND = -60;
    /** Two pictures differ at a pixel whose red, green and blue differ by more than this in all. */
    private static final int CHANGED = 45;
    /** The mobs' pixels that must be seen for the picture to say anything. */
    private static final int ENOUGH = 80;

    @Override
    public String name() {
        return "dhhill";
    }

    @Override
    public void run(ClientGameTestContext context) {
        if (!Platform.isModLoaded("distanthorizons")) {
            Scene.log("dhhill skipped: Distant Horizons is not installed (run.sh dhhill --sodium --with distanthorizons)");
            return;
        }
        context.runOnClient(minecraft -> {
            minecraft.options.cloudStatus().set(CloudStatus.OFF);
            minecraft.options.bobView().set(false);
        });
        Scene.configure(context, config -> {
            config.impostors = Simplification.OFF;
            config.mobTypes.add("minecraft:slime");
            config.hideOccludedMobs = false;
            config.onlyOverTerrain = false;
        });
        try {
            TestWorldSave save;
            try (TestSingleplayerContext world = Scene.flatWorld(context)) {
                save = world.getWorldSave();
                build(context, world);
            }
            // Distant Horizons keeps the ground it first read there: it reads the chunks again as
            // the world opens, hill and all.
            try (TestSingleplayerContext world = save.open()) {
                look(context);
            }
        } finally {
            context.runOnClient(minecraft -> {
                minecraft.options.renderDistance().set(12);
                minecraft.options.fov().set(70);
                minecraft.options.bobView().set(true);
                minecraft.options.cloudStatus().set(CloudStatus.FANCY);
            });
        }
    }

    private void build(ClientGameTestContext context, TestSingleplayerContext world) {
        context.waitTicks(200);
        // Slimes are gone at once in a peaceful world.
        Scene.command(world, "difficulty easy");
        Scene.command(world, "fill -40 " + GROUND + " 104 40 " + (GROUND + 13) + " 108 stone");
        // Facing south, east is on the left: in front of the hill there, behind it on the right.
        for (int i = 0; i < 5; i++) {
            String still = " {NoAI:1b,Silent:1b,PersistenceRequired:1b";
            Scene.command(world, "summon cow " + (8 + i * 5) + " " + GROUND + " 96" + still + "}");
            Scene.command(world, "summon cow " + (-8 - i * 5) + " " + GROUND + " 116" + still + "}");
            // Its outer layer is drawn in the translucent step, after the others.
            Scene.command(world, "summon slime " + (-8 - i * 5) + " " + GROUND + " 122" + still + ",Size:5}");
        }
        Scene.command(world, "fill 0 " + GROUND + " 0 0 " + (GROUND + 5) + " 0 glass");
        Scene.command(world, "tp @a 0.5 " + (GROUND + 6) + " 0.5 0 1");
        context.waitTicks(100);
    }

    private void look(ClientGameTestContext context) {
        context.waitTicks(300);
        context.runOnClient(minecraft -> {
            minecraft.options.renderDistance().set(4);
            minecraft.options.fov().set(30);
        });
        // Distant Horizons builds the hill into its own terrain at its own pace.
        context.waitTicks(600);

        BufferedImage merged = shot(context, "merged", config -> { });
        String depth = context.computeOnClient(minecraft -> FarDepth.state());
        BufferedImage mergedBare = shot(context, "merged-bare", config -> config.distantMobs = false);
        BufferedImage alone = shot(context, "alone", config -> config.depthOcclusion = false);
        BufferedImage aloneBare = shot(context, "alone-bare", config -> {
            config.depthOcclusion = false;
            config.distantMobs = false;
        });
        int front = changed(merged, mergedBare, true), behind = changed(merged, mergedBare, false);
        int through = changed(alone, aloneBare, false);
        int untouched = changed(mergedBare, aloneBare, true) + changed(mergedBare, aloneBare, false);
        Scene.log(String.format("dhhill: %d pixels of mobs before the hill, %d behind it, %d through it with the far depth off;"
                + " %d pixels changed with no mob; far depth: %s", front, behind, through, untouched, depth));
        shot(context, "view", config -> config.debugDepthView = 2);

        shot(context, "skipped", config -> config.hideOccludedMobs = true);
        context.waitTicks(60);
        int skipped = context.computeOnClient(minecraft -> OcclusionQueries.culled());
        Scene.log("dhhill: " + skipped + " mobs skipped as hidden; " + context.computeOnClient(minecraft -> OcclusionQueries.state()));

        if (front < ENOUGH) throw new AssertionError("dhhill: the mobs before the hill are not drawn (" + front + " pixels)");
        if (through < ENOUGH) throw new AssertionError("dhhill: no mob to hide behind the hill (" + through + " pixels)");
        if (behind > through / 20) {
            throw new AssertionError("dhhill: mobs show through Distant Horizons' hill, " + behind + " pixels of " + through);
        }
        if (untouched > ENOUGH) throw new AssertionError("dhhill: merging the depth changed " + untouched + " pixels with no mob there");
        if (skipped < 5) throw new AssertionError("dhhill: Skip Hidden Mobs skips " + skipped + " of the mobs behind the hill");
    }

    private BufferedImage shot(ClientGameTestContext context, String name, Consumer<FarConfig> change) {
        Scene.configure(context, config -> {
            config.distantMobs = true;
            config.depthOcclusion = true;
            config.hideOccludedMobs = false;
            config.debugDepthView = 0;
            change.accept(config);
        });
        // A pack keeps some of the last frames in the next ones.
        context.waitTicks(40);
        Path shot = Scene.screenshotFrame(context, this, name);
        try {
            return ImageIO.read(shot.toFile());
        } catch (IOException e) {
            throw new AssertionError("cannot read " + shot, e);
        }
    }

    /**
     * The pixels that differ in one half of the picture, where the mobs stand: under the horizon,
     * since Distant Horizons' clouds move, and over the hand.
     */
    private static int changed(BufferedImage a, BufferedImage b, boolean left) {
        int w = a.getWidth(), changed = 0;
        for (int y = a.getHeight() / 2; y < a.getHeight() * 7 / 10; y++) {
            for (int x = left ? 0 : w / 2; x < (left ? w / 2 : w); x++) {
                int p = a.getRGB(x, y), q = b.getRGB(x, y);
                int d = Math.abs((p >> 16 & 255) - (q >> 16 & 255)) + Math.abs((p >> 8 & 255) - (q >> 8 & 255)) + Math.abs((p & 255) - (q & 255));
                if (d > CHANGED) changed++;
            }
        }
        return changed;
    }
}
