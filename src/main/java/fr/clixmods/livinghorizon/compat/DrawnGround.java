package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.render.CullBox;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Whether terrain is drawn under a distant mob, for {@link FarConfig#onlyOverTerrain}: the
 * game's own chunk, or the far world's terrain (Voxy, Distant Horizons or Lodistance). A mob remembered
 * where neither draws anything yet would stand in the void.
 *
 * <p>Chunks the game holds within its render distance are answered at once. The others are
 * asked of the far world a chunk at a time, in one read per frame, off the game's thread. A
 * chunk found empty is asked again, later and later, since the far world fills in as it loads;
 * one found with terrain stays so until the world changes.
 *
 * <p>Never a blink: a mob is hidden only on a "no terrain" answer. While its chunk has no
 * answer yet, it stays as it was the frame before ({@link Decisions}), so a mob walking out of
 * the game's chunks never drops out while the far world is asked. And the far world is asked
 * ahead, about the game's chunks along the edge of its render distance, before mobs or the
 * edge cross them.
 */
public final class DrawnGround {
    /** The first wait before a chunk found empty is asked again, and the longest. */
    private static final long RETRY_NANOS = 1_000_000_000L, RETRY_MAX_NANOS = 10_000_000_000L;
    /**
     * Chunks asked in one read, and waiting to be: a read answers all its chunks at its end, and
     * one of thousands of columns (as many guessed mobs ask) kept every mob waiting, hidden, for
     * seconds. The mobs drawn first, the nearest, ask first.
     */
    private static final int BATCH = 256;
    /** A read is on its way since then: the next waits for it, 30 s at most (a read that never came back). */
    private static volatile boolean reading;
    private static volatile long readingSince;
    private static final long READ_STUCK_NANOS = 30_000_000_000L;
    /** The least time between two calls asking every chunk found empty again. */
    private static final long REVISIT_NANOS = 1_000_000_000L;
    /**
     * Chunks whose answer is kept; past that, the farthest half from the camera is forgotten.
     * Thousands of guessed mobs ask about as many chunks: forgetting them all at once hid every
     * mob again, and asked it all over again.
     */
    private static final int CHUNKS_KEPT = 100_000;
    /** Chunks from the edge of the game's render distance asked of the far world ahead. */
    private static final int AHEAD = 3;

    /** What is known of a chunk. */
    enum Answer { TERRAIN, VOID, UNKNOWN }

    /** What is known of one chunk; written by the reader threads, read by the game's. */
    private static final class Chunk {
        /** Where it is, packed ({@link ChunkKey#pack}). */
        final long key;
        volatile boolean ground;
        volatile boolean asking;
        volatile long next;
        volatile int misses;

        Chunk(long key) {
            this.key = key;
            // Found with terrain before, in this game or an earlier one: never asked again.
            ground = GroundMemory.has(key);
        }

        Answer answer() {
            return ground ? Answer.TERRAIN : misses > 0 ? Answer.VOID : Answer.UNKNOWN;
        }
    }

    /** By their {@link ChunkKey#hashed} keys. */
    private static final ConcurrentHashMap<Long, Chunk> CHUNKS = new ConcurrentHashMap<>();
    /** Asked this frame: the chunk and the column of the mob that asked. */
    private static final List<Chunk> ASKED = new ArrayList<>();
    private static int[] askedX = new int[64], askedZ = new int[64];
    private static final Decisions DECISIONS = new Decisions();

    /**
     * A chunk found empty turned out to hold terrain: the far world is filling in (Distant
     * Horizons answers "nothing" for a while as a world opens), and every chunk found empty is
     * asked again at once rather than after its wait.
     */
    private static volatile boolean revisit;
    private static long revisitedAt = Long.MIN_VALUE;

    private static double farDrawn;
    private static long farDrawnAt = Long.MIN_VALUE;

    /**
     * The chunks last looked up, by a few bits of their key: the same few chunks are asked about
     * for each of a thousand mobs a frame, and a lookup of the map (a boxed key) each time cost.
     * Several hundred chunks a frame when guessed mobs spread far: 1024 places made them push
     * each other out. Emptied whenever a chunk leaves the map.
     */
    private static final Chunk[] RECENT = new Chunk[8192];

    /** What every mob of a frame asks: read once a frame ({@link #frame}), not once a mob. */
    private static boolean fresh;
    private static int renderDistance;
    private static boolean installed, present;

    /**
     * The frame's clock: System.nanoTime for each of a thousand mobs, in a loop waiting on
     * memory, cost about 100 ns a call.
     */
    private static long frameNanos;

    /** A frame starts, at {@code nanos}: what the mobs ask is read again at the first of them. */
    public static void frame(long nanos) {
        fresh = false;
        frameNanos = nanos;
    }

    private static void refresh() {
        if (fresh) return;
        fresh = true;
        renderDistance = Minecraft.getInstance().options.getEffectiveRenderDistance();
        installed = LodWorld.installed();
        present = LodWorld.present();
    }

    /** The chunk at {@code packed} if one is known, from {@link #RECENT} when it is there. */
    private static @Nullable Chunk known(long packed) {
        long hashed = ChunkKey.hashed(packed);
        int slot = (int) (hashed ^ hashed >>> 32) & (RECENT.length - 1);
        Chunk chunk = RECENT[slot];
        if (chunk != null && chunk.key == packed) return chunk;
        chunk = CHUNKS.get(hashed);
        if (chunk != null) RECENT[slot] = chunk;
        return chunk;
    }

    private DrawnGround() {
    }

    /** Another world, or none: every chunk is asked again, and every mob starts hidden. */
    static void clear() {
        // Chunks waiting in the read on its way are another world's: let them go.
        ASKED.clear();
        reading = false;
        CHUNKS.clear();
        Arrays.fill(RECENT, null);
        DECISIONS.clear();
        revisit = false;
    }

    /**
     * Whether the mob {@code key}, standing at {@code (x, z)}, is drawn: terrain is drawn under
     * it seen from {@code eye}, or its chunk has no answer yet and it was drawn the last time.
     * Asks the far world when needed; {@link #ask()} sends the questions.
     */
    public static boolean shown(ClientLevel level, Vec3 eye, Object key, CullBox.@Nullable Kept kept, double x, double z) {
        long now = frameNanos;
        if (revisit && (revisitedAt == Long.MIN_VALUE || now - revisitedAt >= REVISIT_NANOS)) {
            revisit = false;
            revisitedAt = now;
            for (Chunk chunk : CHUNKS.values()) {
                if (!chunk.ground) chunk.next = now;
            }
        }
        return DECISIONS.decide(key, kept, answer(level, eye, x, z), now);
    }

    /** The camera's chunk, as last asked from: the chunks kept are those nearest it. */
    private static int eyeX, eyeZ;

    /**
     * The GPU sees terrain right under the mob {@code key} this frame ({@code Occlusion.groundSeen}):
     * drawn, and kept so while its chunk has no answer. The chunk itself is not taken as terrain:
     * an island between the camera and the mob's feet hides them as well.
     */
    public static void seen(Object key, CullBox.@Nullable Kept kept) {
        DECISIONS.decide(key, kept, Answer.TERRAIN, frameNanos);
    }

    /**
     * Whether terrain is already known under {@code (x, z)}, asking nothing: the game's own chunk,
     * or one the far world said has terrain, now or in an earlier game. The GPU need not look then.
     */
    public static boolean known(ClientLevel level, Vec3 eye, double x, double z) {
        refresh();
        int cx = Mth.floor(x) >> 4, cz = Mth.floor(z) >> 4;
        int distance = renderDistance;
        if (reach(eye, cx, cz) < (long) distance * distance && level.hasChunk(cx, cz)) return true;
        long key = ChunkKey.pack(cx, cz);
        Chunk chunk = known(key);
        return chunk != null && chunk.ground || GroundMemory.has(key);
    }

    private static Answer answer(ClientLevel level, Vec3 eye, double x, double z) {
        int bx = Mth.floor(x), bz = Mth.floor(z), cx = bx >> 4, cz = bz >> 4;
        eyeX = Mth.floor(eye.x) >> 4;
        eyeZ = Mth.floor(eye.z) >> 4;
        refresh();
        int distance = renderDistance;
        long reach = reach(eye, cx, cz);
        if (reach < (long) distance * distance && level.hasChunk(cx, cz)) {
            // Near the edge, the far world is asked ahead: the answer is there when the mob or the edge moves.
            int inner = Math.max(0, distance - AHEAD);
            if (reach >= (long) inner * inner && present && withinFar(eye, x, z)) chunk(cx, cz, bx, bz);
            return Answer.TERRAIN;
        }
        if (!installed) return Answer.VOID;
        // Installed but not read now (paused after a failed read): no answer either way.
        if (!present) return Answer.UNKNOWN;
        if (!withinFar(eye, x, z)) return Answer.VOID;
        return chunk(cx, cz, bx, bz).answer();
    }

    /**
     * The chunk's square distance from the camera's, in chunks, the way the game picks the
     * sections it draws ({@code ChunkTrackingView.isInViewDistance}): within the render
     * distance when below its square.
     */
    private static long reach(Vec3 eye, int cx, int cz) {
        long dx = Math.max(0, Math.abs(cx - (Mth.floor(eye.x) >> 4)) - 1);
        long dz = Math.max(0, Math.abs(cz - (Mth.floor(eye.z) >> 4)) - 1);
        return dx * dx + dz * dz;
    }

    /** Within the far world's own render distance, when it says. */
    private static boolean withinFar(Vec3 eye, double x, double z) {
        double far = farDrawn();
        double dx = x - eye.x, dz = z - eye.z;
        return far <= 0 || dx * dx + dz * dz <= far * far;
    }

    /** What is known of a chunk, asking the far world about it when it is time. */
    private static Chunk chunk(int cx, int cz, int bx, int bz) {
        long packed = ChunkKey.pack(cx, cz);
        Chunk chunk = known(packed);
        if (chunk == null) {
            if (CHUNKS.size() > CHUNKS_KEPT) forgetFarthest(eyeX, eyeZ);
            chunk = CHUNKS.computeIfAbsent(ChunkKey.hashed(packed), hashed -> new Chunk(ChunkKey.packed(hashed)));
        }
        // Its file read since this chunk was first asked about.
        if (!chunk.ground && GroundMemory.has(chunk.key)) chunk.ground = true;
        if (!chunk.ground && !chunk.asking && ASKED.size() < BATCH && frameNanos >= chunk.next) {
            chunk.asking = true;
            int i = ASKED.size();
            if (i == askedX.length) {
                askedX = Arrays.copyOf(askedX, i * 2);
                askedZ = Arrays.copyOf(askedZ, i * 2);
            }
            askedX[i] = bx;
            askedZ[i] = bz;
            ASKED.add(chunk);
        }
        return chunk;
    }

    /**
     * Forgets the half of the chunks farthest from the camera's: they are asked again only if
     * the camera goes back there.
     */
    private static void forgetFarthest(int cx, int cz) {
        long[] keys = CHUNKS.keySet().stream().mapToLong(Long::longValue).toArray();
        long[] far = new long[keys.length];
        for (int i = 0; i < keys.length; i++) {
            long packed = ChunkKey.packed(keys[i]);
            long dx = ChunkKey.x(packed) - cx, dz = ChunkKey.z(packed) - cz;
            far[i] = dx * dx + dz * dz;
        }
        long[] sorted = far.clone();
        Arrays.sort(sorted);
        long keep = sorted[sorted.length / 2];
        for (int i = 0; i < keys.length; i++) {
            if (far[i] > keep) CHUNKS.remove(keys[i]);
        }
        Arrays.fill(RECENT, null);
    }

    /**
     * For {@code /livinghorizon lod}: the chunks known with terrain, found empty, waiting for an
     * answer and never answered, and how fast the far world answers.
     */
    public static String status() {
        int terrain = 0, empty = 0, asking = 0, none = 0;
        for (Chunk chunk : CHUNKS.values()) {
            if (chunk.ground) terrain++;
            else if (chunk.asking) asking++;
            else if (chunk.misses > 0) empty++;
            else none++;
        }
        return "ground under mobs: " + terrain + " chunks with terrain, " + empty + " empty, " + asking
                + " waiting for an answer, " + none + " not asked yet; " + LodWorld.groundTimes();
    }

    /**
     * A read of the far world found blocks at this column, for whatever it was read (the ground a
     * mob walks on, most often): its chunk has terrain, without a question of its own. Most mobs
     * have their ground read anyway; asked again here, their answer waited behind those reads.
     */
    static void noted(int x, int z) {
        int cx = x >> 4, cz = z >> 4;
        Chunk chunk = CHUNKS.computeIfAbsent(ChunkKey.hashed(ChunkKey.pack(cx, cz)), hashed -> new Chunk(ChunkKey.packed(hashed)));
        if (chunk.ground) return;
        if (chunk.misses > 0) revisit = true;
        chunk.ground = true;
        GroundMemory.add(chunk.key);
    }

    /** Sends the far world this frame's questions, in one read. */
    public static void ask() {
        long started = System.nanoTime();
        if (ASKED.isEmpty() || reading && started - readingSince < READ_STUCK_NANOS) return;
        reading = true;
        readingSince = started;
        Chunk[] chunks = ASKED.toArray(new Chunk[0]);
        int[] xs = Arrays.copyOf(askedX, chunks.length), zs = Arrays.copyOf(askedZ, chunks.length);
        ASKED.clear();
        LodWorld.ground(xs, zs, (i, terrain) -> answered(chunks[i], terrain, System.nanoTime()))
                .whenComplete((found, error) -> {
                    // Any chunk still waiting got no answer (no world, a failed read): asked again soon.
                    long now = System.nanoTime();
                    for (Chunk chunk : chunks) {
                        if (chunk.asking) answered(chunk, null, now);
                    }
                    reading = false;
                });
    }

    /** One chunk's answer: terrain, nothing, or none (not void, asked again soon). */
    private static void answered(Chunk chunk, @Nullable Boolean terrain, long now) {
        if (terrain == null) {
            chunk.next = now + RETRY_NANOS;
        } else if (terrain) {
            if (chunk.misses > 0) revisit = true;
            chunk.ground = true;
            GroundMemory.add(chunk.key);
        } else {
            int misses = Math.min(chunk.misses, 5);
            chunk.next = now + Math.min(RETRY_MAX_NANOS, RETRY_NANOS << misses);
            chunk.misses = misses + 1;
        }
        chunk.asking = false;
    }

    /** {@link LodWorld#drawnDistance}, read again once a second: the settings it reads seldom change. */
    private static double farDrawn() {
        if (farDrawnAt == Long.MIN_VALUE || frameNanos - farDrawnAt > 1_000_000_000L) {
            farDrawn = LodWorld.drawnDistance();
            farDrawnAt = frameNanos;
        }
        return farDrawn;
    }

    /**
     * Whether each mob was drawn the last time it was asked about, so that one without an
     * answer stays as it was. Mobs not asked about for a while are forgotten: two maps, the
     * older dropped every {@link #FORGET_NANOS}. On the game's thread only.
     */
    static final class Decisions {
        static final long FORGET_NANOS = 20_000_000_000L;

        private Map<Object, Boolean> recent = new HashMap<>(), older = new HashMap<>();
        private long turnedAt = Long.MIN_VALUE;
        /** Turns of the two maps, and changes made by mobs without a kept box: a copy whose own last write still holds skips its own. */
        private int turn, foreign;

        boolean decide(Object key, Answer answer, long now) {
            return decide(key, null, answer, now);
        }

        /**
         * The decision about {@code key}; {@code kept}, a remembered copy's box, remembers the last
         * one written for it, so that the same decision frame after frame is not written again: a
         * write into the map, the id's hash, for each of a thousand copies a frame cost.
         */
        boolean decide(Object key, CullBox.@Nullable Kept kept, Answer answer, long now) {
            if (turnedAt == Long.MIN_VALUE) turnedAt = now;
            if (now - turnedAt > FORGET_NANOS) {
                older = recent;
                recent = new HashMap<>();
                turnedAt = now;
                turn++;
            }
            boolean shown = switch (answer) {
                case TERRAIN -> true;
                case VOID -> false;
                case UNKNOWN -> {
                    @Nullable Boolean last = recent.get(key);
                    if (last == null) last = older.get(key);
                    yield last != null && last;
                }
            };
            if (kept == null) {
                Boolean was = recent.put(key, shown);
                if (was == null || was != shown) foreign++;
            } else if (kept.groundTurn != turn || kept.groundShown != shown || kept.groundForeign != foreign) {
                // The map holds it already otherwise: written into this turn's map, the same, nothing changed since.
                recent.put(key, shown);
                kept.groundShown = shown;
                kept.groundTurn = turn;
                kept.groundForeign = foreign;
            }
            return shown;
        }

        void clear() {
            recent.clear();
            older.clear();
            turnedAt = Long.MIN_VALUE;
            turn++;
        }
    }
}
