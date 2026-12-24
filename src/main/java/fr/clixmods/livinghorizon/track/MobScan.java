package fr.clixmods.livinghorizon.track;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.storage.EntityStorage;
//? if >=1.20.5
import net.minecraft.world.level.chunk.storage.SimpleRegionStorage;
import net.minecraft.world.level.entity.EntityPersistentStorage;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * The mobs of the chunks around, read from the world itself instead of met on the way.
 *
 * <p>Only in a single player world: the integrated server runs in this game, and its
 * world is right here. The chunks it has loaded give their mobs as they are now; the
 * others are read from the world's save, the way the game reads them when a chunk loads -
 * without loading it, nor generating anything. A chunk never visited has nothing saved.
 *
 * <p>On another server there is nothing to read: a client only receives the mobs near it,
 * and a server with the mod shares them from farther ({@link PositionPublisher}).
 */
public final class MobScan {
    /** One mob found, as the game saves it, ready to be remembered. */
    public record Found(UUID id, String type, double x, double y, double z, float yaw, CompoundTag nbt, boolean named,
                        @Nullable UUID vehicle) {
    }

    /** What a scan found, and the chunks it covered: a remembered mob in those that was not found is gone. */
    public record Result(String dimension, int centerX, int centerZ, int radius, int chunksRead, List<Found> mobs) {
        public boolean covers(double x, double z) {
            int dx = ((int) Math.floor(x) >> 4) - centerX, dz = ((int) Math.floor(z) >> 4) - centerZ;
            return dx * dx + dz * dz <= radius * radius;
        }
    }

    public static final int MIN_RADIUS = 4;
    /** The top of the settings slider; the command takes any radius. */
    public static final int MAX_RADIUS = 1024;

    /** Saved chunks asked of the game's storage at once: a scan stops within one such part. */
    private static final int BATCH = 1024;

    private static boolean running;
    /** The scan under way, or the last one; null before any. Written on the game's thread. */
    private static volatile @Nullable Progress progress;

    /**
     * How far a scan has come, for its map ({@code ui/ProgressMapScreen}): its middle and radius
     * in chunks, the chunks read so far (the server's thread marks them), the mobs found once done.
     */
    public static final class Progress {
        public final String dimension;
        public final int centerX, centerZ, radius;
        private final int side;
        private final java.util.BitSet read;
        private volatile int chunks, done, found = -1;
        private volatile boolean stopping, finished;

        Progress(String dimension, int centerX, int centerZ, int radius) {
            this.dimension = dimension;
            this.centerX = centerX;
            this.centerZ = centerZ;
            this.radius = radius;
            this.side = 2 * radius + 1;
            this.read = new java.util.BitSet(side * side);
        }

        /** Marked on the server's thread. */
        private synchronized void mark(int cx, int cz) {
            int dx = cx - centerX + radius, dz = cz - centerZ + radius;
            if (dx < 0 || dz < 0 || dx >= side || dz >= side) return;
            if (!read.get(dx * side + dz)) {
                read.set(dx * side + dz);
                done++;
            }
        }

        /** Whether this scan has read a chunk. */
        public synchronized boolean read(int cx, int cz) {
            int dx = cx - centerX + radius, dz = cz - centerZ + radius;
            return dx >= 0 && dz >= 0 && dx < side && dz < side && read.get(dx * side + dz);
        }

        public int chunks() { return chunks; }
        public int done() { return Math.min(done, chunks); }
        /** Mobs found, once it is done; -1 before. */
        public int found() { return found; }
        public boolean running() { return !finished; }
        public boolean stopped() { return stopping; }
    }

    private MobScan() {
    }

    /** How many chunks are within {@code radius} chunks of one, middle to middle. */
    public static int chunksWithin(int radius) {
        return Foresight.chunksWithin(radius);
    }

    /** The scan under way, or the last one; null before any. */
    public static @Nullable Progress progress() {
        return progress;
    }

    /** Stops the scan under way: what it found is dropped, and the remembered mobs left as they are. */
    public static void stop() {
        Progress now = progress;
        if (now != null && !now.finished) now.stopping = true;
    }

