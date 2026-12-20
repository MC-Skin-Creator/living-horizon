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
 * looks, and those behind them drawn at once as they turn round.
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

            // Towards them, away from them, sideways: each way, every copy read, then at a glance.
            for (int yaw : new int[]{0, 180, 90, 0, -90}) {
                Scene.command(world, "tp @a 0 ~ -160 " + yaw + " 0");
                int[] read = counts(context, false, 10);
                int[] glanced = counts(context, true, 40);
                Scene.log("glance yaw " + yaw + ": read drawn=" + read[0] + " left out=" + read[1] + "; at a glance drawn="
                        + glanced[0] + " left out=" + glanced[1] + ", " + glanced[2] + " of them from their row");
                if (read[0] != glanced[0] || read[1] != glanced[1]) {
                    throw new AssertionError("Looking " + yaw + ": " + glanced[0] + " drawn and " + glanced[1]
                            + " left out at a glance, " + read[0] + " and " + read[1] + " when each copy is read");
                }
                if (yaw == 0 && read[0] < shown) throw new AssertionError("Facing them, " + read[0] + " of " + shown + " drawn");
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
            Scene.screenshot(context, this, "facing");
        }
    }

    /** Copies drawn, left out, and left out from their row alone, in the last frame, after some ticks with the switch set. */
    private static int[] counts(ClientGameTestContext context, boolean glance, int ticks) {
        Scene.configure(context, config -> config.optGlance = glance);
        context.waitTicks(ticks);
        return context.computeOnClient(minecraft -> new int[]{Stats.drawn(), Stats.skipped(), GhostRenderer.glanced()});
    }
}
