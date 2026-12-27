package fr.clixmods.livinghorizon.compat.terrain.world;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A far-terrain mod of a version not known never hides every distant mob: nothing is said of its ground. */
class FarWorldUnreadableTest {
    private record Source(boolean loaded, boolean unreadable) implements FarWorldSource {
        @Override
        public String name() {
            return "test";
        }

        @Override
        public boolean available() {
            return !unreadable;
        }

        @Override
        public String failure() {
            return null;
        }

        @Override
        public void clear() {
        }

        @Override
        public Object open() {
            return null;
        }

        @Override
        public FarWorld.Surface column(Object world, int x, int z) {
            return null;
        }

        @Override
        public double firstHit(Object world, double ax, double ay, double az, double dx, double dy, double dz, double from, double to) {
            return Double.NaN;
        }

        @Override
        public void fail(Throwable e) {
        }
    }

    private static boolean unreadable(Source... sources) {
        return FarWorldSource.unreadable(sources);
    }

    @Test
    void isAnInstalledModThisSessionNeverReads() {
        assertTrue(unreadable(new Source(true, true)));
        assertTrue(unreadable(new Source(false, false), new Source(true, true)), "a mod not installed counts for nothing");
    }

    @Test
    void isNeverAModReadOrOnlyPaused() {
        assertFalse(unreadable(new Source(true, false)));
        assertFalse(unreadable(new Source(true, true), new Source(true, false)), "another one is read");
    }

    @Test
    void isNothingWithoutAnyMod() {
        assertFalse(unreadable());
        assertFalse(unreadable(new Source(false, true)));
    }
}
