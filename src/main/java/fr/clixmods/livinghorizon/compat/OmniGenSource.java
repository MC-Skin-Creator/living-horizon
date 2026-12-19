package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import org.jspecify.annotations.Nullable;

/**
 * OmniGen's far terrain ({@link OmniGenLink}): the voxel columns it keeps of each chunk past the
 * render distance ({@code VoxelLodCache}), runs of blocks from the bottom up, and further out the
 * surface map its far ring and minimap are drawn from ({@code SurfaceMapLayer}), the top block of
 * each column alone. No biome. Its classes are reached by reflection; any change on its side
 * turns this source off for the session instead of crashing.
 *
 * <p>A chunk's columns are in an {@code Entry}: {@code res} cells a side ({@code 16 / res} blocks
 * each, row by row from the north-west corner), each a slice of the run arrays
 * ({@code cellStart}, {@code cellCount}) whose runs go from {@code spanY0} to {@code spanY1},
 * both included, of the block {@code spanBlockId} names in the game's registry. OmniGen puts the
 * entries it has not used for a while to sleep, packed or on disk: only awake ones are read, so
 * that a read never makes it unpack one or read its disk; a sleeping one is read from the surface
 * map instead. The surface map keeps the last region it was asked for in two fields read apart,
 * which two readers at once could mismatch: our reads of it take turns.
 */
final class OmniGenSource implements LodSource {
    private static final String LOD = OmniGenLink.PACKAGE + "lod.";
    /** A column the surface map knows nothing of. */
    static final long UNKNOWN = Long.MIN_VALUE;
    private static final Object SURFACE_LOCK = new Object();

    private boolean ready;
    private volatile boolean broken;
    private volatile @Nullable String failure;
    /** After a failed read, nothing is read until then. */
    private volatile long pausedUntil;

    private MethodHandle entry, awake, res, cellStart, cellCount, spanY0, spanY1, spanBlock;
    private @Nullable MethodHandle surfaceAt;

    /** Columns asked for, those read from its voxels, and those from its surface map. */
    private final AtomicInteger reads = new AtomicInteger(), voxels = new AtomicInteger(), surfaces = new AtomicInteger();

    /** The runs of one column, as OmniGen held them when read. */
    record Runs(int[] y0, int[] y1, int[] blocks, int start, int count) {
    }

    @Override
    public String name() {
        return "OmniGen";
    }

    @Override
    public boolean loaded() {
        return OmniGenLink.installed();
    }

    @Override
    public @Nullable String failure() {
        return failure;
    }

    @Override
    public String details() {
        return reads.get() + " columns read, " + voxels.get() + " from its voxels, " + surfaces.get() + " from its surface map";
    }

    /**
     * Linked, and drawing its terrain: when the player chose Distant Horizons or Voxy for the far
     * terrain, OmniGen draws none, and the next mod of the list is read.
     */
    @Override
    public synchronized boolean available() {
        if (broken || System.nanoTime() < pausedUntil) return false;
        if (!ready) {
            ready = true;
            try {
                if (!OmniGenLink.linked()) throw new IllegalStateException("its classes are not the ones this mod knows");
                link();
            } catch (Throwable e) {
                broken = true;
                failure = "OmniGen found, but not the version this mod knows: " + e;
                LivingHorizonClient.LOGGER.warn("OmniGen found, but not the version this mod knows: its terrain cannot be read", e);
                return false;
            }
        }
        return OmniGenLink.draws(Minecraft.getInstance());
    }

