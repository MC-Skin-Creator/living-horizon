package fr.clixmods.livinghorizon.track;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
//? if >=26.3 {
/*import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributes;
*///?}
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.LevelHeightAccessor;
//? if >=26.4 {
/*import net.minecraft.world.level.levelgen.NoiseColumn;
*///?} else
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
//? if >=1.20.5 {
import net.minecraft.world.level.biome.Biomes;
//?}
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.biome.TheEndBiomeSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The game's draws for a chunk's first animals ({@code NaturalSpawner.spawnMobsForChunkGeneration}),
 * made for a chunk the game has not generated yet: the server's generator in a world played here
 * or by the server itself ({@link SeedMobs}), or the vanilla generator built from a seed a server
 * shares ({@link #vanilla}).
 *
 * <p>The game places a chunk's first animals with a random of its own, seeded by the world's seed
 * and the chunk's position alone. The same draws are made here, on the biome the generator gives
 * and on the bare terrain of its noise (no grass, trees or snow yet): a column topped with water is
 * no place for an animal, any other is, and a turtle only low enough. Where the game turns a spot
 * down for what the bare terrain lacks, its draws and these part ways for the rest of the chunk.
 * The look (colour, coat, age) the game draws with a random nothing can foresee: it is drawn here
 * from the mob's own id, with the game's odds. What only the biome under its feet decides (a cow's
 * climate, a wolf's coat, a fox's) is the game's own answer.
 *
 * <p>The End gets no first animals: its endermen spawn
 * around the players and despawn once they leave. There a few of the monsters its biomes list are
 * drawn at random on every column of land ({@link #filled}), generated or not: a guess, so that its
 * far islands are not empty.
 *
 * <p>Each foreseen mob has an id of its own, the same every time (a name-based one, version 3,
 * that no mob the game makes has: {@link #foreseen}).
 *
 * <p>Thread-safe: a {@link Source} is read from any thread, and each thread makes its own
 * {@link BiomeManager} ({@link Source#biomes()}). Nothing here reaches a class of the client's.
 */
public final class SeedDraws {
    private SeedDraws() {
    }

    /**
     * What making a dimension's first animals needs: its generator, seed, height and sea, and
     * whether its mobs are {@link #filled} at random instead (the End).
     */
    public record Source(String dimension, ChunkGenerator generator, RandomState random, long seed,
                         LevelHeightAccessor height, DimensionType type, int seaLevel, @Nullable Tags tags,
                         boolean filled) {
        /**
         * The server's own, or null where nothing is foreseen (see {@link SeedMobs}): a dimension
         * with a ceiling, another generator than the game's noise, or no mob spawning.
         */
        public static @Nullable Source of(ServerLevel level) {
            if (level.dimensionType().hasCeiling() || !spawnsMobs(level)) return null;
            ChunkGenerator generator = level.getChunkSource().getGenerator();
            if (!(generator instanceof NoiseBasedChunkGenerator noise)) return null;
            boolean filled = fills(generator);
            if (!filled && noise.generatorSettings().value().disableMobGeneration()) return null;
            return new Source(SharedPositions.dimensionId(level.dimension()), generator, level.getChunkSource().randomState(),
                    level.getSeed(), level, level.dimensionType(), level.getSeaLevel(), null, filled);
        }

        /**
         * The biomes of the generator, through the same zoom as the game's, kept to the height of the
         * world as a chunk keeps them. One per thread: 26.3's resolver is not shared.
         */
        public BiomeManager biomes() {
            int lowest = QuartPos.fromBlock(height.getMinY());
            int highest = lowest + QuartPos.fromBlock(height.getHeight()) - 1;
            //? if >=26.3 {
            /*var resolver = generator.getBiomeSource().createUncachedResolver(random);
            return new BiomeManager((qx, qy, qz) -> resolver.getNoiseBiome(qx, Mth.clamp(qy, lowest, highest), qz),
                    BiomeManager.obfuscateSeed(seed));
            *///?} else {
            var biomes = generator.getBiomeSource();
            var sampler = random.sampler();
            return new BiomeManager((qx, qy, qz) -> biomes.getNoiseBiome(qx, Mth.clamp(qy, lowest, highest), qz, sampler),
                    BiomeManager.obfuscateSeed(seed));
            //?}
        }

        /** Whether a biome is in a tag: the generator's own say, or those of {@link #tags} when it has none bound. */
        boolean is(Holder<Biome> biome, TagKey<Biome> tag) {
            return tags == null ? biome.is(tag) : tags.has(biome, tag);
        }
    }

    /**
     * Which biomes a tag holds, read from other registries than the generator's: the game's own,
     * built again for a client ({@link #vanilla}), come without tags, which data packs add. A
     * client reads them from its level, where the server sent them; none known, no biome is in one.
     */
    public static final class Tags {
        private final Function<TagKey<Biome>, Set<ResourceKey<Biome>>> reader;
        private final Map<TagKey<Biome>, Set<ResourceKey<Biome>>> held = new ConcurrentHashMap<>();

        /** The tags of some registries; none known, no biome is in one. */
        static Tags of(HolderLookup.@Nullable Provider registries) {
            return new Tags(tag -> read(registries, tag));
        }

        Tags(Function<TagKey<Biome>, Set<ResourceKey<Biome>>> reader) {
            this.reader = reader;
        }

        boolean has(Holder<Biome> biome, TagKey<Biome> tag) {
            Set<ResourceKey<Biome>> keys = held.computeIfAbsent(tag, reader);
            return biome.unwrapKey().map(keys::contains).orElse(false);
        }

        private static Set<ResourceKey<Biome>> read(HolderLookup.@Nullable Provider registries, TagKey<Biome> tag) {
            if (registries == null) return Set.of();
            Set<ResourceKey<Biome>> keys = new HashSet<>();
            registries.lookupOrThrow(Registries.BIOME).get(tag)
                    .ifPresent(set -> set.forEach(holder -> holder.unwrapKey().ifPresent(keys::add)));
            return keys;
        }
    }

    /**
     * The land a chunk's animals are drawn on: the generator's, for a chunk the game has not made
     * yet ({@link Generated}), or what a far-terrain mod recorded of it where no seed is known
     * ({@link RecordedLand}). One chunk after the other, on one thread.
     */
    interface Land {
        String dimension();

        long seed();

        DimensionType type();

        /** Whether mobs are {@link SeedDraws#filled} at random here: the End. */
        boolean filled();

        /** The biome a chunk's first animals are those of, from its corner. */
        Holder<Biome> biome(int minX, int minZ);

        /** The biome their odds are read from: the same but on 26.3, where the game reads it unzoomed. */
        default Holder<Biome> oddsBiome(int minX, int minZ) {
            return biome(minX, minZ);
        }

        /** The biome under a mob's feet. */
        Holder<Biome> under(double x, int y, double z);

        /** The height a mob stands at on a column, or {@code MIN_VALUE} where it cannot. */
        int top(int x, int z);

        /** Whether a turtle may stand this high, the one rule bare terrain can tell: on a beach low enough. */
        boolean beach(int y);

        boolean is(Holder<Biome> biome, TagKey<Biome> tag);
    }

    /** The land as the game's generator makes it, on the bare terrain of its noise. */
    private static final class Generated implements Land {
        private final Source source;
        private final BiomeManager biomes;
        private final Map<Long, Integer> tops = new HashMap<>();

        Generated(Source source, BiomeManager biomes) {
            this.source = source;
            this.biomes = biomes;
        }

        @Override
        public String dimension() {
            return source.dimension();
        }

        @Override
        public long seed() {
            return source.seed();
        }

        @Override
        public DimensionType type() {
            return source.type();
        }

        @Override
        public boolean filled() {
            return source.filled();
        }

        /** The biome the game reads for them: at the chunk's corner, at the top of the world; the End's at its middle. */
        @Override
        public Holder<Biome> biome(int minX, int minZ) {
            int in = source.filled() ? 8 : 0;
            return biomes.getBiome(new BlockPos(minX + in, topY(source.height()), minZ + in));
        }

        //? if >=26.3 <26.4 {
        /*@Override
        public Holder<Biome> oddsBiome(int minX, int minZ) {
            return biomes.getNoiseBiomeAtPosition(minX + 0.5, topY(source.height()) + 0.5, minZ + 0.5);
        }
        *///?}

        @Override
        public Holder<Biome> under(double x, int y, double z) {
            return biomes.getBiome(BlockPos.containing(x, y, z));
        }

        @Override
        public int top(int x, int z) {
            return tops.computeIfAbsent(chunk(x, z), key -> SeedDraws.top(source, x, z));
        }

        @Override
        public boolean beach(int y) {
            return y < source.seaLevel() + 4;
        }

        @Override
        public boolean is(Holder<Biome> biome, TagKey<Biome> tag) {
            return source.is(biome, tag);
        }
    }

    /** Whether a dimension's mobs are drawn at random: the End's, told by its biomes. */
    static boolean fills(ChunkGenerator generator) {
        return generator.getBiomeSource() instanceof TheEndBiomeSource;
    }

    /** The biome key {@link #vanillaKeys} gives for the End's own biome source, which has no preset. */
    static final String END_BIOMES = "minecraft:the_end";

    /**
     * What a server says of a dimension whose generator is the game's own, for a client to build it
     * again from the seed: the noise settings ({@code minecraft:overworld}, {@code large_biomes},
     * {@code amplified}, {@code end}) and the biome preset ({@link #END_BIOMES} for the End's). Null
     * for any other generator: a mod's or a data pack's, which the client cannot build.
     */
    public static String @Nullable [] vanillaKeys(ServerLevel level) {
        if (Source.of(level) == null) return null;
        if (!(level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator noise)) return null;
        if (noise.getBiomeSource() instanceof TheEndBiomeSource) {
            return noise.stable(NoiseGeneratorSettings.END)
                    ? new String[]{NoiseGeneratorSettings.END.identifier().toString(), END_BIOMES} : null;
        }
        if (!(noise.getBiomeSource() instanceof MultiNoiseBiomeSource biomes)
                || !biomes.stable(MultiNoiseBiomeSourceParameterLists.OVERWORLD)) return null;
        // A data pack that adds biomes to the preset keeps its name: its biomes tell it apart.
        for (Holder<Biome> biome : biomes.possibleBiomes()) {
            if (biome.unwrapKey().map(key -> !key.identifier().getNamespace().equals("minecraft")).orElse(true)) return null;
        }
        for (ResourceKey<NoiseGeneratorSettings> key : List.of(NoiseGeneratorSettings.OVERWORLD,
                NoiseGeneratorSettings.LARGE_BIOMES, NoiseGeneratorSettings.AMPLIFIED)) {
            if (noise.stable(key)) {
                return new String[]{key.identifier().toString(), MultiNoiseBiomeSourceParameterLists.OVERWORLD.identifier().toString()};
            }
        }
        return null;
    }

    /**
     * The game's own generator for a dimension, built from the seed a server shares and the keys
     * of {@link #vanillaKeys}; null when those keys are not the game's. Slow the first time: the
     * game's registries are built once ({@code VanillaRegistries}). Biome tags are read from
     * {@code tags}, the client level's registries.
     */
    public static @Nullable Source vanilla(String dimension, long seed, String settingsKey, String biomesKey,
                                           LevelHeightAccessor height, DimensionType type,
                                           HolderLookup.@Nullable Provider tags) {
        HolderLookup.Provider lookup = VanillaLookup.get();
        var settings = lookup.lookupOrThrow(Registries.NOISE_SETTINGS).get(key(Registries.NOISE_SETTINGS, settingsKey));
        if (settings.isEmpty()) return null;
        net.minecraft.world.level.biome.BiomeSource biomeSource;
        if (biomesKey.equals(END_BIOMES)) {
            biomeSource = TheEndBiomeSource.create(lookup.lookupOrThrow(Registries.BIOME));
        } else {
            var preset = lookup.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                    .get(key(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST, biomesKey));
            if (preset.isEmpty()) return null;
            Holder<MultiNoiseBiomeSourceParameterList> list = preset.get();
            biomeSource = MultiNoiseBiomeSource.createFromPreset(list);
        }
        NoiseBasedChunkGenerator generator = new NoiseBasedChunkGenerator(biomeSource, settings.get());
        //? if >=26.4 {
        /*RandomState random = RandomState.createForGenerator(lookup.lookupOrThrow(Registries.NOISE), seed, generator, height);
        *///?} else if >=26.3 {
        /*RandomState random = RandomState.create(lookup.lookupOrThrow(Registries.NOISE), seed, settings.get().value());
        *///?} else
        RandomState random = RandomState.create(settings.get().value(), lookup.lookupOrThrow(Registries.NOISE), seed);
        return new Source(dimension, generator, random, seed, height, type, settings.get().value().seaLevel(),
                Tags.of(tags), fills(generator));
    }

    /** The game's own registries, as built for {@link #vanilla}. */
    static HolderLookup.Provider vanillaLookup() {
        return VanillaLookup.get();
    }

    /** The game's registries, built once, on the first thread that asks. */
    private static final class VanillaLookup {
        private static volatile HolderLookup.@Nullable Provider built;

        static synchronized HolderLookup.Provider get() {
            if (built == null) {
                //? if >=26.3 {
                /*built = net.minecraft.data.registries.VanillaRegistries.createWorldLookup();
                *///?} else
                built = net.minecraft.data.registries.VanillaRegistries.createLookup();
            }
            return built;
        }
    }

    private static <T> ResourceKey<T> key(ResourceKey<? extends net.minecraft.core.Registry<T>> registry, String id) {
        Identifier location = Identifier.tryParse(id);
        return ResourceKey.create(registry, location != null ? location : Identifier.fromNamespaceAndPath("minecraft", "none"));
    }

    /** Whether a mob is one foreseen here, not one the game made: by its id alone. */
    public static boolean foreseen(UUID id) {
        return id.version() == 3;
    }

    /**
     * The first animals of one chunk: every one is drawn, each taking its share of the random as in
     * the game, and those a server shares ({@link MobKinds}) kept. Throws what the generator throws.
     */
    public static List<PositionsMessage.Mob> spawns(Source source, BiomeManager biomes, int cx, int cz) {
        return spawns(new Generated(source, biomes), cx, cz);
    }

    /** The same draws on any land: the game's own only on the {@link Generated} one. */
    static List<PositionsMessage.Mob> spawns(Land land, int cx, int cz) {
        if (land.filled()) return filled(land, cx, cz);
        int minX = cx << 4, minZ = cz << 4;
        Holder<Biome> biome = land.biome(minX, minZ);
        // From 26.3 the animals and their odds are environment attributes: the dimension's, then the biome's.
        // 26.4 reads both from the zoomed biome of that block; 26.3 the odds from the unzoomed one.
        //? if >=26.4 {
        /*MobSpawnSettings settings = attribute(land, biome, EnvironmentAttributes.NATURAL_MOB_SPAWNS);
        float probability = attribute(land, biome, EnvironmentAttributes.CREATURE_WORLD_GEN_SPAWN_PROBABILITY);
        var creatures = settings.getMobsToSpawn(MobCategory.CREATURE);
        *///?} else if >=26.3 {
        /*MobSpawnSettings settings = attribute(land, biome, EnvironmentAttributes.NATURAL_MOB_SPAWNS);
        float probability = attribute(land, land.oddsBiome(minX, minZ), EnvironmentAttributes.CREATURE_WORLD_GEN_SPAWN_PROBABILITY);
        var creatures = settings.getMobsToSpawn(MobCategory.CREATURE);
        *///?} else {
        MobSpawnSettings settings = biome.value().getMobSettings();
        float probability = settings.getCreatureProbability();
        var creatures = settings.getMobs(MobCategory.CREATURE);
        //?}
        if (creatures.isEmpty()) return List.of();

        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        random.setDecorationSeed(land.seed(), minX, minZ);
        List<PositionsMessage.Mob> mobs = new ArrayList<>();
        List<Float> widths = new ArrayList<>();
        int index = 0;
        while (random.nextFloat() < probability) {
            var picked = creatures.getRandom(random);
            if (picked.isEmpty()) continue;
            MobSpawnSettings.SpawnerData data = picked.get();
            EntityType<?> type = type(data);
            int count = count(data, random);
            int x = minX + random.nextInt(16), z = minZ + random.nextInt(16);
            int startX = x, startZ = z;
            String id = EntityType.getKey(type).toString();
            int kind = MobKinds.kind(id);
            Random group = new Random(mix(land.seed(), cx, cz, index * 31L + 7));
            Look look = new Look(id, land, group);
            for (int member = 0; member < count; member++) {
                boolean placed = false;
                for (int attempt = 0; !placed && attempt < 4; attempt++) {
                    int y = type.canSummon() ? land.top(x, z) : Integer.MIN_VALUE;
                    if (y != Integer.MIN_VALUE) {
                        // Turned down by its own rules: the game tries the same spot again, with no draw.
                        if (!allowed(id, y, land)) continue;
                        float width = type.getWidth();
                        double px = Mth.clamp(x, minX + width, minX + 16.0 - width);
                        double pz = Mth.clamp(z, minZ + width, minZ + 16.0 - width);
                        random.nextFloat(); // Which way it faces.
                        placed = true;
                        if (kind > 0) {
                            UUID uuid = id(land.seed(), land.dimension(), cx, cz, index);
                            Random own = new Random(uuid.getLeastSignificantBits());
                            boolean baby = look.baby(own);
                            // The biome under its feet, as the game reads it: not the chunk corner's, high above.
                            int variant = look.variant(own, () -> land.under(px, y, pz));
                            mobs.add(new PositionsMessage.Mob(uuid, px, y, pz, kind, land.dimension(), baby, variant, null));
                            widths.add(width);
                        }
                        index++;
                    }
                    x += random.nextInt(5) - random.nextInt(5);
                    z += random.nextInt(5) - random.nextInt(5);
                    while (x < minX || x >= minX + 16 || z < minZ || z >= minZ + 16) {
                        x = startX + random.nextInt(5) - random.nextInt(5);
                        z = startZ + random.nextInt(5) - random.nextInt(5);
                    }
                }
            }
            index++;
        }
        if (mobs.isEmpty()) return List.of();
        return List.copyOf(apart(mobs, widths, minX, minZ, land::top));
    }

    /** How many times the animals of a chunk are pushed apart, as many ticks of the game's pushing. */
    private static final int PUSHES = 8;

    /**
     * The animals of a chunk moved off each other, as the game's pushing moves them on their first
     * ticks: it places a group's members a few blocks apart at random, often none, and two chickens
     * born on one block part at once. A copy pushes nothing, and two guessed there stood on each
     * other for good, one mob drawn twice. Each overlapping pair is moved apart along the line
     * between them, or a way its id picks when they stand on one spot, inside the chunk and onto
     * the ground there; the same animals always end in the same places, here and on a server.
     */
    static List<PositionsMessage.Mob> apart(List<PositionsMessage.Mob> mobs, List<Float> widths, int minX, int minZ,
                                             java.util.function.IntBinaryOperator ground) {
        int n = mobs.size();
        double[] x = new double[n], z = new double[n];
        for (int i = 0; i < n; i++) {
            x[i] = mobs.get(i).x();
            z[i] = mobs.get(i).z();
        }
        boolean moved = false;
        for (int push = 0; push < PUSHES; push++) {
            boolean overlap = false;
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    // A block apart in height still overlaps on screen, and one may be set down to the other's level.
                    if (Math.abs(mobs.get(i).y() - mobs.get(j).y()) >= 2) continue;
                    double room = (widths.get(i) + widths.get(j)) / 2 + GAP;
                    double dx = x[j] - x[i], dz = z[j] - z[i], d = Math.hypot(dx, dz);
                    if (d >= room) continue;
                    overlap = true;
                    if (d < 1e-6) {
                        // On one spot: a way of its own, from the id, the same every time.
                        double angle = (mobs.get(j).id().getMostSignificantBits() & 0xFFFF) / 65536.0 * Math.PI * 2;
                        dx = Math.cos(angle);
                        dz = Math.sin(angle);
                        d = 1;
                    }
                    double half = (room - Math.hypot(x[j] - x[i], z[j] - z[i])) / 2;
                    x[i] -= dx / d * half;
                    z[i] -= dz / d * half;
                    x[j] += dx / d * half;
                    z[j] += dz / d * half;
                    for (int k : new int[]{i, j}) {
                        x[k] = Mth.clamp(x[k], minX + widths.get(k), minX + 16.0 - widths.get(k));
                        z[k] = Mth.clamp(z[k], minZ + widths.get(k), minZ + 16.0 - widths.get(k));
                    }
                }
            }
            if (!overlap) break;
            moved = true;
        }
        if (!moved) return mobs;
        List<PositionsMessage.Mob> placed = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            PositionsMessage.Mob mob = mobs.get(i);
            if (x[i] == mob.x() && z[i] == mob.z()) {
                placed.add(mob);
                continue;
            }
            // On the ground where it was moved to: a step up or down, never in the air.
            int y = ground.applyAsInt(Mth.floor(x[i]), Mth.floor(z[i]));
            if (y == Integer.MIN_VALUE || Math.abs(y - mob.y()) > 1) y = (int) mob.y();
            placed.add(new PositionsMessage.Mob(mob.id(), x[i], y, z[i], mob.kind(), mob.dimension(), mob.baby(),
                    mob.variant(), mob.extra()));
        }
        return placed;
    }

    /** Blocks left between two animals pushed apart. */
    private static final double GAP = 0.05;

    /** Chunks of land, out of a hundred, given a group of monsters in a dimension {@link Source#filled}. */
    private static final int FILL_CHANCE = 30;

    /**
     * A guess at the monsters of a chunk where the game puts none as it generates it, the End: they
     * spawn around the players and despawn once they leave. One group of the kinds its biome lists
     * now and then, the same for the same chunk every time, on columns of land. Never the game's draws.
     */
    private static List<PositionsMessage.Mob> filled(Land land, int cx, int cz) {
        int minX = cx << 4, minZ = cz << 4;
        Holder<Biome> biome = land.biome(minX, minZ);
        //? if >=26.3 {
        /*var monsters = attribute(land, biome, EnvironmentAttributes.NATURAL_MOB_SPAWNS).getMobsToSpawn(MobCategory.MONSTER);
        *///?} else
        var monsters = biome.value().getMobSettings().getMobs(MobCategory.MONSTER);
        if (monsters.isEmpty()) return List.of();
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(mix(land.seed(), cx, cz, 0x456E64L)));
        if (random.nextInt(100) >= FILL_CHANCE) return List.of();
        var picked = monsters.getRandom(random);
        if (picked.isEmpty()) return List.of();
        EntityType<?> type = type(picked.get());
        int kind = MobKinds.kind(EntityType.getKey(type).toString());
        if (kind <= 0 || !type.canSummon()) return List.of();
        int count = 1 + random.nextInt(Math.max(1, count(picked.get(), random)));
        float width = type.getWidth();
        List<PositionsMessage.Mob> mobs = new ArrayList<>();
        int index = 0;
        for (int member = 0; member < count; member++) {
            for (int attempt = 0; attempt < 4; attempt++) {
                int x = minX + random.nextInt(16), z = minZ + random.nextInt(16);
                int y = land.top(x, z);
                if (y == Integer.MIN_VALUE) continue;
                double px = Mth.clamp(x + 0.5, minX + width, minX + 16.0 - width);
                double pz = Mth.clamp(z + 0.5, minZ + width, minZ + 16.0 - width);
                mobs.add(new PositionsMessage.Mob(id(land.seed(), land.dimension(), cx, cz, index++), px, y, pz, kind,
                        land.dimension(), false, 0, null));
                break;
            }
        }
        return mobs.isEmpty() ? List.of() : List.copyOf(mobs);
    }

    //? if >=26.3 {
    /*/^* An attribute where nothing but the dimension and the biome sets it, as in a chunk being generated. ^/
    private static <T> T attribute(Land land, Holder<Biome> biome, EnvironmentAttribute<T> attribute) {
        T value = attribute.defaultValue();
        value = land.type().attributes().applyModifier(attribute, value);
        return biome.value().getAttributes().applyModifier(attribute, value);
    }
    *///?}

    /**
     * The height an animal stands at on a column of bare terrain, or {@code MIN_VALUE} where it
     * cannot: water or lava on top, or nothing at all.
     */
    private static int top(Source source, int x, int z) {
        LevelHeightAccessor height = source.height();
        NoiseColumn column = source.generator().getBaseColumn(x, z, height, source.random());
        for (int y = height.getMinY() + height.getHeight() - 1; y >= height.getMinY(); y--) {
            BlockState state = column.getBlock(y);
            // From 26.4 the column leaves its solid blocks null: the dimension's default block,
            // put in later.
            if (state == null) return y + 1;
            if (state.isAir()) continue;
            return state.getFluidState().isEmpty() ? y + 1 : Integer.MIN_VALUE;
        }
        return Integer.MIN_VALUE;
    }

    /**
     * The game's own rules for a kind, where the bare terrain can tell them: a turtle only on a
     * beach low enough. The others want grass, sand or snow, which the bare terrain does not have.
     */
    private static boolean allowed(String type, int y, Land land) {
        return !type.equals("minecraft:turtle") || land.beach(y);
    }

    /**
     * How a group looks: what its members share (a herd of horses one coat, a family of rabbits
     * one fur, a pack of wolves the coat of the first one's biome), then each one's own, with the
     * game's odds and rules.
     */
    private static final class Look {
        final String type;
        final Land land;
        final float babies;
        /** The group's draw: a coat, or the odds its fur is picked with. */
        final int roll;
        /** What the first member's biome gives the whole group, -1 before one stands. */
        int shared = -1;
        int members;

        Look(String type, Land land, Random group) {
            this.type = type;
            this.land = land;
            this.roll = switch (type) {
                case "minecraft:horse" -> group.nextInt(7);
                case "minecraft:llama" -> group.nextInt(4);
                case "minecraft:rabbit" -> group.nextInt(100);
                default -> 0;
            };
            // The first of a group is never a baby; the game's odds for each one after it.
            this.babies = switch (type) {
                case "minecraft:rabbit", "minecraft:polar_bear", "minecraft:ocelot" -> 1.0F;
                case "minecraft:donkey", "minecraft:mule", "minecraft:panda" -> 0.2F;
                case "minecraft:fox", "minecraft:parrot" -> 0.0F;
                default -> 0.05F;
            };
        }

        boolean baby(Random own) {
            return members++ > 0 && own.nextFloat() <= babies;
        }

        /** A member's variant ({@link MobKinds#nbt}); the biome where it stands is read only for a kind it changes. */
        int variant(Random own, Supplier<Holder<Biome>> biome) {
            return switch (type) {
                case "minecraft:horse" -> roll | own.nextInt(5) << 8;
                case "minecraft:llama" -> roll;
                case "minecraft:parrot" -> own.nextInt(5);
                case "minecraft:rabbit", "minecraft:fox", "minecraft:wolf" -> {
                    if (shared < 0) shared = ofGroup(biome.get());
                    yield shared;
                }
                case "minecraft:sheep" -> sheep(biome.get(), own);
                //? if >=1.21.5 {
                case "minecraft:cow", "minecraft:pig", "minecraft:chicken" -> climate(biome.get(),
                        BiomeTags.SPAWNS_WARM_VARIANT_FARM_ANIMALS, BiomeTags.SPAWNS_COLD_VARIANT_FARM_ANIMALS);
                //?}
                case "minecraft:frog" -> climate(biome.get(), BiomeTags.SPAWNS_WARM_VARIANT_FROGS, BiomeTags.SPAWNS_COLD_VARIANT_FROGS);
                default -> 0;
            };
        }

        private int ofGroup(Holder<Biome> biome) {
            return switch (type) {
                case "minecraft:rabbit" -> rabbit(biome);
                case "minecraft:fox" -> MobKinds.variant(type, land.is(biome, BiomeTags.SPAWNS_SNOW_FOXES) ? "snow" : "red");
                default -> MobKinds.variant(type, wolf(biome));
            };
        }

        private int climate(Holder<Biome> biome, TagKey<Biome> warm, TagKey<Biome> cold) {
            return MobKinds.variant(type, land.is(biome, warm) ? "minecraft:warm"
                    : land.is(biome, cold) ? "minecraft:cold" : "minecraft:temperate");
        }

        /** {@code Rabbit.getRandomRabbitVariant}: brown 0, white 1, black 2, splotched 3, gold 4, salt 5. */
        private int rabbit(Holder<Biome> biome) {
            if (land.is(biome, BiomeTags.SPAWNS_WHITE_RABBITS)) return roll < 80 ? 1 : 3;
            if (land.is(biome, BiomeTags.SPAWNS_GOLD_RABBITS)) return 4;
            return roll < 50 ? 0 : roll < 90 ? 5 : 2;
        }

        /** The game's {@code wolf_variant} data: a coat per biome, the pale one everywhere else and before 1.20.5. */
        private String wolf(Holder<Biome> biome) {
            //? if >=1.20.5 {
            if (biome.is(Biomes.FOREST)) return "minecraft:woods";
            if (biome.is(Biomes.SNOWY_TAIGA)) return "minecraft:ashen";
            if (biome.is(Biomes.OLD_GROWTH_PINE_TAIGA)) return "minecraft:black";
            if (biome.is(Biomes.OLD_GROWTH_SPRUCE_TAIGA)) return "minecraft:chestnut";
            if (biome.is(Biomes.GROVE)) return "minecraft:snowy";
            if (land.is(biome, BiomeTags.IS_SAVANNA)) return "minecraft:spotted";
            if (land.is(biome, BiomeTags.IS_JUNGLE)) return "minecraft:rusty";
            if (land.is(biome, BiomeTags.IS_BADLANDS)) return "minecraft:striped";
            //?}
            return "minecraft:pale";
        }

        /** {@code SheepColorSpawnRules}, as wool colour ids: most white, brown where warm, black where cold. */
        private int sheep(Holder<Biome> biome, Random own) {
            int common = 0;
            int[] rare = {15, 7, 8, 12};
            //? if >=1.21.5 {
            if (land.is(biome, BiomeTags.SPAWNS_WARM_VARIANT_FARM_ANIMALS)) {
                common = 12;
                rare = new int[]{7, 8, 0, 15};
            } else if (land.is(biome, BiomeTags.SPAWNS_COLD_VARIANT_FARM_ANIMALS)) {
                common = 15;
                rare = new int[]{8, 7, 0, 12};
            }
            //?}
            int roll = own.nextInt(100);
            if (roll < 5) return rare[0];
            if (roll < 10) return rare[1];
            if (roll < 15) return rare[2];
            if (roll < 18) return rare[3];
            return own.nextInt(500) == 0 ? 6 : common;
        }
    }

    /**
     * The id of a foreseen mob: always the same for the same mob of the same world, version 3. The
     * chunk's own, its last 16 bits its place among the chunk's draws ({@link #index}), so that a
     * file can keep that place alone ({@code Foresight}).
     */
    static UUID id(long seed, String dimension, int cx, int cz, int index) {
        ByteBuffer bytes = ByteBuffer.allocate(16 + dimension.length() * 3);
        bytes.putLong(seed).putInt(cx).putInt(cz).put(dimension.getBytes(StandardCharsets.UTF_8));
        UUID chunk = UUID.nameUUIDFromBytes(java.util.Arrays.copyOf(bytes.array(), bytes.position()));
        return new UUID(chunk.getMostSignificantBits(), chunk.getLeastSignificantBits() & ~0xFFFFL | index & 0xFFFF);
    }

    /** A foreseen mob's place among its chunk's draws, from its id. */
    static int index(UUID id) {
        return (int) (id.getLeastSignificantBits() & 0xFFFF);
    }

    private static long mix(long seed, int cx, int cz, long salt) {
        long h = seed ^ (cx * 0x9E3779B97F4A7C15L) ^ (cz * 0xC2B2AE3D27D4EB4FL) ^ (salt * 0x165667B19E3779F9L);
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }

    // --- What changed between versions ---------------------------------------------------

    /** The game rule that keeps every mob from spawning, a chunk's first animals included. */
    private static boolean spawnsMobs(ServerLevel level) {
        // Before 1.21.11 the game puts them there whatever the rule says.
        //? if >=1.21.11 {
        return level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.SPAWN_MOBS);
        //?} else
        /*return true;*/
    }

    /** Where the game reads the biome of a chunk's first animals: the top block of the world. */
    private static int topY(LevelHeightAccessor height) {
        return height.getMinY() + height.getHeight() - 1;
    }

    // SpawnerData became a record in 1.21.5.
    private static EntityType<?> type(MobSpawnSettings.SpawnerData data) {
        //? if >=1.21.5 {
        return data.type();
        //?} else
        /*return data.type;*/
    }

    /** How many in a group: one draw, between the two counts; a value provider from 26.3, which draws the same. */
    private static int count(MobSpawnSettings.SpawnerData data, WorldgenRandom random) {
        //? if >=26.3 {
        /*return data.count().sample(random);
        *///?} elif >=1.21.5 {
        return data.minCount() + random.nextInt(1 + data.maxCount() - data.minCount());
        //?} else
        /*return data.minCount + random.nextInt(1 + data.maxCount - data.minCount);*/
    }

    /** A chunk's two coordinates in one number, as the game packs them. */
    public static long chunk(int x, int z) {
        return (x & 0xFFFFFFFFL) | (z & 0xFFFFFFFFL) << 32;
    }

    public static int chunkX(long chunk) {
        return (int) chunk;
    }

    public static int chunkZ(long chunk) {
        return (int) (chunk >>> 32);
    }
}