    /**
     * Scans and remembers what it finds, saying so in the chat: the settings button and
     * {@code /livinghorizon scan}. One scan at a time.
     */
    public static void start(Minecraft client, int radius) {
        if (running) {
            tell(client, Component.translatable("livinghorizon.scan.running"));
            return;
        }
        CompletableFuture<Result> scan = scan(client, radius);
        if (scan == null) {
            tell(client, Component.translatable("livinghorizon.scan.unavailable"));
            return;
        }
        running = true;
        Progress now = progress;
        tell(client, Component.translatable("livinghorizon.scan.started", Math.max(radius, MIN_RADIUS)));
        scan.whenComplete((result, error) -> client.execute(() -> {
            running = false;
            if (now != null) now.finished = true;
            if (now != null && now.stopping) {
                tell(client, Component.translatable("livinghorizon.scan.stopped"));
                return;
            }
            if (error != null || result == null) {
                LivingHorizonClient.LOGGER.warn("Could not scan the chunks around", error);
                tell(client, Component.translatable("livinghorizon.scan.failed"));
                return;
            }
            // Left the world, or another dimension, while it was reading: what it found is not here.
            if (client.level == null || !client.level.dimension().identifier().toString().equals(result.dimension())) return;
            int found = FarPlayerTracker.get().mobs().adopt(result);
            if (now != null) now.found = found;
            tell(client, Component.translatable("livinghorizon.scan.done", found, result.radius()));
        }));
    }

    private static void tell(Minecraft client, Component message) {
        //? if >=26.1 {
        /*if (client.player != null) client.gui.getChat().addClientSystemMessage(message);
        *///?} else {
        if (client.player != null) client.player.displayClientMessage(message, false);
        //?}
    }

    /** Whether there is a world here to read: a single player one. */
    public static boolean available(Minecraft client) {
        return client.getSingleplayerServer() != null && client.level != null && client.player != null;
    }

    /**
     * Reads every mob within {@code radius} chunks of the player, in this dimension. Kinds
     * and names are filtered as for the mobs met on the way. Null outside single player.
     * The future completes off the game's thread.
     */
    public static @Nullable CompletableFuture<Result> scan(Minecraft client, int radius) {
        IntegratedServer server = client.getSingleplayerServer();
        if (server == null || client.level == null || client.player == null) return null;
        ResourceKey<Level> key = client.level.dimension();
        ChunkPos center = client.player.chunkPosition();
        int r = Math.max(radius, MIN_RADIUS);
        FarConfig config = FarConfig.get();
        Filter filter = new Filter(Set.copyOf(config.mobTypes), Set.copyOf(config.hiddenMobs), config.rememberNamedMobs);
        String dimension = key.identifier().toString();
        Progress now = new Progress(dimension, x(center), z(center), r);
        progress = now;

        // The world belongs to the server's thread: everything it holds is read there.
        return server.submit(() -> {
            ServerLevel level = server.getLevel(key);
            if (level == null) return CompletableFuture.completedFuture(new Result(dimension, x(center), z(center), r, 0, List.of()));
            List<Found> found = new ArrayList<>();
            Set<UUID> seen = new HashSet<>();
            // Chunks with their mobs in the world: as they are now, not as last saved.
            for (Entity entity : level.getAllEntities()) {
                int dx = x(entity.chunkPosition()) - x(center), dz = z(entity.chunkPosition()) - z(center);
                if (dx * dx + dz * dz > r * r || entity.isRemoved()) continue;
                add(entity, level, filter, found, seen);
            }
            // The others, from the save, without loading them: the nearest first, a part at a time,
            // each asked once the one before is read, so that a scan stops between two.
            Saves storage = Saves.of(level);
            int[] chunks = {0};
            List<ChunkPos> saved = new ArrayList<>();
            int cx = x(center), cz = z(center);
            now.chunks = chunksWithin(r);
            for (int ring = 0; ring <= r; ring++) {
                // Round the edge of each ring only: its two rows, then its two columns between them.
                for (int i = -ring; i <= ring; i++) {
                    for (int[] at : ring == 0 ? new int[][]{{0, 0}}
                            : i == -ring || i == ring ? edge(i, ring) : new int[][]{{i, -ring}, {i, ring}}) {
                        int dx = at[0], dz = at[1];
                        if (dx * dx + dz * dz > r * r) continue;
                        ChunkPos pos = new ChunkPos(cx + dx, cz + dz);
                        if (storage == null || level.areEntitiesLoaded(pack(pos))) now.mark(cx + dx, cz + dz);
                        else saved.add(pos);
                    }
                    if (ring == 0) break;
                }
            }
            CompletableFuture<Void> chain = CompletableFuture.completedFuture(null);
            for (int from = 0; from < saved.size(); from += BATCH) {
                List<ChunkPos> part = saved.subList(from, Math.min(saved.size(), from + BATCH));
                chain = chain.thenComposeAsync(previous -> {
                    if (now.stopping) return CompletableFuture.completedFuture(null);
                    List<CompletableFuture<Void>> reads = new ArrayList<>();
                    for (ChunkPos pos : part) {
                        chunks[0]++;
                        reads.add(storage.read(pos)
                                .thenAcceptAsync(tag -> {
                                    tag.ifPresent(chunk -> load(storage, chunk, level, filter, found, seen));
                                    now.mark(x(pos), z(pos));
                                }, server)
                                .exceptionally(error -> {
                                    now.mark(x(pos), z(pos));
                                    return null;
                                }));
                    }
                    return CompletableFuture.allOf(reads.toArray(CompletableFuture[]::new));
                }, server);
            }
            return chain.thenApply(done -> new Result(dimension, cx, cz, r, chunks[0], found));
        }).thenCompose(future -> future);
    }

