package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorld;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorldSource;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;

/**
 * Remembered mobs in chunks this client no longer holds walk on the ground of the far world. The
 * client's level says it has every chunk, so their columns were read as its own, empty: no far
 * world was ever asked, and they only turned on the spot, for good. Cows are left 240 blocks
 * behind at a render distance of 8 chunks, under a far terrain made up here which counts the
 * columns it is asked for; a lake it alone knows of, to the west of them, must stay clear of them.
 *
 * <p>Then the cost: every guessed mob of 1500 blocks around at once over a far world slow to
 * answer. Their reads must not pile up in front of what else is asked of it.
 */
public final class FarGroundScenario implements Scenario {
    private static final int COWS = 6;
    /** West of this the made up far world is water. */
    private static final int SHORE = -14;
    /** Reads waiting at once: the grounds let through, and the few others of a tick. */
    private static final int MOST_WAITING = 24;

    @Override
    public String name() {
        return "farground";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.simulationDistance().set(5);
        });
        Scene.configure(context, config -> {
            config.onlyOverTerrain = false;
            config.hideOccludedMobs = false;
            config.animationMinPixels = 0;
            config.animationMaxDistance = 0;
            // What is measured is where they walk, drawn or not.
            config.optFreezeHidden = false;
            config.mobMaxDistance = 640;
        });
        MadeUp terrain = new MadeUp();
        FarWorldSource before = replaceSource(terrain);
        try {
            cows(context, terrain);
            crowd(context, terrain);
        } finally {
            replaceSource(before);
        }
    }

    private static void cows(ClientGameTestContext context, MadeUp terrain) {
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            for (int i = 0; i < COWS; i++) {
                Scene.command(world, "execute at @p run summon cow ~" + (i * 6 - 10) + " ~ ~40 {NoAI:1b,PersistenceRequired:1b}");
            }
            context.waitTicks(60);
            terrain.asked.set(0);
            Scene.command(world, "tp @a 0 ~ -200 0 0");
            context.waitTicks(100);
            int held = context.computeOnClient(minecraft -> {
                int chunks = 0;
                for (MobMemory.Remembered mob : FarPlayerTracker.get().mobs().shown()) {
                    if (minecraft.level.getChunkSource().hasChunk(Mth.floor(mob.x()) >> 4, Mth.floor(mob.z()) >> 4)) chunks++;
                }
                return chunks;
            });
            double[] walked = walked(context);
            Scene.log("farground " + (int) walked[1] + " copies, " + held + " in chunks held, " + terrain.asked.get()
                    + " columns asked of the far world, " + String.format("%.1f", walked[0]) + " blocks walked, "
                    + (int) walked[2] + " copies walked, " + (int) walked[3] + " times in the lake");
            if (walked[1] < COWS || held > 0) throw new AssertionError("Not " + COWS + " copies past the chunks held: nothing is checked");
            if (terrain.asked.get() == 0) throw new AssertionError("The far world was never asked for the ground of mobs past the chunks held");
            if (walked[2] < COWS) throw new AssertionError("Only " + (int) walked[2] + " of " + COWS + " copies walk on the far world's ground");
            if (walked[3] > 0) throw new AssertionError("Copies walked into the far world's lake " + (int) walked[3] + " times");
        }
    }

    private static void crowd(ClientGameTestContext context, MadeUp terrain) {
        context.runOnClient(minecraft -> minecraft.options.renderDistance().set(4));
        Scene.configure(context, config -> {
            config.seedMobs = true;
            config.mobMaxDistance = 1500;
            config.maxDistantMobs = FarConfig.UNLIMITED_MOBS;
        });
        terrain.columnNanos = 100_000;
        try (TestSingleplayerContext world = context.worldBuilder()
                .setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("living horizon"))
                .create()) {
            context.waitTicks(200);
            terrain.asked.set(0);
            Profile.Section.TICK_MOBS_GROUND.cpu().reset();
            int[] most = new int[1];
            for (int tick = 0; tick < 400; tick++) {
                context.runOnClient(minecraft -> most[0] = Math.max(most[0], FarWorld.pending()));
                context.waitTicks(1);
            }
            Scene.log("farground crowd: " + context.computeOnClient(minecraft -> {
                Profile.Stat ground = Profile.Section.TICK_MOBS_GROUND.cpu(), motion = Profile.Section.TICK_MOBS_MOTION.cpu();
                return FarPlayerTracker.get().mobs().stats().built() + " copies, " + terrain.asked.get() / 289
                        + " grounds read in 20 s, at most " + most[0] + " reads waiting; the game's thread a tick: grounds "
                        + Profile.millis(ground.average()) + " ms (worst " + Profile.millis(ground.worst(System.nanoTime()))
                        + "), moving " + Profile.millis(motion.average()) + " ms";
            }));
            if (terrain.asked.get() == 0) throw new AssertionError("No ground of the crowd was read");
            if (most[0] > MOST_WAITING) throw new AssertionError(most[0] + " reads of the far world waiting at once");
        } finally {
            terrain.columnNanos = 0;
        }
    }

    /** Over 400 ticks: the blocks covered together, the copies seen, those that walked, the times one was in the lake. */
    private static double[] walked(ClientGameTestContext context) {
        Map<MobMemory.Remembered, double[]> last = new IdentityHashMap<>();
        Map<MobMemory.Remembered, Double> path = new IdentityHashMap<>();
        int[] wet = new int[1];
        for (int tick = 0; tick < 400; tick++) {
            context.runOnClient(minecraft -> {
                for (MobMemory.Remembered mob : FarPlayerTracker.get().mobs().shown()) {
                    Entity puppet = mob.puppet();
                    if (puppet == null) continue;
                    double[] at = {puppet.getX(), puppet.getZ()};
                    double[] was = last.put(mob, at);
                    if (at[0] < SHORE) wet[0]++;
                    path.merge(mob, was == null ? 0 : Math.hypot(at[0] - was[0], at[1] - was[1]), Double::sum);
                }
            });
            context.waitTicks(1);
        }
        double all = path.values().stream().mapToDouble(Double::doubleValue).sum();
        return new double[]{all, path.size(), path.values().stream().filter(blocks -> blocks > 1).count(), wet[0]};
    }

    /** Puts a far-terrain mod of our own first in {@link FarWorld}'s list, and hands back the one it stands in for. */
    private static FarWorldSource replaceSource(FarWorldSource source) {
        try {
            Field sources = FarWorld.class.getDeclaredField("SOURCES");
            sources.setAccessible(true);
            FarWorldSource[] list = (FarWorldSource[]) sources.get(null);
            FarWorldSource before = list[0];
            list[0] = source;
            return before;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("FarWorld.SOURCES: " + e, e);
        }
    }

    /** The flat world's grass, and a lake west of {@link #SHORE}. */
    private static final class MadeUp implements FarWorldSource {
        /** Columns read for the ground of a mob. */
        final AtomicInteger asked = new AtomicInteger();
        /** How long one takes. */
        volatile long columnNanos;

        @Override
        public String name() {
            return "made up";
        }

        @Override
        public boolean loaded() {
            return true;
        }

        @Override
        public boolean available() {
            return true;
        }

        @Override
        public @Nullable String failure() {
            return null;
        }

        @Override
        public void clear() {
        }

        @Override
        public Object open() {
            return this;
        }

        @Override
        public FarWorld.Surface column(Object world, int x, int z) {
            boolean water = x < SHORE;
            return new FarWorld.Surface(-61, "minecraft:plains", water, (water ? Blocks.WATER : Blocks.GRASS_BLOCK).defaultBlockState());
        }

        @Override
        public BlockState @Nullable [] slice(Object world, int x, int z, int bottom, int height) throws Throwable {
            asked.incrementAndGet();
            if (columnNanos > 0) LockSupport.parkNanos(columnNanos);
            return FarWorldSource.super.slice(world, x, z, bottom, height);
        }

        @Override
        public double firstHit(Object world, double ax, double ay, double az, double dx, double dy, double dz, double from, double to) {
            return Double.NaN;
        }

        @Override
        public void fail(Throwable e) {
            throw new AssertionError("the made up terrain failed", e);
        }
    }
}
