package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.compat.InstalledMod;
import fr.clixmods.livinghorizon.compat.Links;
import fr.clixmods.livinghorizon.compat.VersionTable;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Distant Horizons keeps its terrain in a database, by sections of 64 by 64 blocks (4 by 4
 * chunks), with how far each column was generated. Which sections exist, and which of their
 * columns hold terrain, is one small query a section, where reading a column through its API
 * loads or builds the whole section's terrain (a quarter of a second each, measured). Not
 * called off as a world is left: it never waits for Distant Horizons' threads, and an
 * interrupt could close its database. Not API.
 */
final class DistantHorizonsSections {
    /** The coarsest detail kept by the versions that leave the holes of a section as they are: 15 up to 3.2, 14 up to 3.4.1. */
    private static final int COARSEST_LEAVING_HOLES = 15;

    /** Before 2.4 its database is not reached: its columns are read one by one. */
    static final VersionTable<DistantHorizonsSections> VERSIONS = VersionTable.<DistantHorizonsSections>of("terrain held")
            // It keeps them far coarser too, by which it is known.
            .from("3.5.0", mod -> {
                DistantHorizonsSections sections = new DistantHorizonsSections(mod, Holes.FILLED);
                return sections.coarsest > COARSEST_LEAVING_HOLES ? sections : null;
            })
            .from("2.4", mod -> new DistantHorizonsSections(mod, Holes.LEFT));

    /** What is drawn in the holes of a section still being generated. */
    enum Holes {
        /** From 3.5.0: a coarser section, until they are. */
        FILLED,
        /** Before: nothing. The finest section that exists is drawn alone, and a mob over one of its holes is over the void. */
        LEFT
    }

    private static final long HELD_NANOS = 2_000_000_000L;
    private static final int SECTIONS_KEPT = 50_000;
    /** The columns of a section, 64 by 64 at every detail. */
    private static final int COLUMNS = 64 * 64;
    /** The 16 chunks of a 64-block section, a bit each. */
    private static final long ALL_CHUNKS = 0xFFFFL;
    /** Coarser sections kept, 4 kB each at most. */
    private static final int COARSE_KEPT = 2_000;

    private final Holes holes;
    /** The detail of its coarsest sections, as it says it: 15 or 14 (16 384 blocks across) up to 3.4.1, 26 from 3.5.0. */
    private final int coarsest;
    private final MethodHandle dhWorld, loadedLevels, levelWrapper, dataProvider, providerRepo, sectionAt, newBytes, bytesOf,
            generationSteps;
    private final @Nullable MethodHandle timestampAt;
    /** Sections asked of its database, and those holding at least one chunk. */
    private final AtomicInteger asked = new AtomicInteger(), held = new AtomicInteger();

    /** What was read, for as long as the world is the same. */
    static final class Kept {
        /** Which chunks of each section it holds ({@link #holds}), and when that was read. */
        private final ConcurrentHashMap<Long, long[]> held = new ConcurrentHashMap<>();
        /** Its coarser sections, shared by many 64-block ones ({@link #coarseSteps}). */
        private final ConcurrentHashMap<Long, Steps> coarse = new ConcurrentHashMap<>();
        /** The database of the level last asked about, and that level. */
        private volatile @Nullable Database database;
    }

    private record Database(Object level, Object repo) {
    }

    /** How far each column of a section was generated ({@code x * 64 + z}, 0 never), empty where there is no such section, and when it was read. */
    private record Steps(byte[] columns, long readAt) {
    }