    /** The column {@code dx} of a ring's edge: every chunk of it, from one row to the other. */
    private static int[][] edge(int dx, int ring) {
        int[][] column = new int[2 * ring + 1][];
        for (int dz = -ring; dz <= ring; dz++) column[dz + ring] = new int[]{dx, dz};
        return column;
    }

    /** Read on the server's thread: a copy of the lists, never the config itself. */
    private record Filter(Set<String> types, Set<String> hidden, boolean named) {
        boolean wants(Entity entity) {
            if (!MobMemory.rememberable(entity) || !Decorations.shows(entity)) return false;
            String type = EntityType.getKey(entity.getType()).toString();
            if (hidden.contains(type) || hidden.contains(FarConfig.wholeMod(type))) return false;
            if (named && entity.hasCustomName()) return true;
            return types.contains(type);
        }
    }

    /** The mobs of one saved chunk, brought up to this version as the game does, never added to the world. */
    private static void load(Saves storage, CompoundTag saved, ServerLevel level, Filter filter,
                             List<Found> found, Set<UUID> seen) {
        try {
            CompoundTag chunk = storage.upgrade(saved);
            EntityNbt.chunkEntities(chunk, level).forEach(root -> {
                add(root, level, filter, found, seen);
                for (Entity passenger : root.getIndirectPassengers()) add(passenger, level, filter, found, seen);
            });
        } catch (RuntimeException e) {
            LivingHorizonClient.LOGGER.debug("Could not read the mobs of a saved chunk", e);
        }
    }

    private static void add(Entity entity, ServerLevel level, Filter filter, List<Found> found, Set<UUID> seen) {
        if (!filter.wants(entity) || !seen.add(entity.getUUID())) return;
        try {
            found.add(new Found(entity.getUUID(), EntityType.getKey(entity.getType()).toString(),
                    entity.getX(), entity.getY(), entity.getZ(), entity.getYRot(), EntityNbt.save(entity, level),
                    entity.hasCustomName(), entity.isPassenger() ? entity.getRootVehicle().getUUID() : null));
        } catch (RuntimeException e) {
            seen.remove(entity.getUUID());
        }
    }

    /** Where the server keeps the mobs of the chunks it has not loaded: the entity storage's own file before 1.20.5. */
    private record Saves(
            //? if >=1.20.5 {
            SimpleRegionStorage storage
            //?} else
            /*EntityStorage storage*/
    ) {
        static @Nullable Saves of(ServerLevel level) {
            EntityPersistentStorage<Entity> storage = level.entityManager.permanentStorage;
            if (!(storage instanceof EntityStorage entities)) return null;
            //? if >=1.20.5 {
            return new Saves(entities.simpleRegionStorage);
            //?} else
            /*return new Saves(entities);*/
        }

        CompletableFuture<Optional<CompoundTag>> read(ChunkPos pos) {
            //? if >=1.20.5 {
            return storage.read(pos);
            //?} else
            /*return storage.worker.loadAsync(pos);*/
        }

        /** Brought up to this version as the game does. */
        CompoundTag upgrade(CompoundTag saved) {
            //? if >=1.20.5 {
            return storage.upgradeChunkTag(saved, -1);
            //?} else
            /*return storage.upgradeChunkTag(saved);*/
        }
    }

    // ChunkPos became a record in 26.1: its fields are read through accessors.
    private static int x(ChunkPos pos) {
        //? if >=26.1 {
        /*return pos.x();
        *///?} else {
        return pos.x;
        //?}
    }

    private static int z(ChunkPos pos) {
        //? if >=26.1 {
        /*return pos.z();
        *///?} else {
        return pos.z;
        //?}
    }

    private static long pack(ChunkPos pos) {
        //? if >=26.1 {
        /*return pos.pack();
        *///?} else {
        return pos.toLong();
        //?}
    }
}
