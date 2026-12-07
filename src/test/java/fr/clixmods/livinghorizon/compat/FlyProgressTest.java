package fr.clixmods.livinghorizon.compat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Where a flyer of Alex's mods or Ice and Fire keeps its flight, found by name, without the mods. */
class FlyProgressTest {
    /** As Alex's Mobs' crow: both progresses public, and its own setter. */
    static class Crow {
        public float prevFlyProgress;
        public float flyProgress;

        public void setFlying(boolean flying) {
        }
    }

    /** As Alex's Caves' vesper: private fields, declared on the class it extends. */
    static class Bat {
        private float flyProgress;
        private float prevFlyProgress;
    }

    static class Vesper extends Bat {
    }

    /** A mob of these mods that never flies. */
    static class Snail {
        public float sitProgress;
    }

    /** A {@code flyProgress} that is not a number of the kind: not one of theirs. */
    static class Odd {
        public int flyProgress;
    }

    @Test
    void findsTheFieldsAndTheSetter() {
        FlyProgress.Pose crow = FlyProgress.of(Crow.class);
        assertNotNull(crow);
        assertEquals("flyProgress", crow.progress().getName());
        assertNotNull(crow.previous());
        assertNotNull(crow.setFlying());
        assertNull(crow.previousAll());
        assertFalse(crow.dragon());
    }

    @Test
    void findsPrivateFieldsUpTheClasses() {
        FlyProgress.Pose vesper = FlyProgress.of(Vesper.class);
        assertNotNull(vesper);
        assertNotNull(vesper.previous());
        assertNull(vesper.setFlying());
    }

    @Test
    void othersHaveNone() {
        assertNull(FlyProgress.of(Snail.class));
        assertNull(FlyProgress.of(Odd.class));
        assertNull(FlyProgress.of(Object.class));
    }

    @Test
    void anAdapterWithoutItsModCoversNothing() {
        assertFalse(new AlexsMobs().covers(Crow.class));
        assertFalse(new AlexsCaves().covers(Vesper.class));
    }
}
