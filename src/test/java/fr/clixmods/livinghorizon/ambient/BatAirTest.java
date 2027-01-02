package fr.clixmods.livinghorizon.ambient;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Bats turned back from water and rock, and how little of the world that reads. */
class BatAirTest {
    /** Blocks read so far by the air of {@link #cave}. */
    private int reads;

    /** A cave of 8 by 5 by 8 blocks, water or rock all round. */
    private final BatAir cave = new BatAir((x, y, z) -> {
        reads++;
        return x >= 0 && x < 8 && y >= 0 && y < 5 && z >= 0 && z < 8;
    });

    @Test
    void feetAndHeadBothNeedRoom() {
        assertTrue(cave.open(4, 1, 4));
        assertFalse(cave.open(4, -0.1, 4), "feet in the floor");
        assertTrue(cave.open(4, 4.1, 4), "hanging under the ceiling");
        assertFalse(cave.open(4, 4.3, 4), "head in the ceiling");
    }

    @Test
    void wallTurnsBackSidewaysOnly() {
        double[] vx = {0.3}, vy = {0.1}, vz = {0.2};
        cave.turn(7.9, 2, 4, vx, vy, vz, 0);
        assertEquals(-0.3, vx[0]);
        assertEquals(0.1, vy[0]);
        assertEquals(0.2, vz[0]);
    }

    @Test
    void waterBelowTurnsBackUp() {
        double[] vx = {0.3}, vy = {-0.2}, vz = {0};
        cave.turn(4, 0.1, 4, vx, vy, vz, 0);
        assertEquals(0.3, vx[0]);
        assertEquals(0.2, vy[0]);
    }

    /** The two blocks beside are open, the one between them is not: back the way it came. */
    @Test
    void cornerTurnsBackWhereItCameFrom() {
        BatAir post = new BatAir((x, y, z) -> !(x == 1 && z == 1));
        double[] vx = {0.2}, vy = {0}, vz = {0.2};
        post.turn(0.9, 2, 0.9, vx, vy, vz, 0);
        assertEquals(-0.2, vx[0]);
        assertEquals(-0.2, vz[0]);
    }

    /** Minutes of erratic flight pulled at a point in the rock: never out of the cave, and few blocks read. */
    @Test
    void neverLeavesTheCave() {
        Random random = new Random(591);
        double x = 4, y = 2, z = 4;
        double[] vx = {0}, vy = {0}, vz = {0};
        int ticks = 20_000, turned = 0;
        for (int tick = 0; tick < ticks; tick++) {
            vx[0] += random.nextGaussian() * 0.06 + (14 - x) * 0.004;
            vy[0] += random.nextGaussian() * 0.04 + (2 - y) * 0.006;
            vz[0] += random.nextGaussian() * 0.06 + (4 - z) * 0.004;
            double speed = Math.sqrt(vx[0] * vx[0] + vy[0] * vy[0] + vz[0] * vz[0]), slow = Math.min(1, 0.35 / speed);
            vx[0] *= slow;
            vy[0] *= slow;
            vz[0] *= slow;
            double was = vx[0];
            cave.turn(x, y, z, vx, vy, vz, 0);
            if (vx[0] != was) turned++;
            x += vx[0];
            y += vy[0];
            z += vz[0];
            assertTrue(x >= 0 && x < 8 && y >= 0 && y + BatAir.TALL < 5 && z >= 0 && z < 8, x + " " + y + " " + z);
        }
        assertTrue(turned > 100, "the wall was met: " + turned);
        assertTrue(reads < ticks * 3, "blocks read: " + reads);
    }

    @Test
    void nothingReadWithinTheSameBlocks() {
        double[] vx = {0.1}, vy = {0.02}, vz = {0.1};
        cave.turn(4.2, 2.02, 4.2, vx, vy, vz, 0);
        assertEquals(0, reads);
    }
}
