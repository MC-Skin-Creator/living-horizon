package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.GameBoot;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Char's Far View's height grid, as {@link CharFarViewSource} reads it: a grid made by hand, as
 * its API answers (the top face, one over the highest block, and the flags), no Far View.
 */
class CharFarViewSourceTest {
    private final CharFarViewSource source = new CharFarViewSource();

    @BeforeAll
    static void boot() {
        GameBoot.start();
    }

    /** A grid: every column known at {@code face} with no flag, but where set otherwise. */
    private static final class Grid implements CharFarViewSource.Heights {
        final int face;
        final Map<Long, int[]> columns = new HashMap<>();
        int reach = Integer.MAX_VALUE;

        Grid(int face) {
            this.face = face;
        }

        Grid set(int x, int z, int face, int flags) {
            columns.put((long) x << 32 | (z & 0xFFFFFFFFL), new int[]{face, flags});
            return this;
        }

        private int[] at(int x, int z) {
            if (Math.abs(x) > reach || Math.abs(z) > reach) return new int[]{CharFarViewSource.UNKNOWN, 0};
            int[] column = columns.get((long) x << 32 | (z & 0xFFFFFFFFL));
            return column != null ? column : new int[]{face, 0};
        }

        @Override
        public int height(int x, int z) {
            return at(x, z)[0];
        }

        @Override
        public int flags(int x, int z) {
            return at(x, z)[1];
        }
    }

    @Test
    void theHighestBlockIsOneUnderTheTopFace() throws Throwable {
        Grid grid = new Grid(71).set(5, -3, 63, CharFarViewLink.WATER).set(6, -3, 90, CharFarViewLink.TREES);
        LodWorld.Surface ground = source.column(grid, 0, 0);
        assertNotNull(ground);
        assertEquals(70, ground.y());
        assertFalse(ground.water());
        assertNull(ground.block(), "it keeps no block");

        LodWorld.Surface lake = source.column(grid, 5, -3);
        assertNotNull(lake);
        assertEquals(62, lake.y());
        assertTrue(lake.water());

        LodWorld.Surface forest = source.column(grid, 6, -3);
        assertNotNull(forest);
        assertEquals(89, forest.y());
        assertNotNull(forest.block());
        // The tags are bound only once a world's data is in: the block itself.
        assertTrue(forest.block().is(Blocks.OAK_LEAVES), "the birds find its forests by their leaves");
    }

    @Test
    void anUnknownColumnIsNothing() throws Throwable {
        Grid grid = new Grid(CharFarViewSource.UNKNOWN);
        assertNull(source.column(grid, 10, 10));
        assertNull(source.slice(grid, 10, 10, 60, 20));
    }

    @Test
    void aHerdWalksUnderTheTreesOnTheGroundAround() throws Throwable {
        // A wood whose leaves top out at 79, in a plain at 70.
        Grid grid = new Grid(71);
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) grid.set(x, z, 80, CharFarViewLink.TREES);
        }
        BlockState[] slice = source.slice(grid, 0, 0, 60, 30);
        assertNotNull(slice);
        assertTrue(slice[70 - 60].is(Blocks.GRASS_BLOCK), "the ground of the plain around");
        assertTrue(slice[71 - 60].isAir(), "room to walk under the leaves");
        assertTrue(slice[79 - 60].is(Blocks.OAK_LEAVES));
        assertTrue(slice[80 - 60].isAir());
        assertTrue(slice[65 - 60].is(Blocks.STONE));
    }

    @Test
    void aHillUnderTheForestKeepsItsLeavesOnTop() throws Throwable {
        // Leaves 30 blocks over the plain around: a wooded hill, not a canopy over the plain.
        Grid grid = new Grid(71);
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) grid.set(x, z, 101, CharFarViewLink.TREES);
        }
        assertEquals(CharFarViewSource.UNKNOWN, CharFarViewSource.groundUnderTrees(grid, 0, 0, 100));
        BlockState[] slice = source.slice(grid, 0, 0, 90, 20);
        assertNotNull(slice);
        assertTrue(slice[100 - 90].is(Blocks.GRASS_BLOCK), "walked on at its top");
        assertTrue(slice[99 - 90].is(Blocks.STONE));
    }

    @Test
    void noGroundFoundWhereTheGridEnds() throws Throwable {
        Grid grid = new Grid(71);
        grid.reach = 1;
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) grid.set(x, z, 80, CharFarViewLink.TREES);
        }
        assertEquals(CharFarViewSource.UNKNOWN, CharFarViewSource.groundUnderTrees(grid, 0, 0, 79));
    }

    @Test
    void theFirstHitIsWhereTheRayGoesUnderAHill() throws Throwable {
        // Flat at 64, a ridge 40 blocks high from x = 200 to 210.
        Grid grid = new Grid(65);
        for (int x = 200; x <= 210; x++) {
            for (int z = -20; z <= 20; z++) grid.set(x, z, 105, 0);
        }
        double hit = source.firstHit(grid, 0.5, 80.5, 0.5, 1, 0, 0, 16, 600);
        assertEquals(199.5, hit, 1.0);
        // Looking up and over it: nothing.
        double over = source.firstHit(grid, 0.5, 80.5, 0.5, Math.cos(0.3), Math.sin(0.3), 0, 16, 600);
        assertTrue(Double.isNaN(over));
        // A stretch with nothing in front.
        assertTrue(Double.isNaN(source.firstHit(grid, 0.5, 80.5, 0.5, 1, 0, 0, 16, 150)));
    }
}
