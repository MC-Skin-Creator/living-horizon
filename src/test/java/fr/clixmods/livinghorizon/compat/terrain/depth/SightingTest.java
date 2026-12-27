package fr.clixmods.livinghorizon.compat.terrain.depth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SightingTest {
    private static final long MS = 1_000_000L;

    @Test
    void aHiddenMobStaysHiddenWhenTheCameraComesBack() {
        Sighting mob = new Sighting();
        mob.hidden(10, 0, false);
        mob.answer(false, 10);
        assertTrue(mob.hidden(12, 0, false));
        // Out of view for long, then back: its answer is stale.
        assertTrue(mob.hidden(500, 5000 * MS, true));
        mob.answer(true, 500);
        assertFalse(mob.hidden(503, 5050 * MS, true));
    }

    @Test
    void aMobNeverAnsweredWaitsUnlessItTakesOver() {
        assertTrue(new Sighting().hidden(10, 0, true));
        // A copy taking over from the mob the game drew there until now.
        assertFalse(new Sighting().hidden(10, 0, false));
    }

    @Test
    void aMobInViewBeforeIsDrawnAtOnce() {
        Sighting mob = new Sighting();
        mob.answer(true, 10);
        assertFalse(mob.hidden(500, 0, true));
    }

    @Test
    void aMobAtTheEdgeOfAHillDoesNotBlink() {
        // Seen by a pixel or two: the answer turns every other frame, at 100 frames a second.
        Sighting mob = new Sighting();
        for (long frame = 10; frame < 200; frame++) {
            mob.answer(frame % 4 < 2, frame - 1);
            if (frame > 12) assertFalse(mob.hidden(frame, frame * 10 * MS, true), "blinked at frame " + frame);
            else mob.hidden(frame, frame * 10 * MS, true);
        }
    }

    /** The player walks by a hill: a pixel of the mob shows for a moment about once a second. */
    @Test
    void aMobShowingOnceASecondDoesNotBlink() {
        Sighting mob = new Sighting();
        mob.answer(true, 10);
        assertFalse(mob.hidden(11, 0, true));
        for (long frame = 12; frame < 500; frame++) {
            mob.answer(frame % 100 < 10, frame - 1);
            assertFalse(mob.hidden(frame, (frame - 11) * 10 * MS, true), "blinked at frame " + frame);
        }
    }

    @Test
    void aMobGoneBehindAHillIsLeftOutSoonAfter() {
        Sighting mob = new Sighting();
        mob.answer(true, 10);
        assertFalse(mob.hidden(11, 0, true));
        long hiddenAt = 0;
        for (long frame = 12; frame < 400 && hiddenAt == 0; frame++) {
            mob.answer(false, frame - 1);
            if (mob.hidden(frame, (frame - 11) * 10 * MS, true)) hiddenAt = (frame - 11) * 10;
        }
        assertTrue(hiddenAt > 1000 && hiddenAt < 2500, "left out after " + hiddenAt + " ms");
    }

    @Test
    void mobsAreDrawnOnceTheGpuStopsAnswering() {
        Sighting mob = new Sighting();
        mob.answer(false, 10);
        long drawnAt = 0;
        for (long frame = 11; frame < 200 && drawnAt == 0; frame++) {
            if (!mob.hidden(frame, frame * 10 * MS, false)) drawnAt = frame;
        }
        // Stale after 8 frames, then 250 ms.
        assertTrue(drawnAt > 40 && drawnAt < 50, "drawn at " + drawnAt);
        assertFalse(mob.hidden(drawnAt + 1, (drawnAt + 1) * 10 * MS, false));
    }

    @Test
    void aSlowGameWaitsSomeFramesAtLeast() {
        Sighting mob = new Sighting();
        for (int frame = 10; frame <= 18; frame++) assertTrue(mob.hidden(frame, frame * 100 * MS, true));
        assertFalse(mob.hidden(19, 1900 * MS, true));
    }

    @Test
    void outsideTheScreenNothingIsLearnt() {
        Sighting seen = new Sighting(), hidden = new Sighting(), never = new Sighting();
        seen.answer(true, 10);
        hidden.answer(false, 10);
        for (Sighting mob : new Sighting[]{seen, hidden, never}) mob.offScreen(20);
        assertFalse(seen.hidden(21, 0, true));
        assertTrue(hidden.hidden(21, 0, true));
        assertTrue(never.hidden(21, 0, true));
    }
}
