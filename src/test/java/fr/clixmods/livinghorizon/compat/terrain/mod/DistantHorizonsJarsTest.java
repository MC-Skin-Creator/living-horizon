package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.compat.ModJars;
import fr.clixmods.livinghorizon.compat.VersionTable;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.io.IOException;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every version Distant Horizons published, each read by the line of each table that names it. Needs its jars ({@link ModJars}). */
class DistantHorizonsJarsTest {
    @TestFactory
    Stream<DynamicTest> readsEachVersionAsItsOwn() throws IOException {
        return ModJars.of("distanthorizons", "Distant Horizons").stream()
                .filter(jar -> ModJars.names("from 2.3", jar.version())) // the oldest supported
                .map(jar -> DynamicTest.dynamicTest(jar.name(), () -> check(jar)));
    }

    private static void check(ModJars.Jar jar) throws ReflectiveOperationException {
        DistantHorizonsLink.link(jar.mod());
        // Before 26.1 those from 3.0 to 3.2 have no Blaze3D renderer to read.
        boolean noBlaze = !jar.minecraft().startsWith("26.") && ModJars.names("from 3.0, before 3.3", jar.version());
        String texture = versions(DistantHorizonsTexture.VERSIONS, jar);
        if (noBlaze) assertEquals("before 3.0", texture);
        else named("texture", texture, jar);
        named("layout", versions(DistantHorizonsLayout.VERSIONS, jar), jar);
        named("projection", versions(DistantHorizonsProjection.VERSIONS, jar), jar);
        named("opacity", versions(DistantHorizonsWorld.Opacity.VERSIONS, jar), jar);
        named("cache", versions(DistantHorizonsWorld.Caches.VERSIONS, jar), jar);
        if (ModJars.names("before 2.4", jar.version())) {
            assertThrows(ReflectiveOperationException.class, () -> DistantHorizonsSections.VERSIONS.choose(jar.mod()));
        } else {
            named("sections", versions(DistantHorizonsSections.VERSIONS, jar), jar);
        }
    }

    private static String versions(VersionTable<?> table, ModJars.Jar jar) throws ReflectiveOperationException {
        VersionTable.Chosen<?> chosen = table.choose(jar.mod());
        assertNull(chosen.renamed(), jar.name());
        return chosen.versions();
    }

    private static void named(String part, String versions, ModJars.Jar jar) {
        assertTrue(ModJars.names(versions, jar.version()), part + " of " + jar.name() + " read as " + versions);
    }
}
