package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Char's Far View's terrain ({@link CharFarViewLink}): a height grid, the top of each column and
 * whether it is water or trees. No block, no biome, no ground under the trees: enough for the
 * ground a herd walks on, the hills that hide it, and whether there is terrain under a mob at all.
 *
 * <p>Its API answers from memory only, never its files, and from any thread: the readers ask it
 * directly. What it keeps follows the client's level, so the player's dimension in single player too.
 */
final class CharFarViewSource implements LodSource {
    /** What {@link CharFarViewLink#height} answers for a column it does not know. */
    static final int UNKNOWN = Integer.MIN_VALUE;
    /** How far, in blocks, the ground under trees is looked for among the columns around. */
    static final int GROUND_REACH = 24;
    /** Leaves deeper than this over the ground found around are taken for a hill under the trees. */
    static final int CANOPY_DEPTH = 12;
    private static final int TICKS = 20;

    private volatile boolean drawing;
    private volatile double drawn, clear;
    private int clock;

    private volatile boolean broken;
    private volatile @Nullable String failure;
    /** After a failed read, nothing is read until then. */
    private volatile long pausedUntil;

    /** Columns asked for, and those with terrain. */
    private final AtomicInteger reads = new AtomicInteger(), found = new AtomicInteger();

    /** Where a column's terrain comes from: its API, or a grid in the tests. */
    interface Heights {
        /** The top face of a column, one over its highest block, or {@link #UNKNOWN}. */
        int height(int x, int z) throws Throwable;

        /** Its flags ({@link CharFarViewLink#WATER}, {@link CharFarViewLink#TREES}). */
        int flags(int x, int z) throws Throwable;
    }

    private static final Heights API = new Heights() {
        @Override
        public int height(int x, int z) throws Throwable {
            return CharFarViewLink.height(x, z);
        }

        @Override
        public int flags(int x, int z) throws Throwable {
            return CharFarViewLink.flags(x, z);
        }
    };

    @Override
    public String name() {
        return "Char's Far View";
    }

    @Override
    public boolean loaded() {
        return CharFarViewLink.installed();
    }

    @Override
    public boolean available() {
        if (broken || System.nanoTime() < pausedUntil) return false;
        if (!CharFarViewLink.linked()) {
            broken = true;
            failure = "Char's Far View found, but not the version this mod knows";
            return false;
        }
        return true;
    }

    @Override
    public @Nullable String failure() {
        return failure;
    }

    /** On the game's thread, once a second: whether it draws, and how far. */
    @Override
    public void tick() {
        if (++clock % TICKS != 1 || !available()) return;
        boolean now = CharFarViewLink.drawing();
        drawn = now ? CharFarViewLink.drawnDistance() : 0;
        float[] haze = new float[2];
        // Clear of its haze up to where the haze starts; under a shader pack, where the game's chunks end.
        clear = !now ? 0 : CharFarViewLink.haze(haze) ? haze[0] : CharFarViewLink.clearDistance();
        drawing = now;
    }

    @Override
    public void clear() {
        // Nothing kept here: its own grid follows the client's level.
    }

    @Override
    public @Nullable Object open() {
        return drawing ? API : null;
    }

    @Override
    public double drawnDistance() {
        return drawn;
    }

    @Override
    public double clearDistance() {
        return clear;
    }

    @Override
    public String details() {
        return reads.get() + " columns read, " + found.get() + " with terrain";
    }

    @Override
    public void fail(Throwable e) {
        pausedUntil = System.nanoTime() + 20_000_000_000L;
        failure = "Char's Far View did not answer as expected: " + e;
        LivingHorizonClient.LOGGER.warn("Reading Char's Far View's terrain paused for 20 seconds: it did not answer as expected", e);
    }

    @Override
    public LodWorld.@Nullable Surface column(Object world, int x, int z) throws Throwable {
        reads.incrementAndGet();
        Heights heights = (Heights) world;
        int top = topBlock(heights, x, z);
        if (top == UNKNOWN) return null;
        found.incrementAndGet();
        int flags = heights.flags(x, z);
        boolean water = (flags & CharFarViewLink.WATER) != 0;
        // It keeps no block: leaves where it says trees, so that the birds find its forests.
        BlockState block = water ? Blocks.WATER.defaultBlockState()
                : (flags & CharFarViewLink.TREES) != 0 ? Blocks.OAK_LEAVES.defaultBlockState() : null;
        return new LodWorld.Surface(top, "", water, block);
    }

