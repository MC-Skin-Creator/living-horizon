package fr.clixmods.livinghorizon.track;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MobMotionTest {
    @Test
    void calledBackToItsSpotOnlyAsTheHandoverNears() {
        assertFalse(MobMotion.called(200, 64, false));
        assertFalse(MobMotion.called(120, 64, false));
        assertTrue(MobMotion.called(110, 64, false));
        assertTrue(MobMotion.called(10, 64, false));
        // Let go only well past where it was called: a player walking to and fro in between changes nothing.
        assertTrue(MobMotion.called(125, 64, true));
        assertFalse(MobMotion.called(129, 64, true));
    }

    @Test
    void thePlayersStepsNeverChangeTheCall() {
        // Issue #482: how far a copy was called back followed the player's distance, so every
        // step moved it. Now one call, however the player wanders inside the band.
        boolean called = MobMotion.called(100, 64, false);
        assertTrue(called);
        for (int tick = 0; tick < 200; tick++) {
            called = MobMotion.called(110 + 15 * Math.sin(tick * 0.7), 64, called);
            assertTrue(called, "tick " + tick);
        }
    }

    @Test
    void glanceStaysWithinAHalfTurnAndMovesContinuously() {
        float last = MobMotion.glance(99L, 0);
        for (int tick = 1; tick < 2000; tick++) {
            float now = MobMotion.glance(99L, tick);
            assertTrue(Math.abs(now) <= 45.001f);
            // At most 90 degrees over 20 ticks, eased: 1.5 * 90 / 20 = 6.75 degrees a tick.
            assertTrue(Math.abs(now - last) <= 6.8f, "no snap at tick " + tick);
            last = now;
        }
    }
}
