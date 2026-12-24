package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.BlockFigures;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * What a base full of chests and banners costs far away, drawn as models and as simplified images:
 * 2000 blocks in view past the 64 blocks the game draws them to, the same frame drawn with none of
 * them, as models, as classic images and as octahedral ones, by turns, three rounds. What a mode
 * costs is its median frame less the one without any block.
 *
 * <p>The game renders on the CPU here (llvmpipe): the game's own thread is what compares with a
 * player's, the whole frame also holds what a graphics card would do.
 */
public final class BlockCostScenario implements Scenario {
    private static final String[] ROWS = {"chest[facing=north]", "red_shulker_box", "barrier", "white_banner[rotation=8]",
            "ender_chest[facing=north]", "decorated_pot[facing=north]", "barrier", "blue_banner[rotation=8]", "skeleton_skull[rotation=8]",
            "bell[facing=north]"};
    private static final int WIDE = 100, DEEP = 25, FROM = 80, SETTLE = 15, FRAMES = 50, ROUNDS = 3;

    private enum Mode { NONE, MODELS, CLASSIC, OCTAHEDRAL }

    /** Milliseconds of each frame, whole and of the game's thread alone, and bytes that thread allocated. */
    private static final class Times {
        final List<Double> whole = new ArrayList<>(), thread = new ArrayList<>(), kilobytes = new ArrayList<>();
    }

    @Override
    public String name() {
        return "blockcost";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> {
            minecraft.options.renderDistance().set(16);
            minecraft.options.fov().set(70);
        });
        Scene.configure(context, config -> {
            config.hideOccludedMobs = false;
            config.onlyOverTerrain = false;
            config.maxDistantBlocks = FarConfig.UNLIMITED_MOBS;
            config.skyBirds = false;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            int blocks = 0;
            for (int row = 0; row < DEEP; row++) {
                String block = ROWS[row % ROWS.length];
                if (block.equals("barrier")) continue;
                int z = FROM + 3 * row;
                Scene.command(world, "execute positioned 0 0 " + z + " positioned over world_surface run fill ~"
                        + -WIDE / 2 + " ~ ~ ~" + (WIDE / 2 - 1) + " ~ ~ " + block);
                blocks += WIDE;
            }
            Scene.command(world, "tp @a 0 ~12 0 0 6");
            Scene.command(world, "gamemode spectator @a");
            context.waitTicks(200);
            Times[] times = new Times[Mode.values().length];
            Arrays.setAll(times, mode -> new Times());
            for (int round = 0; round <= ROUNDS; round++) {
                for (Mode mode : Mode.values()) {
                    set(context, mode);
                    if (round == 0) {
                        // Not measured: the images are made, and what draws each mode is warm.
                        context.waitTicks(100);
                        check(context, mode, blocks);
                        Scene.screenshot(context, this, mode.name().toLowerCase(Locale.ROOT));
                        continue;
                    }
                    context.waitTicks(SETTLE);
                    measure(context, times[mode.ordinal()]);
                }
            }
            Times none = times[Mode.NONE.ordinal()];
            for (Mode mode : Mode.values()) {
                Times of = times[mode.ordinal()];
                Scene.log(String.format(Locale.ROOT,
                        "blockcost %-10s frame %6.2f ms (%+.2f), game's thread %6.2f ms (%+.2f, %.2f us a block), allocated %6.0f KB (%+.0f)",
                        mode, median(of.whole), median(of.whole) - median(none.whole), median(of.thread),
                        median(of.thread) - median(none.thread), (median(of.thread) - median(none.thread)) * 1000 / blocks,
                        median(of.kilobytes), median(of.kilobytes) - median(none.kilobytes)));
            }
            Scene.log("blockcost " + blocks + " blocks, " + ImpostorAtlas.baked().stream()
                    .filter(baked -> baked.key().type().contains("block/")).map(baked -> baked.key().type()
                            + (baked.sheet().octahedral() ? " octahedral" : " classic")).sorted().toList());
            double models = median(times[Mode.MODELS.ordinal()].thread) - median(none.thread);
            double images = median(times[Mode.OCTAHEDRAL.ordinal()].thread) - median(none.thread);
            if (images >= models) throw new AssertionError("the images cost " + images + " ms a frame, the models " + models);
        }
    }

    private static void set(ClientGameTestContext context, Mode mode) {
        Scene.configure(context, config -> {
            config.distantBlocks = mode != Mode.NONE;
            config.impostorEntities = switch (mode) {
                case NONE, MODELS -> Simplification.OFF;
                case CLASSIC -> Simplification.CLASSIC;
                case OCTAHEDRAL -> Simplification.OCTAHEDRAL;
            };
        });
    }

    private static void check(ClientGameTestContext context, Mode mode, int blocks) {
        int drawn = context.computeOnClient(minecraft -> BlockFigures.drawn());
        int pictures = context.computeOnClient(minecraft -> BlockFigures.pictures());
        Scene.log("blockcost " + mode + ": " + drawn + " blocks drawn, " + pictures + " as images");
        int expected = mode == Mode.NONE ? 0 : blocks;
        if (drawn != expected) throw new AssertionError(drawn + " blocks drawn, not " + expected);
        if (pictures != (mode == Mode.NONE || mode == Mode.MODELS ? 0 : blocks)) throw new AssertionError(pictures + " images with " + mode);
    }

    private static void measure(ClientGameTestContext context, Times into) {
        long thread = context.computeOnClient(minecraft -> Thread.currentThread().threadId());
        var threads = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        for (int frame = 0; frame < FRAMES; frame++) {
            long cpu = threads.getThreadCpuTime(thread), bytes = threads.getThreadAllocatedBytes(thread), started = System.nanoTime();
            context.waitTick();
            into.whole.add((System.nanoTime() - started) / 1e6);
            into.thread.add((threads.getThreadCpuTime(thread) - cpu) / 1e6);
            into.kilobytes.add((threads.getThreadAllocatedBytes(thread) - bytes) / 1024.0);
        }
    }

    private static double median(List<Double> of) {
        double[] sorted = of.stream().mapToDouble(Double::doubleValue).sorted().toArray();
        return sorted[sorted.length / 2];
    }
}
