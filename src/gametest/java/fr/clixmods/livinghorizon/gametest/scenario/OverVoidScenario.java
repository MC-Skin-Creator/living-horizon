package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.debug.DebugMarks;
import fr.clixmods.livinghorizon.debug.DebugMarks.Mark;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.level.ChunkPos;

/**
 * Distant mobs are drawn only over drawn terrain ({@code onlyOverTerrain}). Copies 200 blocks
 * away are drawn with a render distance of 16 chunks, where the game draws their chunks; left
 * out once it is lowered to 8, where nothing is drawn under them (no Voxy or Distant Horizons
 * here); and drawn again there with the setting off. Then with <i>Skip Hidden Mobs</i> on, the GPU
 * sees the ground under their feet within the render distance, and none past it, where they stay
 * left out. Last, within it again but in chunks this client does not hold, they are left out too.
 */
public final class OverVoidScenario implements Scenario {
    private static final String[] MOBS = {"cow", "sheep", "pig", "horse"};

    @Override
    public String name() {
        return "void";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> {
            minecraft.options.entityDistanceScaling().set(0.5);
            minecraft.options.renderDistance().set(16);
        });
        Scene.configure(context, config -> {
            config.hideOccludedMobs = false;
            config.debugBoxes = true;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            // Past 32 blocks: a mob that vanishes closer is taken as killed or despawned.
            Scene.row(world, MOBS, 2, 40, 5.0);
            context.waitTicks(100);
            Scene.command(world, "tp @a 0 ~ -160 0 0");
            context.waitTicks(300);
            Scene.screenshot(context, this, "within");
            expect(context, "within the render distance", true);

            context.runOnClient(minecraft -> minecraft.options.renderDistance().set(8));
            context.waitTicks(60);
            Scene.screenshot(context, this, "past");
            expect(context, "past the render distance", false);

            Scene.configure(context, config -> config.onlyOverTerrain = false);
            context.waitTicks(20);
            Scene.screenshot(context, this, "off");
            expect(context, "with the setting off", true);

            // The GPU's look under their feet: terrain within the render distance, none past it. Made to
            // look where the game's own chunks already answer: the only terrain here, without Voxy.
            context.runOnClient(minecraft -> fr.clixmods.livinghorizon.render.Occlusion.lookWhereKnown = true);
            Scene.configure(context, config -> {
                config.onlyOverTerrain = true;
                config.hideOccludedMobs = true;
            });
            context.runOnClient(minecraft -> minecraft.options.renderDistance().set(16));
            context.waitTicks(100);
            long[] before = context.computeOnClient(minecraft ->
                    new long[]{fr.clixmods.livinghorizon.render.Occlusion.groundAsked, fr.clixmods.livinghorizon.render.Occlusion.groundSeen});
            context.waitTicks(40);
            long[] within = context.computeOnClient(minecraft ->
                    new long[]{fr.clixmods.livinghorizon.render.Occlusion.groundAsked, fr.clixmods.livinghorizon.render.Occlusion.groundSeen});
            Scene.log("void ground under their feet within: asked " + (within[0] - before[0]) + ", seen " + (within[1] - before[1]));
            if (within[0] - before[0] == 0) throw new AssertionError("nothing asked of the GPU under the copies' feet");
            if (within[1] - before[1] == 0) throw new AssertionError("the GPU sees no ground under the copies' feet within the render distance");
            expect(context, "within the render distance, asked of the GPU", true);

            context.runOnClient(minecraft -> minecraft.options.renderDistance().set(8));
            context.waitTicks(60);
            long[] pastBefore = context.computeOnClient(minecraft ->
                    new long[]{fr.clixmods.livinghorizon.render.Occlusion.groundAsked, fr.clixmods.livinghorizon.render.Occlusion.groundSeen});
            context.waitTicks(40);
            long[] past = context.computeOnClient(minecraft ->
                    new long[]{fr.clixmods.livinghorizon.render.Occlusion.groundAsked, fr.clixmods.livinghorizon.render.Occlusion.groundSeen});
            Scene.log("void ground under their feet past: asked " + (past[0] - pastBefore[0]) + ", seen " + (past[1] - pastBefore[1]));
            Scene.screenshot(context, this, "past-gpu");
            if (past[1] - pastBefore[1] > 0) throw new AssertionError("the GPU sees ground under copies over the void");
            expect(context, "past the render distance, asked of the GPU", false);
            context.runOnClient(minecraft -> fr.clixmods.livinghorizon.render.Occlusion.lookWhereKnown = false);

            Scene.configure(context, config -> config.hideOccludedMobs = false);
            context.runOnClient(minecraft -> minecraft.options.renderDistance().set(16));
            context.waitTicks(100);
            expect(context, "within the render distance again", true);
            // Within it too, but in chunks this client does not hold, as on land still being generated.
            context.runOnClient(minecraft -> {
                for (int cx = -4; cx <= 4; cx++) {
                    for (int cz = -1; cz <= 6; cz++) minecraft.level.getChunkSource().drop(new ChunkPos(cx, cz));
                }
            });
            context.waitTicks(20);
            Scene.screenshot(context, this, "not-loaded");
            expect(context, "within the render distance, their chunks not loaded", false);
        }
    }

    /** The copies are drawn, or all left out over the void. */
    private static void expect(ClientGameTestContext context, String when, boolean drawn) {
        int[] counts = context.computeOnClient(minecraft ->
                new int[]{DebugMarks.count(Mark.FAKE), DebugMarks.count(Mark.VOID)});
        Scene.log("void " + when + ": copies drawn " + counts[0] + ", over the void " + counts[1]);
        if (drawn && (counts[0] == 0 || counts[1] > 0)) {
            throw new AssertionError("Copies not drawn " + when + ": " + counts[0] + " drawn, " + counts[1] + " over the void");
        }
        if (!drawn && (counts[0] > 0 || counts[1] == 0)) {
            throw new AssertionError("Copies drawn over the void " + when + ": " + counts[0] + " drawn, " + counts[1] + " left out");
        }
    }
}
