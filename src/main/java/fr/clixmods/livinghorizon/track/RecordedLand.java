package fr.clixmods.livinghorizon.track;

import fr.clixmods.livinghorizon.compat.terrain.world.FarWorld;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.dimension.DimensionType;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.BiPredicate;

/**
 * The land as Voxy or Distant Horizons recorded it, for a server that shares no seed: the biome of
 * a column and the block on top of it are known, never what the game drew there. The same draws as
 * from a seed ({@link SeedDraws#spawns}) are made with a number of our own in its place, the same
 * every time: likely animals for the biome, on natural ground, none of them the server's.
 *
 * <p>The biomes' animals are read from the game's own registries: a client is told a biome's name and
 * colours, not what spawns in it. A mod's or a data pack's biome is not in them, and stays empty.
 *
 * <p>One chunk at a time, off the game's thread: each column asked for waits for the far world's readers.
 */
final class RecordedLand implements SeedDraws.Land {
    /** Seconds the chunks asked for may take in all: Distant Horizons can take one to load an area, and never answers once left. */
    private static final int WAIT = 20;
    /** Chunks along an area read at once, as a power of two: what Distant Horizons loads whole for any column of it. */
    private static final int AREA = 2;
    /** Mixed into the world's number to make the one the draws come from. */
    private static final long SALT = 0x4C486C616E64L;
    /** What the game lets one land animal or another spawn on: a roof, a road or a tree is none of them. */
    private static final List<TagKey<Block>> GROUND = List.of(BlockTags.ANIMALS_SPAWNABLE_ON, BlockTags.GOATS_SPAWNABLE_ON,
            BlockTags.MOOSHROOMS_SPAWNABLE_ON, BlockTags.RABBITS_SPAWNABLE_ON, BlockTags.WOLVES_SPAWNABLE_ON,
            BlockTags.FOXES_SPAWNABLE_ON, BlockTags.FROGS_SPAWNABLE_ON, BlockTags.SAND, BlockTags.TERRACOTTA);

    /** The dimension drawn in, and the number that stands for its seed ({@link #seed(long)}). */
    record World(String dimension, long seed, DimensionType type, int seaLevel, boolean filled, SeedDraws.Tags tags) {
    }

    /** The top of a column of the far world; null where it has nothing or did not answer. */
    @FunctionalInterface
    interface Columns {
        FarWorld.@Nullable Surface at(int x, int z);
    }

    /** The animals of some chunks, those with some only, and the chunks the far world has nothing of yet. */
    record Drawn(Long2ObjectMap<List<PositionsMessage.Mob>> mobs, long[] unknown) {
    }

    private final World world;
    private final Columns columns;
    private final Holder<Biome> biome;

    private RecordedLand(World world, Columns columns, Holder<Biome> biome) {
        this.world = world;
        this.columns = columns;
        this.biome = biome;
    }

    /** The number that stands for the seed of a world that shares none: the same in every game. */
    static long seed(long world) {
        return world ^ SALT;
    }

    /**
     * The animals of some chunks, read from the far world. Never on the game's thread: it waits. A
     * chunk whose land was not read in time is unknown too, never half drawn.
     */
    static Drawn draw(World world, long[] chunks) {
        Reads reads = new Reads(chunks);
        Long2ObjectOpenHashMap<List<PositionsMessage.Mob>> found = new Long2ObjectOpenHashMap<>();
        LongArrayList unknown = new LongArrayList();
        for (long chunk : chunks) {
            reads.late = false;
            List<PositionsMessage.Mob> mobs = draw(world, reads, SeedDraws.chunkX(chunk), SeedDraws.chunkZ(chunk));
            if (mobs == null || reads.late) unknown.add(chunk);
            else if (!mobs.isEmpty()) found.put(chunk, mobs);
        }
        return new Drawn(found, unknown.toLongArray());
    }

    /**
     * The columns the draws ask for, each read once. The middle of every chunk is asked for from the
     * start, an area at a time: nearly all chunks have no animal and need no other column, and the
     * far world's readers are free for others between two areas.
     */
    private static final class Reads implements Columns {
        private final Long2ObjectOpenHashMap<CompletableFuture<FarWorld.@Nullable Surface>> columns = new Long2ObjectOpenHashMap<>();
        private final long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT);
        /** Whether a column asked for since this was last cleared did not come in time. */
        boolean late;

        Reads(long[] chunks) {
            Long2ObjectOpenHashMap<LongArrayList> areas = new Long2ObjectOpenHashMap<>();
            for (long chunk : chunks) {
                long area = SeedDraws.chunk(SeedDraws.chunkX(chunk) >> AREA, SeedDraws.chunkZ(chunk) >> AREA);
                areas.computeIfAbsent(area, key -> new LongArrayList())
                        .add(SeedDraws.chunk(middle(SeedDraws.chunkX(chunk)), middle(SeedDraws.chunkZ(chunk))));
            }
            for (LongArrayList area : areas.values()) ask(area.toLongArray());
        }

