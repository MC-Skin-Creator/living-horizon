package fr.clixmods.livinghorizon.track;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.clixmods.livinghorizon.GameBoot;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.dimension.DimensionType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The draws of a chunk's first animals: the ids, the packing, and the game's generator built from a seed. */
class SeedDrawsTest {
    @BeforeAll
    static void boot() {
        GameBoot.start();
    }

    @Test
    void tellsAForeseenMobByItsIdAlone() {
        // The game gives its mobs random ids, version 4; those foreseen are name-based, version 3.
        for (int i = 0; i < 100; i++) assertFalse(SeedDraws.foreseen(UUID.randomUUID()));
        assertTrue(SeedDraws.foreseen(UUID.nameUUIDFromBytes("a cow".getBytes(StandardCharsets.UTF_8))));
    }

    @Test
    void buildsTheGamesGeneratorFromASeedAndDrawsTheSameAnimalsEveryTime() {
        // What a client does with the seed a server shares: the game's overworld, built again.
        DimensionType overworld = SeedDraws.vanillaLookup().lookupOrThrow(Registries.DIMENSION_TYPE)
                .getOrThrow(BuiltinDimensionTypes.OVERWORLD).value();
        LevelHeightAccessor height = LevelHeightAccessor.create(-64, 384);
        SeedDraws.Source source = SeedDraws.vanilla("minecraft:overworld", 4242L, "minecraft:overworld",
                "minecraft:overworld", height, overworld, null);
        assertNotNull(source);
        assertNull(SeedDraws.vanilla("minecraft:overworld", 4242L, "somemod:islands", "minecraft:overworld", height, overworld, null));
        long[] chunks = new long[256];
        for (int i = 0; i < chunks.length; i++) chunks[i] = SeedDraws.chunk(i % 16 - 8, i / 16 - 8);
        Long2ObjectMap<List<PositionsMessage.Mob>> first = SeedMobs.draw(source, chunks, null);
        Long2ObjectMap<List<PositionsMessage.Mob>> again = SeedMobs.draw(source, chunks, null);
        assertFalse(first.isEmpty(), "no animal in 256 chunks of an overworld");
        assertEquals(first, again);
        for (List<PositionsMessage.Mob> mobs : first.values()) {
            for (PositionsMessage.Mob mob : mobs) {
                assertTrue(SeedDraws.foreseen(mob.id()));
                assertTrue(MobKinds.type(mob.kind()) != null);
                assertEquals("minecraft:overworld", mob.dimension());
            }
        }
    }

    @Test
    void neverStandsTwoGuessedAnimalsOnEachOther() {
        // The game places a group's members a few blocks apart at random, often not at all: two
        // chickens born on one block, which push each other apart on their first tick. Copies never
        // push: guessed there, they stood on each other for good, a mob drawn twice (issue #502).
        DimensionType overworld = SeedDraws.vanillaLookup().lookupOrThrow(Registries.DIMENSION_TYPE)
                .getOrThrow(BuiltinDimensionTypes.OVERWORLD).value();
        SeedDraws.Source source = SeedDraws.vanilla("minecraft:overworld", 4242L, "minecraft:overworld",
                "minecraft:overworld", LevelHeightAccessor.create(-64, 384), overworld, null);
        assertNotNull(source);
        long[] chunks = new long[1024];
        for (int i = 0; i < chunks.length; i++) chunks[i] = SeedDraws.chunk(i % 32 - 16, i / 32 - 16);
        int animals = 0;
        List<String> stacked = new java.util.ArrayList<>();
        for (List<PositionsMessage.Mob> mobs : SeedMobs.draw(source, chunks, null).values()) {
            animals += mobs.size();
            for (int i = 0; i < mobs.size(); i++) {
                for (int j = i + 1; j < mobs.size(); j++) {
                    PositionsMessage.Mob a = mobs.get(i), b = mobs.get(j);
                    double room = (width(a) + width(b)) / 2;
                    double apart = Math.hypot(a.x() - b.x(), a.z() - b.z());
                    if (apart < room && Math.abs(a.y() - b.y()) < 1) {
                        stacked.add(String.format("%s %.2f %.0f %.2f and %s %.2f apart", MobKinds.type(a.kind()), a.x(), a.y(),
                                a.z(), MobKinds.type(b.kind()), apart));
                    }
                }
            }
        }
        assertTrue(animals > 100, "too few animals to tell: " + animals);
        assertTrue(stacked.isEmpty(), stacked.size() + " pairs of " + animals + " guessed animals on each other, as "
                + stacked.subList(0, Math.min(5, stacked.size())));
    }

