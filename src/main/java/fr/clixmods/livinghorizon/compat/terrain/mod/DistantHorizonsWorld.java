package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.compat.InstalledMod;
import fr.clixmods.livinghorizon.compat.ModCalls;
import fr.clixmods.livinghorizon.compat.VersionTable;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorld;
import fr.clixmods.livinghorizon.compat.terrain.world.ReflectiveFarWorld;
import fr.clixmods.livinghorizon.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Distant Horizons' world, through its public API ({@code com.seibel.distanthorizons.api}):
 * the column of blocks at a position, and a ray cast through its level-of-detail data.
 * The API is reached by reflection, like Voxy, so that the mod loads without it and any
 * change on its side turns this source off for the session instead of crashing. What changed from
 * version to version is read as the installed one has it: {@link Opacity}, {@link Caches} and
 * {@link DistantHorizonsSections}.
 *
 * <p>Distant Horizons stores coarser data the farther it is, so a column is as precise as
 * the detail level it holds there: good enough for the ground a herd walks on and the
 * hills that hide it.
 */
final class DistantHorizonsWorld extends ReflectiveFarWorld {
    private MethodHandle terrainRepo, worldProxy;
    private MethodHandle worldLoaded, levels, wrapped, columnAt;
    private MethodHandle top, blockOf, biomeOf, clearCache;
    private MethodHandle isAir, isLiquid, biomeName;
    /** What changed from version to version, as the one installed has it. */
    private Opacity opacity;
    private Caches caches;
    /** Its database; null on a version whose own differs, or once a query failed: its columns are read one by one instead. */
    private volatile @Nullable DistantHorizonsSections sections;

    /** Whether a block stops the eye. */
    @FunctionalInterface
    interface Opacity {
        VersionTable<Opacity> VERSIONS = VersionTable.<Opacity>of("opacity")
                .from("3.0.2", mod -> {
                    MethodHandle opacity = MethodHandles.publicLookup()
                            .findVirtual(mod.find(BLOCK), "getOpacity", MethodType.methodType(int.class));
                    return block -> (int) opacity.invoke(block) > 0;
                })
                // Without a word of it: solid blocks and liquids do.
                .older(mod -> {
                    MethodType yes = MethodType.methodType(boolean.class);
                    MethodHandle solid = MethodHandles.publicLookup().findVirtual(mod.find(BLOCK), "isSolid", yes);
                    MethodHandle liquid = MethodHandles.publicLookup().findVirtual(mod.find(BLOCK), "isLiquid", yes);
                    return block -> (boolean) solid.invoke(block) || (boolean) liquid.invoke(block);
                });

        boolean stops(Object block) throws Throwable;
    }

    /** Makes the cache a reader hands to its reads, from its terrain repository; null in a version that has none. */
    @FunctionalInterface
    interface Caches {
        VersionTable<Caches> VERSIONS = VersionTable.<Caches>of("read cache")
                .from("2.4", mod -> {
                    MethodHandle soft = MethodHandles.publicLookup()
                            .findVirtual(mod.find(REPO), "createSoftCache", MethodType.methodType(mod.find(CACHE)));
                    return repo -> soft.invoke(repo);
                })
                .older(mod -> repo -> null);

        @Nullable Object make(Object repo) throws Throwable;
    }

    private static final String REPO = DistantHorizonsLink.API + "interfaces.data.IDhApiTerrainDataRepo",
            CACHE = DistantHorizonsLink.API + "interfaces.data.IDhApiTerrainDataCache",
            BLOCK = DistantHorizonsLink.API + "interfaces.block.IDhApiBlockStateWrapper";

    /**
     * One reader's cache of Distant Horizons' data, for the level it was made for. Distant
     * Horizons' cache keeps an area as it was first read for as long as memory allows: read
     * before Distant Horizons had filled it in (it builds its terrain over minutes in a new
     * world), the area stayed empty, and a mob standing there stayed hidden over terrain in
     * plain view. So the cache is emptied every {@link #RENEW_NANOS}, and soon after a column
     * comes back empty ({@link #MISSED_NANOS}).
     */
    private static final class Cached {
        final Object level;
        final @Nullable Object cache;
        final Era era;
        long emptied = System.nanoTime();
        boolean missed;