    private DistantHorizonsSections(InstalledMod mod, Holes holes) throws ReflectiveOperationException {
        this.holes = holes;
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        String core = DistantHorizonsLink.CORE;
        Class<?> shared = mod.find(core + "api.internal.SharedApi");
        Class<?> world = mod.find(core + "world.IDhWorld");
        Class<?> level = mod.find(core + "level.IDhLevel");
        Class<?> wrapper = mod.find(core + "wrapperInterfaces.world.ILevelWrapper");
        Class<?> provider = mod.find(core + "file.fullDatafile.V2.FullDataSourceProviderV2");
        Class<?> repo = mod.find(core + "sql.repo.FullDataSourceV2Repo");
        Class<?> section = mod.find(core + "pos.DhSectionPos");
        Class<?> bytes = Class.forName("it.unimi.dsi.fastutil.bytes.ByteArrayList", true, repo.getClassLoader());
        dhWorld = lookup.findStatic(shared, "getAbstractDhWorld", MethodType.methodType(mod.find(core + "world.AbstractDhWorld")));
        loadedLevels = lookup.findVirtual(world, "getAllLoadedLevels", MethodType.methodType(Iterable.class));
        levelWrapper = lookup.findVirtual(level, "getLevelWrapper", MethodType.methodType(wrapper));
        dataProvider = lookup.findVirtual(level, "getFullDataProvider", MethodType.methodType(provider));
        providerRepo = lookup.findGetter(provider, "repo", repo);
        sectionAt = lookup.findStatic(section, "encode", MethodType.methodType(long.class, byte.class, int.class, int.class));
        newBytes = lookup.findConstructor(bytes, MethodType.methodType(void.class));
        bytesOf = lookup.findVirtual(bytes, "toByteArray", MethodType.methodType(byte[].class));
        timestampAt = Links.optional(lookup, repo, "getTimestampForPos", MethodType.methodType(Long.class, long.class));
        Field root = Links.optionalField(provider, "ROOT_SECTION_DETAIL_LEVEL");
        coarsest = root == null ? 14 : root.getByte(null);
        generationSteps = lookup.findVirtual(repo, "getColumnGenerationStepForPos", MethodType.methodType(void.class, long.class, bytes));
    }

    /** For {@code /livinghorizon lod}. */
    String details() {
        return "asked about " + asked.get() + " sections, " + held.get() + " with terrain";
    }

    /** Whether a chunk of a level holds terrain; null where the database cannot tell. {@code wrapped} gives the game's level of a wrapper. */
    @Nullable Boolean holds(Kept kept, Object level, MethodHandle wrapped, int cx, int cz) throws Throwable {
        long key = (long) (cx >> 2) << 32 | ((cz >> 2) & 0xFFFFFFFFL);
        long now = System.nanoTime();
        long[] known = kept.held.get(key);
        if (known == null || now - known[1] > HELD_NANOS) {
            Long mask = chunksHeld(kept, level, wrapped, cx >> 2, cz >> 2);
            if (mask == null) return null;
            if (kept.held.size() > SECTIONS_KEPT) kept.held.clear();
            kept.held.put(key, known = new long[]{mask, now});
        }
        return (known[0] >> ((cx & 3) * 4 + (cz & 3)) & 1) != 0;
    }

    /**
     * The chunks of a section that hold terrain, a bit each ({@code x * 4 + z} within the
     * section); 0 where the database has no such section, null where it cannot tell.
     */
    private @Nullable Long chunksHeld(Kept kept, Object level, MethodHandle wrapped, int sx, int sz) throws Throwable {
        Object repo = repoOf(kept, level, wrapped);
        if (repo == null) return null;
        long section = (long) sectionAt.invoke((byte) 6, sx, sz);
        byte[] generated = steps(repo, section);
        // No steps: no such section, unless a row without them (cannot tell, then).
        if (generated.length == 0 && timestampAt != null && timestampAt.invoke(repo, section) != null) return null;
        if (generated.length != 0 && generated.length != COLUMNS) return null;
        long mask = withCoarser(generated, sx, sz, coarsest, holes,
                (detail, x, z) -> coarseSteps(repo, kept, (long) sectionAt.invoke((byte) detail, x, z)));
        if (mask != 0) held.incrementAndGet();
        return mask;
    }

    /** The columns of the section of a detail level at a place, in sections of that level, as {@link #steps}. */
    interface Coarse {
        byte[] at(int detail, int x, int z) throws Throwable;
    }

