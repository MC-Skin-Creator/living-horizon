package fr.clixmods.livinghorizon.compat.terrain.mod;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Distant Horizons' coarser sections, read for the chunks of a 64-block section they cover: the
 * column under each chunk, at any detail, and nothing from the parts of the section around it.
 */
class DistantHorizonsCoarseTest {
    /** A coarse section's steps with the one column covering block (x, z) generated, the section {@code shift} levels coarser. */
    private static byte[] oneColumn(int blockX, int blockZ, int shift) {
        byte[] steps = new byte[64 * 64];
        int size = 64 << shift;
        int x = Math.floorMod(blockX, size) >> shift, z = Math.floorMod(blockZ, size) >> shift;
        steps[x * 64 + z] = 1;
        return steps;
    }

    @Test
    void findsTheChunkUnderAColumnAtEveryDetail() {
        for (int shift = 1; shift <= 6; shift++) {
            // A block of chunk (x 2, z 1) of the 64-block section (sx 5, sz -3).
            int sx = 5, sz = -3, blockX = sx * 64 + 2 * 16 + 3, blockZ = sz * 64 + 16 + 7;
            long mask = DistantHorizonsWorld.coarseMask(oneColumn(blockX, blockZ, shift), sx, sz, shift);
            if (shift <= 4) {
                // A column no wider than a chunk: that chunk alone.
                assertEquals(1L << (2 * 4 + 1), mask, "shift " + shift);
            } else {
                // A column wider than a chunk: every chunk it covers.
                assertEquals(1L << (2 * 4 + 1), mask & (1L << (2 * 4 + 1)), "shift " + shift);
            }
        }
    }

    @Test
    void ignoresTheRestOfTheCoarseSection() {
        // Generated beside the 64-block section, in the same 128-block one: none of its chunks.
        int sx = 4, sz = 4;
        long mask = DistantHorizonsWorld.coarseMask(oneColumn((sx + 1) * 64 + 5, sz * 64 + 5, 1), sx, sz, 1);
        assertEquals(0L, mask);
        assertEquals(0L, DistantHorizonsWorld.coarseMask(new byte[64 * 64], sx, sz, 3));
    }
}