        Cached(Object level, @Nullable Object cache, Era era) {
            this.level = level;
            this.cache = cache;
            this.era = era;
        }
    }

    private static final long RENEW_NANOS = 30_000_000_000L, MISSED_NANOS = 2_000_000_000L;

    /**
     * What reads share until the next {@link #clear()}, which starts another: every reader's
     * cache is made again, and the heights read before are forgotten.
     */
    private static final class Era {
        /** The height of the highest block of each column read, and until when it is trusted. */
        final ConcurrentHashMap<Long, Long> tops = new ConcurrentHashMap<>();
        /** What was read of its database. */
        final DistantHorizonsSections.Kept sections = new DistantHorizonsSections.Kept();
    }

    /** A level opened for a read, in the era it was opened in. */
    private record Opened(Object level, Era era) {
    }

    DistantHorizonsWorld() {
        super("Distant Horizons");
    }

    /**
     * The era, and the reads waiting on Distant Horizons. Its reads are not waited for when a
     * world is left, since one can be waiting for the game's thread: a read still running then
     * asks nothing more and keeps nothing ({@link #left}), and {@link #cancel()} calls it off.
     */
    private final ModCalls<Era> calls = new ModCalls<>(new Era());
    /** The last read on this thread was answered "failed" by Distant Horizons, rather than empty. */
    private final ThreadLocal<Boolean> unanswered = ThreadLocal.withInitial(() -> false);

    private final ThreadLocal<Cached> cached = new ThreadLocal<>();

    /** Columns asked for, columns that came back with blocks, and the last thing Distant Horizons said. */
    private final AtomicInteger reads = new AtomicInteger(), found = new AtomicInteger();
    private volatile String lastAnswer = "nothing asked yet";

    @Override
    public String details() {
        DistantHorizonsSections held = sections;
        String database = held == null ? "; its database not read" : "; its database " + held.details();
        return reads.get() + " columns read, " + found.get() + " with blocks; last answer: " + lastAnswer + database;
    }

    /** The data points of a column, or null; counts the answers and keeps the last message. */
    private Object @Nullable [] read(Object repo, Opened opened, int x, int z, Object cache) throws Throwable {
        unanswered.set(false);
        if (!calls.enter(opened.era)) return null;
        Object result;
        try {
            result = columnAt.invoke(repo, opened.level, x, z, cache);
        } catch (Throwable e) {
            // Called off as the world was left (a version that lets the interrupt through).
            if (left(opened)) return null;
            throw e;
        } finally {
            calls.leave();
        }
        // Called off, or answered for a world left since: not counted.
        if (left(opened)) return null;
        reads.incrementAndGet();
        if (result == null) {
            lastAnswer = "null";
            return missed();
        }
        Object message = DistantHorizonsLink.message(result);
        if (!DistantHorizonsLink.success(result)) {
            lastAnswer = "failed: " + message;
            unanswered.set(true);
            return missed();
        }
        Object[] points = (Object[]) DistantHorizonsLink.payload(result);
        if (points == null || points.length == 0) {
            lastAnswer = "empty: " + message;
            return missed();
        }
        found.incrementAndGet();
        lastAnswer = "ok: " + message;
        return points;
    }

    @Override
    public boolean loaded() {
        return Platform.isModLoaded("distanthorizons");
    }

    /** A column without data: this reader's cache may hold its area as it was before Distant Horizons filled it in. */
    private Object @Nullable [] missed() {
        Cached last = cached.get();
        if (last != null) last.missed = true;
        return null;
    }

    @Override
    public void clear() {
        calls.moveOn(new Era());
    }

    /**
     * Distant Horizons shuts its threads down as the player leaves, and a read it had queued
     * then never ends: its reader waited for good, a reader fewer every time a world was left.
     * Interrupted, the wait ends, and Distant Horizons answers that the read was cancelled.
     */
    @Override
    public void cancel() {
        calls.callOff();
    }

