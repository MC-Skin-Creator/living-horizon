package fr.clixmods.livinghorizon.render;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FrameCostTest {
    @BeforeEach
    void anewFrame() {
        FrameCost.frame();
    }

    @Test
    void whatRunsOneAfterTheOtherAddsUp() {
        FrameCost.spent(10, 15);
        FrameCost.spent(20, 27);
        assertEquals(12, FrameCost.frame());
        assertEquals(0, FrameCost.frame());
    }

    @Test
    void whatRunsInsideAnotherCountsOnce() {
        FrameCost.spent(1, 4);
        // Two inside the one that began at 10, one of them with another in it.
        FrameCost.spent(12, 13);
        FrameCost.spent(11, 15);
        FrameCost.spent(20, 25);
        FrameCost.spent(10, 30);
        FrameCost.spent(30, 31);
        assertEquals(3 + 20 + 1, FrameCost.frame());
    }

    @Test
    void aFrameOfManySectionsIsCountedWhole() {
        for (int i = 0; i < 1000; i++) FrameCost.spent(i * 10, i * 10 + 3);
        assertEquals(3000, FrameCost.frame());
    }
}
