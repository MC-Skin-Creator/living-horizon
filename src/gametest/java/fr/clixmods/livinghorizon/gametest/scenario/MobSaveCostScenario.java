package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.Locale;

/**
 * What the save of the remembered mobs costs, once a minute: a crowd of mobs met, then left
 * far behind, remembered. Prints the game thread's part (the copy of every mob), the write on
 * the save thread with its size, the game's tick at the save against the others, and the
 * garbage collector's work around it.
 */
public final class MobSaveCostScenario implements Scenario {
    /** The flat world's grass is the block below this one. */
    private static final int GROUND = -60;
    private static final int MOBS = Integer.getInteger("lh.mobsave.mobs", 2000);
    private static final int RADIUS = 100;
    /** A minute and a bit: one save at least. */
    private static final int TICKS = 1300;

    @Override
    public String name() {
        return "mobsave";
    }

    @Override
    public void run(ClientGameTestContext context) {
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            world.getServer().runOnServer(server -> {
                for (int i = 0; i < MOBS; i++) {
                    double angle = i * Math.PI * (3 - Math.sqrt(5)), distance = 16 + (i * 37 % (RADIUS - 16));
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                            String.format(Locale.ROOT, "summon cow %.1f %d %.1f {NoAI:1b}",
                                    Math.cos(angle) * distance, GROUND, Math.sin(angle) * distance));
                }
            });
            context.waitTicks(200);
            // Far off: every cow unloads, and is remembered.
            Scene.command(world, "tp @a 4000 " + GROUND + " 4000");
            context.waitTicks(300);
            int remembered = context.computeOnClient(minecraft -> FarPlayerTracker.get().mobs().size());
            Scene.log("mobsave: " + remembered + " mobs remembered");

            Profile.Section.SAVE_MOBS_COPY.cpu().reset();
            Profile.Section.SAVE_MOBS.cpu().reset();
            long[] ticks = new long[TICKS];
            long[] gcAt = new long[TICKS];
            long[] copiesAt = new long[TICKS];
            for (int i = 0; i < TICKS; i++) {
                long started = System.nanoTime();
                context.waitTick();
                ticks[i] = System.nanoTime() - started;
                gcAt[i] = gcMillis();
                copiesAt[i] = Profile.Section.SAVE_MOBS_COPY.cpu().calls();
            }
            long[] sorted = ticks.clone();
            Arrays.sort(sorted);
            long median = sorted[TICKS / 2];
            for (int i = 1; i < TICKS; i++) {
                if (copiesAt[i] == copiesAt[i - 1]) continue;
                long around = 0;
                for (int j = Math.max(0, i - 1); j <= Math.min(TICKS - 1, i + 3); j++) around = Math.max(around, ticks[j]);
                long gc = gcAt[Math.min(TICKS - 1, i + 40)] - gcAt[i - 1];
                Scene.log(String.format(Locale.ROOT,
                        "mobsave save at tick %d: client tick %.2f ms (worst of the 5 around it %.2f, median %.2f), GC in the 2 s after %d ms",
                        i, ticks[i] / 1e6, around / 1e6, median / 1e6, gc));
            }
            for (Profile.Section section : new Profile.Section[]{Profile.Section.SAVE_MOBS_COPY, Profile.Section.SAVE_MOBS}) {
                Profile.Stat stat = section.cpu();
                Scene.log(String.format(Locale.ROOT, "mobsave %-14s calls %d, last %.3f ms, average %.3f ms, bytes %d",
                        section.id(), stat.calls(), stat.last() / 1e6, stat.average() / 1e6, stat.bytes()));
            }
            int slow = 0;
            for (long tick : ticks) if (tick > 3 * median) slow++;
            Scene.log(String.format(Locale.ROOT,
                    "mobsave client ticks: median %.2f ms, p99 %.2f ms, worst %.2f ms, over 3x the median %d; GC %d ms in all",
                    median / 1e6, sorted[(int) (TICKS * 0.99)] / 1e6, sorted[TICKS - 1] / 1e6, slow,
                    gcAt[TICKS - 1] - gcAt[0]));
        }
    }

    private static long gcMillis() {
        long total = 0;
        for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans()) total += Math.max(0, bean.getCollectionTime());
        return total;
    }
}
