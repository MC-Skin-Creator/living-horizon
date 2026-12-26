package fr.clixmods.livinghorizon.compat.terrain.world;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What every far-terrain mod's world shares: linked once, paused by a failed read, off for good in a version not known. */
class ReflectiveFarWorldTest {
    private interface Link {
        boolean link() throws Throwable;
    }

    private static final class World extends ReflectiveFarWorld {
        final boolean installed;
        final Link link;
        int links;

        World(boolean installed, Link link) {
            super("Hills");
            this.installed = installed;
            this.link = link;
        }

        @Override
        protected boolean link() throws Throwable {
            links++;
            return link.link();
        }

        @Override
        public boolean loaded() {
            return installed;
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
    }

    @Test
    void linksOnce() {
        World world = new World(true, () -> true);
        assertFalse(world.unreadable(), "not looked at yet");
        assertTrue(world.available());
        assertTrue(world.available());
        assertEquals(1, world.links);
        assertNull(world.failure());
        assertFalse(world.unreadable());
    }

    @Test
    void isUnreadableInAVersionNotKnown() {
        for (Link unknown : new Link[]{() -> false, () -> {
            throw new NoSuchMethodException("renamed");
        }, () -> {
            throw new NoClassDefFoundError("gone");
        }}) {
            World world = new World(true, unknown);
            assertFalse(world.available());
            assertFalse(world.available());
            assertEquals(1, world.links);
            assertTrue(world.unreadable());
            assertTrue(world.failure().startsWith("Hills found, but not the version this mod knows"), world.failure());
        }
    }

    @Test
    void saysNothingOfAModNotInstalled() {
        World world = new World(false, () -> true);
        assertFalse(world.available());
        assertEquals(0, world.links);
        assertFalse(world.unreadable());
        assertNull(world.failure());
    }

    @Test
    void isOnlyPausedByAFailedRead() {
        World world = new World(true, () -> true);
        assertTrue(world.available());
        world.fail(new IllegalStateException("a level closing"));
        assertFalse(world.available());
        assertFalse(world.unreadable(), "it will be read again");
        assertEquals("Hills did not answer as expected: java.lang.IllegalStateException: a level closing", world.failure());
    }

    @Test
    void canBeTurnedOffForTheSession() {
        World world = new World(true, () -> true);
        assertTrue(world.available());
        world.off(new IllegalStateException("its arrays are not there"));
        assertFalse(world.available());
        assertTrue(world.unreadable());
    }
}
