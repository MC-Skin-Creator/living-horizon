package fr.clixmods.livinghorizon.compat;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * While the mod draws its figures, FAUNA Engine draws them at once instead of queueing them for
 * after the far terrain's depth is taken back; its own creatures are queued as before.
 */
class FaunaEngineTest {
    /** Stands in for FAUNA Engine's {@code SpeciesBatches}, with its flag as private as there. */
    static final class Batches {
        private static boolean entityPass;
    }

    /** A class whose flag is not the one this mod knows. */
    static final class Renamed {
        private static int entityPass;
    }

    @Test
    void figuresDrawnDuringTheEntityPassAreNotQueued() throws Exception {
        Field flag = FaunaEngine.flag(Batches.class);
        Batches.entityPass = true;
        Runnable back = FaunaEngine.drawingNow(flag);
        assertFalse(Batches.entityPass, "the engine still queues the mod's figures");
        back.run();
        assertTrue(Batches.entityPass, "the engine no longer queues its own creatures");
    }

    @Test
    void outsideTheEntityPassNothingChanges() throws Exception {
        Field flag = FaunaEngine.flag(Batches.class);
        Batches.entityPass = false;
        Runnable back = FaunaEngine.drawingNow(flag);
        back.run();
        assertFalse(Batches.entityPass, "the engine was told to queue outside its pass");
    }

    @Test
    void withoutTheEngineNothingHappens() {
        assertDoesNotThrow(() -> FaunaEngine.drawingNow(null).run());
    }

    @Test
    void aFlagOfAnotherKindIsRefused() {
        assertThrows(NoSuchFieldException.class, () -> FaunaEngine.flag(Renamed.class));
        assertThrows(NoSuchFieldException.class, () -> FaunaEngine.flag(Object.class));
    }
}
