package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.LivingEntity;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Remembered mobs past *Animation Distance* stand where they are. They used to go on along
 * their animation with their legs at rest, gliding to and fro, and tremble: their tick count
 * stopped, so the game replayed a tick of their idle movements twenty times a second. Cows are left 140 blocks behind,
 * out of the chunks the server moves, so that their copies play their own animation; how far
 * they go is measured animated, still, and animated again, where they must go on without a jump;
 * then with the player turned away, where nobody draws them and they stay put, and looked at again.
 */
public final class StillMobsScenario implements Scenario {
    @Override
    public String name() {
        return "stillmobs";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> {
            minecraft.options.entityDistanceScaling().set(0.5);
            minecraft.options.simulationDistance().set(5);
            minecraft.options.renderDistance().set(16);
        });
        Scene.configure(context, config -> {
            config.impostors = Simplification.OFF;
            config.hideOccludedMobs = false;
            config.animationMinPixels = 0;
            config.animationMaxDistance = 0;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            for (int i = 0; i < 6; i++) {
                Scene.command(world, "execute at @p run summon cow ~" + (i - 3) * 6 + " ~ ~40 {NoAI:1b,PersistenceRequired:1b}");
            }
            context.waitTicks(100);
            // Past the 80 blocks cows are sent at, and outside the five chunks the server moves.
            Scene.command(world, "tp @a 0 ~ -100 0 0");
            context.waitTicks(200);
            double[] animated = measure(context, "animated");
            Scene.configure(context, config -> config.animationMaxDistance = 32);
            context.waitTicks(2);
            double[] still = measure(context, "still");
            Scene.screenshot(context, this, "still");
            Scene.configure(context, config -> config.animationMaxDistance = 0);
            double[] again = measure(context, "animated again");
            if (animated[0] < 20) throw new AssertionError("The animated cows hardly moved: " + animated[0] + " blocks");
            if (still[0] > 0.5) throw new AssertionError("Cows past Animation Distance moved " + still[0] + " blocks");
            if (again[0] < 20) throw new AssertionError("The cows did not walk again: " + again[0] + " blocks");
            if (again[1] > 0.3) throw new AssertionError("A cow jumped " + again[1] + " blocks in a tick as it walked again");
            if (still[2] > 0) throw new AssertionError("A still cow's tick count stood still " + still[2] + " times: it trembles");

            // The player turns away: nobody draws the cows, which stay where they are (Freeze Undrawn
            // Mobs), and walk on from there, without a jump, once the player looks at them again.
            face(context, 180);
            context.waitTicks(40);
            double[] unseen = measure(context, "unseen");
            face(context, 0);
            context.waitTicks(5);
            double[] seen = measure(context, "seen again");
            // Left to walk unseen, as they did before the switch was on for everyone.
            Scene.configure(context, config -> config.optFreezeHidden = false);
            face(context, 180);
            context.waitTicks(40);
            double[] unfrozen = measure(context, "unseen, not frozen");
            Scene.configure(context, config -> config.optFreezeHidden = true);
            if (unseen[0] > 0.5) throw new AssertionError("Cows nobody drew moved " + unseen[0] + " blocks");
            if (seen[0] < 20) throw new AssertionError("The cows did not walk again once looked at: " + seen[0] + " blocks");
            if (seen[1] > 0.3) throw new AssertionError("A cow jumped " + seen[1] + " blocks in a tick as it was looked at again");
            if (unfrozen[0] < 20) throw new AssertionError("With Freeze Undrawn Mobs off the cows hardly moved unseen: " + unfrozen[0] + " blocks");
        }
    }

    /** Turned on the client: the server need not be asked, and the cows are drawn or not from the next frame. */
    private static void face(ClientGameTestContext context, float yaw) {
        context.runOnClient(minecraft -> {
            if (minecraft.player != null) minecraft.player.setYRot(yaw);
        });
    }

    /**
     * Over 600 ticks: the blocks the cows covered together, the longest step one made in a tick,
     * and how many times a cow's tick count did not go on. Each copy is read as the renderer draws
     * a model: its clocks made up first, since a resting copy is left untouched between two looks.
     */
    private static double[] measure(ClientGameTestContext context, String label) {
        Map<MobMemory.Remembered, double[]> last = new IdentityHashMap<>();
        Map<MobMemory.Remembered, Integer> ticks = new IdentityHashMap<>();
        double[] path = new double[1], longest = new double[1], legs = new double[1], stopped = new double[1],
                madeUp = new double[1], inPlace = new double[1];
        for (int tick = 0; tick < 600; tick++) {
            context.runOnClient(minecraft -> {
                MobMemory memory = FarPlayerTracker.get().mobs();
                for (MobMemory.Remembered mob : memory.shown()) {
                    if (!(mob.puppet() instanceof LivingEntity puppet)) continue;
                    int untouched = puppet.tickCount;
                    memory.catchUp(mob);
                    if (puppet.tickCount != untouched) madeUp[0]++;
                    double[] at = {puppet.getX(), puppet.getZ()};
                    double[] was = last.put(mob, at);
                    legs[0] = Math.max(legs[0], puppet.walkAnimation.speed());
                    Integer count = ticks.put(mob, puppet.tickCount);
                    if (count != null && puppet.tickCount == count) stopped[0]++;
                    if (was == null) continue;
                    double d = Math.hypot(at[0] - was[0], at[1] - was[1]);
                    // Legs walking while it stays where it is: a walk played on the spot.
                    if (d < 1e-4 && puppet.walkAnimation.speed() >= 0.12f) inPlace[0]++;
                    path[0] += d;
                    longest[0] = Math.max(longest[0], d);
                }
            });
            context.waitTicks(1);
        }
        Scene.log("stillmobs " + label + ": " + last.size() + " cows covered " + String.format("%.1f", path[0])
                + " blocks, at most " + String.format("%.2f", longest[0]) + " a tick, legs " + String.format("%.2f", legs[0])
                + ", tick count stopped " + (int) stopped[0] + " times, clocks made up " + (int) madeUp[0] + " times"
                + ", legs walking on the spot " + (int) inPlace[0] + " times");
        return new double[]{path[0], longest[0], stopped[0], inPlace[0]};
    }
}