    /** A read whose world was left since it was opened: nothing more is asked for it. */
    private boolean left(Opened opened) {
        return opened.era != calls.world();
    }

    private static final long TOP_SECONDS = 90;
    private static final int TOPS_KEPT = 300_000;

    /**
     * The top (exclusive) of the highest solid block of a column, or {@link Integer#MIN_VALUE}
     * where there is none. A line of sight asks about thousands of columns, the same ones again
     * and again, and every read makes Distant Horizons build a block of objects: a column is
     * read once, then remembered for a while.
     */
    private int topOf(Object repo, Opened opened, Object cache, int x, int z) throws Throwable {
        ConcurrentHashMap<Long, Long> tops = opened.era.tops;
        long key = (long) x << 32 | (z & 0xFFFFFFFFL);
        long now = System.currentTimeMillis() / 1000;
        Long known = tops.get(key);
        if (known != null && (known >>> 32) > now) return (int) known.longValue();
        Object[] points = read(repo, opened, x, z, cache);
        int best = Integer.MIN_VALUE;
        if (points != null) {
            for (Object point : points) {
                Object block = blockOf.invoke(point);
                if (block == null || (boolean) isAir.invoke(block) || !opacity.stops(block)) continue;
                best = Math.max(best, (int) top.invoke(point));
            }
        }
        if (tops.size() > TOPS_KEPT) tops.clear();
        tops.put(key, (now + TOP_SECONDS) << 32 | (best & 0xFFFFFFFFL));
        return best;
    }

    /**
     * Distant Horizons' render distance, from its settings through its API, as far as its far
     * fog is still thin: its start and end are fractions of the render distance. 0 with its
     * rendering off or no settings to read.
     */
    @Override
    public double clearDistance() {
        return distance(true);
    }

    /** Distant Horizons' render distance, {@link #clearDistance} without its fog. */
    @Override
    public double drawnDistance() {
        return distance(false);
    }

