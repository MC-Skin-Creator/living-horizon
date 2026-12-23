package fr.clixmods.livinghorizon.track;

import fr.clixmods.livinghorizon.GameBoot;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.dimension.DimensionType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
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
