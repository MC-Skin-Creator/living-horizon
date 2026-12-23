package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Some three thousand copies in view at once, far away, as pictures: a crowd a player sees from a
 * hill, where every copy goes the whole way through the frame's extraction (unlike the guessed
 * crowds, mostly out of view). For profiling (`JAVA_TOOL_OPTIONS=-XX:StartFlightRecording...`);
 * logs the extraction's cost per frame and how many copies were shown and drawn.
 */
public final class ViewCrowdScenario implements Scenario {
    private static final String[] MOBS = {"cow", "sheep", "pig", "chicken"};

    @Override
    public String name() {
        return "viewcrowd";
    }

    @Override
    public void run(ClientGameTestContext context) {
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            int i = 0;
            for (int x = -174; x <= 174; x += 6) {
                for (int z = -174; z <= 174; z += 6) {
                    Scene.command(world, "summon " + MOBS[i % MOBS.length] + " " + x + " -60 " + z
                            + " {NoAI:1b,Rotation:[" + (i * 45 % 360) + "f,0f]}");
                    i++;
                }
            }
            context.waitTicks(100);
            // Away from it, looking at it: the whole field is remembered copies 124 to 476 blocks ahead.
            Scene.command(world, "tp @a 0 -40 -300 0 10");
            for (int second = 10; second <= 60; second += 10) {
                context.waitTicks(200);
                int at = second;
                Scene.log("viewcrowd " + context.computeOnClient(minecraft -> {
                    var mobs = FarPlayerTracker.get().mobs();
                    Profile.Stat extract = Profile.Section.EXTRACT.cpu();
                    return at + " s: shown " + mobs.shown().size() + ", drawn " + fr.clixmods.livinghorizon.Stats.drawn()
                            + ", extraction " + Profile.millis(extract.average()) + " ms (worst "
                            + Profile.millis(extract.worst(System.nanoTime())) + "), motion "
                            + Profile.millis(Profile.Section.TICK_MOBS_MOTION.cpu().average()) + " ms";
                }));
            }
        }
    }
}
