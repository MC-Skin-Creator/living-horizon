package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.Stats;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.Dissolve;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.util.Arrays;
import java.util.Locale;

/**
 * What <i>Gradual Appearance</i> costs with a crowd in view: turned off, on with every mob there, and
 * on with every one of them half way in, far more at once than a player ever sees. Measured by turns,
 * several times over; the middle frame of each, which a pause of the game does not move.
 */
public final class DissolveCostScenario implements Scenario {
    private static final int ROUNDS = 5, FRAMES = 60, SETTLE = 12;
    private static final String[] WAYS = {"off", "on, all there", "on, all half way in"};

    private final Simplification mode;

    public DissolveCostScenario(Simplification mode) {
        this.mode = mode;
    }

    @Override
    public String name() {
        return mode.octahedral() ? "dissolvecost" : "dissolvecost" + mode.id();
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> {
            minecraft.options.entityDistanceScaling().set(0.5);
            minecraft.options.enableVsync().set(false);
            Scene.hideGui(minecraft, true);
        });
        Scene.configure(context, config -> {
            config.picturesIn(mode);
            config.hideOccludedMobs = false;
            config.onlyOverTerrain = false;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            String[] mobs = {"cow", "sheep", "pig", "villager"};
            int count = 0;
            for (int x = -57; x <= 57; x += 6) {
                for (int z = 65; z <= 137; z += 4) {
                    Scene.command(world, "summon " + mobs[count % mobs.length] + " " + x + " ~ " + z
                            + " {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[" + count * 45 % 360 + "f,0f]}");
                    count++;
                }
            }
            Scene.command(world, "tp @p 0.5 ~6 0.5 0 3");
            context.runOnClient(minecraft -> {
                minecraft.player.getAbilities().flying = true;
                minecraft.player.onUpdateAbilities();
            });
            context.waitTicks(200);
            double[][] frames = new double[WAYS.length][ROUNDS], own = new double[WAYS.length][ROUNDS];
            int[] drawn = new int[WAYS.length];
            for (int round = 0; round < ROUNDS; round++) {
                for (int turn = 0; turn < WAYS.length; turn++) {
                    // Not always in the same order: a machine warming up would favour the last.
                    int way = (turn + round) % WAYS.length;
                    set(context, way);
                    double[] frame = new double[FRAMES], extract = new double[FRAMES];
                    for (int i = 0; i < FRAMES; i++) {
                        long started = System.nanoTime();
                        context.waitTick();
                        frame[i] = (System.nanoTime() - started) / 1e6;
                        extract[i] = context.computeOnClient(minecraft -> Stats.lastExtractNanos()) / 1e6;
                    }
                    frames[way][round] = middle(frame);
                    own[way][round] = middle(extract);
                    drawn[way] = context.computeOnClient(minecraft -> Stats.drawn());
                    if (round == 0) Scene.screenshot(context, this, "way" + way);
                }
            }
            for (int way = 0; way < WAYS.length; way++) {
                double frame = middle(frames[way]);
                Arrays.sort(frames[way]);
                Scene.log(String.format(Locale.ROOT, name() + " %-20s %d drawn, %.2f ms a frame (%.1f FPS; rounds %.2f to %.2f), extraction %.3f ms",
                        WAYS[way], drawn[way], frame, 1000 / frame, frames[way][0], frames[way][ROUNDS - 1], middle(own[way])));
            }
            for (int way = 0; way < WAYS.length; way++) {
                if (drawn[way] < count * 0.8) throw new AssertionError(WAYS[way] + ": " + drawn[way] + " of " + count + " mobs drawn");
            }
        } finally {
            Dissolve.held = -1;
        }
    }

    private static void set(ClientGameTestContext context, int way) {
        context.runOnClient(minecraft -> {
            Dissolve.lasts = 1_000_000_000L;
            Dissolve.held = 1;
        });
        // Out of reach and back: they start coming in, and stand half way.
        Scene.configure(context, config -> {
            config.dissolveMobs = false;
            config.mobMaxDistance = way == 2 ? 32 : 512;
        });
        context.waitTicks(SETTLE);
        Scene.configure(context, config -> {
            config.dissolveMobs = way > 0;
            config.mobMaxDistance = 512;
        });
        context.waitTicks(SETTLE);
        if (way == 2) context.runOnClient(minecraft -> Dissolve.held = 1 + Dissolve.lasts / 2);
        context.waitTicks(SETTLE);
    }

    private static double middle(double[] values) {
        double[] sorted = values.clone();
        Arrays.sort(sorted);
        return sorted[sorted.length / 2];
    }
}