    /**
     * The column's blocks. Where it says trees, its height is the top of the leaves: the ground is
     * taken from the nearest columns around without trees, the leaves kept over it and air between,
     * so that a herd walks under the trees rather than on them. Elsewhere the top block alone.
     */
    @Override
    public BlockState @Nullable [] slice(Object world, int x, int z, int bottom, int height) throws Throwable {
        Heights heights = (Heights) world;
        int top = topBlock(heights, x, z);
        if (top == UNKNOWN) return null;
        int flags = heights.flags(x, z);
        boolean water = (flags & CharFarViewLink.WATER) != 0;
        int ground = (flags & CharFarViewLink.TREES) != 0 && !water ? groundUnderTrees(heights, x, z, top) : UNKNOWN;
        BlockState upper = water ? Blocks.WATER.defaultBlockState()
                : ground != UNKNOWN ? Blocks.OAK_LEAVES.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
        // The canopy: a few blocks of leaves down from its top, never lower than two over the ground.
        int canopy = ground == UNKNOWN ? top : Math.max(ground + 2, top - 2);
        BlockState[] slice = new BlockState[height];
        for (int k = 0; k < height; k++) {
            int y = bottom + k;
            BlockState state;
            if (y > top) state = Blocks.AIR.defaultBlockState();
            else if (ground == UNKNOWN) state = y == top ? upper : Blocks.STONE.defaultBlockState();
            else if (y >= canopy) state = upper;
            else if (y > ground) state = Blocks.AIR.defaultBlockState();
            else state = y == ground ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.STONE.defaultBlockState();
            slice[k] = state;
        }
        return slice;
    }

    /** The highest block of a column: its API gives the top face, one over it. {@link #UNKNOWN} when unknown. */
    static int topBlock(Heights heights, int x, int z) throws Throwable {
        int face = heights.height(x, z);
        return face == UNKNOWN ? UNKNOWN : face - 1;
    }

    /**
     * The ground under the trees at a column, whose highest block is {@code top}: the lowest top among the nearest columns without
     * trees or water, looked for along eight directions out to {@link #GROUND_REACH} blocks.
     * {@link #UNKNOWN} when none is found, or when it lies more than {@link #CANOPY_DEPTH} under
     * the leaves (a hill under the forest, or a valley beside it), or less than three blocks.
     */
    static int groundUnderTrees(Heights heights, int x, int z, int top) throws Throwable {
        int ground = UNKNOWN;
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
            for (int step = 2; step <= GROUND_REACH; step += 2) {
                int cx = x + d[0] * step, cz = z + d[1] * step;
                int h = topBlock(heights, cx, cz);
                if (h == UNKNOWN) break;
                int f = heights.flags(cx, cz);
                if ((f & (CharFarViewLink.TREES | CharFarViewLink.WATER)) != 0) continue;
                if (h < top - 2 && h >= top - CANOPY_DEPTH && (ground == UNKNOWN || h < ground)) ground = h;
                break;
            }
        }
        return ground;
    }

    /**
     * Its own walk along the ray, from {@code from} to {@code to}: the first point under the top
     * of a column, trees included. Its answer is a fraction of that stretch.
     */
    @Override
    public double firstHit(Object world, double ax, double ay, double az, double dx, double dy, double dz,
                           double from, double to) throws Throwable {
        if (!(to > from)) return Double.NaN;
        double t = world == API
                ? CharFarViewLink.firstHit(ax + dx * from, ay + dy * from, az + dz * from, ax + dx * to, ay + dy * to, az + dz * to)
                : walk((Heights) world, ax, ay, az, dx, dy, dz, from, to);
        return t < 0 ? Double.NaN : from + t * (to - from);
    }

    /** The same walk on any grid, for the tests: a block a step, the fraction where it first goes under. */
    static double walk(Heights heights, double ax, double ay, double az, double dx, double dy, double dz,
                       double from, double to) throws Throwable {
        for (double t = from; t <= to; t += 1.0) {
            int top = heights.height((int) Math.floor(ax + dx * t), (int) Math.floor(az + dz * t));
            if (top != UNKNOWN && ay + dy * t < top) return (t - from) / (to - from);
        }
        return -1;
    }
}