        private void ask(long... asked) {
            int[] xs = new int[asked.length], zs = new int[asked.length];
            for (int i = 0; i < asked.length; i++) {
                xs[i] = SeedDraws.chunkX(asked[i]);
                zs[i] = SeedDraws.chunkZ(asked[i]);
            }
            // Read again where nothing was a moment ago: the far world fills in as the player travels.
            CompletableFuture<FarWorld.@Nullable Surface[]> read = FarWorld.fresh(xs, zs);
            for (int i = 0; i < asked.length; i++) {
                int at = i;
                columns.put(asked[i], read.thenApply(surfaces -> surfaces[at]));
            }
        }

        @Override
        public FarWorld.@Nullable Surface at(int x, int z) {
            long column = SeedDraws.chunk(x, z);
            if (!columns.containsKey(column)) ask(column);
            try {
                return columns.get(column).get(Math.max(0, until - System.nanoTime()), TimeUnit.NANOSECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (TimeoutException | ExecutionException e) {
                // Said below.
            }
            late = true;
            return null;
        }
    }

    /** One chunk's animals, the same every time for the same land; null where the far world has nothing of it. */
    static @Nullable List<PositionsMessage.Mob> draw(World world, Columns columns, int cx, int cz) {
        FarWorld.Surface middle = columns.at(middle(cx), middle(cz));
        if (middle == null) return null;
        Holder<Biome> biome = biome(middle.biome());
        return biome == null ? List.of() : SeedDraws.spawns(new RecordedLand(world, columns, biome), cx, cz);
    }

    private static int middle(int chunk) {
        return (chunk << 4) + 8;
    }

    /** The game's own biome of this name, or null. */
    private static @Nullable Holder<Biome> biome(String name) {
        Identifier id = name.isEmpty() ? null : Identifier.tryParse(name);
        if (id == null) return null;
        return SeedDraws.vanillaLookup().lookupOrThrow(Registries.BIOME).get(ResourceKey.create(Registries.BIOME, id)).orElse(null);
    }

    @Override
    public String dimension() {
        return world.dimension();
    }

    @Override
    public long seed() {
        return world.seed();
    }

    @Override
    public DimensionType type() {
        return world.type();
    }

    @Override
    public boolean filled() {
        return world.filled();
    }

    @Override
    public Holder<Biome> biome(int minX, int minZ) {
        return biome;
    }

    @Override
    public Holder<Biome> under(double x, int y, double z) {
        FarWorld.Surface surface = columns.at(Mth.floor(x), Mth.floor(z));
        Holder<Biome> here = surface == null ? null : biome(surface.biome());
        return here == null ? biome : here;
    }

    @Override
    public int top(int x, int z) {
        FarWorld.Surface surface = columns.at(x, z);
        return surface == null ? Integer.MIN_VALUE : stand(surface, world.filled());
    }

    @Override
    public boolean beach(int y) {
        return y < world.seaLevel() + 4;
    }

    @Override
    public boolean is(Holder<Biome> biome, TagKey<Biome> tag) {
        return world.tags().has(biome, tag);
    }

    /**
     * The height a mob stands at on a column, or {@code MIN_VALUE}: on natural ground alone, under
     * the grass, flowers or thin snow that grew on it. Not on water, a tree, a field or a building.
     */
    static int stand(FarWorld.Surface surface, boolean end) {
        return stand(surface, end, BlockState::is);
    }

    /** @param tagged whether a block is in a tag: what a server sent, which there is not in a test */
    static int stand(FarWorld.Surface surface, boolean end, BiPredicate<BlockState, TagKey<Block>> tagged) {
        if (surface.water()) return Integer.MIN_VALUE;
        BlockState block = surface.block();
        // A mod that keeps no block, only a height.
        if (block == null) return surface.y() + 1;
        if (end) return block.is(Blocks.END_STONE) ? surface.y() + 1 : Integer.MIN_VALUE;
        if (!block.getFluidState().isEmpty()) return Integer.MIN_VALUE;
        if ((tagged.test(block, BlockTags.REPLACEABLE) || tagged.test(block, BlockTags.FLOWERS))
                && block.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty()) {
            boolean upper = block.hasProperty(DoublePlantBlock.HALF) && block.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER;
            return upper ? surface.y() - 1 : surface.y();
        }
        for (TagKey<Block> ground : GROUND) if (tagged.test(block, ground)) return surface.y() + 1;
        return Integer.MIN_VALUE;
    }
}
