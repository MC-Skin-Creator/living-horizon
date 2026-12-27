package fr.clixmods.livinghorizon.ambient;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A far light keeps its own size, and fades rather than stay a square of the same few pixels. */
class LightSizeTest {
    @Test
    void growsOnScreenAsItComesNearer() {
        double far = 1 / 200.0, near = far / 5;
        LightSize there = LightSize.of(2, 2, far), here = LightSize.of(2, 2, near);
        assertEquals(5, (here.across() / near) / (there.across() / far), 0.001);
        assertEquals(1, there.strength(), 0.001);
        assertEquals(1, here.strength(), 0.001);
    }

    @Test
    void fadesOnceTooSmall() {
        LightSize small = LightSize.of(1, 2, 1), smaller = LightSize.of(1, 2, 10);
        assertEquals(2, small.across(), 0.001);
        assertEquals(0.5, small.strength(), 0.001);
        assertEquals(20, smaller.across(), 0.001);
        assertTrue(smaller.strength() < 0.1);
    }
}
