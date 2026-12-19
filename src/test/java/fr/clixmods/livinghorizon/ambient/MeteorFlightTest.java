package fr.clixmods.livinghorizon.ambient;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Easter egg 31's rock comes near without a jump: in time, at its fall's speed at the end, smoothly. */
class MeteorFlightTest {
    private static void checks(double ticks, double speed) {
        MeteorFlight flight = new MeteorFlight(MeteorFlight.farFor(40000, speed, ticks), speed, ticks);
        assertEquals(flight.far(), flight.left(0), 1e-6);
        assertEquals(0, flight.left(ticks), 1e-6);
        assertTrue(flight.left(ticks - 1) < speed * 1.05 && flight.left(ticks - 1) > speed * 0.95,
                "the last tick is not at its fall's speed: " + flight.left(ticks - 1));
        assertEquals(speed, flight.speed(ticks), 1e-6);
        double before = flight.left(0), step = Double.MAX_VALUE;
        for (int t = 1; t <= ticks; t++) {
            double now = flight.left(t), moved = before - now;
            assertTrue(moved > 0, "goes back at " + t);
            assertTrue(moved <= step * 1.0001 + 1e-9, "speeds up at " + t);
            step = moved;
            before = now;
        }
    }

    @Test
    void aWholeDay() {
        checks(24000 - Fireball.FALL, 6.5);
    }

    @Test
    void halfAMinute() {
        checks(600, 5);
    }
}
