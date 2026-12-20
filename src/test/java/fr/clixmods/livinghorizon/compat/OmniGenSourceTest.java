package fr.clixmods.livinghorizon.compat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Where a column sits in OmniGen's voxels, and which of its runs is where. */
class OmniGenSourceTest {
    @Test
    void aColumnFallsInTheCellOfItsChunkThatHoldsIt() {
        // Full detail: a cell per column, row by row from the north-west corner.
        assertEquals(0, OmniGenSource.cell(0, 0, 16));
        assertEquals(15, OmniGenSource.cell(15, 0, 16));
        assertEquals(16 * 3 + 2, OmniGenSource.cell(18, 35, 16));
        // West and north of 0: counted from the chunk's own corner.
        assertEquals(15 * 16 + 15, OmniGenSource.cell(-1, -1, 16));
        // Coarser: a cell of 4 by 4 columns at 4 cells a side, the whole chunk at 1.
        assertEquals(0, OmniGenSource.cell(3, 3, 4));
        assertEquals(4 + 1, OmniGenSource.cell(4, 7, 4));
        assertEquals(15, OmniGenSource.cell(-1, -1, 4));
        assertEquals(0, OmniGenSource.cell(-7, 9, 1));
        // A grid that does not divide 16 still lands inside it.
        assertEquals(8, OmniGenSource.cell(15, 15, 3));
        assertEquals(-1, OmniGenSource.cell(0, 0, 0));
    }

    @Test
    void runsAreReadFromTheirCellsSliceBottomAndTopIncluded() {
        // Two columns: stone 0..60 and grass 61..61 under an oak's leaves 66..70; then sand 0..63.
        int[] y0 = {0, 61, 66, 0};
        int[] y1 = {60, 61, 70, 63};
        int[] blocks = {1, 9, 252, 37};
        OmniGenSource.Runs tree = new OmniGenSource.Runs(y0, y1, blocks, 0, 3);
        OmniGenSource.Runs beach = new OmniGenSource.Runs(y0, y1, blocks, 3, 1);

        assertEquals(2, OmniGenSource.top(tree));
        assertEquals(3, OmniGenSource.top(beach));

        assertEquals(0, OmniGenSource.runAt(tree, 0));
        assertEquals(0, OmniGenSource.runAt(tree, 60));
        assertEquals(1, OmniGenSource.runAt(tree, 61));
        // Between the ground and the leaves: air, where a herd walks.
        assertEquals(-1, OmniGenSource.runAt(tree, 62));
        assertEquals(-1, OmniGenSource.runAt(tree, 65));
        assertEquals(2, OmniGenSource.runAt(tree, 70));
        assertEquals(-1, OmniGenSource.runAt(tree, 71));
        // Another cell's runs are never read.
        assertEquals(-1, OmniGenSource.runAt(beach, 64));
        assertEquals(3, OmniGenSource.runAt(beach, 10));
        assertEquals(-1, OmniGenSource.top(new OmniGenSource.Runs(y0, y1, blocks, 0, 0)));
    }
}
