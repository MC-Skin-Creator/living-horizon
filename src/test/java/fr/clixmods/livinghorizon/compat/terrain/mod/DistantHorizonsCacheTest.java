package fr.clixmods.livinghorizon.compat.terrain.mod;

import org.junit.jupiter.api.Test;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Emptying Distant Horizons' read cache, which up to its 3.2 may throw: never a reason to stop reading its world. */
class DistantHorizonsCacheTest {
    /** Stands in for its cache: emptied, or thrown out of, as each version does. */
    public static final class Cache {
        final Throwable thrown;
        int emptied;

        Cache(Throwable thrown) {
            this.thrown = thrown;
        }

        public void clear() throws Throwable {
            if (thrown != null) throw thrown;
            emptied++;
        }
    }

    private static MethodHandle clear() throws ReflectiveOperationException {
        return MethodHandles.lookup().findVirtual(Cache.class, "clear", MethodType.methodType(void.class));
    }

    @Test
    void emptiesTheCacheThatCanBe() throws Throwable {
        Cache cache = new Cache(null);
        assertTrue(DistantHorizonsWorld.emptied(clear(), cache));
        assertEquals(1, cache.emptied);
    }

    @Test
    void letsGoOfTheCacheItsOlderVersionsFailToEmpty() throws Throwable {
        assertFalse(DistantHorizonsWorld.emptied(clear(), new Cache(new NullPointerException("this.wrapped is null"))));
    }

    @Test
    void keepsAMissingClassAFailure() {
        assertThrows(NoClassDefFoundError.class, () -> DistantHorizonsWorld.emptied(clear(), new Cache(new NoClassDefFoundError())));
    }
}
