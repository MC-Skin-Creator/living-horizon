package fr.clixmods.livinghorizon.track;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorld;
import fr.clixmods.livinghorizon.render.TargetFps;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.IntConsumer;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * The first animals of the land nobody has explored, foreseen by this client ({@link SeedDraws}),
 * on top of those the server foresees around its players and shares ({@link SeedMobs}).
 *
 * <p>Asked for three ways: by itself, everywhere within <i>Mob Render Distance</i>, so that they
 * stand on the far terrain as Voxy or Distant Horizons draws it; through a spyglass, where the
 * player looks, however far, the middle of the view first and ahead of anything else; and by
 * hand, in a circle of up to {@link #MAX_RADIUS} chunks ({@link #start}, <i>Guess Nearby Mobs</i>).
 *
 * <p>Who works them out: in a world played alone or hosted on LAN, the server in this game
 * ({@link SeedMobs#foresee}), which knows which chunks are generated; on another server, this
 * client, from the seed that server shares when its owner allows it ({@code shareSeed}) and the
 * game's own generator built again ({@link SeedDraws#vanilla}). This client then only knows the
 * chunks it has held itself: those are left out, their real mobs being there. On a server that
 * shares none, or without the mod, this client again, from the biomes and the ground that Voxy or
 * Distant Horizons recorded ({@link RecordedLand}): likely animals, not those of that world. The
 * land there was mostly seen already: only the chunks the server would have sent the animals of are
 * left out, or those it tells about itself ({@link SharedPositions#told}).
 *
 * <p>What is found is kept per chunk in a few numbers a mob ({@link #index}): a scan of a thousand
 * chunks around finds about a million animals. Only the nearest become remembered mobs, as many as
 * <i>Max Mobs</i> lets be drawn ({@link #wanted}). Saved per world and dimension in a file of its
 * own, about ten bytes a mob ({@link #save}); read again in the next game, and in a world played
 * here, those of its chunks generated since are left out.
 *
 * <p>On the game's thread but the work, done on threads of its own.
 */
public final class Foresight {
    public static final int MIN_RADIUS = 4;
    /** The top of the settings slider and the command. */
    public static final int MAX_RADIUS = 1024;
    /** Ticks between two automatic requests, two through the spyglass, two saves. */
    private static final int AUTO_EVERY = 5, SCOPE_EVERY = 4, SAVE_EVERY = 6000;
    /**
     * Chunks in an automatic request; through the spyglass; in one part of a scan, small enough
     * that a scan stops within a second or two and its map fills as it goes.
     */
    private static final int BATCH = 1024, SCOPE_BATCH = 256, SCAN_BATCH = 4096;
    /** A scan this large says in the chat each quarter of the way. */
    private static final int TOLD_FROM = 65536;
    /** What the player sees by itself, asked for first: this far either side of where they look. */
    private static final double VIEW_COS = Math.cos(Math.toRadians(75));
    /** How far the spyglass looks, in chunks, and how wide: about what it shows. */
    private static final int SCOPE_REACH = 256;
    private static final double SCOPE_COS = Math.cos(Math.toRadians(8));
    /** Blocks: how far it foresees by itself when <i>Mob Render Distance</i> has no limit. */
    private static final int UNLIMITED_REACH = 4096;
    /** Longs a mob takes in the index: its id, x and z, then y, kind, variant and age. */
    private static final int LONGS = 4;
    /**
     * The file's first bytes and its layout. Version 2: the same layout, but the animals of a chunk
     * pushed off each other ({@code SeedDraws.apart}). Version 3: dressed for the biome they stand in
     * ({@code SeedDraws.Look}). An older file is foreseen again.
     */
    private static final int MAGIC = 0x4C484653, FILE_VERSION = 3;
    /** Ticks after coming into a world or dimension before a server is taken for one that shares no seed: it says so every five seconds. */
    private static final int SEED_WAIT = 200;
    /**
     * Ticks before the chunks the far terrain had nothing of are asked for again: Voxy and Distant
     * Horizons open their world after the game's and fill it as the player travels. Twice as long
     * each time, up to the second; from the first again once the player is this many chunks away.
     */
    private static final int UNKNOWN_FIRST = 1200, UNKNOWN_LAST = 9600, UNKNOWN_MOVED = 8;
    /**
     * Chunks in a request read from the far terrain: a column each at least, on the readers
     * everything else that asks about the far terrain waits for.
     */
    private static final int RECORDED_BATCH = 256;
    /** As on a server without the mod: no seed, wherever it is played. For the game tests. */
    public static volatile boolean seedless;
    private static final ExecutorService THREAD = thread("Living Horizon foresight (client)", Thread.MIN_PRIORITY);
    /** Where the spyglass looks, never behind a scan. */
    private static final ExecutorService URGENT = thread("Living Horizon foresight (client, urgent)", Thread.NORM_PRIORITY);
    /** A scan by hand: it waits there for each of its parts, worked out on {@link #THREAD}. */
    private static final ExecutorService SCANS = thread("Living Horizon foresight (scan)", Thread.MIN_PRIORITY);
    /** Files read and written, one at a time. */
    private static final ExecutorService FILES = thread("Living Horizon foresight (files)", Thread.MIN_PRIORITY);

    private static ExecutorService thread(String name, int priority) {
        return Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, name);
            thread.setDaemon(true);
            thread.setPriority(priority);
            return thread;
        });
    }

    /** Works out the chunks given. */
    private interface Seer {
        CompletableFuture<RecordedLand.Drawn> foresee(long[] chunks, boolean urgent);
    }

    /** What a seed says: nothing left unknown. */
    private static RecordedLand.Drawn whole(Long2ObjectMap<List<PositionsMessage.Mob>> mobs) {
        return new RecordedLand.Drawn(mobs, new long[0]);
    }

    /** Where the spyglass looks: from the eye, along a line, a few degrees round it. */
    private record Scope(double x, double y, double z, double dx, double dy, double dz) {
        boolean contains(double px, double py, double pz) {
            double vx = px - x, vy = py - y, vz = pz - z;
            double length = Math.sqrt(vx * vx + vy * vy + vz * vz);
            return length > 1 && (vx * dx + vy * dy + vz * dz) / length >= SCOPE_COS;
        }

        /** How close to the line of sight a chunk's middle is across the ground: 1 on it, below {@link #SCOPE_COS} out of view. */
        double across(double px, double pz) {
            double vx = px - x, vz = pz - z;
            double flat = Math.sqrt(dx * dx + dz * dz), length = Math.sqrt(vx * vx + vz * vz);
            if (flat < 1e-3) return length < 64 ? 1 : -1;
            if (length < 24) return 1;
            return (vx * dx + vz * dz) / (length * flat);
        }

        /** The chunk it looks from and the way it looks, to a degree: what {@link #coneChunks} depends on. */
        long key() {
            int yaw = (int) Math.floor(Math.toDegrees(Math.atan2(dz, dx)));
            boolean down = Math.sqrt(dx * dx + dz * dz) < 1e-3;
            return SeedDraws.chunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4) * 31 + (down ? 1000 : yaw);
        }
    }

    /** A scan by hand: under way, or the last one, until the world or dimension changes. */
    private static final class Scan {
        final int radius, centerX, centerZ;
        int chunks, done, mobs, told;
        volatile boolean stopping;
        boolean stopped, finished;

        Scan(int radius, int centerX, int centerZ) {
            this.radius = radius;
            this.centerX = centerX;
            this.centerZ = centerZ;
        }
    }

    /**
     * Where a scan by hand stands, for its map ({@code ui/ProgressMapScreen}): its middle and
     * radius in chunks, the chunks within it and those done (asked for before included), the mobs
     * found, and whether it runs, was stopped or is done.
     */
    public record ScanView(int centerX, int centerZ, int radius, int chunks, int done, int mobs,
                           boolean running, boolean stopped) {
    }

    /** What a file held: the chunks asked for, those with mobs, and the seed their ids come from. */
    record Saved(long seed, Worked worked, Long2ObjectOpenHashMap<long[]> index) {
    }

    private long world = Long.MIN_VALUE;
    private @Nullable String dimension;
    /** Bumped whenever the index changes: what was wanted from it is worked out again then only. */
    private int version;
    /** What {@link #wantingIfChanged} last answered from: the index, where the player was, the spyglass, the settings. */
    private long wantedFrom = Long.MIN_VALUE;
    /** Chunk to its foreseen mobs, {@link #LONGS} longs each; only chunks with some. Never changed once put. */
    private Long2ObjectOpenHashMap<long[]> index = new Long2ObjectOpenHashMap<>();
    /** Chunks asked for already, whatever came of it. */
    private Worked worked = new Worked();
    /** Where {@link #around} left off among them. */
    private final Frontier frontier = new Frontier();
    /** Bumped when the world or dimension changes: what was asked before is dropped as it comes. */
    private int generation;
    private int clock;
    private @Nullable CompletableFuture<?> asking, scoping;
    private @Nullable Scan scan, lastScan;
    private @Nullable Scope scope;
    private @Nullable String sharedKey;
    private SeedDraws.@Nullable Source shared;
    private @Nullable CompletableFuture<SeedDraws.@Nullable Source> building;
    /** The seed the ids are drawn from: needed to write them in a few bytes. Null before any. */
    private @Nullable Long seed;
    /** The folder of this server's files; null before {@link #open}. */
    private @Nullable Path folder;
    private boolean dirty;
    private @Nullable CompletableFuture<@Nullable Saved> loading;
    /** The chunks along the spyglass, middle of the view first, for the way it looked last. */
    private long coneKey = Long.MIN_VALUE;
    private long[] cone = new long[0];
    /** Since which tick this client is in this world and dimension. */
    private int arrived;
    /** Chunks marked as asked for that the far terrain had nothing of: asked for again later, never saved as done. */
    private final LongOpenHashSet unknown = new LongOpenHashSet();
    /** When and where {@link #unknown} was last asked for again, and how long the next time waits. */
    private int unknownAt, unknownWait = UNKNOWN_FIRST;
    private long unknownFrom;
    /** Where the server itself tells every mob, guessed ones too; null where it tells nothing. */
    private PositionsMessage.@Nullable Mobs told;

    // --- Every tick ------------------------------------------------------------------------

    /** @param seenWithin blocks round the player within which this server sends every animal; 0 when not known yet */
    void tick(Minecraft minecraft, ClientLevel level, LocalPlayer self, long world, FarConfig config,
              @Nullable SharedPositions shares, double seenWithin) {
        SharedPositions pack = seedless ? null : shares;
        String here = SharedPositions.dimensionId(level.dimension());
        if (world != this.world || !here.equals(dimension)) reset(world, here);
        clock++;
        if (loading != null && loading.isDone()) restore(minecraft, level, loading.getNow(null));
        Vec3 eye = self.getEyePosition();
        Vec3 look = self.getViewVector(1f);
        scope = config.seedMobs && self.isScoping() ? new Scope(eye.x, eye.y, eye.z, look.x, look.y, look.z) : null;
        boolean seeded = seeded(minecraft, level, pack);
        if (seeded && guessedFromLand()) dropGuesses();
        if (clock % 20 == 0) {
            told = pack == null ? null : pack.told();
            int held = minecraft.options.getEffectiveRenderDistance() + 2;
            // No seed: the land is known already, and a chunk held whose animals were never sent keeps its guess.
            forgetHeld(level, self, held, seeded ? Double.MAX_VALUE : seenWithin);
            if (!seeded) askUnknownAgain(self);
        }
        if (dirty && clock % SAVE_EVERY == 0) save();
        if (!config.seedMobs) return;
        Seer seer = null;
        // Where the spyglass looks: on its own, never waiting for the rest.
        if (scope != null && clock % SCOPE_EVERY == 0 && (scoping == null || scoping.isDone())) {
            long[] chunks = coneRequest(scope);
            if (chunks.length > 0 && (seer = seer(minecraft, level, pack)) != null) scoping = ask(minecraft, seer, chunks, true);
        }
        if (clock % AUTO_EVERY == 0 && (asking == null || asking.isDone())) {
            // From the far terrain, no farther than it is drawn.
            double drawn = seeded ? 0 : FarWorld.drawnDistance();
            int reach = drawn > 0 ? (int) Math.min(reach(config), drawn) : reach(config);
            long[] chunks = around(self.getX(), self.getZ(), look.x, look.z, reach / 16 + 1, seeded ? BATCH : RECORDED_BATCH);
            if (chunks.length > 0 && (seer != null || (seer = seer(minecraft, level, pack)) != null)) {
                asking = ask(minecraft, seer, chunks, false);
            }
        }
    }

    private CompletableFuture<?> ask(Minecraft minecraft, Seer seer, long[] chunks, boolean urgent) {
        for (long chunk : chunks) worked.mark(chunk);
        int asked = generation;
        return seer.foresee(chunks, urgent).whenComplete((found, error) -> minecraft.execute(() -> {
            if (error != null) LivingHorizonClient.LOGGER.debug("Could not foresee the mobs of the chunks around", error);
            if (asked != generation) return;
            if (found != null) take(found);
            // Asked again later: a chunk marked and never worked out would stay empty for good.
            else for (long chunk : chunks) worked.unmark(chunk);
        }));
    }

    /** Another world or dimension: nothing found applies there. What was found is saved, and the new one's read. */
    void reset(long world, @Nullable String dimension) {
        save();
        this.world = world;
        this.dimension = dimension;
        index = new Long2ObjectOpenHashMap<>();
        worked = new Worked();
        generation++;
        version++;
        asking = scoping = null;
        scan = lastScan = null;
        scope = null;
        seed = null;
        dirty = false;
        coneKey = Long.MIN_VALUE;
        arrived = clock;
        unknown.clear();
        unknownWait = UNKNOWN_FIRST;
        told = null;
        Path file = file();
        loading = file == null ? null : CompletableFuture.supplyAsync(() -> read(file, dimension), FILES);
    }

    /** The folder this server's foreseen mobs are saved in: read from the next world or dimension on. */
    void open(Path folder) {
        this.folder = folder;
    }

    /** Leaving the server: what was found is saved. */
    void close() {
        reset(Long.MIN_VALUE, null);
        folder = null;
    }

    /**
     * The chunks this client holds are generated: their real mobs are there, never those foreseen.
     * Only those whose middle is {@code within} so many blocks.
     */
    private void forgetHeld(ClientLevel level, LocalPlayer self, int reach, double within) {
        int cx = self.getBlockX() >> 4, cz = self.getBlockZ() >> 4;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (Math.hypot(((cx + dx) << 4) + 8 - self.getX(), ((cz + dz) << 4) + 8 - self.getZ()) > within) continue;
                if (!level.getChunkSource().hasChunk(cx + dx, cz + dz)) continue;
                long chunk = SeedDraws.chunk(cx + dx, cz + dz);
                if (index.remove(chunk) != null) {
                    dirty = true;
                    version++;
                }
                if (!worked.contains(chunk)) dirty = true;
                worked.mark(chunk);
                unknown.remove(chunk);
            }
        }
    }

    private void take(RecordedLand.Drawn found) {
        for (Long2ObjectMap.Entry<List<PositionsMessage.Mob>> entry : found.mobs().long2ObjectEntrySet()) {
            index.put(entry.getLongKey(), pack(entry.getValue()));
        }
        for (long chunk : found.unknown()) unknown.add(chunk);
        dirty = true;
        if (!found.mobs().isEmpty()) version++;
    }

    /** The chunks the far terrain had nothing of are asked for again, now and then. */
    private void askUnknownAgain(LocalPlayer self) {
        int cx = self.getBlockX() >> 4, cz = self.getBlockZ() >> 4;
        if (unknown.isEmpty()) {
            unknownAt = clock;
            unknownFrom = SeedDraws.chunk(cx, cz);
            return;
        }
        boolean moved = Math.max(Math.abs(SeedDraws.chunkX(unknownFrom) - cx), Math.abs(SeedDraws.chunkZ(unknownFrom) - cz)) >= UNKNOWN_MOVED;
        if (clock - unknownAt < (moved ? UNKNOWN_FIRST : unknownWait)) return;
        unknownWait = moved ? UNKNOWN_FIRST : Math.min(unknownWait * 2, UNKNOWN_LAST);
        unknownAt = clock;
        unknownFrom = SeedDraws.chunk(cx, cz);
        for (long chunk : unknown) worked.unmark(chunk);
        unknown.clear();
    }

    /** Blocks around the player it foresees by itself: as far as mobs are drawn, and a little more. */
    private static int reach(FarConfig config) {
        int most = TargetFps.mobDistance(config);
        return most > 0 ? most + 64 : UNLIMITED_REACH;
    }

    // --- Who works them out ----------------------------------------------------------------

    /**
     * Whether anything can be foreseen here: a world played here, a server sharing its seed for this
     * dimension, or a far terrain that knows its biomes.
     */
    public boolean available(Minecraft minecraft) {
        ClientLevel level = minecraft.level;
        if (level == null) return false;
        return seeded(minecraft, level, seedless ? null : FarPlayerTracker.get().shared()) || recorded(level);
    }

    /** Whether the seed is known here: the first choice, always. */
    private static boolean seeded(Minecraft minecraft, ClientLevel level, @Nullable SharedPositions pack) {
        if (seedless) return false;
        return minecraft.getSingleplayerServer() != null
                || pack != null && ground(pack.seed(), SharedPositions.dimensionId(level.dimension())) != null;
    }

    /** Whether a far-terrain mod tells the biomes here. Under a ceiling the top of a column is that ceiling. */
    private boolean recorded(ClientLevel level) {
        // Foreseen from the seed when this server shared it: better than anything found here.
        return !level.dimensionType().hasCeiling() && FarWorld.knowsBiomes() && (seed == null || guessedFromLand());
    }

    /** From the seed, in a world played here or once a server shares it; or else from the far terrain. */
    private @Nullable Seer seer(Minecraft minecraft, ClientLevel level, @Nullable SharedPositions pack) {
        if (!seeded(minecraft, level, pack)) return recordedSeer(level);
        IntegratedServer server = minecraft.getSingleplayerServer();
        if (server != null) {
            ResourceKey<Level> key = level.dimension();
            seed = server.overworld().getSeed();
            return (chunks, urgent) -> SeedMobs.foresee(server, key, chunks, null, urgent).thenApply(Foresight::whole);
        }
        PositionsMessage.Seed shares = pack == null ? null : pack.seed();
        PositionsMessage.SeedGround ground = ground(shares, SharedPositions.dimensionId(level.dimension()));
        if (shares == null || ground == null) return null;
        String key = shares.seed() + "|" + ground;
        if (!key.equals(sharedKey)) {
            sharedKey = key;
            shared = null;
            long number = shares.seed();
            building = CompletableFuture.supplyAsync(() -> {
                try {
                    return SeedDraws.vanilla(ground.dimension(), number, ground.settings(), ground.biomes(), level,
                            level.dimensionType(), level.registryAccess());
                } catch (RuntimeException e) {
                    LivingHorizonClient.LOGGER.warn("Living Horizon: could not build the generator of {} from the shared seed",
                            ground.dimension(), e);
                    return null;
                }
            }, THREAD);
        }
        if (shared == null && building != null && building.isDone()) shared = building.getNow(null);
        SeedDraws.Source source = shared;
        if (source == null) return null;
        seed = source.seed();
        return (chunks, urgent) -> CompletableFuture.supplyAsync(
                () -> whole(SeedMobs.draw(source, chunks, null, urgent)), urgent ? URGENT : THREAD);
    }

    /** From what Voxy or Distant Horizons recorded, once the server had time to share its seed. */
    private @Nullable Seer recordedSeer(ClientLevel level) {
        if (!recorded(level) || loading != null || clock - arrived < SEED_WAIT) return null;
        long number = RecordedLand.seed(world);
        seed = number;
        RecordedLand.World land = new RecordedLand.World(SharedPositions.dimensionId(level.dimension()), number, level.dimensionType(),
                level.getSeaLevel(), level.dimension() == Level.END, SeedDraws.Tags.of(level.registryAccess()));
        return (chunks, urgent) -> CompletableFuture.supplyAsync(() -> RecordedLand.draw(land, chunks), urgent ? URGENT : THREAD);
    }

    /** Whether what is kept was guessed from the far terrain, with no seed. */
    private boolean guessedFromLand() {
        return seed != null && seed == RecordedLand.seed(world);
    }

    /** The seed is known after all: what was guessed without it goes, for what is foreseen from it. */
    private void dropGuesses() {
        index = new Long2ObjectOpenHashMap<>();
        worked = new Worked();
        unknown.clear();
        generation++;
        version++;
        asking = scoping = null;
        scan = lastScan = null;
        seed = null;
    }

    private static PositionsMessage.@Nullable SeedGround ground(PositionsMessage.@Nullable Seed seed, String dimension) {
        if (seed == null) return null;
        for (PositionsMessage.SeedGround ground : seed.dimensions()) {
            if (ground.dimension().equals(dimension)) return ground;
        }
        return null;
    }

    // --- Where to ask ------------------------------------------------------------------------

    /** What to keep of a chunk while going round the rings. */
    interface Filter {
        boolean keep(int cx, int cz);
    }

    /**
     * The chunks within {@code reach} chunks of a chunk that {@code filter} keeps, ring after ring:
     * the nearest first, with no sorting, and only each ring's edge gone round. {@code most} at most.
     */
    static long[] rings(int cx, int cz, int reach, int most, Filter filter) {
        LongArrayList chunks = new LongArrayList();
        long reachSquared = (long) reach * reach;
        for (int ring = 0; ring <= reach && chunks.size() < most; ring++) {
            int side = ring == 0 ? 1 : 8 * ring;
            for (int step = 0; step < side && chunks.size() < most; step++) {
                int dx, dz;
                if (ring == 0) {
                    dx = 0;
                    dz = 0;
                } else if (step < 2 * ring) {
                    dx = -ring + step;
                    dz = -ring;
                } else if (step < 4 * ring) {
                    dx = ring;
                    dz = -ring + (step - 2 * ring);
                } else if (step < 6 * ring) {
                    dx = ring - (step - 4 * ring);
                    dz = ring;
                } else {
                    dx = -ring;
                    dz = ring - (step - 6 * ring);
                }
                if ((long) dx * dx + (long) dz * dz > reachSquared) continue;
                if (filter.keep(cx + dx, cz + dz)) chunks.add(SeedDraws.chunk(cx + dx, cz + dz));
            }
        }
        return chunks.toLongArray();
    }

    /**
     * Chunks within {@code reach} chunks of a point not asked for yet, {@code most} at most: those
     * the player sees first (where they look, and right round them), then the others, each the
     * nearest first. A wider <i>Mob Render Distance</i> fills in where they look before behind them.
     */
    private long[] around(double x, double z, double lookX, double lookZ, int reach, int most) {
        int cx = Mth.floor(x) >> 4, cz = Mth.floor(z) >> 4;
        double flat = Math.sqrt(lookX * lookX + lookZ * lookZ);
        Filter seen = (a, b) -> {
            double dx = (a << 4) + 8 - x, dz = (b << 4) + 8 - z, length = Math.sqrt(dx * dx + dz * dz);
            return length < 64 || flat < 1e-3 || (dx * lookX + dz * lookZ) / (length * flat) >= VIEW_COS;
        };
        return frontier.next(worked, cx, cz, reach, most, seen);
    }

    /**
     * Where the search for chunks not asked for yet left off. Asked four times a second, it went
     * round every ring from the player out each time, twice: 160 000 chunks looked up at 3500
     * blocks, for good once all of them were asked for, which cost the game's thread more than
     * working the guessed mobs out. It remembers how far from the player every chunk is asked
     * for: nothing nearer is looked up again, from there or from a few chunks on, and nothing at
     * all while the player stays in a chunk with none left.
     */
    static final class Frontier {
        private static final long[] NONE = new long[0];
        /** The chunks marked that the answers below were worked out from, and its count of chunks unmarked then. */
        private @Nullable Object from;
        private long unmarks;
        private int cx, cz, reach;
        /** Every chunk nearer than this many chunks from {@code cx, cz} is asked for. */
        private double done;
        /** Every chunk within reach of {@code cx, cz} is. */
        private boolean nothingLeft;

        long[] next(Worked worked, int cx, int cz, int reach, int most, Filter first) {
            return next(worked::contains, worked, worked.unmarks, cx, cz, reach, most, first);
        }

        /**
         * What {@link Foresight#around} gives: the chunks {@code asked} does not hold within
         * {@code reach} chunks, those {@code first} keeps before the others, each the nearest
         * first, {@code most} at most.
         *
         * @param from    what {@code asked} reads: another one, or more {@code unmarks} of it, and nothing is taken as known
         */
        long[] next(java.util.function.LongPredicate asked, Object from, long unmarks, int cx, int cz, int reach, int most,
                    Filter first) {
            double safe = 0;
            if (from == this.from && unmarks == this.unmarks && reach == this.reach) {
                if (nothingLeft && cx == this.cx && cz == this.cz) return NONE;
                double dx = cx - this.cx, dz = cz - this.cz;
                safe = done - Math.sqrt(dx * dx + dz * dz) - 1e-6;
            }
            double safeSquared = safe > 0 ? safe * safe : -1;
            long reachSquared = (long) reach * reach;
            LongArrayList seen = new LongArrayList(), others = new LongArrayList();
            int firstLeft = -1;
            // A ring lies wholly within the known distance while its corners do.
            walk:
            for (int ring = safe > 0 ? (int) (safe / Math.sqrt(2)) : 0; ring <= reach; ring++) {
                int side = ring == 0 ? 1 : 8 * ring;
                for (int step = 0; step < side; step++) {
                    if (seen.size() >= most) break walk;
                    int dx, dz;
                    if (ring == 0) {
                        dx = 0;
                        dz = 0;
                    } else if (step < 2 * ring) {
                        dx = -ring + step;
                        dz = -ring;
                    } else if (step < 4 * ring) {
                        dx = ring;
                        dz = -ring + (step - 2 * ring);
                    } else if (step < 6 * ring) {
                        dx = ring - (step - 4 * ring);
                        dz = ring;
                    } else {
                        dx = -ring;
                        dz = ring - (step - 6 * ring);
                    }
                    long distance = (long) dx * dx + (long) dz * dz;
                    if (distance > reachSquared || distance < safeSquared) continue;
                    long chunk = SeedDraws.chunk(cx + dx, cz + dz);
                    if (asked.test(chunk)) continue;
                    if (firstLeft < 0) firstLeft = ring;
                    if (first.keep(cx + dx, cz + dz)) seen.add(chunk);
                    else if (others.size() < most) others.add(chunk);
                }
            }
            this.from = from;
            this.unmarks = unmarks;
            this.cx = cx;
            this.cz = cz;
            this.reach = reach;
            // The walk only stops short on a chunk not asked for: none met, every ring was gone round.
            nothingLeft = firstLeft < 0;
            done = nothingLeft ? reach : Math.min(firstLeft, reach);
            int rest = Math.min(others.size(), most - seen.size());
            long[] both = new long[seen.size() + rest];
            seen.getElements(0, both, 0, seen.size());
            others.getElements(0, both, seen.size(), rest);
            return both;
        }
    }

    /**
     * Every chunk the spyglass shows, out to {@link #SCOPE_REACH}: the line of sight first, then
     * wider and wider, each step the nearest first. Worked out again when it looks elsewhere.
     */
    private long[] coneChunks(Scope scope) {
        long key = scope.key();
        if (key == coneKey) return cone;
        int cx = Mth.floor(scope.x()) >> 4, cz = Mth.floor(scope.z()) >> 4;
        double flat = Math.sqrt(scope.dx() * scope.dx() + scope.dz() * scope.dz());
        LongArrayList found = new LongArrayList();
        if (flat < 1e-3) {
            // Straight down: the ground under the player.
            found.addElements(0, rings(cx, cz, 4, Integer.MAX_VALUE, (x, z) -> true));
        } else {
            // Along the line of sight and across it, half a chunk at a time: only the chunks in view.
            double ux = scope.dx() / flat, uz = scope.dz() / flat, ox = scope.x() / 16, oz = scope.z() / 16;
            double tan = Math.tan(Math.acos(SCOPE_COS - 0.01));
            LongOpenHashSet seen = new LongOpenHashSet();
            for (double along = 0; along <= SCOPE_REACH; along += 0.5) {
                double width = along * tan + 1;
                for (double side = -width; side <= width; side += 0.5) {
                    int x = Mth.floor(ox + ux * along - uz * side), z = Mth.floor(oz + uz * along + ux * side);
                    long chunk = SeedDraws.chunk(x, z);
                    if (seen.add(chunk) && scope.across((x << 4) + 8, (z << 4) + 8) >= SCOPE_COS - 0.01) found.add(chunk);
                }
            }
        }
        // In steps of half a degree off the line of sight, each step the nearest first.
        long[] all = found.toLongArray();
        long[] order = new long[all.length];
        for (int i = 0; i < all.length; i++) {
            int x = SeedDraws.chunkX(all[i]), z = SeedDraws.chunkZ(all[i]);
            double cos = Mth.clamp(scope.across((x << 4) + 8, (z << 4) + 8), -1, 1);
            long step = (long) (Math.toDegrees(Math.acos(cos)) * 2);
            long distance = (long) (x - cx) * (x - cx) + (long) (z - cz) * (z - cz);
            order[i] = step << 40 | distance << 20 | i;
        }
        java.util.Arrays.sort(order);
        long[] sorted = new long[all.length];
        for (int i = 0; i < all.length; i++) sorted[i] = all[(int) (order[i] & 0xFFFFF)];
        coneKey = key;
        cone = sorted;
        return sorted;
    }

    /** The next chunks to ask for along the spyglass: those not asked for yet, middle of the view first. */
    private long[] coneRequest(Scope scope) {
        LongArrayList chunks = new LongArrayList();
        for (long chunk : coneChunks(scope)) {
            if (worked.contains(chunk)) continue;
            chunks.add(chunk);
            if (chunks.size() >= SCOPE_BATCH) break;
        }
        return chunks.toLongArray();
    }

    // --- By hand ---------------------------------------------------------------------------

    /**
     * Foresees every chunk within {@code radius} chunks not asked for yet, the nearest first,
     * saying so in the chat: the button of its map ({@code ui/ProgressMapScreen}) and
     * {@code /livinghorizon foresee}. One at a time; {@link #stop} ends it within a part.
     */
    public void start(Minecraft minecraft, int radius) {
        ClientLevel level = minecraft.level;
        LocalPlayer self = minecraft.player;
        if (scan != null) {
            tell(minecraft, Component.translatable("livinghorizon.foresee.running"));
            return;
        }
        Seer seer = level == null || self == null ? null : seer(minecraft, level, FarPlayerTracker.get().shared());
        if (seer == null || !FarConfig.get().seedMobs) {
            tell(minecraft, Component.translatable(level != null && available(minecraft) && !FarConfig.get().seedMobs
                    ? "livinghorizon.foresee.off" : "livinghorizon.foresee.unavailable"));
            return;
        }
        int r = Mth.clamp(radius, MIN_RADIUS, MAX_RADIUS);
        int cx = Mth.floor(self.getX()) >> 4, cz = Mth.floor(self.getZ()) >> 4;
        Scan running = new Scan(r, cx, cz);
        running.chunks = chunksWithin(r);
        running.done = worked.count(cx, cz, r);
        scan = running;
        int asked = generation;
        tell(minecraft, Component.translatable("livinghorizon.foresee.started", r));
        // What was asked for already is left out: a copy, read off the game's thread.
        Worked before = worked.copy();
        int batch = guessedFromLand() ? RECORDED_BATCH : SCAN_BATCH;
        CompletableFuture.runAsync(() -> {
            long[] left = rings(cx, cz, r, Integer.MAX_VALUE, (x, z) -> !before.contains(SeedDraws.chunk(x, z)));
            for (int from = 0; from < left.length; from += batch) {
                if (asked != generation || running.stopping) return;
                long[] part = java.util.Arrays.copyOfRange(left, from, Math.min(left.length, from + batch));
                RecordedLand.Drawn found = seer.foresee(part, false).join();
                int mobs = 0;
                for (List<PositionsMessage.Mob> list : found.mobs().values()) mobs += list.size();
                int counted = mobs;
                minecraft.execute(() -> {
                    if (asked != generation) return;
                    for (long chunk : part) worked.mark(chunk);
                    take(found);
                    running.mobs += counted;
                    running.done += part.length;
                    progress(minecraft, running);
                });
            }
        }, SCANS).whenComplete((done, error) -> minecraft.execute(() -> {
            if (scan == running) scan = null;
            if (asked != generation) return;
            running.finished = true;
            running.stopped = running.stopping;
            lastScan = running;
            if (error != null) {
                LivingHorizonClient.LOGGER.warn("Living Horizon: could not foresee the mobs of the chunks around", error);
                tell(minecraft, Component.translatable("livinghorizon.foresee.failed"));
                return;
            }
            save();
            tell(minecraft, running.stopped
                    ? Component.translatable("livinghorizon.foresee.stopped", running.mobs)
                    : Component.translatable("livinghorizon.foresee.done", running.mobs, running.radius));
        }));
    }

    /** Stops the scan by hand under way, once the part it works on is done. */
    public void stop() {
        Scan running = scan;
        if (running != null) running.stopping = true;
    }

    /** The scan by hand under way, or else the last one in this world and dimension; null before any. */
    public @Nullable ScanView scanView() {
        Scan shown = scan != null ? scan : lastScan;
        if (shown == null) return null;
        return new ScanView(shown.centerX, shown.centerZ, shown.radius, shown.chunks, Math.min(shown.done, shown.chunks),
                shown.mobs, !shown.finished, shown.stopped || shown.stopping && !shown.finished);
    }

    /** Whether a chunk was asked for already (or held by this client): its guessed mobs, if any, are known. */
    public boolean guessed(int cx, int cz) {
        return worked.contains(SeedDraws.chunk(cx, cz));
    }

    /** How many of the chunks within {@code radius} chunks of a chunk were asked for already. */
    public int guessedWithin(int cx, int cz, int radius) {
        return worked.count(cx, cz, radius);
    }

    /** How many chunks are within {@code radius} chunks of one: its middle to theirs, as the scan goes round. */
    public static int chunksWithin(int radius) {
        long r2 = (long) radius * radius;
        int count = 0;
        for (int dx = -radius; dx <= radius; dx++) count += 2 * (int) Math.floor(Math.sqrt(r2 - (long) dx * dx)) + 1;
        return count;
    }

    /** Every quarter of the way, in the chat. */
    private void progress(Minecraft minecraft, Scan running) {
        if (running.chunks < TOLD_FROM) return;
        int quarter = running.done * 4 / Math.max(1, running.chunks);
        if (quarter <= running.told || quarter >= 4) return;
        running.told = quarter;
        tell(minecraft, Component.translatable("livinghorizon.foresee.progress", quarter * 25));
    }

    private static void tell(Minecraft minecraft, Component message) {
        //? if >=26.1 {
        /*if (minecraft.player != null) minecraft.gui.getChat().addClientSystemMessage(message);
        *///?} else {
        if (minecraft.player != null) minecraft.player.displayClientMessage(message, false);
        //?}
    }

    // --- What becomes a remembered mob -------------------------------------------------------

    /**
     * What working the wanted mobs out reads, copied on the game's thread so that another may do
     * it ({@link #wanted}): the chunks' mobs as they were (a chunk's mobs never change once put),
     * where the player and the spyglass were, and the settings.
     */
    record Wanting(Long2ObjectOpenHashMap<long[]> index, String dimension, @Nullable Scope scope, long[] cone,
                   double x, double y, double z, int reach, int most, PositionsMessage.@Nullable Mobs told) {
    }

    /** {@link #index} as {@link #wanting} last copied it, and the {@link #version} it had then. */
    private Long2ObjectOpenHashMap<long[]> copied = new Long2ObjectOpenHashMap<>();
    private int copiedAt = -1;

    /** What {@link #wanted} reads, as it is now. Game's thread. */
    Wanting wanting(double x, double y, double z, FarConfig config) {
        String here = dimension;
        if (!config.seedMobs || here == null || index.isEmpty()) {
            return new Wanting(new Long2ObjectOpenHashMap<>(), "", null, new long[0], x, y, z, 0, 0, null);
        }
        // Copied only when a chunk came or went since: the player walking on reads the same copy.
        if (copiedAt != version) {
            copied = index.clone();
            copiedAt = version;
        }
        Scope seen = scope;
        return new Wanting(copied, here, seen, seen == null ? new long[0] : coneChunks(seen), x, y, z, reach(config),
                TargetFps.most(config, true, Integer.MAX_VALUE), guessedFromLand() ? told : null);
    }

    /**
     * The foreseen mobs worth remembering: those where the spyglass looks, however far, then those
     * within <i>Mob Render Distance</i>; as many as <i>Max Mobs</i> lets be drawn, since no other
     * could be, the nearest of each when there are more, in no order. Any thread: it reads what it
     * is given and nothing else. No mob is unpacked before it is kept, and the nearest are
     * selected, never all sorted: with tens of thousands within reach and a few thousand drawn,
     * unpacking and sorting them all held the game's thread 7 ms a second.
     */
    static List<PositionsMessage.Mob> wanted(Wanting w) {
        if (w.most <= 0 || w.index.isEmpty()) return List.of();
        Found near = new Found(), looked = new Found();
        double reachSquared = (double) w.reach * w.reach;
        int cx = Mth.floor(w.x) >> 4, cz = Mth.floor(w.z) >> 4, r = w.reach / 16 + 1;
        Scope seen = w.scope;
        if (w.index.size() < (2L * r + 1) * (2L * r + 1)) {
            for (Long2ObjectMap.Entry<long[]> entry : w.index.long2ObjectEntrySet()) {
                pick(entry.getValue(), w, reachSquared, seen, near, looked);
            }
        } else {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    long[] mobs = w.index.get(SeedDraws.chunk(cx + dx, cz + dz));
                    if (mobs != null) pick(mobs, w, reachSquared, null, near, looked);
                }
            }
            if (seen != null) {
                for (long chunk : w.cone) {
                    int ax = SeedDraws.chunkX(chunk) - cx, az = SeedDraws.chunkZ(chunk) - cz;
                    if (Math.abs(ax) <= r && Math.abs(az) <= r) continue; // gone through above
                    long[] mobs = w.index.get(chunk);
                    if (mobs != null) pick(mobs, w, 0, seen, near, looked);
                }
            }
        }
        // Those where the spyglass looks first, then the others: the nearest of each when not all fit.
        int most = Math.min(w.most, looked.size + near.size);
        List<PositionsMessage.Mob> wanted = new ArrayList<>(most);
        looked.nearest(most, w.dimension, wanted);
        near.nearest(most - wanted.size(), w.dimension, wanted);
        return wanted;
    }

    /**
     * {@link #wanting}, or null when nothing {@link #wanted} depends on changed since the last
     * call: the index, the chunk the player is in, where the spyglass looks, the settings.
     * Thousands of mobs are then not gone through again for nothing.
     */
    @Nullable Wanting wantingIfChanged(double x, double y, double z, FarConfig config) {
        Scope seen = scope;
        long from = version;
        from = from * 31 + SeedDraws.chunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4);
        from = from * 31 + (seen == null ? 0 : seen.key());
        from = from * 31 + TargetFps.mobDistance(config);
        from = from * 31 + TargetFps.most(config, true, Integer.MAX_VALUE);
        from = from * 31 + (config.seedMobs ? 1 : 0);
        PositionsMessage.Mobs circle = guessedFromLand() ? told : null;
        from = from * 31 + (circle == null ? 0 : SeedDraws.chunk(Mth.floor(circle.x()) >> 4, Mth.floor(circle.z()) >> 4) + 1);
        if (from == wantedFrom) return null;
        wantedFrom = from;
        return wanting(x, y, z, config);
    }

    /** Mobs gone through, each kept as where it is packed and how far it stands across the ground. */
    private static final class Found {
        private long[][] from = new long[256][];
        private int[] at = new int[256];
        private double[] distance = new double[256];
        private int size;

        void add(long[] packed, int place, double far) {
            if (size == at.length) {
                from = java.util.Arrays.copyOf(from, size * 2);
                at = java.util.Arrays.copyOf(at, size * 2);
                distance = java.util.Arrays.copyOf(distance, size * 2);
            }
            from[size] = packed;
            at[size] = place;
            distance[size++] = far;
        }

        /** Unpacks the {@code most} nearest into a list. */
        void nearest(int most, String dimension, List<PositionsMessage.Mob> into) {
            for (int place : ByDistance.nearest(distance, size, most)) into.add(unpack(from[place], at[place], dimension));
        }
    }

    private static void pick(long[] mobs, Wanting w, double reachSquared, @Nullable Scope seen, Found near, Found looked) {
        for (int i = 0; i < mobs.length; i += LONGS) {
            long place = mobs[i + 2];
            double x = Float.intBitsToFloat((int) (place >>> 32)), z = Float.intBitsToFloat((int) place);
            // Guessed without the seed where the server tells its mobs, and those it foresees: its word alone.
            if (w.told != null && w.told.covers(w.dimension, x, z)) continue;
            double dx = x - w.x, dz = z - w.z, far = dx * dx + dz * dz;
            if (seen != null && seen.contains(x, (short) (mobs[i + 3] >>> 48) + 0.5, z)) looked.add(mobs, i, far);
            else if (far <= reachSquared) near.add(mobs, i, far);
        }
    }

    /** Whether a point is where the spyglass looks now: drawn there whatever <i>Mob Render Distance</i> says. */
    public boolean inScope(double x, double y, double z) {
        Scope seen = scope;
        return seen != null && seen.contains(x, y, z);
    }

    /** Foreseen mobs kept, for the debug panel and the game tests. */
    public int size() {
        int mobs = 0;
        for (long[] list : index.values()) mobs += list.length / LONGS;
        return mobs;
    }

    /** What is kept, for the Statistics screen: mobs, chunks with some, chunks asked for, the memory it takes, the folder. */
    public record Stats(int mobs, int chunks, long asked, long bytes, @Nullable Path folder) {
    }

    public Stats stats() {
        int mobs = size();
        long asked = 0;
        for (long[] bits : worked.regions.values()) {
            for (long word : bits) asked += Long.bitCount(word);
        }
        // The longs of each mob, then each chunk's array and its place in the map, then the regions asked for.
        long bytes = (long) mobs * LONGS * 8 + index.size() * 48L + worked.regions.size() * 200L;
        return new Stats(mobs, index.size(), asked, bytes, folder);
    }

    /** Whether a scan by hand is under way. */
    public boolean scanning() {
        return scan != null;
    }

    // --- The index's numbers -----------------------------------------------------------------

    static long[] pack(List<PositionsMessage.Mob> mobs) {
        long[] packed = new long[mobs.size() * LONGS];
        for (int i = 0; i < mobs.size(); i++) {
            PositionsMessage.Mob mob = mobs.get(i);
            pack(packed, i * LONGS, mob.id(), mob.x(), mob.y(), mob.z(), mob.kind(), mob.variant(), mob.baby());
        }
        return packed;
    }

    private static void pack(long[] packed, int at, UUID id, double x, double y, double z, int kind, int variant, boolean baby) {
        packed[at] = id.getMostSignificantBits();
        packed[at + 1] = id.getLeastSignificantBits();
        packed[at + 2] = (long) Float.floatToIntBits((float) x) << 32 | Float.floatToIntBits((float) z) & 0xFFFFFFFFL;
        packed[at + 3] = ((long) Mth.floor(y) & 0xFFFF) << 48 | ((long) kind & 0xFFFF) << 32
                | ((long) variant & 0x7FFFFFFFL) << 1 | (baby ? 1 : 0);
    }

    private static PositionsMessage.Mob unpack(long[] packed, int at, String dimension) {
        long place = packed[at + 2], rest = packed[at + 3];
        double x = Float.intBitsToFloat((int) (place >>> 32)), z = Float.intBitsToFloat((int) place);
        int y = (short) (rest >>> 48);
        int kind = (int) (rest >>> 32) & 0xFFFF;
        int variant = (int) ((rest >>> 1) & 0x7FFFFFFFL);
        return new PositionsMessage.Mob(new UUID(packed[at], packed[at + 1]), x, y, z, kind, dimension,
                (rest & 1) != 0, variant, null);
    }

    /** Chunks asked for, a bit each, in blocks of 32 by 32: a scan of a thousand chunks around takes half a megabyte. */
    static final class Worked {
        private final Long2ObjectOpenHashMap<long[]> regions = new Long2ObjectOpenHashMap<>();
        /** Times a chunk was unmarked: what was known to be marked may no longer be ({@link Frontier}). */
        private long unmarks;

        void mark(long chunk) {
            int cx = SeedDraws.chunkX(chunk), cz = SeedDraws.chunkZ(chunk);
            long[] bits = regions.computeIfAbsent(SeedDraws.chunk(cx >> 5, cz >> 5), key -> new long[16]);
            int i = (cx & 31) + (cz & 31) * 32;
            bits[i >> 6] |= 1L << (i & 63);
        }

        void unmark(long chunk) {
            int cx = SeedDraws.chunkX(chunk), cz = SeedDraws.chunkZ(chunk);
            long[] bits = regions.get(SeedDraws.chunk(cx >> 5, cz >> 5));
            if (bits == null) return;
            int i = (cx & 31) + (cz & 31) * 32;
            bits[i >> 6] &= ~(1L << (i & 63));
            unmarks++;
        }

        /**
         * How many chunks within {@code radius} chunks of one are marked: a block of 32 by 32 wholly
         * inside counted from its bits at once, the others chunk by chunk. Quick enough to ask once a
         * second for a thousand chunks round.
         */
        int count(int cx, int cz, int radius) {
            long r2 = (long) radius * radius;
            int count = 0;
            for (int rx = (cx - radius) >> 5; rx <= (cx + radius) >> 5; rx++) {
                for (int rz = (cz - radius) >> 5; rz <= (cz + radius) >> 5; rz++) {
                    long[] bits = regions.get(SeedDraws.chunk(rx, rz));
                    if (bits == null) continue;
                    int x0 = rx << 5, z0 = rz << 5;
                    // Its farthest corner within the radius: every chunk of it is.
                    long fx = Math.max(Math.abs(x0 - cx), Math.abs(x0 + 31 - cx));
                    long fz = Math.max(Math.abs(z0 - cz), Math.abs(z0 + 31 - cz));
                    if (fx * fx + fz * fz <= r2) {
                        for (long word : bits) count += Long.bitCount(word);
                        continue;
                    }
                    for (int i = 0; i < 1024; i++) {
                        if ((bits[i >> 6] & 1L << (i & 63)) == 0) continue;
                        long dx = x0 + (i & 31) - cx, dz = z0 + (i >> 5) - cz;
                        if (dx * dx + dz * dz <= r2) count++;
                    }
                }
            }
            return count;
        }

        boolean contains(long chunk) {
            int cx = SeedDraws.chunkX(chunk), cz = SeedDraws.chunkZ(chunk);
            long[] bits = regions.get(SeedDraws.chunk(cx >> 5, cz >> 5));
            if (bits == null) return false;
            int i = (cx & 31) + (cz & 31) * 32;
            return (bits[i >> 6] & 1L << (i & 63)) != 0;
        }

        /** Every chunk of the other marked here too. */
        void add(Worked other) {
            for (Long2ObjectMap.Entry<long[]> entry : other.regions.long2ObjectEntrySet()) {
                long[] bits = regions.computeIfAbsent(entry.getLongKey(), key -> new long[16]);
                for (int i = 0; i < 16; i++) bits[i] |= entry.getValue()[i];
            }
        }

        Worked copy() {
            Worked copy = new Worked();
            copy.add(this);
            return copy;
        }
    }

    // --- The file ----------------------------------------------------------------------------

    /** This world and dimension's file; null before {@link #open} or outside a world. */
    private @Nullable Path file() {
        if (folder == null || dimension == null || world == Long.MIN_VALUE) return null;
        return folder.resolve(Long.toHexString(world) + "-" + dimension.replaceAll("[^a-z0-9_.-]", "_") + ".bin");
    }

    /** Written on threads of its own, from a copy: the index's arrays are never changed once put. */
    void save() {
        Path file = file();
        Long known = seed;
        if (!dirty || file == null || known == null) return;
        dirty = false;
        Long2ObjectOpenHashMap<long[]> mobs = new Long2ObjectOpenHashMap<>(index);
        Worked asked = worked.copy();
        for (long chunk : unknown) asked.unmark(chunk);
        String here = dimension;
        long at = world;
        FILES.execute(() -> {
            try {
                Files.createDirectories(file.getParent());
                Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
                try (OutputStream out = Files.newOutputStream(temporary)) {
                    write(out, new Saved(known, asked, mobs), at, here);
                }
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException | RuntimeException e) {
                LivingHorizonClient.LOGGER.warn("Living Horizon: could not save the mobs foreseen in {}", file, e);
            }
        });
    }

    /**
     * The file: its header, the chunks asked for, then per chunk with mobs a few bytes each: its
     * place among the chunk's draws (its id comes again from the seed), where it stands in the
     * chunk to a 256th of a block, its height, kind and age, and its variant. Gzipped.
     */
    static void write(OutputStream to, Saved saved, long world, String dimension) throws IOException {
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(to)))) {
            out.writeInt(MAGIC);
            out.writeInt(FILE_VERSION);
            out.writeLong(world);
            out.writeUTF(dimension);
            out.writeLong(saved.seed());
            out.writeInt(saved.worked().regions.size());
            for (Long2ObjectMap.Entry<long[]> entry : saved.worked().regions.long2ObjectEntrySet()) {
                out.writeLong(entry.getLongKey());
                for (long bits : entry.getValue()) out.writeLong(bits);
            }
            out.writeInt(saved.index().size());
            for (Long2ObjectMap.Entry<long[]> entry : saved.index().long2ObjectEntrySet()) {
                long chunk = entry.getLongKey();
                long[] mobs = entry.getValue();
                int minX = SeedDraws.chunkX(chunk) << 4, minZ = SeedDraws.chunkZ(chunk) << 4;
                out.writeLong(chunk);
                varint(out, mobs.length / LONGS);
                for (int at = 0; at < mobs.length; at += LONGS) {
                    long place = mobs[at + 2], rest = mobs[at + 3];
                    double x = Float.intBitsToFloat((int) (place >>> 32)), z = Float.intBitsToFloat((int) place);
                    varint(out, SeedDraws.index(new UUID(mobs[at], mobs[at + 1])));
                    out.writeShort((int) Math.round((x - minX) * 256));
                    out.writeShort((int) Math.round((z - minZ) * 256));
                    out.writeShort((short) (rest >>> 48));
                    varint(out, ((int) (rest >>> 32) & 0xFFFF) << 1 | (int) (rest & 1));
                    varint(out, (int) ((rest >>> 1) & 0x7FFFFFFFL));
                }
            }
        }
    }

    /** A file written by {@link #write} for this world and dimension; null when there is none, or another's. */
    static @Nullable Saved read(InputStream from, long world, String dimension) throws IOException {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(from)))) {
            if (in.readInt() != MAGIC || in.readInt() != FILE_VERSION) return null;
            if (in.readLong() != world || !in.readUTF().equals(dimension)) return null;
            long seed = in.readLong();
            Worked worked = new Worked();
            for (int regions = in.readInt(); regions > 0; regions--) {
                long[] bits = new long[16];
                long key = in.readLong();
                for (int i = 0; i < 16; i++) bits[i] = in.readLong();
                worked.regions.put(key, bits);
            }
            int chunks = in.readInt();
            Long2ObjectOpenHashMap<long[]> index = new Long2ObjectOpenHashMap<>(chunks);
            for (int c = 0; c < chunks; c++) {
                long chunk = in.readLong();
                int cx = SeedDraws.chunkX(chunk), cz = SeedDraws.chunkZ(chunk);
                long[] mobs = new long[varint(in) * LONGS];
                for (int at = 0; at < mobs.length; at += LONGS) {
                    UUID id = SeedDraws.id(seed, dimension, cx, cz, varint(in));
                    double x = (cx << 4) + in.readUnsignedShort() / 256.0, z = (cz << 4) + in.readUnsignedShort() / 256.0;
                    int y = in.readShort();
                    int kindBaby = varint(in);
                    pack(mobs, at, id, x, y, z, kindBaby >>> 1, varint(in), (kindBaby & 1) != 0);
                }
                index.put(chunk, mobs);
            }
            return new Saved(seed, worked, index);
        }
    }

    private static @Nullable Saved read(Path file, @Nullable String dimension) {
        if (dimension == null || !Files.exists(file)) return null;
        String name = file.getFileName().toString();
        long world;
        try {
            world = Long.parseUnsignedLong(name.substring(0, name.indexOf('-')), 16);
        } catch (RuntimeException e) {
            return null;
        }
        try (InputStream in = Files.newInputStream(file)) {
            return read(in, world, dimension);
        } catch (IOException | RuntimeException e) {
            LivingHorizonClient.LOGGER.warn("Living Horizon: could not read the mobs foreseen in {}", file, e);
            return null;
        }
    }

    /**
     * What a file held, taken in: in a world played here, only the chunks still not generated,
     * which the server says first. Those found since stay as found.
     */
    private void restore(Minecraft minecraft, ClientLevel level, @Nullable Saved saved) {
        loading = null;
        if (saved == null) return;
        if (seed == null) seed = saved.seed();
        else if (seed != saved.seed()) return;
        IntegratedServer server = minecraft.getSingleplayerServer();
        int asked = generation;
        if (server == null) {
            merge(saved, saved.index().keySet().toLongArray());
            return;
        }
        SeedMobs.unexplored(server, level.dimension(), saved.index().keySet().toLongArray())
                .whenComplete((free, error) -> minecraft.execute(() -> {
                    if (asked != generation) return;
                    if (error != null) {
                        LivingHorizonClient.LOGGER.debug("Could not check the chunks of the mobs foreseen before", error);
                        return;
                    }
                    merge(saved, free);
                }));
    }

    private void merge(Saved saved, long[] keep) {
        worked.add(saved.worked());
        for (long chunk : keep) {
            if (!index.containsKey(chunk)) index.put(chunk, saved.index().get(chunk));
        }
        // Chunks generated since: asked for, none to show.
        if (keep.length != saved.index().size()) dirty = true;
        if (keep.length > 0) version++;
    }

    /** <i>Forget All</i>: what was foreseen goes, here and in every file of this server. */
    void forgetAll() {
        version++;
        index = new Long2ObjectOpenHashMap<>();
        worked = new Worked();
        generation++;
        asking = scoping = null;
        scan = lastScan = null;
        loading = null;
        dirty = false;
        coneKey = Long.MIN_VALUE;
        unknown.clear();
        Path files = folder;
        if (files == null) return;
        FILES.execute(() -> {
            if (!Files.isDirectory(files)) return;
            try (Stream<Path> list = Files.list(files)) {
                for (Path file : list.toList()) Files.deleteIfExists(file);
            } catch (IOException e) {
                LivingHorizonClient.LOGGER.warn("Living Horizon: could not delete the mobs foreseen in {}", files, e);
            }
        });
    }

    private static void varint(DataOutputStream out, int value) throws IOException {
        while ((value & ~0x7F) != 0) {
            out.writeByte(value & 0x7F | 0x80);
            value >>>= 7;
        }
        out.writeByte(value);
    }

    private static int varint(DataInputStream in) throws IOException {
        int value = 0;
        for (int shift = 0; shift < 35; shift += 7) {
            int b = in.readUnsignedByte();
            value |= (b & 0x7F) << shift;
            if ((b & 0x80) == 0) return value;
        }
        throw new IOException("varint too long");
    }
}
