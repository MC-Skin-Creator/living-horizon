package fr.clixmods.livinghorizon.track;

import fr.clixmods.livinghorizon.GameBoot;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.dimension.DimensionType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The file the foreseen mobs are kept in: what is read back, and how small it is. */
class ForesightTest {
    private static final long SEED = 4242L, WORLD = 0x1234L;
    private static final String OVERWORLD = "minecraft:overworld";

    @BeforeAll
    static void boot() {
        GameBoot.start();
    }

    @Test
    void anIdKeepsItsPlaceAmongTheChunksDraws() {
        Set<UUID> ids = new HashSet<>();
        for (int index = 0; index < 40; index++) {
            UUID id = SeedDraws.id(SEED, OVERWORLD, 3, -7, index);
            assertTrue(SeedDraws.foreseen(id));
            assertEquals(index, SeedDraws.index(id));
            assertEquals(id, SeedDraws.id(SEED, OVERWORLD, 3, -7, index));
            ids.add(id);
            ids.add(SeedDraws.id(SEED, OVERWORLD, 4, -7, index));
            ids.add(SeedDraws.id(SEED, "minecraft:the_nether", 3, -7, index));
        }
        assertEquals(120, ids.size());
    }

    @Test
    void readsBackWhatItWroteInAFewBytesAMob() throws IOException {
        DimensionType overworld = SeedDraws.vanillaLookup().lookupOrThrow(Registries.DIMENSION_TYPE)
                .getOrThrow(BuiltinDimensionTypes.OVERWORLD).value();
        SeedDraws.Source source = SeedDraws.vanilla(OVERWORLD, SEED, OVERWORLD, OVERWORLD,
                LevelHeightAccessor.create(-64, 384), overworld, null);
        assertNotNull(source);
        long[] chunks = new long[1024];
        for (int i = 0; i < chunks.length; i++) chunks[i] = SeedDraws.chunk(i % 32 - 16, i / 32 - 16);
        Long2ObjectMap<List<PositionsMessage.Mob>> found = SeedMobs.draw(source, chunks, null);
        Long2ObjectOpenHashMap<long[]> index = new Long2ObjectOpenHashMap<>();
        int mobs = 0;
        for (Long2ObjectMap.Entry<List<PositionsMessage.Mob>> entry : found.long2ObjectEntrySet()) {
            index.put(entry.getLongKey(), Foresight.pack(entry.getValue()));
            mobs += entry.getValue().size();
        }
        Foresight.Worked worked = new Foresight.Worked();
        for (long chunk : chunks) worked.mark(chunk);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Foresight.write(out, new Foresight.Saved(SEED, worked, index), WORLD, OVERWORLD);
        byte[] bytes = out.toByteArray();
        assertTrue(bytes.length < mobs * 16 + 4096, bytes.length + " bytes for " + mobs + " mobs");
        System.out.println("foresight file: " + bytes.length + " bytes for " + mobs + " mobs in " + found.size()
                + " of " + chunks.length + " chunks");

        Foresight.Saved read = Foresight.read(new ByteArrayInputStream(bytes), WORLD, OVERWORLD);
        assertNotNull(read);
        assertEquals(SEED, read.seed());
        for (long chunk : chunks) assertTrue(read.worked().contains(chunk));
        assertEquals(index.keySet(), read.index().keySet());
        for (Long2ObjectMap.Entry<long[]> entry : index.long2ObjectEntrySet()) {
            long[] was = entry.getValue(), is = read.index().get(entry.getLongKey());
            assertEquals(was.length, is.length);
            for (int at = 0; at < was.length; at += 4) {
                // The id, its height, kind, variant and age exactly; where it stands to a 256th of a block.
                assertArrayEquals(new long[]{was[at], was[at + 1], was[at + 3]}, new long[]{is[at], is[at + 1], is[at + 3]});
                assertEquals(Float.intBitsToFloat((int) (was[at + 2] >>> 32)), Float.intBitsToFloat((int) (is[at + 2] >>> 32)), 1 / 256.0);
                assertEquals(Float.intBitsToFloat((int) was[at + 2]), Float.intBitsToFloat((int) is[at + 2]), 1 / 256.0);
            }
        }
        // Another world's or dimension's file is not read as this one's.
        assertNull(Foresight.read(new ByteArrayInputStream(bytes), WORLD + 1, OVERWORLD));
        assertNull(Foresight.read(new ByteArrayInputStream(bytes), WORLD, "minecraft:the_nether"));
    }

