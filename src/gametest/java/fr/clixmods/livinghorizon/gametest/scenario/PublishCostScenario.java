package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.PositionPublisher;
import fr.clixmods.livinghorizon.track.PositionsMessage;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What the server inside the game costs as it shares the positions, alone in a world with a
 * crowd of mobs and of test players who logged off: each part of the publication (the mobs
 * read, the guessed ones, the messages built and sent), the client's handling of what it
 * receives and the save, as the debug panel shows them, and the game's ticks around them. Run it
 * before and after a change to {@code PositionPublisher}, and compare the lines.
 */
public final class PublishCostScenario implements Scenario {
    /** The flat world's grass is the block below this one. */
    private static final int GROUND = -60;
    private static final int MOBS = Integer.getInteger("lh.publishcost.mobs", 2000);
    private static final int OFFLINE = Integer.getInteger("lh.publishcost.offline", 300);
    private static final int RADIUS = 100;
    /** Ticks measured: thirty seconds, six full updates. */
    private static final int TICKS = Integer.getInteger("lh.publishcost.ticks", 600);
    private static final Profile.Section[] SECTIONS = {Profile.Section.PUBLISH, Profile.Section.PUBLISH_MOBS,
            Profile.Section.PUBLISH_FORESEE, Profile.Section.PUBLISH_SEND, Profile.Section.RECEIVE_POSITIONS,
            Profile.Section.TICK_MOBS_FOLLOW, Profile.Section.SAVE_POSITIONS};

    @Override
    public String name() {
        return "publishcost";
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
            context.runOnClient(minecraft -> {
                List<PositionsMessage.Player> placed = new ArrayList<>();
                String dimension = "minecraft:overworld";
                for (int i = 0; i < OFFLINE; i++) {
                    placed.add(new PositionsMessage.Player("Test" + i, 3000 + i * 7, GROUND, 3000 - i * 5, 0,
                            dimension, false, false, null, null, null, System.currentTimeMillis(), true));
                }
                PositionPublisher.of(minecraft.getSingleplayerServer()).offerTestPlayers(placed);
            });
            context.waitTicks(300);
            int mobs = context.computeOnClient(minecraft -> minecraft.level.getEntityCount());
            Scene.log("publishcost: " + mobs + " entities on the client, " + OFFLINE + " test players");

            for (Profile.Section section : SECTIONS) section.cpu().reset();
            long gcBefore = gcMillis(), gcCountBefore = gcCount();
            long[] ticks = new long[TICKS];
            Map<Profile.Section, Long> worst = new EnumMap<>(Profile.Section.class);
            Map<Profile.Section, Long> bytes = new EnumMap<>(Profile.Section.class);
            for (int i = 0; i < TICKS; i++) {
                long started = System.nanoTime();
                context.waitTick();
                ticks[i] = System.nanoTime() - started;
                if (i % 20 == 19) {
                    long now = System.nanoTime();
                    for (Profile.Section section : SECTIONS) {
                        worst.merge(section, section.cpu().worst(now), Math::max);
                        if (section.cpu().bytes() >= 0) bytes.merge(section, section.cpu().bytes(), Math::max);
                    }
                }
            }
            for (Profile.Section section : SECTIONS) {
                Profile.Stat stat = section.cpu();
                Scene.log(String.format(Locale.ROOT, "publishcost %-18s calls %5d, average %6.3f ms, worst %7.3f ms, bytes %d",
                        section.id(), stat.calls(), stat.average() / 1e6, worst.getOrDefault(section, 0L) / 1e6,
                        bytes.getOrDefault(section, -1L)));
            }
            long[] sorted = ticks.clone();
            Arrays.sort(sorted);
            long median = sorted[sorted.length / 2];
            int slow = 0;
            for (long tick : ticks) if (tick > 3 * median) slow++;
            Scene.log(String.format(Locale.ROOT,
                    "publishcost client ticks: median %.2f ms, p99 %.2f ms, worst %.2f ms, over 3x the median %d; GC %d runs, %d ms",
                    median / 1e6, sorted[(int) (sorted.length * 0.99)] / 1e6, sorted[sorted.length - 1] / 1e6, slow,
                    gcCount() - gcCountBefore, gcMillis() - gcBefore));
        }
    }

    private static long gcMillis() {
        long total = 0;
        for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans()) total += Math.max(0, bean.getCollectionTime());
        return total;
    }

    private static long gcCount() {
        long total = 0;
        for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans()) total += Math.max(0, bean.getCollectionCount());
        return total;
    }
}
