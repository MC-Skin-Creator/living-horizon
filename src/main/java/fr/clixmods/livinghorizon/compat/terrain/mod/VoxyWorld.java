package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.compat.terrain.world.FarWorld;
import fr.clixmods.livinghorizon.compat.terrain.world.ReflectiveFarWorld;
import fr.clixmods.livinghorizon.platform.Platform;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Voxy's world, one block per voxel, in sections of 32 blocks a side at level 0. Voxy has
 * no API for this: its classes are reached by reflection ({@link VoxySections}) so that the mod still loads
 * without it, and a version this mod does not know turns this source off for the session.
 */
final class VoxyWorld extends ReflectiveFarWorld {
    private static final double STEP = 0.75;
    /** Sections each reader keeps acquired between reads: 256 KiB each in Voxy's memory. */
    private static final int CACHED_SECTIONS = 96;
    /** A section Voxy did not have is asked for again after this long: it may have it by then. */
    private static final long MISS_NANOS = 2_000_000_000L;

    /** Where Voxy had nothing, and since when. */
    private record Miss(long at) {
    }

    private VoxySections sections;
    /** The world Voxy closes, or closed last: read no more, though its renderer may still give it. */
    private volatile WeakReference<Object> closed = new WeakReference<>(null);

    VoxyWorld() {
        super("Voxy");
    }

    @Override
    public boolean loaded() {
        return Platform.isModLoaded("voxy");
    }

    @Override
    protected boolean link() throws ReflectiveOperationException {
        if (!VoxyLink.linked()) return false;
        sections = VoxyLink.choose(VoxySections.VERSIONS);
        return true;
    }

    /**
     * Every section held is let go now, whatever thread holds it: Voxy waits for them before
     * it closes its world, and a reader only lets go at its next read - which never comes
     * once the world is left. Called with no read running.
     */
    @Override
    public void clear() {
        generation++;
        if (!working()) return;
        for (Cache cache : ALL_CACHES) releaseAll(cache);
    }

    /** Each reader keeps its sections between reads: {@link #clear()} waits for the reads to end. */
    @Override
    public boolean keepsBetweenReads() {
        return true;
    }

    /** Its world is let go for good: no read opens it again, however long Voxy takes to close it. */
    @Override
    public void closing() {
        if (!working()) return;
        try {
            Object from = VoxyLink.renderer().now();
            if (from != null) closed = new WeakReference<>(VoxyLink.renderer().world(from));
        } catch (Throwable e) {
            fail(e);
        }
    }

    /** One reader's sections, for one world; a {@link Miss} where Voxy had none. */
    private static final class Cache {
        final LinkedHashMap<Long, Object> sections = new LinkedHashMap<>(128, 0.75f, true);
        @Nullable Object world;
        int generation;
    }

    /** Every reader's cache, so that they can all be emptied from the game's thread. */
    private final Set<Cache> ALL_CACHES = ConcurrentHashMap.newKeySet();
    private final ThreadLocal<Cache> CACHES = ThreadLocal.withInitial(() -> {
        Cache cache = new Cache();
        ALL_CACHES.add(cache);
        return cache;
    });
    /** Bumped when the world changes: every reader lets go of what it holds at its next read. */
    private volatile int generation;

    @Override
    public FarWorld.@Nullable Surface column(Object world, int x, int z) throws Throwable {
        Object types = sections.types(world);
        for (int y = 319; y >= -64; y--) {
            long[] voxels = section(world, x >> 5, y >> 5, z >> 5,
                    ((long) (x >> 5) & 0xFFFFFFL) | ((long) (z >> 5) & 0xFFFFFFL) << 24 | ((long) (y >> 5) & 0xFFL) << 48);
            if (voxels == null) {
                y -= y & 31; // a whole empty section: on to the one below
                continue;
            }
            long id = voxels[(y & 31) << 10 | (z & 31) << 5 | (x & 31)];
            if (sections.air(id)) continue;
            BlockState state = sections.block(types, id);
            return new FarWorld.Surface(y, sections.biome(types, id), state != null && state.getFluidState().is(FluidTags.WATER), state);
        }
        return null;
    }

    /** How far its terrain is seen clear of its fog; 0 with its rendering off, or in a version whose settings are not known. */
    @Override
    public double clearDistance() {
        return distance(true);
    }

