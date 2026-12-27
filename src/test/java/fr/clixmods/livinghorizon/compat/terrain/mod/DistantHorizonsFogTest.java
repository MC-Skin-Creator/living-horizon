package fr.clixmods.livinghorizon.compat.terrain.mod;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Distant Horizons' far fog as the game's two ramps give it to the entities. */
class DistantHorizonsFogTest {
    private static final double RADIUS = 512 * 16;

    /** The game's fog on a mob at a distance across the ground: {@code total_fog_value} times the alpha. */
    private static double game(DistantHorizonsFog.Ramps ramps, double distance) {
        return Math.max(linear(distance, ramps.environmentalStart(), ramps.environmentalEnd()),
                linear(distance, ramps.renderDistanceStart(), ramps.renderDistanceEnd())) * ramps.alpha();
    }

    private static double linear(double d, float start, float end) {
        if (d <= start) return 0;
        if (d >= end) return 1;
        return (d - start) / (end - start);
    }

    private static double worst(DistantHorizonsFog.Settings settings) {
        DistantHorizonsFog.Ramps ramps = DistantHorizonsFog.fit(settings);
        double worst = 0;
        for (int i = 0; i <= 200; i++) {
            double x = 1.5 * i / 200;
            worst = Math.max(worst, Math.abs(game(ramps, x * RADIUS) - DistantHorizonsFog.thickness(settings, x)));
        }
        return worst;
    }

    @Test
    void aLinearFogIsMatchedExactly() {
        assertTrue(worst(new DistantHorizonsFog.Settings(RADIUS, 0.4f, 1f, 0f, 1f, DistantHorizonsFog.LINEAR, 2.5f, false)) < 1e-3);
        // Some fog from the start, never all of it.
        assertTrue(worst(new DistantHorizonsFog.Settings(RADIUS, 0.2f, 0.9f, 0.1f, 0.8f, DistantHorizonsFog.LINEAR, 2.5f, false)) < 1e-3);
    }

    @Test
    void anExponentialFogIsCloselyFollowed() {
        double squared = worst(new DistantHorizonsFog.Settings(RADIUS, 0f, 1f, 0f, 1f, DistantHorizonsFog.EXPONENTIAL_SQUARED, 2.5f, false));
        double plain = worst(new DistantHorizonsFog.Settings(RADIUS, 0f, 1f, 0f, 1f, DistantHorizonsFog.EXPONENTIAL, 2.5f, false));
        assertTrue(squared < 0.12, "exponential squared off by " + squared);
        // Thickening fastest at its start, which no straight ramp can follow: closest on average.
        assertTrue(plain < 0.2, "exponential off by " + plain);
    }

    @Test
    void thinnestFogIsAFloorAndTheSlopeTakesTheRightDistance() {
        DistantHorizonsFog.Ramps across = DistantHorizonsFog.fit(new DistantHorizonsFog.Settings(RADIUS, 0.5f, 1f, 0.3f, 1f, DistantHorizonsFog.LINEAR, 1f, false));
        assertEquals(0.3, game(across, 0), 1e-3);
        assertEquals(0.3, game(across, 0.25 * RADIUS), 1e-3);
        assertTrue(across.renderDistanceEnd() < 2 * RADIUS, "the slope is across the ground: the render distance ramp");
        DistantHorizonsFog.Ramps spherical = DistantHorizonsFog.fit(new DistantHorizonsFog.Settings(RADIUS, 0.5f, 1f, 0.3f, 1f, DistantHorizonsFog.LINEAR, 1f, true));
        assertTrue(spherical.environmentalEnd() < 2 * RADIUS, "the slope in every direction: the environmental ramp");
        // No fog at all: nothing changes the mobs.
        assertEquals(0, DistantHorizonsFog.fit(new DistantHorizonsFog.Settings(RADIUS, 0f, 1f, 0f, 0f, DistantHorizonsFog.LINEAR, 1f, false)).alpha());
    }

    /** The game's fog on a mob before 1.21.6: one smooth ramp times the alpha. */
    private static double game(DistantHorizonsFog.Smooth fog, double distance) {
        return DistantHorizonsFog.smoothstep(fog.start(), fog.end(), distance) * fog.alpha();
    }

    private static double worstSmooth(DistantHorizonsFog.Settings settings) {
        DistantHorizonsFog.Smooth fog = DistantHorizonsFog.fitSmooth(settings);
        double worst = 0;
        for (int i = 0; i <= 200; i++) {
            double x = 1.5 * i / 200;
            worst = Math.max(worst, Math.abs(game(fog, x * RADIUS) - DistantHorizonsFog.thickness(settings, x)));
        }
        return worst;
    }

    @Test
    void beforeOneTwentyOneSixOneSmoothRampFollowsIt() {
        // Distant Horizons' default: exponential squared from 0.4 to 1 of its render distance.
        double squared = worstSmooth(new DistantHorizonsFog.Settings(RADIUS, 0.4f, 1f, 0f, 1f, DistantHorizonsFog.EXPONENTIAL_SQUARED, 2.5f, false));
        double linear = worstSmooth(new DistantHorizonsFog.Settings(RADIUS, 0.4f, 1f, 0f, 1f, DistantHorizonsFog.LINEAR, 2.5f, false));
        double plain = worstSmooth(new DistantHorizonsFog.Settings(RADIUS, 0f, 1f, 0f, 1f, DistantHorizonsFog.EXPONENTIAL, 2.5f, false));
        assertTrue(squared < 0.06, "exponential squared off by " + squared);
        assertTrue(linear < 0.06, "linear off by " + linear);
        assertTrue(plain < 0.2, "exponential off by " + plain);
        DistantHorizonsFog.Smooth spherical = DistantHorizonsFog.fitSmooth(new DistantHorizonsFog.Settings(RADIUS, 0.4f, 1f, 0f, 1f, DistantHorizonsFog.LINEAR, 1f, true));
        assertTrue(spherical.spherical(), "in every direction when its height fog mixes spherically");
    }

    @Test
    void beforeOneTwentyOneSixAnEvenFogAndNoFogAreKept() {
        DistantHorizonsFog.Smooth even = DistantHorizonsFog.fitSmooth(new DistantHorizonsFog.Settings(RADIUS, 0f, 1f, 0.6f, 0.6f, DistantHorizonsFog.LINEAR, 1f, false));
        assertEquals(0.6, game(even, 1), 1e-6);
        assertEquals(0.6, game(even, RADIUS), 1e-6);
        assertEquals(0, DistantHorizonsFog.fitSmooth(new DistantHorizonsFog.Settings(RADIUS, 0f, 1f, 0f, 0f, DistantHorizonsFog.LINEAR, 1f, false)).alpha());
    }
}
