package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Stats;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.GhostRenderer;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Copies left out of the frame from their row alone ({@code track/Glance}, <i>Quick View
 * Check</i>): the same copies drawn and left out as when each is read, whichever way the player
 * looks, and those behind them drawn at once as they turn round; behind a wall too, and drawn
 * again once it is gone.
 */
public final class GlanceScenario implements Scenario {
    private static final String[] MOBS = {"cow", "sheep", "villager", "horse", "wolf", "iron_golem"};

    @Override
    public String name() {
        return "glance";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> {
            minecraft.options.entityDistanceScaling().set(0.5);
            minecraft.options.renderDistance().set(16);
        });
        Scene.configure(context, config -> config.hideOccludedMobs = false);
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            // Past 32 blocks: a mob that vanishes closer is taken as killed or despawned.
            Scene.row(world, MOBS, 4, 40, 5.0);
            context.waitTicks(100);
            // Walk away: the copies take over once the real mobs are no longer sent, 200 blocks south.
            Scene.command(world, "tp @a 0 ~ -160 0 0");
            context.waitTicks(300);
            int shown = context.computeOnClient(minecraft -> FarPlayerTracker.get().mobs().shown().size());
            if (shown < MOBS.length * 4) throw new AssertionError("Only " + shown + " copies shown");
            // Their pictures are baked as they are first drawn: until then nothing is kept of them.
            context.waitTicks(100);

            // Towards them, away from them, sideways: each way, every copy read, then at a glance.
            for (int yaw : new int[]{0, 180, 90, 0, -90}) {
                Scene.command(world, "tp @a 0 ~ -160 " + yaw + " 0");
                int[] read = counts(context, false, 10);
                int[] glanced = counts(context, true, 40);
                Scene.log("glance yaw " + yaw + ": read drawn=" + read[0] + " left out=" + read[1] + "; at a glance drawn="
                        + glanced[0] + " (" + glanced[3] + " from their row) left out=" + glanced[1] + ", " + glanced[2]
                        + " of them from their row");
                if (read[0] != glanced[0] || read[1] != glanced[1]) {
                    throw new AssertionError("Looking " + yaw + ": " + glanced[0] + " drawn and " + glanced[1]
                            + " left out at a glance, " + read[0] + " and " + read[1] + " when each copy is read");
                }
                if (yaw == 0 && read[0] < shown) throw new AssertionError("Facing them, " + read[0] + " of " + shown + " drawn");
                // Facing them, standing still: most are drawn again from their rows, a few being read again each tick.
                if (yaw == 0 && glanced[3] < shown / 2) {
                    throw new AssertionError("Facing them, only " + glanced[3] + " of " + shown + " pictures drawn from their row");
                }
                if (read[3] != 0) throw new AssertionError("Quick View Check off, and " + read[3] + " pictures drawn from their row");
                // Out of view, most are left out without being read: the others are those the tick just looked at.
                if (yaw != 0 && glanced[2] < shown / 2) {
                    throw new AssertionError("Looking away, only " + glanced[2] + " of " + shown + " copies left out from their row");
                }
                if (read[2] != 0) throw new AssertionError("Quick View Check off, and " + read[2] + " copies left out from their row");
            }

            // Their rows known, the player turns round: drawn on the very next frames, not once their rows run out.
            Scene.command(world, "tp @a 0 ~ -160 180 0");
            counts(context, true, 40);
            Scene.command(world, "tp @a 0 ~ -160 0 0");
            context.waitTicks(2);
            int drawn = context.computeOnClient(minecraft -> Stats.drawn());
            Scene.log("glance turning round: " + drawn + " of " + shown + " drawn two ticks later");
            if (drawn < shown) throw new AssertionError("Turning round, " + drawn + " of " + shown + " copies drawn");
            // The same picture either way: each copy read, then drawn from its row.
            counts(context, false, 20);
            Scene.screenshot(context, this, "facing-read");
            counts(context, true, 20);
            Scene.screenshot(context, this, "facing");

            // A wall in front of the player: every copy is in view and behind blocks. Left out the same
            // way either way, from their rows once hidden, and drawn again once the wall is gone.
            Scene.configure(context, config -> config.hideOccludedMobs = true);
            Scene.command(world, "execute as @p at @s run fill ~-8 ~-1 ~10 ~8 ~6 ~10 stone");
            // A copy that showed is drawn two seconds more once the GPU says it is hidden: well past that.
            int[] read = counts(context, false, 100);
            int[] glanced = counts(context, true, 40);
            Scene.log("glance behind a wall: read drawn=" + read[0] + " left out=" + read[1] + "; at a glance drawn="
                    + glanced[0] + " left out=" + glanced[1] + ", " + glanced[2] + " of them from their row");
            if (read[0] != 0 || read[1] < shown) throw new AssertionError("Behind the wall, " + read[0] + " copies drawn");
            if (glanced[0] != read[0] || glanced[1] != read[1]) {
                throw new AssertionError("Behind the wall: " + glanced[0] + " drawn and " + glanced[1]
                        + " left out at a glance, " + read[0] + " and " + read[1] + " when each copy is read");
            }
            if (glanced[2] < shown / 2) {
                throw new AssertionError("Behind the wall, only " + glanced[2] + " of " + shown + " copies left out from their row");
            }
            int after = back(context, world, shown);
            // The same wall again, each copy read: they must not come back any later at a glance.
            Scene.command(world, "execute as @p at @s run fill ~-8 ~-1 ~10 ~8 ~6 ~10 stone");
            counts(context, false, 100);
            int read2 = back(context, world, shown);
            Scene.log("glance wall gone: all " + shown + " drawn after " + after + " ticks at a glance, " + read2
                    + " when each copy is read");
            if (after > read2 + 4) {
                throw new AssertionError("The wall gone, the copies came back after " + after + " ticks at a glance, "
                        + read2 + " when each is read");
            }
        }
    }

    /** Takes the wall away, and counts the ticks until every copy is drawn again. */
    private static int back(ClientGameTestContext context, TestSingleplayerContext world, int shown) {
        Scene.command(world, "execute as @p at @s run fill ~-8 ~-1 ~10 ~8 ~6 ~10 air");
        int drawn = 0, ticks = 0;
        while (drawn < shown && ticks < 60) {
            context.waitTicks(2);
            ticks += 2;
            drawn = context.computeOnClient(minecraft -> Stats.drawn());
        }
        if (drawn < shown) throw new AssertionError("The wall gone, " + drawn + " of " + shown + " copies drawn after " + ticks + " ticks");
        return ticks;
    }

    /**
     * Copies drawn and left out in the last frame, after some ticks with the switch set, then how
     * many were left out and drawn from their row alone, a frame, over the ten ticks after: a row
     * is read again every few ticks, each at a moment of its own.
     */
    private static int[] counts(ClientGameTestContext context, boolean glance, int ticks) {
        Scene.configure(context, config -> config.optGlance = glance);
        context.waitTicks(ticks);
        int out = 0, again = 0;
        for (int tick = 0; tick < 10; tick++) {
            context.waitTicks(1);
            int[] frame = context.computeOnClient(minecraft -> new int[]{GhostRenderer.glanced(), GhostRenderer.repictured()});
            out += frame[0];
            again += frame[1];
        }
        int[] last = context.computeOnClient(minecraft -> new int[]{Stats.drawn(), Stats.skipped()});
        return new int[]{last[0], last[1], out / 10, again / 10};
    }
}
