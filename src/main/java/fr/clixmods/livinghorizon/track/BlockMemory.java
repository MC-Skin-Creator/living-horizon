package fr.clixmods.livinghorizon.track;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.platform.Platform;
import fr.clixmods.livinghorizon.render.BlockFigures;
import fr.clixmods.livinghorizon.render.BlockLook;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * The blocks the game draws as entities, chests above all, but also shulker boxes, banners,
 * heads: it stops drawing them 64 blocks away, and a far terrain mod leaves them out, since
 * their block has no model of its own ({@link BlockFigures#drawnWhole}). Those of every chunk
 * the client holds are noted, and stay known once the chunk is gone, as it last was. A chunk
 * back is read again: what was broken or placed there meanwhile is seen then.
 *
 * <p>One file per server, world and dimension, in {@code config/livinghorizon/blocks/<server>/},
 * read and written on {@link SaveThread}. Everything else on the game's thread.
 */
public final class BlockMemory {
    private static final int FILE_VERSION = 1;
    /** Blocks kept at most in a dimension: past that, the chunks seen the longest ago are let go. */
    static final int MOST = 20_000;
    /** Ticks for the chunks held to be gone through once, and between two choices. */
    private static final int ROUND = 20;
    /** Ticks between two choices while chunks come in with such blocks. */
    private static final int SOON = 5;
    /** Ticks between two saves, when something changed. */
    private static final int SAVE_EVERY = 6000;
    /** Seconds a file is waited for as the world closes. */
    private static final int SAVE_WAIT = 5;

    /** One block, where it is or was. */
    public static final class Placed {
        final BlockPos pos;
        final BlockState state;
        /** What the game saves of it, once asked: a banner's patterns, a head's owner. */
        private @Nullable CompoundTag tag;
        /** The block entity itself, the chunk's own or one made from {@link #tag}. */
        private @Nullable BlockEntity entity;
        private boolean failed;
        /** In a cave, a mine or a cellar ({@link Underground}); null until known. */
        private @Nullable Boolean underground;
        /** Its simplified image, once drawn far away. */
        public final BlockLook look = new BlockLook();

        Placed(BlockPos pos, BlockState state, @Nullable CompoundTag tag, @Nullable BlockEntity entity) {
            this.pos = pos;
            this.state = state;
            this.tag = tag;
            this.entity = entity;
        }

        public BlockPos pos() { return pos; }

        public BlockState state() { return state; }

        /** What the game draws it from, made the first time it is asked for; null when it cannot be. */
        public @Nullable BlockEntity entity(ClientLevel level) {
            if (entity == null && !failed) {
                try {
                    entity = BlockEntity.loadStatic(pos, state, tag
                            //? if >=1.20.5
                            , level.registryAccess()
                    );
                } catch (RuntimeException e) {
                    LivingHorizonClient.LOGGER.debug("Living Horizon: {} at {} could not be made again", state, pos, e);
                }
                if (entity == null) failed = true;
                else entity.setLevel(level);
            }
            return entity;
        }

        /** What the game saves of it, read from the block entity again when it may have {@code changed}; null when it cannot be. */
        public @Nullable CompoundTag data(boolean changed) {
            if (tag == null || changed) keepTag();
            return tag;
        }

        /** A block entity of its own made from {@link #data}, still: the chunk's may be open or ringing. */
        public @Nullable BlockEntity copy(ClientLevel level) {
            return new Placed(pos, state, tag, null).entity(level);
        }

        /** Its saved data read from the block entity again, which may have changed while its chunk was held. */
        private void keepTag() {
            if (entity == null || entity.getLevel() == null) return;
            try {
                tag = entity.saveWithFullMetadata(
                        //? if >=1.20.5
                        entity.getLevel().registryAccess()
                );
            } catch (RuntimeException e) {
                LivingHorizonClient.LOGGER.debug("Living Horizon: {} at {} could not be saved", state, pos, e);
            }
        }
    }

    /** By chunk ({@link #key}), those seen last at the end. */
    private final Long2ObjectLinkedOpenHashMap<List<Placed>> chunks = new Long2ObjectLinkedOpenHashMap<>();
    /** The chunks of {@link #chunks} the client holds. */
    private final LongOpenHashSet held = new LongOpenHashSet();
    private int count;
    private List<Placed> shown = List.of();

    private @Nullable Path folder;
    private @Nullable Path file;
    private @Nullable ClientLevel level;
    private @Nullable CompletableFuture<List<Placed>> reading;
    private @Nullable CompletableFuture<Void> saving;
    private boolean dirty;
    /** Blocks noted or read since the last choice. */
    private boolean stale;
    private int clock;

    /** Those to draw now, the nearest ones within the settings' distance and number. */
    public List<Placed> shown(@Nullable ClientLevel current) {
        return current == level ? shown : List.of();
    }

    /** How many are known in this dimension. */
    public int known() {
        return count;
    }

    /** Whether the client holds the chunk of this block, where the game draws it itself up close. */
    public static boolean held(ClientLevel level, BlockPos pos) {
        return level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }

    void open(Path serverFolder) {
        close();
        folder = serverFolder;
    }

    void close() {
        leave();
        SaveThread.await(saving, SAVE_WAIT, "writing the remembered blocks");
        saving = null;
        folder = null;
    }

    /** The dimension left, or the world: what is known there is saved and let go. */
    private void leave() {
        for (LongIterator each = held.iterator(); each.hasNext(); ) keepTags(each.nextLong());
        save();
        chunks.clear();
        held.clear();
        count = 0;
        shown = List.of();
        reading = null;
        file = null;
        level = null;
        dirty = false;
    }

    /** Forgets every block of this server, here and on disk; those of the chunks held come back at once. */
    void forgetAll() {
        reading = null;
        chunks.clear();
        held.clear();
        count = 0;
        shown = List.of();
        dirty = false;
        Path files = folder;
        if (files == null) return;
        saving = SaveThread.run(() -> {
            if (!Files.isDirectory(files)) return;
            try (Stream<Path> list = Files.list(files)) {
                for (Path one : list.toList()) Files.deleteIfExists(one);
            } catch (IOException e) {
                LivingHorizonClient.LOGGER.warn("Living Horizon: could not delete the blocks remembered in {}", files, e);
            }
        });
    }

    void tick(ClientLevel current, LocalPlayer self, int renderDistance, FarConfig config) {
        if (current != level) {
            leave();
            level = current;
            openFile(current);
        }
        if (!config.distantBlocks) {
            shown = List.of();
            return;
        }
        adoptRead();
        clock++;
        note(current, self.getBlockX() >> 4, self.getBlockZ() >> 4, renderDistance);
        if (clock % ROUND == 0) {
            release(current);
            trim();
        }
        if (clock % (stale ? SOON : ROUND) == 0) {
            stale = false;
            choose(current, self, config);
        }
        if (clock % SAVE_EVERY == 0) save();
    }

    private void openFile(ClientLevel current) {
        if (folder == null) return;
        Path from = file = folder.resolve((Long.toHexString(MobMemory.worldOf(current)) + "-"
                + SharedPositions.dimensionId(current.dimension())).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_") + ".dat");
        HolderGetter<Block> blocks = current.holderLookup(Registries.BLOCK);
        reading = SaveThread.supply(() -> read(from, blocks));
    }

    /** What the file holds, for the chunks not seen since the world opened. */
    private void adoptRead() {
        CompletableFuture<List<Placed>> read = reading;
        if (read == null || !read.isDone()) return;
        reading = null;
        List<Placed> saved = read.isCompletedExceptionally() ? List.of() : read.join();
        Long2ObjectLinkedOpenHashMap<List<Placed>> seen = chunks.clone();
        chunks.clear();
        for (Placed block : saved) {
            long chunk = key(block.pos);
            if (seen.containsKey(chunk) || held.contains(chunk)) continue;
            chunks.computeIfAbsent(chunk, each -> new ArrayList<>()).add(block);
            count++;
        }
        chunks.putAll(seen);
        stale = true;
    }

    /** Notes the blocks of a share of the chunks round the player each tick, all of them once a second. */
    private void note(ClientLevel current, int cx, int cz, int renderDistance) {
        int reach = renderDistance + 1, side = 2 * reach + 1, all = side * side;
        for (int i = clock % ROUND; i < all; i += ROUND) {
            int x = cx - reach + i % side, z = cz - reach + i / side;
            LevelChunk chunk = current.getChunkSource().getChunk(x, z, false);
            if (chunk != null) noted(key(x, z), chunk.getBlockEntities().values());
        }
    }

    private void noted(long chunk, Collection<BlockEntity> there) {
        List<Placed> before = chunks.get(chunk);
        held.add(chunk);
        int kept = 0;
        boolean same = before != null;
        for (BlockEntity entity : there) {
            if (!wanted(entity)) continue;
            // In the order of the last round: nothing to make again when nothing changed.
            same = same && kept < before.size() && before.get(kept).entity == entity
                    && before.get(kept).state == entity.getBlockState();
            kept++;
        }
        if (kept == 0 && before == null || same && kept == before.size()) return;
        if (before != null) count -= before.size();
        chunks.remove(chunk);
        dirty = true;
        if (kept == 0) return;
        List<Placed> now = new ArrayList<>(kept);
        for (BlockEntity entity : there) {
            if (!wanted(entity)) continue;
            now.add(new Placed(entity.getBlockPos().immutable(), entity.getBlockState(), null, entity));
        }
        count += now.size();
        chunks.putAndMoveToLast(chunk, now);
        // Drawn sooner than the next round: a chunk of them just came in, or changed.
        stale = true;
    }

    private static boolean wanted(BlockEntity entity) {
        return !entity.isRemoved() && BlockFigures.drawnWhole(entity);
    }

    /** The chunks the client let go: their blocks stay as they were. */
    private void release(ClientLevel current) {
        for (LongIterator each = held.iterator(); each.hasNext(); ) {
            long chunk = each.nextLong();
            if (current.getChunkSource().hasChunk((int) (chunk >> 32), (int) chunk)) continue;
            keepTags(chunk);
            each.remove();
        }
    }

    private void keepTags(long chunk) {
        List<Placed> there = chunks.get(chunk);
        if (there != null) there.forEach(Placed::keepTag);
    }

    /** Lets the chunks seen the longest ago go past {@link #MOST}, never one the client holds. */
    private void trim() {
        if (count <= MOST) return;
        for (var each = chunks.long2ObjectEntrySet().iterator(); each.hasNext() && count > MOST; ) {
            var entry = each.next();
            if (held.contains(entry.getLongKey())) continue;
            count -= entry.getValue().size();
            each.remove();
            dirty = true;
        }
    }

    private void choose(ClientLevel current, LocalPlayer self, FarConfig config) {
        double reach = config.blockMaxDistance <= 0 ? Double.MAX_VALUE : config.blockMaxDistance;
        boolean hiding = Underground.hiding(current, config);
        List<Placed> near = new ArrayList<>();
        for (var entry : chunks.long2ObjectEntrySet()) {
            long chunk = entry.getLongKey();
            // The whole chunk too far, whatever its blocks' own places.
            double dx = Math.max(0, Math.abs(((int) (chunk >> 32) << 4) + 8 - self.getX()) - 8);
            double dz = Math.max(0, Math.abs(((int) chunk << 4) + 8 - self.getZ()) - 8);
            if (dx * dx + dz * dz > reach * reach) continue;
            boolean here = held.contains(chunk);
            for (Placed block : entry.getValue()) {
                if (block.failed || distance(block, self) > reach) continue;
                if (hiding && underground(current, block, here)) continue;
                near.add(block);
            }
        }
        shown = nearest(near, FarConfig.most(config.maxDistantBlocks, near.size()), self.getX(), self.getY(), self.getZ());
    }

    private boolean underground(ClientLevel current, Placed block, boolean here) {
        // Looked at again now and then while its chunk is here: a roof built over it, or its light just come.
        if (here && (block.underground == null || (clock / ROUND + block.pos.hashCode()) % 16 == 0)) {
            block.underground = Underground.at(current, block.pos.getX() + 0.5, block.pos.getY(), block.pos.getZ() + 0.5);
        }
        return Boolean.TRUE.equals(block.underground);
    }

    private static double distance(Placed block, LocalPlayer self) {
        return Math.sqrt(self.distanceToSqr(block.pos.getX() + 0.5, block.pos.getY() + 0.5, block.pos.getZ() + 0.5));
    }

    /** The {@code most} nearest to a place, in no order. */
    static List<Placed> nearest(List<Placed> blocks, int most, double x, double y, double z) {
        if (most >= blocks.size()) return blocks;
        double[] distance = new double[blocks.size()];
        for (int i = 0; i < distance.length; i++) {
            BlockPos pos = blocks.get(i).pos;
            double dx = pos.getX() + 0.5 - x, dy = pos.getY() + 0.5 - y, dz = pos.getZ() + 0.5 - z;
            distance[i] = dx * dx + dy * dy + dz * dz;
        }
        List<Placed> chosen = new ArrayList<>(most);
        for (int place : ByDistance.nearest(distance, distance.length, most)) chosen.add(blocks.get(place));
        return chosen;
    }

    private static long key(BlockPos pos) {
        return key(pos.getX() >> 4, pos.getZ() >> 4);
    }

    private static long key(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }

    // --- File --------------------------------------------------------------------------

    private void save() {
        Path to = file;
        // Still being read: written now, the file would lose what it holds.
        if (!dirty || to == null || reading != null) return;
        dirty = false;
        List<Saved> kept = new ArrayList<>(count);
        for (List<Placed> there : chunks.values()) {
            for (Placed block : there) {
                if (block.tag == null) block.keepTag();
                if (block.tag != null) kept.add(new Saved(block.pos, block.state, block.tag, block.underground));
            }
        }
        saving = SaveThread.run(() -> write(to, kept));
    }

    /** What the file keeps of one block. */
    record Saved(BlockPos pos, BlockState state, CompoundTag tag, @Nullable Boolean underground) {
    }

    static void write(Path to, List<Saved> blocks) {
        try {
            ListTag list = new ListTag();
            for (Saved block : blocks) {
                CompoundTag one = new CompoundTag();
                one.putLong("pos", block.pos.asLong());
                one.put("state", NbtUtils.writeBlockState(block.state));
                one.put("data", block.tag);
                if (block.underground != null) one.putBoolean("underground", block.underground);
                list.add(one);
            }
            CompoundTag root = new CompoundTag();
            root.putInt("version", FILE_VERSION);
            root.put("blocks", list);
            Files.createDirectories(to.getParent());
            Path temporary = to.resolveSibling(to.getFileName() + ".tmp");
            try (OutputStream out = new BufferedOutputStream(Files.newOutputStream(temporary))) {
                NbtIo.writeCompressed(root, out);
            }
            Files.move(temporary, to, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException | RuntimeException e) {
            LivingHorizonClient.LOGGER.warn("Living Horizon: could not save the remembered blocks in {}", to, e);
        }
    }

    /** The blocks a file holds; one of a mod taken out since is left out. */
    static List<Placed> read(Path from, HolderGetter<Block> known) {
        if (!Files.exists(from)) return List.of();
        List<Placed> read = new ArrayList<>();
        try (InputStream in = new BufferedInputStream(Files.newInputStream(from))) {
            //? if >=1.20.3 {
            CompoundTag root = NbtIo.readCompressed(in, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
            //?} else
            /*CompoundTag root = NbtIo.readCompressed(in);*/
            for (CompoundTag one : list(root)) {
                BlockState state = NbtUtils.readBlockState(known, compound(one, "state"));
                if (state.isAir()) continue;
                Placed block = new Placed(BlockPos.of(number(one)), state, compound(one, "data"), null);
                if (one.contains("underground")) block.underground = flag(one);
                read.add(block);
            }
        } catch (IOException | RuntimeException e) {
            LivingHorizonClient.LOGGER.warn("Living Horizon: could not read the remembered blocks in {}", from, e);
        }
        return read;
    }

    // From 1.21.5 a tag answers with what it holds or nothing, before with a default.

    private static List<CompoundTag> list(CompoundTag root) {
        //? if >=1.21.5 {
        return root.getListOrEmpty("blocks").compoundStream().toList();
        //?} else
        /*return root.getList("blocks", net.minecraft.nbt.Tag.TAG_COMPOUND).stream().map(tag -> (CompoundTag) tag).toList();*/
    }

    private static CompoundTag compound(CompoundTag tag, String name) {
        //? if >=1.21.5 {
        return tag.getCompoundOrEmpty(name);
        //?} else
        /*return tag.getCompound(name);*/
    }

    private static long number(CompoundTag tag) {
        //? if >=1.21.5 {
        return tag.getLongOr("pos", 0);
        //?} else
        /*return tag.getLong("pos");*/
    }

    private static boolean flag(CompoundTag tag) {
        //? if >=1.21.5 {
        return tag.getBooleanOr("underground", false);
        //?} else
        /*return tag.getBoolean("underground");*/
    }
}
