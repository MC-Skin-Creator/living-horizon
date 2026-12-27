package fr.clixmods.livinghorizon.compat.terrain.world;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChunkKeyTest {
    @Test
    void packsAndUnpacks() {
        for (int[] chunk : new int[][]{{0, 0}, {-5, 12}, {30000, -29999}, {Integer.MIN_VALUE, Integer.MAX_VALUE}}) {
            long packed = ChunkKey.pack(chunk[0], chunk[1]);
            assertEquals(chunk[0], ChunkKey.x(packed));
            assertEquals(chunk[1], ChunkKey.z(packed));
        }
        // The packing saved in GroundMemory's files never changes.
        assertEquals((long) -5 << 32 | (12 & 0xFFFFFFFFL), ChunkKey.pack(-5, 12));
    }

    @Test
    void hashedKeysGoBackToTheChunk() {
        assertEquals(1L, ChunkKey.INVERSE * 0x9E3779B97F4A7C15L);
        Random random = new Random(1);
        for (int i = 0; i < 10_000; i++) {
            long packed = random.nextLong();
            assertEquals(packed, ChunkKey.packed(ChunkKey.hashed(packed)));
        }
    }

    /**
     * A square of 64 by 64 chunks: packed, its boxed keys hash to 64 values only (cx ^ cz), and
     * a ConcurrentHashMap turns its bins into trees. Hashed, nearly every chunk has a hash of its own.
     */
    @Test
    void chunksNearEachOtherHashApart() {
        Set<Integer> packed = new HashSet<>(), hashed = new HashSet<>();
        for (int cx = -32; cx < 32; cx++) {
            for (int cz = -32; cz < 32; cz++) {
                packed.add(Long.hashCode(ChunkKey.pack(cx, cz)));
                hashed.add(Long.hashCode(ChunkKey.hashed(ChunkKey.pack(cx, cz))));
            }
        }
        assertTrue(packed.size() <= 128, "packed: " + packed.size());
        assertTrue(hashed.size() > 4000, "hashed: " + hashed.size());
    }
}
