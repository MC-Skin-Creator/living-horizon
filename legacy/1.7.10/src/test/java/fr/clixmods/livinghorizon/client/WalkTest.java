package fr.clixmods.livinghorizon.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A puppet turns the short way, and its legs swing with its pace. */
class WalkTest {
    @Test
    void turnsTheShortWay() {
        assertEquals(20, Walk.turn(170, -170), 1e-4);
        assertEquals(-20, Walk.turn(-170, 170), 1e-4);
        assertEquals(90, Walk.turn(0, 90), 1e-4);
        assertEquals(0, Walk.turn(30, 390), 1e-4);
    }

    @Test
    void legsFollowThePace() {
        assertEquals(0, Walk.legs(0), 1e-6);
        // Walking: 0.2 blocks a tick.
        assertEquals(0.8f, Walk.legs(0.2), 1e-6);
        assertEquals(1, Walk.legs(0.6), 1e-6);
    }
}
