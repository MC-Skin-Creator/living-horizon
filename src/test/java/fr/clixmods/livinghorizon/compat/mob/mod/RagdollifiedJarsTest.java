package fr.clixmods.livinghorizon.compat.mob.mod;

import fr.clixmods.livinghorizon.compat.ModJars;
import fr.clixmods.livinghorizon.compat.VersionTable;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.io.IOException;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every version Ragdollified published, each read by the line that names it. Needs its jars ({@link ModJars}). */
class RagdollifiedJarsTest {
    @TestFactory
    Stream<DynamicTest> readsEachVersionAsItsOwn() throws IOException {
        return ModJars.members("ragdollified", "Ragdollified").stream().map(jar -> DynamicTest.dynamicTest(jar.name(), () -> {
            VersionTable.Chosen<RagdollifiedBodies> chosen = RagdollifiedBodies.VERSIONS.choose(jar.mod());
            assertNull(chosen.renamed(), jar.name());
            assertTrue(ModJars.names(chosen.versions(), jar.version()), jar.name() + " read as " + chosen.versions());
        }));
    }
}
