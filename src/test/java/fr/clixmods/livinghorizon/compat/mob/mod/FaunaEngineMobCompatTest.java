package fr.clixmods.livinghorizon.compat.mob.mod;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Around each figure the mod draws, FAUNA Engine draws it at once instead of queueing it for after
 * the far terrain's depth is taken back; its own creatures are queued as before.
 */
class FaunaEngineMobCompatTest {
    /** Stands in for FAUNA Engine's {@code SpeciesBatches}, with its flag as private as there. */
    static final class Batches {
        private static boolean entityPass;
    }

    /** A class whose flag is not the one this mod knows. */
    static final class Renamed {
        private static int entityPass;
    }

    private static FaunaEngineMobCompat engine(Class<?> batches) {
        return new FaunaEngineMobCompat(batches.getName());
    }

    @Test
    void figuresDrawnDuringTheEntityPassAreNotQueued() {
        FaunaEngineMobCompat engine = engine(Batches.class);
        Batches.entityPass = true;
        Runnable back = engine.drawing(new Object(), 0);
        assertNotNull(back, "nothing to put back after the figure");
        assertFalse(Batches.entityPass, "the engine still queues the mod's figures");
        back.run();
        assertTrue(Batches.entityPass, "the engine no longer queues its own creatures");
    }

    @Test
    void outsideTheEntityPassNothingChanges() {
        FaunaEngineMobCompat engine = engine(Batches.class);
        Batches.entityPass = false;
        assertNull(engine.drawing(new Object(), 0));
        assertFalse(Batches.entityPass, "the engine was told to queue outside its pass");
    }

    @Test
    void anotherVersionTurnsItOff() {
        assertNull(engine(Renamed.class).drawing(new Object(), 0));
        assertNull(new FaunaEngineMobCompat("no.such.Batches").drawing(new Object(), 0));
    }

    @Test
    void itTakesNoEntity() {
        assertFalse(engine(Batches.class).covers(Object.class));
    }
}
