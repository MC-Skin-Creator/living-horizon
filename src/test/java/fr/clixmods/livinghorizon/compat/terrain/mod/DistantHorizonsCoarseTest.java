package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.compat.terrain.mod.DistantHorizonsSections.Holes;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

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
        // 0 is the 64-block section itself; 20 is Distant Horizons 3.5.0's coarsest (detail 26).
        for (int shift = 0; shift <= 20; shift++) {
            // A block of chunk (x 2, z 1) of the 64-block section (sx 5, sz -3).
            int sx = 5, sz = -3, blockX = sx * 64 + 2 * 16 + 3, blockZ = sz * 64 + 16 + 7;
            long mask = DistantHorizonsSections.sectionMask(oneColumn(blockX, blockZ, shift), sx, sz, shift);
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
        long mask = DistantHorizonsSections.sectionMask(oneColumn((sx + 1) * 64 + 5, sz * 64 + 5, 1), sx, sz, 1);
        assertEquals(0L, mask);
        assertEquals(0L, DistantHorizonsSections.sectionMask(new byte[64 * 64], sx, sz, 3));
    }

    @Test
    void readsTheOneColumnOverTheWholeSectionPastItsSize() {
        // From a shift of 7 a column is wider than the 64-block section: all of its chunks, or none.
        for (int shift = 7; shift <= 20; shift++) {
            int sx = -7, sz = 9, wide = 1 << shift;
            byte[] over = oneColumn(sx * 64, sz * 64, shift);
            assertEquals(0xFFFFL, DistantHorizonsSections.sectionMask(over, sx, sz, shift), "shift " + shift);
            byte[] beside = oneColumn(sx * 64 + wide, sz * 64, shift);
            assertEquals(0L, DistantHorizonsSections.sectionMask(beside, sx, sz, shift), "beside, shift " + shift);
        }
    }

    /** No section at the finest. */
    private static final byte[] NONE = new byte[0];

    /** Sections of the levels given, each with every column generated, and none at the others. */
    private static DistantHorizonsSections.Coarse only(int... details) {
        byte[] full = new byte[64 * 64];
        Arrays.fill(full, (byte) 1);
        return (detail, x, z) -> Arrays.stream(details).anyMatch(d -> d == detail) ? full : new byte[0];
    }

    @Test
    void fillsTheHolesOfAFinerSectionFromACoarserOne() throws Throwable {
        // From 3.5.0 a finer section still being generated leaves the coarser one drawn in its holes.
        assertEquals(0xFFFFL, DistantHorizonsSections.withCoarser(oneColumn(3 * 64, -8 * 64, 0), 3, -8, 26, Holes.FILLED, only(9)));
        // A coarser one that exists but holds nothing here does not hide the ones over it.
        DistantHorizonsSections.Coarse emptyFirst =
                (detail, x, z) -> detail == 7 ? new byte[64 * 64] : only(11).at(detail, x, z);
        assertEquals(0xFFFFL, DistantHorizonsSections.withCoarser(NONE, 3, -8, 26, Holes.FILLED, emptyFirst));
    }

    @Test
    void leavesTheHolesThatOlderVersionsLeave() throws Throwable {
        // Up to 3.4.1 (15, then 14) the finest section that exists is drawn alone: a mob over one of its holes is over the void.
        for (int coarsest : new int[]{14, 15}) {
            assertEquals(1L, DistantHorizonsSections.withCoarser(oneColumn(3 * 64, -8 * 64, 0), 3, -8, coarsest, Holes.LEFT, only(9)));
            assertEquals(0L, DistantHorizonsSections.withCoarser(new byte[64 * 64], 3, -8, coarsest, Holes.LEFT, only(7)));
            // The same between two coarser ones, where there is no finest.
            DistantHorizonsSections.Coarse holed =
                    (detail, x, z) -> detail == 7 ? oneColumn(3 * 64, -8 * 64, 1) : only(8).at(detail, x, z);
            assertEquals(1L, DistantHorizonsSections.withCoarser(NONE, 3, -8, coarsest, Holes.LEFT, holed));
            assertEquals(0xFFFFL, DistantHorizonsSections.withCoarser(NONE, 3, -8, coarsest, Holes.LEFT, only(9)));
        }
    }

    @Test
    void looksAsFarAsItsCoarsestSections() throws Throwable {
        for (int detail = 7; detail <= 26; detail++) {
            assertEquals(0xFFFFL, DistantHorizonsSections.withCoarser(NONE, 100, -100, 26, Holes.FILLED, only(detail)), "detail " + detail);
        }
        // From 3.3 to 3.4.1 there is nothing past 14, nor is it asked.
        assertEquals(0L, DistantHorizonsSections.withCoarser(NONE, 100, -100, 14, Holes.LEFT, only(15)));
        assertEquals(0L, DistantHorizonsSections.withCoarser(NONE, 100, -100, 26, Holes.FILLED, only()));
    }

    @Test
    void asksNoCoarserSectionOnceEveryChunkIsHeld() throws Throwable {
        byte[] full = new byte[64 * 64];
        Arrays.fill(full, (byte) 1);
        assertEquals(0xFFFFL, DistantHorizonsSections.withCoarser(full, 1, 1, 26, Holes.FILLED, (detail, x, z) -> {
            throw new AssertionError("asked detail " + detail);
        }));
    }
}