    private void link() throws ReflectiveOperationException {
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        Class<?> cache = Class.forName(LOD + "VoxelLodCache");
        Class<?> type = Class.forName(LOD + "VoxelLodCache$Entry");
        entry = lookup.findStatic(cache, "get", MethodType.methodType(type, int.class, int.class))
                .asType(MethodType.methodType(Object.class, int.class, int.class));
        awake = lookup.findVirtual(type, "isAwake", MethodType.methodType(boolean.class))
                .asType(MethodType.methodType(boolean.class, Object.class));
        res = lookup.findVirtual(type, "res", MethodType.methodType(int.class)).asType(MethodType.methodType(int.class, Object.class));
        cellStart = ints(lookup, type, "cellStart");
        cellCount = ints(lookup, type, "cellCount");
        spanY0 = ints(lookup, type, "spanY0");
        spanY1 = ints(lookup, type, "spanY1");
        spanBlock = ints(lookup, type, "spanBlockId");
        try {
            surfaceAt = lookup.findStatic(Class.forName(LOD + "SurfaceMapLayer"), "surfaceAt",
                    MethodType.methodType(long.class, int.class, int.class, double.class, double.class));
        } catch (ReflectiveOperationException e) {
            surfaceAt = null;
            OmniGenLink.fallback("no surface map: only its voxels are read");
        }
    }

    private static MethodHandle ints(MethodHandles.Lookup lookup, Class<?> type, String name) throws ReflectiveOperationException {
        return lookup.findVirtual(type, name, MethodType.methodType(int[].class)).asType(MethodType.methodType(int[].class, Object.class));
    }

    @Override
    public void clear() {
        // Nothing kept between reads: each read asks OmniGen again.
    }

    @Override
    public void fail(Throwable e) {
        pausedUntil = System.nanoTime() + 20_000_000_000L;
        failure = "OmniGen did not answer as expected: " + e;
        LivingHorizonClient.LOGGER.warn("Reading OmniGen's terrain paused for 20 seconds: it did not answer as expected", e);
    }

    /** A world to read while OmniGen draws one; it holds the player's level alone. */
    @Override
    public @Nullable Object open() {
        return OmniGenLink.draws(Minecraft.getInstance()) ? Boolean.TRUE : null;
    }

    /** The runs of a column from OmniGen's voxels, or null where it holds none awake. */
    private @Nullable Runs runs(int x, int z) throws Throwable {
        Object found = (Object) entry.invokeExact(x >> 4, z >> 4);
        if (found == null || !(boolean) awake.invokeExact(found)) return null;
        int side = (int) res.invokeExact(found);
        int[] starts = (int[]) cellStart.invokeExact(found), counts = (int[]) cellCount.invokeExact(found);
        int[] y0 = (int[]) spanY0.invokeExact(found), y1 = (int[]) spanY1.invokeExact(found);
        int[] blocks = (int[]) spanBlock.invokeExact(found);
        int cell = cell(x, z, side);
        if (cell < 0 || starts == null || counts == null || cell >= starts.length || cell >= counts.length) return null;
        int start = starts[cell], count = counts[cell];
        if (count <= 0 || start < 0 || y0 == null || y1 == null || blocks == null
                || start + count > Math.min(y0.length, Math.min(y1.length, blocks.length))) return null;
        return new Runs(y0, y1, blocks, start, count);
    }

    /** The top of a column from OmniGen's surface map, {@code y << 32 | block}, or {@link #UNKNOWN}. */
    private long surface(int x, int z) throws Throwable {
        MethodHandle handle = surfaceAt;
        if (handle == null) return UNKNOWN;
        double fx = (Math.floorMod(x, 16) + 0.5) / 16.0, fz = (Math.floorMod(z, 16) + 0.5) / 16.0;
        synchronized (SURFACE_LOCK) {
            return (long) handle.invokeExact(x >> 4, z >> 4, fx, fz);
        }
    }

    @Override
    public LodWorld.@Nullable Surface column(Object world, int x, int z) throws Throwable {
        reads.incrementAndGet();
        Runs runs = runs(x, z);
        if (runs != null) {
            int top = top(runs);
            if (top < 0) return null;
            voxels.incrementAndGet();
            return surface(runs.y1[top], block(runs.blocks[top]));
        }
        long packed = surface(x, z);
        if (packed == UNKNOWN) return null;
        surfaces.incrementAndGet();
        return surface((int) (packed >> 32), block((int) packed));
    }