    /**
     * The chunks of a 64-block section held at the finest ({@code finest}, empty where there is no
     * such section), or in its coarser sections. Far off, Distant Horizons often keeps only coarser
     * ones (generated there at a lower detail): 128 blocks and up, each column standing for several
     * blocks. Read at the finest alone, all of its far terrain read as void (the End's islands past
     * 1300 m).
     */
    static long withCoarser(byte[] finest, int sx, int sz, int coarsest, Holes holes, Coarse sections) throws Throwable {
        boolean found = finest.length == COLUMNS;
        long mask = found ? sectionMask(finest, sx, sz, 0) : 0;
        for (int detail = 7; detail <= coarsest && mask != ALL_CHUNKS && (holes == Holes.FILLED || !found); detail++) {
            int shift = detail - 6;
            byte[] generated = sections.at(detail, sx >> shift, sz >> shift);
            if (generated.length != COLUMNS) continue;
            found = true;
            mask |= sectionMask(generated, sx, sz, shift);
        }
        return mask;
    }

    /** How far each column of a section was generated, from its database: empty where it has no such section. */
    private byte[] steps(Object repo, long section) throws Throwable {
        Object list = newBytes.invoke();
        generationSteps.invoke(repo, section, list);
        asked.incrementAndGet();
        return (byte[]) bytesOf.invoke(list);
    }

    /** {@link #steps} of a coarser section, kept for {@link #HELD_NANOS}: thousands of 64-block sections ask for the same ones. */
    private byte[] coarseSteps(Object repo, Kept kept, long section) throws Throwable {
        long now = System.nanoTime();
        Steps known = kept.coarse.get(section);
        if (known == null || now - known.readAt > HELD_NANOS) {
            if (kept.coarse.size() > COARSE_KEPT) kept.coarse.clear();
            kept.coarse.put(section, known = new Steps(steps(repo, section), now));
        }
        return known.columns;
    }

    /**
     * The chunks of the 64-block section {@code (sx, sz)} held in a section {@code shift} detail
     * levels coarser (0: that section itself), from its columns' generation steps ({@code x * 64 + z},
     * 0 never generated): a bit each, {@code x * 4 + z}. A column covers 2^shift blocks. Up to a
     * shift of 6 the 64-block section is {@code 64 >> shift} columns from a corner; past it, it lies
     * within a single column, which Distant Horizons only marks once all of it is generated.
     */
    static long sectionMask(byte[] generated, int sx, int sz, int shift) {
        if (shift > 6) {
            int x = sx >> (shift - 6) & 63, z = sz >> (shift - 6) & 63;
            return generated[x * 64 + z] != 0 ? ALL_CHUNKS : 0L;
        }
        int span = 64 >> shift, fromX = (sx & ((1 << shift) - 1)) * span, fromZ = (sz & ((1 << shift) - 1)) * span;
        // A chunk's 16 blocks, as columns of that section: one at least.
        int cols = Math.max(1, 16 >> shift);
        long mask = 0;
        for (int chunk = 0; chunk < 16; chunk++) {
            int x0 = fromX + ((chunk >> 2) * 16 >> shift), z0 = fromZ + ((chunk & 3) * 16 >> shift);
            search:
            for (int i = 0; i < cols; i++) {
                for (int j = 0; j < cols; j++) {
                    if (generated[(x0 + i) * 64 + z0 + j] != 0) {
                        mask |= 1L << chunk;
                        break search;
                    }
                }
            }
        }
        return mask;
    }

    /** The database of the level read, found among Distant Horizons' levels by its wrapper. */
    private @Nullable Object repoOf(Kept kept, Object asked, MethodHandle wrapped) throws Throwable {
        Database database = kept.database;
        if (database != null && database.level == asked) return database.repo;
        Object world = dhWorld.invoke();
        if (world == null) return null;
        Object game = wrapped.invoke(asked);
        for (Object level : (Iterable<?>) loadedLevels.invoke(world)) {
            Object wrapper = levelWrapper.invoke(level);
            if (wrapper == null) continue;
            if (wrapper == asked || game != null && wrapped.invoke(wrapper) == game) {
                Object repo = providerRepo.invoke(dataProvider.invoke(level));
                if (repo == null) return null;
                kept.database = new Database(asked, repo);
                return repo;
            }
        }
        return null;
    }
}
