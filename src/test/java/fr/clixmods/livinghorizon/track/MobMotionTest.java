package fr.clixmods.livinghorizon.track;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MobMotionTest {
    @Test
    void calledBackToItsSpotOnlyAsTheHandoverNears() {
        assertFalse(MobMotion.called(200, 64, false));
        assertFalse(MobMotion.called(100, 64, false));
        assertTrue(MobMotion.called(90, 64, false));
        assertTrue(MobMotion.called(10, 64, false));
        // Let go only well past where it was called: a player walking to and fro in between changes nothing.
        assertTrue(MobMotion.called(100, 64, true));
        assertFalse(MobMotion.called(113, 64, true));
    }

    @Test
    void thePlayersStepsNeverMoveACopy() {
        // Issue #482: how far it is called back followed the player's distance, so every step
        // moved it. Walking to and fro inside the band, it comes back at its own pace all the same.
        MobMotion standing = new MobMotion(1L, null), walking = new MobMotion(1L, null);
        standing.call(100, 64);
        walking.call(100, 64);
        standing.home(false, true);
        walking.home(false, true);
        standing.call(90, 64);
        walking.call(90, 64);
        float last = 0;
        for (int tick = 0; tick < 60; tick++) {
            standing.call(90, 64);
            walking.call(90 + 8 * Math.sin(tick * 0.7), 64);
            float still = standing.home(false, false), moving = walking.home(false, false);
            assertEquals(still, moving, 1e-6, "tick " + tick);
            assertTrue(moving >= last, "never goes back while called");
            last = moving;
        }
        assertEquals(1f, last, 1e-6, "back on its spot within two seconds");
    }

    @Test
    void aStillCopyStaysWhereItStands() {
        MobMotion motion = new MobMotion(1L, null);
        motion.call(200, 64);
        assertEquals(0f, motion.home(false, true), 1e-6);
        motion.call(80, 64);
        for (int tick = 0; tick < 60; tick++) assertEquals(0f, motion.home(true, false), 1e-6);
        // Played again, it walks back from there.
        assertTrue(motion.home(false, false) > 0f);
    }

    @Test
    void madeNearTheHandoverItStartsOnItsSpot() {
        MobMotion motion = new MobMotion(1L, null);
        motion.call(70, 64);
        assertEquals(1f, motion.home(false, true), 1e-6);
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
