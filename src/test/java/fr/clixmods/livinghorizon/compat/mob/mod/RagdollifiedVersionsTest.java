package fr.clixmods.livinghorizon.compat.mob.mod;

import fr.clixmods.livinghorizon.compat.InstalledMod;
import fr.clixmods.livinghorizon.compat.ModVersion;
import fr.clixmods.livinghorizon.compat.VersionTable;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Ragdollified of each generation, played by stand-ins with what that generation has: each is asked
 * its own way. {@link RagdollifiedJarsTest} does the same with the real jars.
 */
class RagdollifiedVersionsTest {
    private static final int RAGDOLL = 1, GONE_RAGDOLL = 2, KNOCKED_DOWN = 3, OTHER = 4;

    public static final class Manager07 {
        public static boolean hasRagdollFor(int id) {
            return id == RAGDOLL;
        }
    }

    public static final class Manager08 {
        public static boolean hasRagdollFor(int id) {
            return id == RAGDOLL;
        }

        public static boolean isEntityExplicitlyHidden(int id) {
            return id == KNOCKED_DOWN;
        }
    }

    public static final class Manager20 {
        public static boolean hasRagdollFor(int id) {
            return id == RAGDOLL;
        }

        public static boolean shouldHideCorpse(int id) {
            return id == RAGDOLL || id == GONE_RAGDOLL;
        }

        public static boolean isEntityExplicitlyHidden(int id) {
            return id == KNOCKED_DOWN;
        }
    }

    public static final class Renamed {
    }

    private static InstalledMod mod(String version, Class<?> manager) {
        return new InstalledMod("Ragdollified", ModVersion.parse(version), name -> {
            if (!name.equals(RagdollifiedBodies.MANAGER)) throw new ClassNotFoundException(name);
            return manager;
        });
    }

    private static RagdollifiedBodies read(String version, Class<?> manager, String as) throws ReflectiveOperationException {
        VersionTable.Chosen<RagdollifiedBodies> chosen = RagdollifiedBodies.VERSIONS.choose(mod(version, manager));
        assertEquals(as, chosen.versions());
        assertNull(chosen.renamed());
        return chosen.reading();
    }

    @Test
    void theDeadStayHiddenOnceTheirRagdollIsGoneFrom2() throws Throwable {
        RagdollifiedBodies bodies = read("2.0.0", Manager20.class, "from 2.0");
        assertTrue(bodies.hidesDead(RAGDOLL));
        assertTrue(bodies.hidesDead(GONE_RAGDOLL));
        assertTrue(bodies.hidesLiving(KNOCKED_DOWN));
        assertFalse(bodies.hidesDead(OTHER));
        assertFalse(bodies.hidesLiving(OTHER));
    }

    @Test
    void theDeadAreHiddenWhileTheirRagdollIsThereBefore2() throws Throwable {
        RagdollifiedBodies bodies = read("1.1.1", Manager08.class, "from 0.8, before 2.0");
        assertTrue(bodies.hidesDead(RAGDOLL));
        assertFalse(bodies.hidesDead(GONE_RAGDOLL));
        assertTrue(bodies.hidesLiving(KNOCKED_DOWN));
    }

    @Test
    void noLivingMobIsARagdollBefore08() throws Throwable {
        RagdollifiedBodies bodies = read("0.7.0", Manager07.class, "before 0.8");
        assertTrue(bodies.hidesDead(RAGDOLL));
        assertFalse(bodies.hidesLiving(KNOCKED_DOWN));
    }

    @Test
    void aNewerVersionThatLostItsQuestionIsSaid() throws ReflectiveOperationException {
        VersionTable.Chosen<RagdollifiedBodies> chosen = RagdollifiedBodies.VERSIONS.choose(mod("3.0.0", Manager08.class));
        assertEquals("from 0.8, before 2.0", chosen.versions());
        assertNotNull(chosen.renamed());
        assertThrows(ReflectiveOperationException.class, () -> RagdollifiedBodies.VERSIONS.choose(mod("3.0.0", Renamed.class)));
    }
}
