package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.LivingHorizonClient;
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
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * The chunks where the far world was found to draw terrain ({@link DrawnGround}), kept on disk:
 * once Voxy or Distant Horizons has terrain in a chunk it keeps it, so the answer never needs
 * asking again, in this game or the next. A mob coming back into view there, or met again in the
 * next session, is drawn at once instead of waiting for a read, hidden as over the void.
 *
 * <p>One file per server, world, dimension and far-terrain mod: another mod draws other land.
 * Eight bytes a chunk, gzipped, in {@code config/livinghorizon/ground/<server>/}. <i>Forget All</i>
 * deletes them. Read and written on a thread of its own; asked from any thread.
 */
public final class GroundMemory {
    private static final int MAGIC = 0x4C484744, FILE_VERSION = 1;
    /** Chunks kept at most, about 8 MB in memory: past that, no more are added. */
    private static final int MOST = 1_000_000;
    /** Ticks between two saves, when something was added. */
    private static final int SAVE_EVERY = 1200;
    private static final ExecutorService FILES = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Living Horizon ground memory");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });

    /** By their {@link ChunkKey#hashed} keys. */
    private static volatile Set<Long> known = ConcurrentHashMap.newKeySet();
    private static @Nullable Path folder;
    /** The file of the world, dimension and mod now; null while not known (no far-terrain mod answering yet). */
    private static @Nullable Path file;
    private static volatile boolean dirty;
    private static int clock;
    /** What {@link #at} was last told, to tell another apart without making its file's name every tick. */
    private static long atWorld;
    private static @Nullable String atDimension, atMod;

    private GroundMemory() {
    }

    /** This server's folder: files are read from the next {@link #at} on. On the game's thread. */
    public static void open(Path serverFolder) {
        close();
        folder = serverFolder;
    }

    /** Leaving the server: what was found is saved, and forgotten here. On the game's thread. */
    public static void close() {
        save();
        folder = null;
        file = null;
        atDimension = null;
        known = ConcurrentHashMap.newKeySet();
    }

    /**
     * Every tick: the world (told apart by its seed) and dimension the player is in, with the
     * far-terrain mod answering now. Another of any of them saves the old file and reads the new one.
     */
    public static void at(long world, String dimension) {
        if (folder == null) return;
        if (++clock % SAVE_EVERY == 0) save();
        String mod = LodWorld.sourceName();
        if (world == atWorld && dimension.equals(atDimension) && mod.equals(atMod)) return;
        atWorld = world;
        atDimension = dimension;
        atMod = mod;
        Path wanted = mod.isEmpty() ? null : folder.resolve(Long.toHexString(world) + "-"
                + (dimension + "-" + mod).toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_") + ".bin");
        if (wanted == null ? file == null : wanted.equals(file)) return;
        save();
        file = wanted;
        Set<Long> fresh = ConcurrentHashMap.newKeySet();
        known = fresh;
        if (wanted == null) return;
        FILES.execute(() -> {
            if (!Files.exists(wanted)) return;
            try (InputStream in = Files.newInputStream(wanted)) {
                read(in, chunk -> fresh.add(ChunkKey.hashed(chunk)));
            } catch (IOException | RuntimeException e) {
                LivingHorizonClient.LOGGER.warn("Living Horizon: could not read the far terrain known in {}", wanted, e);
            }
        });
    }

    /** Whether the far world was found to draw terrain in this chunk (packed as {@link DrawnGround} packs it). */
    static boolean has(long chunk) {
        return known.contains(ChunkKey.hashed(chunk));
    }

    /** The far world draws terrain in this chunk: kept, and saved with the next save. Any thread. */
    static void add(long chunk) {
        Set<Long> now = known;
        if (now.size() < MOST && now.add(ChunkKey.hashed(chunk))) dirty = true;
    }

    /** <i>Forget All</i>: every file of this server deleted, nothing known here. */
    public static void forgetAll() {
        known = ConcurrentHashMap.newKeySet();
        dirty = false;
        Path files = folder;
        if (files == null) return;
        FILES.execute(() -> {
            if (!Files.isDirectory(files)) return;
            try (Stream<Path> list = Files.list(files)) {
                for (Path one : list.toList()) Files.deleteIfExists(one);
            } catch (IOException e) {
                LivingHorizonClient.LOGGER.warn("Living Horizon: could not delete the far terrain known in {}", files, e);
            }
        });
    }

    private static void save() {
        Path to = file;
        if (!dirty || to == null) return;
        dirty = false;
        // Turned into an array on the files' thread: a million chunks boxed took the game's frame.
        Set<Long> from = known;
        FILES.execute(() -> {
            try {
                long[] chunks = from.stream().mapToLong(hashed -> ChunkKey.packed(hashed)).toArray();
                Files.createDirectories(to.getParent());
                Path temporary = to.resolveSibling(to.getFileName() + ".tmp");
                try (OutputStream out = Files.newOutputStream(temporary)) {
                    write(out, chunks);
                }
                Files.move(temporary, to, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException | RuntimeException e) {
                LivingHorizonClient.LOGGER.warn("Living Horizon: could not save the far terrain known in {}", to, e);
            }
        });
    }

    static void write(OutputStream to, long[] chunks) throws IOException {
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(to)))) {
            out.writeInt(MAGIC);
            out.writeInt(FILE_VERSION);
            out.writeInt(chunks.length);
            for (long chunk : chunks) out.writeLong(chunk);
        }
    }

    /** Adds what a file written by {@link #write} holds; a file of another layout adds nothing. */
    static void read(InputStream from, java.util.function.LongConsumer into) throws IOException {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(from)))) {
            if (in.readInt() != MAGIC || in.readInt() != FILE_VERSION) return;
            int count = Math.min(in.readInt(), MOST);
            for (int i = 0; i < count; i++) into.accept(in.readLong());
        }
    }
}