    private static double width(PositionsMessage.Mob mob) {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.tryParse(MobKinds.type(mob.kind()))).orElseThrow().getWidth();
    }

    @Test
    void guessesEndermenOnTheIslandsOfTheEnd() {
        // The game puts no mob in the End as it generates it: its endermen are guessed, on land only.
        DimensionType end = SeedDraws.vanillaLookup().lookupOrThrow(Registries.DIMENSION_TYPE)
                .getOrThrow(BuiltinDimensionTypes.END).value();
        LevelHeightAccessor height = LevelHeightAccessor.create(0, 256);
        SeedDraws.Source source = SeedDraws.vanilla("minecraft:the_end", 4242L, "minecraft:end", SeedDraws.END_BIOMES,
                height, end, null);
        assertNotNull(source);
        assertTrue(source.filled());
        // The main island, around the middle, and the void between it and the outer islands.
        long[] island = new long[144];
        for (int i = 0; i < island.length; i++) island[i] = SeedDraws.chunk(i % 12 - 6, i / 12 - 6);
        Long2ObjectMap<List<PositionsMessage.Mob>> first = SeedMobs.draw(source, island, null);
        assertFalse(first.isEmpty(), "no enderman on the main island");
        assertEquals(first, SeedMobs.draw(source, island, null));
        int enderman = MobKinds.kind("minecraft:enderman");
        for (List<PositionsMessage.Mob> mobs : first.values()) {
            for (PositionsMessage.Mob mob : mobs) {
                assertTrue(SeedDraws.foreseen(mob.id()));
                assertEquals(enderman, mob.kind());
                assertEquals("minecraft:the_end", mob.dimension());
                assertTrue(mob.y() > 0, "an enderman over the void");
            }
        }
        long[] gap = new long[64];
        for (int i = 0; i < gap.length; i++) gap[i] = SeedDraws.chunk(40 + i % 8, i / 8);
        assertTrue(SeedMobs.draw(source, gap, null).isEmpty(), "endermen in the void around the main island");
        assertFalse(MobKinds.shared("minecraft:enderman"), "a server would remember real endermen, which despawn");
    }

    @Test
    void dressesTheAnimalsForTheBiomeUnderTheirFeet() {
        // The game picks a cow's climate, a wolf's coat or a fox's fur from the biome where it stands.
        // The guessed ones were all temperate, pale and red, and a sheep's wool came from the biome of
        // its chunk's corner, at the top of the world.
        DimensionType overworld = SeedDraws.vanillaLookup().lookupOrThrow(Registries.DIMENSION_TYPE)
                .getOrThrow(BuiltinDimensionTypes.OVERWORLD).value();
        SeedDraws.Source bare = SeedDraws.vanilla("minecraft:overworld", 4242L, "minecraft:overworld",
                "minecraft:overworld", LevelHeightAccessor.create(-64, 384), overworld, null);
        assertNotNull(bare);
        SeedDraws.Source source = new SeedDraws.Source(bare.dimension(), bare.generator(), bare.random(), bare.seed(),
                bare.height(), bare.type(), bare.seaLevel(), new SeedDraws.Tags(tag -> biomes(path(tag))), false);
        // Far apart, to meet many biomes.
        long[] chunks = new long[6400];
        for (int i = 0; i < chunks.length; i++) chunks[i] = SeedDraws.chunk((i % 80 - 40) * 24, (i / 80 - 40) * 24);
        BiomeManager land = source.biomes();
        Map<String, Integer> worn = new TreeMap<>();
        for (List<PositionsMessage.Mob> mobs : SeedMobs.draw(source, chunks, null).values()) {
            Map<Integer, Integer> packs = new HashMap<>();
            for (PositionsMessage.Mob mob : mobs) {
                String type = MobKinds.type(mob.kind());
                String look = look(type, MobKinds.nbt(type, mob.variant(), false));
                if (look == null) continue;
                worn.merge(type + " " + look, 1, Integer::sum);
                if (type.equals("minecraft:wolf") || type.equals("minecraft:fox")) {
                    // One coat a group, the first one's: on an edge the others may stand in the next biome.
                    assertEquals(packs.computeIfAbsent(mob.kind(), kind -> mob.variant()), mob.variant(), "two coats in a pack");
                }
                Set<String> around = new TreeSet<>();
                for (int dx = -12; dx <= 12; dx += 4) {
                    for (int dz = -12; dz <= 12; dz += 4) {
                        around.add(land.getBiome(BlockPos.containing(mob.x() + dx, mob.y(), mob.z() + dz)).unwrapKey().orElseThrow()
                                .identifier().toString());
                    }
                }
                // Moved off its neighbour since, or in a pack on an edge: only the middle of a biome tells.
                if (around.size() == 1) assertEquals(expected(type, around.iterator().next()), look, type + " in " + around);
            }
        }
        List<String> looks = new ArrayList<>(List.of("minecraft:fox snow", "minecraft:fox red"));
        //? if >=1.21.5 {
        for (String type : List.of("minecraft:cow", "minecraft:pig", "minecraft:chicken")) {
            for (String climate : List.of("temperate", "warm", "cold")) looks.add(type + " minecraft:" + climate);
        }
        //?}
        //? if >=1.20.5 {
        looks.addAll(List.of("minecraft:wolf minecraft:pale", "minecraft:wolf minecraft:ashen", "minecraft:wolf minecraft:woods"));
        //?}
        assertTrue(worn.keySet().containsAll(looks), "not every look was met: " + worn);
    }

    /** A tag's name; by reference, since the renames of stonecutter.gradle.kts take a call for a ResourceKey's. */
    private static String path(TagKey<Biome> tag) {
        return Optional.of(tag).map(TagKey::location).orElseThrow().getPath();
    }

    /** The variant a kind's saved data names, its default when it names none; null for a kind with none by name. */
    private static String look(String type, String nbt) {
        if (!MobKinds.named(type)) return null;
        String field = MobKinds.variantField(type) + ":\"";
        int at = nbt.indexOf(field);
        if (at < 0) return type.equals("minecraft:fox") ? "red" : type.equals("minecraft:wolf") ? "minecraft:pale" : "minecraft:temperate";
        return nbt.substring(at + field.length(), nbt.indexOf('"', at + field.length()));
    }

    /** What the game's data gives a kind in a biome. */
    private static String expected(String type, String biome) {
        ResourceKey<Biome> key = ResourceKey.create(Registries.BIOME, Identifier.tryParse(biome));
        switch (type) {
            case "minecraft:fox" -> {
                return biomes("spawns_snow_foxes").contains(key) ? "snow" : "red";
            }
            case "minecraft:wolf" -> {
                //? if >=1.20.5 {
                for (String coat : List.of("spotted", "snowy", "black", "ashen", "rusty", "woods", "chestnut", "striped")) {
                    JsonObject data = json("/data/minecraft/wolf_variant/" + coat + ".json");
                    //? if >=1.21.5 {
                    data = data.getAsJsonArray("spawn_conditions").get(0).getAsJsonObject().getAsJsonObject("condition");
                    //?}
                    String where = data.get("biomes").getAsString();
                    if (where.equals(biome) || where.startsWith("#") && biomes(where.substring("#minecraft:".length())).contains(key)) {
                        return "minecraft:" + coat;
                    }
                }
                //?}
                return "minecraft:pale";
            }
            default -> {
                //? if <1.21.5 {
                /*if (!type.equals("minecraft:frog")) return "minecraft:temperate";
                *///?}
                String kinds = type.equals("minecraft:frog") ? "frogs" : "farm_animals";
                return biomes("spawns_warm_variant_" + kinds).contains(key) ? "minecraft:warm"
                        : biomes("spawns_cold_variant_" + kinds).contains(key) ? "minecraft:cold" : "minecraft:temperate";
            }
        }
    }

    /** The biomes of a tag, read from the game's own data: its registries built in a test come without them. */
    private static Set<ResourceKey<Biome>> biomes(String tag) {
        Set<ResourceKey<Biome>> held = new HashSet<>();
        for (JsonElement value : json("/data/minecraft/tags/worldgen/biome/" + tag + ".json").getAsJsonArray("values")) {
            String name = value.getAsString();
            if (name.startsWith("#")) held.addAll(biomes(name.substring("#minecraft:".length())));
            else held.add(ResourceKey.create(Registries.BIOME, Identifier.tryParse(name)));
        }
        return held;
    }

    private static JsonObject json(String path) {
        try (var in = Biome.class.getResourceAsStream(path)) {
            assertNotNull(in, "the game has no " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new AssertionError(path, e);
        }
    }

    @Test
    void packsAChunkAsTheGameDoes() {
        int[][] chunks = {{0, 0}, {1, -1}, {-30000, 29999}, {123456, -654321}};
        for (int[] chunk : chunks) {
            long packed = SeedDraws.chunk(chunk[0], chunk[1]);
            //? if >=26.1 {
            /*assertEquals(new ChunkPos(chunk[0], chunk[1]).pack(), packed);
            *///?} else
            assertEquals(ChunkPos.asLong(chunk[0], chunk[1]), packed);
            assertEquals(chunk[0], SeedDraws.chunkX(packed));
            assertEquals(chunk[1], SeedDraws.chunkZ(packed));
        }
    }
}
