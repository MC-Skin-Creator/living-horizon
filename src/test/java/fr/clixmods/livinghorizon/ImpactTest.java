package fr.clixmods.livinghorizon;

import fr.clixmods.livinghorizon.ui.Impact;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** The impacts both screens show: each names a setting, and the Simplification section has one for each row. */
class ImpactTest {
    private static final String[] SIMPLIFICATION = {"impostors", "impostorEntities", "impostorPlayers", "impostorBirds",
            "impostorAnimation", "impostorPlayerPostures", "impostorDistance", "impostorPixels",
            "impostorAnimationDistance", "scopedModels", "maxScopedModels", "impostorMemoryAuto", "impostorMobMemory", "impostorPlayerMemory"};

    @Test
    void everySimplificationSettingSaysItsImpact() throws NoSuchFieldException {
        for (String name : SIMPLIFICATION) {
            Field field = FarConfig.class.getField(name);
            assertEquals(false, Modifier.isStatic(field.getModifiers()), name);
            assertNotNull(Impact.of(name), name);
        }
    }

    @Test
    void anUnlistedSettingSaysNone() {
        assertEquals(null, Impact.of("easterEggs"));
        assertEquals(null, Impact.of("noSuchSetting"));
    }
}
