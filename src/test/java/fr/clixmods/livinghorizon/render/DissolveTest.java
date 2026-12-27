package fr.clixmods.livinghorizon.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How much of a mob is there as it comes in and goes out. */
class DissolveTest {
    /** Where the clock starts means nothing: {@code System.nanoTime} may be below zero. */
    private static final long START = -5_000_000_000L;

    private static long after(double share) {
        return START + (long) (Dissolve.lasts * share);
    }

    @Test
    void aNewMobComesInLittleByLittle() {
        Dissolve.Presence mob = new Dissolve.Presence();
        assertEquals(0f, mob.part(START));
        mob.enter(START);
        assertEquals(0f, mob.part(START), 0.01f);
        mob.enter(after(0.5));
        assertEquals(0.5f, mob.part(after(0.5)), 0.01f);
        assertEquals(1f, mob.part(after(1)));
        assertEquals(1f, mob.part(after(9)));
    }

    @Test
    void aMobOutOfReachGoesLittleByLittle() {
        Dissolve.Presence mob = new Dissolve.Presence();
        mob.whole();
        assertEquals(1f, mob.part(START));
        assertTrue(mob.leave(START, true));
        assertTrue(mob.leave(after(0.75), true));
        assertEquals(0.25f, mob.part(after(0.75)), 0.01f);
        assertFalse(mob.leave(after(1), true));
    }

    @Test
    void turningBackHalfWayStartsFromThere() {
        Dissolve.Presence mob = new Dissolve.Presence();
        mob.whole();
        mob.leave(START, true);
        mob.enter(after(0.5));
        assertEquals(0.5f, mob.part(after(0.5)), 0.01f);
        assertEquals(0.75f, mob.part(after(0.75)), 0.01f);
        assertEquals(1f, mob.part(after(1.1)));
    }

    @Test
    void oneNotOnScreenGoesAtOnceAndComesInAgain() {
        Dissolve.Presence mob = new Dissolve.Presence();
        mob.whole();
        assertFalse(mob.leave(START, false));
        mob.enter(START);
        assertEquals(0f, mob.part(START), 0.01f);
    }

    @Test
    void anotherCopyCarriesOnFromTheOneGoing() {
        Dissolve.Presence old = new Dissolve.Presence(), copy = new Dissolve.Presence();
        old.whole();
        old.leave(START, true);
        copy.follow(old);
        copy.enter(after(0.5));
        assertEquals(0.5f, copy.part(after(0.5)), 0.01f);
    }

    @Test
    void onlyAWholeMobIsToldWhole() {
        assertEquals(0, Dissolve.code(0f));
        assertEquals(127, Dissolve.code(0.5f));
        assertEquals(Dissolve.WHOLE - 1, Dissolve.code(0.9999f));
        assertEquals(Dissolve.WHOLE, Dissolve.code(1f));
    }

    @Test
    void neverDrawnIsNotLately() {
        assertFalse(Dissolve.lately(0));
        assertTrue(Dissolve.lately(System.nanoTime()));
    }

    @Test
    void aStillCopyOfALaggingGameIsStillOnScreen() {
        // Noted as drawn every four ticks at most, twice as long as they should be.
        long now = System.nanoTime();
        assertTrue(Dissolve.lately(now - 400_000_000L));
        assertFalse(Dissolve.lately(now - 2 * Dissolve.LATELY));
        assertFalse(Dissolve.lately(0));
    }
}
