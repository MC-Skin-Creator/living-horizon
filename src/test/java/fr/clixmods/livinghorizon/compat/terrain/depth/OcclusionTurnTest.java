package fr.clixmods.livinghorizon.compat.terrain.depth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/** Which frame a mob with a recent answer is asked about again in: every other one, whatever draws its box. */
class OcclusionTurnTest {
    @Test
    void everyMobIsAskedAboutEveryOtherFrame() {
        for (boolean oneDraw : new boolean[]{true, false}) {
            for (int key = -5; key <= 5; key++) {
                for (long frame = 1; frame < 20; frame++) {
                    assertNotEquals(OcclusionQueries.itsTurn(key, frame, oneDraw), OcclusionQueries.itsTurn(key, frame + 1, oneDraw));
                }
            }
        }
    }

    @Test
    void oneDrawTakesThemAllAndLeavesTheNextFrameFree() {
        assertEquals(100, asked(10, true));
        assertEquals(0, asked(11, true));
    }

    @Test
    void boxesDrawnOneByOneAreSharedBetweenTheFrames() {
        assertEquals(50, asked(10, false));
        assertEquals(50, asked(11, false));
    }

    private static int asked(long frame, boolean oneDraw) {
        int asked = 0;
        for (int key = 0; key < 100; key++) {
            if (OcclusionQueries.itsTurn(key, frame, oneDraw)) asked++;
        }
        return asked;
    }
}