    /** Voxy's render distance, {@link #clearDistance} without its fog. */
    @Override
    public double drawnDistance() {
        return distance(false);
    }

    private static double distance(boolean clear) {
        VoxySettings settings = VoxyLink.settings();
        try {
            return settings == null ? 0 : clear ? settings.clear() : settings.drawn();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 0;
        }
    }

    /** Voxy's world for this reader, after letting go of what it held for another one. */
    @Override
    public @Nullable Object open() throws Throwable {
        Object from = VoxyLink.renderer().now();
        if (from == null) return null;
        Object world = VoxyLink.renderer().world(from);
        if (world == null || closed.refersTo(world) || !sections.live(world)) return null;
        Cache cache = CACHES.get();
        if (world != cache.world || cache.generation != generation) {
            releaseAll(cache);
            cache.world = world;
            cache.generation = generation;
        }
        return world;
    }

    /** Distance to the first opaque voxel along a unit direction, between two distances; NaN if none. */
    @Override
    public double firstHit(Object world, double ax, double ay, double az, double dx, double dy, double dz,
                                   double from, double to) throws Throwable {
        Object types = sections.types(world);
        long key = Long.MIN_VALUE;
        long[] voxels = null;
        for (double t = from; t < to; t += STEP) {
            int x = (int) Math.floor(ax + dx * t);
            int y = (int) Math.floor(ay + dy * t);
            int z = (int) Math.floor(az + dz * t);
            long k = ((long) (x >> 5) & 0xFFFFFFL) | ((long) (z >> 5) & 0xFFFFFFL) << 24 | ((long) (y >> 5) & 0xFFL) << 48;
            if (k != key) {
                key = k;
                voxels = section(world, x >> 5, y >> 5, z >> 5, k);
            }
            if (voxels == null) continue;
            long id = voxels[(y & 31) << 10 | (z & 31) << 5 | (x & 31)];
            if (!sections.air(id) && sections.opaque(types, id)) return t;
        }
        return Double.NaN;
    }

    /** Every block of the slice, as Voxy keeps them: plants, paths and fences included. */
    @Override
    public BlockState @Nullable [] slice(Object world, int x, int z, int bottom, int height) throws Throwable {
        Object types = sections.types(world);
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState[] slice = new BlockState[height];
        boolean any = false;
        for (int k = 0; k < height; k++) {
            int y = bottom + k;
            long[] voxels = section(world, x >> 5, y >> 5, z >> 5,
                    ((long) (x >> 5) & 0xFFFFFFL) | ((long) (z >> 5) & 0xFFFFFFL) << 24 | ((long) (y >> 5) & 0xFFL) << 48);
            slice[k] = air;
            if (voxels == null) continue;
            any = true;
            long id = voxels[(y & 31) << 10 | (z & 31) << 5 | (x & 31)];
            if (sections.air(id)) continue;
            BlockState state = sections.block(types, id);
            if (state != null) slice[k] = state;
        }
        return any ? slice : null;
    }

    /** A level 0 section's voxels, from this reader's cache or from Voxy; null where Voxy has nothing. */
    private long @Nullable [] section(Object world, int sx, int sy, int sz, long key) throws Throwable {
        LinkedHashMap<Long, Object> held = CACHES.get().sections;
        Object section = held.get(key);
        if (section == null || section instanceof Miss miss && System.nanoTime() - miss.at() > MISS_NANOS) {
            section = sections.acquire(world, sx, sy, sz);
            if (section == null) section = new Miss(System.nanoTime());
            held.put(key, section);
            if (held.size() > CACHED_SECTIONS) {
                Iterator<Map.Entry<Long, Object>> oldest = held.entrySet().iterator();
                Object evicted = oldest.next().getValue();
                oldest.remove();
                if (!(evicted instanceof Miss)) sections.release(evicted);
            }
        }
        return section instanceof Miss ? null : sections.voxels(section);
    }

    private void releaseAll(Cache cache) {
        try {
            for (Object section : cache.sections.values()) {
                if (!(section instanceof Miss)) sections.release(section);
            }
        } catch (Throwable e) {
            fail(e);
        }
        cache.sections.clear();
        cache.world = null;
    }
}
