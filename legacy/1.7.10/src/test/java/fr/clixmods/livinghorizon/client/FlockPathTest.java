package fr.clixmods.livinghorizon.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A flock comes in from the edge of how far birds fly and crosses past the player, never through them unless asked. */
class FlockPathTest {
    @Test
    void startsAtTheEdgeFlyingInwards() {
        for (double angle = 0; angle < 6.28; angle += 0.7) {
            FlockPath path = FlockPath.across(200, angle, 0.3);
            assertEquals(190, Math.hypot(path.x, path.z), 1e-6);
            assertEquals(1, Math.hypot(path.dx, path.dz), 1e-9);
            assertTrue(path.x * path.dx + path.z * path.dz < 0, "flies towards the player's side");
        }
    }

    @Test
    void passesBesideThePlayerAsFarAsAsked() {
        assertEquals(0, FlockPath.across(200, 1.0, 0).closest(), 1e-6);
        double beside = FlockPath.across(200, 1.0, 1).closest();
        assertTrue(beside > 60 && beside < 100, "half the reach, as seen along its path: " + beside);
    }
}
