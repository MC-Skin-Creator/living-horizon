package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Stats;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.FramePlan;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * The remembered mobs' copies tested on the copy threads ({@code FramePlan}, *Copy Threads*) while
 * the game prepares its frame: a field of a few hundred copies, the camera turned round and up and
 * down. Every copy the threads answered is tested again on the render thread, as before the threads,
 * and the two must agree; the threads must have taken part, and as many figures are drawn and left
 * out with the switch on as off.
 */
public final class CopyThreadsScenario implements Scenario {
    private static final String[] MOBS = {"cow", "sheep", "pig", "chicken"};
    private static final int GROUND = -60;

    @Override
    public String name() {
        return "copythreads";
    }

    @Override
    public void run(ClientGameTestContext context) {
        Scene.configure(context, config -> {
            config.optCopyThreads = true;
            // The figures themselves, not whether the terrain hides them.
            config.hideOccludedMobs = false;
            // Standing where they are: two frames apart, the same copies in view.
            for (String mob : MOBS) config.stillMobTypes.add("minecraft:" + mob);
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            int i = 0;
            for (int x = -176; x <= 176; x += 16) {
                for (int z = -176; z <= 176; z += 16) {
                    Scene.command(world, "summon " + MOBS[i % MOBS.length] + " " + x + " " + GROUND + " " + z
                            + " {NoAI:1b,Rotation:[" + (i * 45 % 360) + "f,0f]}");
                    i++;
                }
            }
            context.waitTicks(100);
            // Away from the field: most of it is remembered copies now, the server no longer sends them.
            Scene.command(world, "tp @a 0 ~ -300 0 0");
            context.waitTicks(300);
            int copies = context.computeOnClient(minecraft -> FarPlayerTracker.get().mobs().shown(minecraft.level).size());
            Scene.log("copythreads " + copies + " copies shown, " + context.computeOnClient(minecraft -> FramePlan.status()));
            if (copies < 2 * 128) throw new AssertionError("Too few copies for the threads to take part: " + copies);

            long[] before = context.computeOnClient(minecraft -> FramePlan.counts());
            context.runOnClient(minecraft -> FramePlan.checking = true);
            // Round once, looking up, level and down: copies come into view, leave it, and turn to specks.
            for (int step = 0; step < 180; step++) {
                float yaw = step * 2f, pitch = (float) (Math.sin(step / 15.0) * 40);
                context.runOnClient(minecraft -> {
                    minecraft.player.setYRot(yaw);
                    minecraft.player.setXRot(pitch);
                });
                context.waitTicks(1);
            }
            context.runOnClient(minecraft -> FramePlan.checking = false);
            long[] compared = context.computeOnClient(minecraft -> FramePlan.compared());
            long[] after = context.computeOnClient(minecraft -> FramePlan.counts());
            long byThreads = after[0] - before[0], byRender = after[1] - before[1], plans = after[2] - before[2],
                    dropped = after[3] - before[3];
            Scene.log("copythreads " + compared[0] + " answers checked, " + compared[1] + " differed; " + byThreads
                    + " copies tested by the threads, " + byRender + " by the render thread, " + plans + " frames planned, "
                    + dropped + " dropped");
            if (compared[1] != 0) throw new AssertionError(compared[1] + " answers of the copy threads differ from the render thread's");
            if (plans == 0 || compared[0] == 0) throw new AssertionError("No frame used the copy threads' answers");
            if (byThreads == 0) throw new AssertionError("The copy threads tested nothing: the render thread did it all");
            if (dropped > plans / 4) throw new AssertionError("Too many plans dropped: " + dropped + " of " + (plans + dropped));

            // The camera still, the switch on then off: the same figures drawn and left out, looking
            // along the field, across it and away from it.
            for (float yaw : new float[]{0, 60, 150, 270}) {
                context.runOnClient(minecraft -> {
                    minecraft.player.setYRot(yaw);
                    minecraft.player.setXRot(10);
                });
                Scene.configure(context, config -> config.optCopyThreads = true);
                waitForPictures(context);
                int[] on = counts(context);
                Scene.configure(context, config -> config.optCopyThreads = false);
                context.waitTicks(5);
                int[] off = counts(context);
                Scene.log("copythreads looking at " + yaw + ": drawn " + on[0] + " and left out " + on[1] + " with the threads, "
                        + off[0] + " and " + off[1] + " without");
                if (yaw == 0) Scene.screenshot(context, this, "field");
                if (on[0] != off[0] || on[1] != off[1]) {
                    throw new AssertionError("Looking at " + yaw + ", drawn and left out differ with the threads (" + on[0]
                            + ", " + on[1] + ") and without (" + off[0] + ", " + off[1] + ")");
                }
                if (yaw == 0 && on[0] == 0) throw new AssertionError("No copy drawn: the scene shows nothing to compare");
            }
        }
    }

    /** Until no picture waits to be made: one made meanwhile turns a figure drawn as nothing into one drawn. */
    private static void waitForPictures(ClientGameTestContext context) {
        for (int tick = 0; tick < 600; tick++) {
            context.waitTicks(1);
            if (tick >= 20 && context.computeOnClient(minecraft -> fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas.waiting()) == 0) {
                return;
            }
        }
    }

    /** The figures drawn and left out in the last frame, read once the copies have stood still a moment. */
    private static int[] counts(ClientGameTestContext context) {
        return context.computeOnClient(minecraft -> new int[]{Stats.drawn(), Stats.skipped()});
    }
}