    private static LodWorld.Surface surface(int y, @Nullable BlockState block) {
        boolean water = block != null && block.getFluidState().getType().isSame(Fluids.WATER);
        return new LodWorld.Surface(y, "", water, block);
    }

    /** The column's blocks from its runs, air between them; from its top block alone off the voxels. */
    @Override
    public BlockState @Nullable [] slice(Object world, int x, int z, int bottom, int height) throws Throwable {
        Runs runs = runs(x, z);
        if (runs == null) return LodSource.super.slice(world, x, z, bottom, height);
        BlockState[] slice = new BlockState[height];
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int k = 0; k < height; k++) {
            int run = runAt(runs, bottom + k);
            BlockState state = run < 0 ? null : block(runs.blocks[run]);
            slice[k] = state == null ? air : state;
        }
        return slice;
    }

    /**
     * Walks the ray a block at a time near the eye and in longer steps farther away, and stops
     * inside a run of a column that is not a liquid (on the surface map: under its top block). A
     * column OmniGen does not hold is walked through.
     */
    @Override
    public double firstHit(Object world, double ax, double ay, double az, double dx, double dy, double dz,
                           double from, double to) throws Throwable {
        long column = Long.MIN_VALUE;
        Runs runs = null;
        int top = Integer.MIN_VALUE;
        for (double t = from; t < to; t += Math.max(1.0, Math.min(8.0, t / 48.0))) {
            int x = (int) Math.floor(ax + dx * t);
            int y = (int) Math.floor(ay + dy * t);
            int z = (int) Math.floor(az + dz * t);
            long key = (long) x << 32 | (z & 0xFFFFFFFFL);
            if (key != column) {
                column = key;
                runs = runs(x, z);
                long packed = runs != null ? UNKNOWN : surface(x, z);
                top = packed == UNKNOWN ? Integer.MIN_VALUE : (int) (packed >> 32);
            }
            if (runs != null) {
                int run = runAt(runs, y);
                if (run >= 0) {
                    BlockState state = block(runs.blocks[run]);
                    if (state == null || state.getFluidState().isEmpty()) return t;
                }
            } else if (y <= top) {
                return t;
            }
        }
        return Double.NaN;
    }

    @Override
    public double drawnDistance() {
        return OmniGenLink.drawnDistance(Minecraft.getInstance());
    }

    /** Where its linear fog has reached a fifth of the way, at most as far as it draws. */
    @Override
    public double clearDistance() {
        double drawn = drawnDistance();
        float[] ramp = OmniGenLink.fogRamp();
        if (drawn <= 0 || ramp == null) return drawn;
        return Math.min(drawn, ramp[0] + (ramp[1] - ramp[0]) * 0.2);
    }

    /** A block from its id in the game's registry; null where there is none, or air. */
    private static @Nullable BlockState block(int id) {
        if (id < 0) return null;
        Block block = BuiltInRegistries.BLOCK.byId(id);
        return block == null || block == Blocks.AIR ? null : block.defaultBlockState();
    }

    // --- Without the game, for the tests -------------------------------------------------------

    /** The cell of a chunk's {@code res} by {@code res} grid that holds a column; -1 for a grid of none. */
    static int cell(int x, int z, int res) {
        if (res <= 0 || res > 16) return -1;
        return Math.min(res - 1, Math.floorMod(z, 16) * res / 16) * res + Math.min(res - 1, Math.floorMod(x, 16) * res / 16);
    }

    /** The run of a column whose top is highest, or -1. */
    static int top(Runs runs) {
        int best = -1;
        for (int s = runs.start; s < runs.start + runs.count; s++) {
            if (best < 0 || runs.y1[s] > runs.y1[best]) best = s;
        }
        return best;
    }

    /** The run of a column that holds the height {@code y}, or -1 where it is air. */
    static int runAt(Runs runs, int y) {
        for (int s = runs.start; s < runs.start + runs.count; s++) {
            if (runs.y0[s] <= y && y <= runs.y1[s]) return s;
        }
        return -1;
    }
}