    /** Guessed mobs scattered over 81 by 81 chunks, a few in one chunk in ten. */
    private static Long2ObjectOpenHashMap<long[]> scattered(java.util.Random random, List<PositionsMessage.Mob> all) {
        Long2ObjectOpenHashMap<long[]> index = new Long2ObjectOpenHashMap<>();
        for (int cx = -40; cx <= 40; cx++) {
            for (int cz = -40; cz <= 40; cz++) {
                if (random.nextInt(10) != 0) continue;
                List<PositionsMessage.Mob> here = new java.util.ArrayList<>();
                for (int i = 1 + random.nextInt(4); i > 0; i--) {
                    here.add(new PositionsMessage.Mob(new UUID(random.nextLong(), random.nextLong()),
                            (float) (cx * 16 + random.nextDouble() * 16), 60 + random.nextInt(40),
                            (float) (cz * 16 + random.nextDouble() * 16), 3, OVERWORLD, random.nextBoolean(), random.nextInt(5), null));
                }
                index.put(SeedDraws.chunk(cx, cz), Foresight.pack(here));
                all.addAll(here);
            }
        }
        return index;
    }

    @Test
    void wantsTheNearestWithinReachAndNoMoreThanAreDrawn() {
        java.util.Random random = new java.util.Random(5);
        List<PositionsMessage.Mob> all = new java.util.ArrayList<>();
        Long2ObjectOpenHashMap<long[]> index = scattered(random, all);
        double x = 37.5, z = -120.25;
        // A reach that goes through every chunk kept, then one that looks its own chunks up; few drawn, then all.
        for (int reach : new int[]{500, 160}) {
            List<PositionsMessage.Mob> within = new java.util.ArrayList<>();
            for (PositionsMessage.Mob mob : all) {
                if (Math.hypot(mob.x() - x, mob.z() - z) <= reach) within.add(mob);
            }
            within.sort(java.util.Comparator.comparingDouble(mob -> Math.hypot(mob.x() - x, mob.z() - z)));
            assertTrue(within.size() > 20, within.size() + " within " + reach);
            for (int most : new int[]{0, 1, within.size() / 3, within.size(), Integer.MAX_VALUE}) {
                List<PositionsMessage.Mob> wanted = Foresight.wanted(
                        new Foresight.Wanting(index, OVERWORLD, null, new long[0], x, 70, z, reach, most, null));
                int expected = Math.min(most, within.size());
                assertEquals(expected, wanted.size());
                // The same mobs as the nearest of them all sorted, each as it was packed.
                assertEquals(new HashSet<>(within.subList(0, expected)), new HashSet<>(wanted));
            }
        }
    }

    @Test
    void wantsNothingWhereNothingIsForeseen() {
        assertTrue(Foresight.wanted(new Foresight.Wanting(new Long2ObjectOpenHashMap<>(), OVERWORLD, null, new long[0],
                0, 70, 0, 500, 100, null)).isEmpty());
    }

    @Test
    void leavesToTheServerWhatItTells() {
        // Guessed without the seed, on a server that tells its mobs around the player: only past that circle.
        Long2ObjectOpenHashMap<long[]> index = new Long2ObjectOpenHashMap<>();
        for (int cx = 0; cx < 20; cx++) {
            UUID id = SeedDraws.id(SEED, OVERWORLD, cx, 0, 0);
            index.put(SeedDraws.chunk(cx, 0), Foresight.pack(List.of(new PositionsMessage.Mob(id, cx * 16 + 8, 70, 8, 1, OVERWORLD, false, 0))));
        }
        PositionsMessage.Mobs told = new PositionsMessage.Mobs(List.of(), OVERWORLD, 0, 0, 160);
        List<PositionsMessage.Mob> wanted = Foresight.wanted(
                new Foresight.Wanting(index, OVERWORLD, null, new long[0], 0, 70, 0, 1000, 100, told));
        assertEquals(10, wanted.size());
        assertTrue(wanted.stream().allMatch(mob -> mob.x() > 160));
        assertEquals(20, Foresight.wanted(new Foresight.Wanting(index, OVERWORLD, null, new long[0], 0, 70, 0, 1000, 100, null)).size());
    }
}