    private static double distance(boolean clear) {
        try {
            DistantHorizonsConfig.Page graphics = DistantHorizonsConfig.graphics();
            if (graphics == null || !graphics.on("renderingEnabled")) return 0;
            double drawn = graphics.renderDistance();
            if (!clear) return drawn;
            try {
                DistantHorizonsConfig.Page fog = graphics.fog();
                if (!fog.on("enableDhFog")) return drawn * 0.9;
                DistantHorizonsConfig.Page far = fog.farFog();
                double start = far.number("farFogStartDistance"), end = far.number("farFogEndDistance");
                // A little way into the fog, while it is still thin.
                return drawn * Math.max(0.1, Math.min(0.9, start + (end - start) * 0.2));
            } catch (ReflectiveOperationException | RuntimeException e) {
                // A version whose fog settings this does not know: where its fog starts by default.
                return drawn * 0.4;
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 0;
        }
    }

    @Override
    protected boolean link() throws ReflectiveOperationException {
        // Its link says why in the log.
        if (!DistantHorizonsLink.linked()) return false;
        InstalledMod mod = DistantHorizonsLink.mod();
        String api = DistantHorizonsLink.API;
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        Class<?> repo = mod.find(REPO);
        Class<?> proxy = mod.find(api + "interfaces.world.IDhApiWorldProxy");
        Class<?> level = mod.find(api + "interfaces.world.IDhApiLevelWrapper");
        Class<?> cache = mod.find(CACHE);
        Class<?> unsafe = mod.find(api + "interfaces.IDhApiUnsafeWrapper");
        Class<?> result = DistantHorizonsLink.resultType();
        Class<?> point = mod.find(api + "objects.data.DhApiTerrainDataPoint");
        Class<?> block = mod.find(BLOCK);
        Class<?> biome = mod.find(api + "interfaces.block.IDhApiBiomeWrapper");
        // Filled in by Distant Horizons once it has started: read at every use.
        terrainRepo = DistantHorizonsLink.delayed("terrainRepo", repo);
        worldProxy = DistantHorizonsLink.delayed("worldProxy", proxy);
        worldLoaded = lookup.findVirtual(proxy, "worldLoaded", MethodType.methodType(boolean.class));
        levels = lookup.findVirtual(proxy, "getAllLoadedLevelWrappers", MethodType.methodType(Iterable.class));
        wrapped = lookup.findVirtual(unsafe, "getWrappedMcObject", MethodType.methodType(Object.class));
        columnAt = lookup.findVirtual(repo, "getColumnDataAtBlockPos",
                MethodType.methodType(result, level, int.class, int.class, cache));
        clearCache = lookup.findVirtual(cache, "clear", MethodType.methodType(void.class));
        top = lookup.findGetter(point, "topYBlockPos", int.class);
        blockOf = lookup.findGetter(point, "blockStateWrapper", block);
        biomeOf = lookup.findGetter(point, "biomeWrapper", biome);
        isAir = lookup.findVirtual(block, "isAir", MethodType.methodType(boolean.class));
        isLiquid = lookup.findVirtual(block, "isLiquid", MethodType.methodType(boolean.class));
        biomeName = lookup.findVirtual(biome, "getName", MethodType.methodType(String.class));
        opacity = DistantHorizonsLink.choose(Opacity.VERSIONS);
        caches = DistantHorizonsLink.choose(Caches.VERSIONS);
        sections = DistantHorizonsLink.chooseOptional(DistantHorizonsSections.VERSIONS,
                "no look at its database: the ground under distant mobs is read column by column, slowly");
        return true;
    }

    /** The level Distant Horizons holds for the one the player is in; null while it has none. */
    @Override
    public @Nullable Object open() throws Throwable {
        // First of all: a clear() from here on leaves this read behind, whichever level it finds.
        Era era = calls.world();
        // Both are filled in by Distant Horizons once it has started: until then, nothing to read.
        Object proxy = worldProxy.invoke();
        if (proxy == null || terrainRepo.invoke() == null || !(boolean) worldLoaded.invoke(proxy)) return null;
        Level current = Minecraft.getInstance().level;
        if (current == null) return null;
        // In single player Distant Horizons' levels wrap the server's, one per dimension, in no
        // order: never the client's own level. The one of the player's dimension, then; the first
        // one, as before, read another dimension's terrain (the End's void, the Nether's roof).
        Object sameDimension = null;
        for (Object level : (Iterable<?>) levels.invoke(proxy)) {
            Object game = wrapped.invoke(level);
            if (game == current) return new Opened(level, era);
            if (sameDimension == null && game instanceof Level other && other.dimension().equals(current.dimension())) {
                sameDimension = level;
            }
        }
        return sameDimension == null ? null : new Opened(sameDimension, era);
    }

    @Override
    public @Nullable Boolean holds(Object world, int x, int z) throws Throwable {
        DistantHorizonsSections held = sections;
        if (held == null) return null;
        Opened opened = (Opened) world;
        if (left(opened)) return null;
        try {
            Boolean answer = held.holds(opened.era.sections, opened.level, wrapped, x >> 4, z >> 4);
            return left(opened) ? null : answer;
        } catch (Throwable e) {
            // Its database is not what this mod knows: its columns are read instead.
            sections = null;
            DistantHorizonsLink.fallback("its database did not answer as expected, read column by column: " + e);
            LivingHorizonClient.LOGGER.warn("Distant Horizons' database did not answer as expected: its columns are read one by one", e);
            return null;
        }
    }

    @Override
    public FarWorld.@Nullable Surface column(Object world, int x, int z) throws Throwable {
        Opened opened = (Opened) world;
        if (left(opened)) return null;
        Object[] points = read(terrainRepo.invoke(), opened, x, z, cache(opened));
        // Distant Horizons said it could not answer: not the same as a column it holds nothing in.
        if (points == null && unanswered.get()) throw FarWorld.Unanswered.INSTANCE;
        if (points == null) return null;
        Object best = null;
        int bestTop = Integer.MIN_VALUE;
        for (Object point : points) {
            Object block = blockOf.invoke(point);
            if (block == null || (boolean) isAir.invoke(block)) continue;
            int y = (int) top.invoke(point);
            if (y > bestTop) {
                bestTop = y;
                best = point;
            }
        }
        if (best == null) return null;
        Object block = blockOf.invoke(best);
        Object biome = biomeOf.invoke(best);
        String name = biome == null ? "" : biomeId(wrapped.invoke(biome), String.valueOf(biomeName.invoke(biome)));
        BlockState state = wrapped.invoke(block) instanceof BlockState found ? found : null;
        boolean water = state != null ? state.getFluidState().is(FluidTags.WATER) : (boolean) isLiquid.invoke(block);
        // The top of a data point is exclusive: the block itself is the one below.
        return new FarWorld.Surface(bestTop - 1, name, water, state);
    }

    /**
     * A biome's id, {@code minecraft:plains}, from the game's own that Distant Horizons wraps. The name
     * it gives, taken only when that is no biome of the game, is the registry's in every version up to
     * 3.5: {@code minecraft:worldgen/biome}, whatever the biome.
     */
    static String biomeId(@Nullable Object game, String name) {
        Optional<? extends ResourceKey<?>> key = game instanceof Holder<?> holder ? holder.unwrapKey() : Optional.empty();
        if (key.isPresent()) return key.get().identifier().toString();
        return name.endsWith("worldgen/biome") ? "" : name;
    }

    /**
     * A cache of Distant Horizons' data for this thread and level: without one its reads are
     * far slower. A new one when the level is another.
     */
    private @Nullable Object cache(Opened opened) throws Throwable {
        Cached last = cached.get();
        boolean same = last != null && last.level == opened.level && last.era == opened.era;
        long now = System.nanoTime();
        if (same && (last.cache == null || now - last.emptied <= (last.missed ? MISSED_NANOS : RENEW_NANOS))) return last.cache;
        boolean emptied = last != null && last.cache != null && emptied(clearCache, last.cache);
        if (same && emptied) {
            last.emptied = now;
            last.missed = false;
            return last.cache;
        }
        last = new Cached(opened.level, caches.make(terrainRepo.invoke()), opened.era);
        cached.set(last);
        return last.cache;
    }

    /**
     * Empties a cache, or says it could not: up to 3.2 Distant Horizons takes entries out of the map it
     * is walking, which throws now and then. What it holds is softly held, so such a cache is let go.
     */
    static boolean emptied(MethodHandle clear, Object cache) throws Throwable {
        try {
            clear.invoke(cache);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /**
     * Walks the ray a block at a time near the eye and in longer steps farther away, where
     * Distant Horizons' data is coarser, and stops where it goes under the highest block of a
     * column. Caves under a hill do not count: from far away that is all the data tells.
     * Its own {@code raycast} looks at nine columns per block and gives up at the first column
     * without data, which is far too slow and too fragile for rays of hundreds of blocks.
     * A column without data is walked through.
     */
    @Override
    public double firstHit(Object world, double ax, double ay, double az, double dx, double dy, double dz,
                           double from, double to) throws Throwable {
        Opened opened = (Opened) world;
        if (left(opened)) return Double.NaN;
        Object repo = terrainRepo.invoke();
        Object cache = cache(opened);
        long column = Long.MIN_VALUE;
        int height = Integer.MIN_VALUE;
        for (double t = from; t < to; t += Math.clamp(t / 48.0, 1.0, 8.0)) {
            int x = (int) Math.floor(ax + dx * t);
            int y = (int) Math.floor(ay + dy * t);
            int z = (int) Math.floor(az + dz * t);
            long key = (long) x << 32 | (z & 0xFFFFFFFFL);
            if (key != column) {
                column = key;
                height = topOf(repo, opened, cache, x, z);
            }
            // Under the highest block of a column: inside the ground, or a tree on it.
            if (y < height) return t;
        }
        return Double.NaN;
    }
}
