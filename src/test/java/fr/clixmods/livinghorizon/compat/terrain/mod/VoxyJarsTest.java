package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.compat.ModJars;
import fr.clixmods.livinghorizon.compat.VersionTable;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.io.IOException;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every version Voxy published, each read by the line of each table that names it. Needs its jars ({@link ModJars}). */
class VoxyJarsTest {
    @TestFactory
    Stream<DynamicTest> readsEachVersionAsItsOwn() throws IOException {
        return ModJars.members("voxy", "Voxy").stream()
                .map(jar -> DynamicTest.dynamicTest(jar.name(), () -> check(jar)));
    }

    private static void check(ModJars.Jar jar) throws ReflectiveOperationException {
        named(VoxyRenderer.VERSIONS, jar);
        named(VoxySettings.VERSIONS, jar);
        named(VoxySections.VERSIONS, jar);
        named(VoxyPipeline.VERSIONS, jar);
        named(VoxyDepthLayout.VERSIONS, jar);
        if (ModJars.names("before 0.2.4", jar.version())) {
            assertThrows(ReflectiveOperationException.class, () -> VoxyShaderPipeline.VERSIONS.choose(jar.mod()), "no shader pipeline there");
        } else {
            named(VoxyShaderPipeline.VERSIONS, jar);
        }
    }

    private static void named(VersionTable<?> table, ModJars.Jar jar) throws ReflectiveOperationException {
        VersionTable.Chosen<?> chosen = table.choose(jar.mod());
        assertNull(chosen.renamed(), jar.name());
        assertTrue(ModJars.names(chosen.versions(), jar.version()), chosen.part() + " of " + jar.name() + " read as " + chosen.versions());
    }
}
