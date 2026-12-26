package fr.clixmods.livinghorizon.compat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The version numbers of other mods, each written its own way. */
class ModVersionTest {
    private static int compare(String a, String b) {
        return Integer.signum(ModVersion.of(a).compareTo(ModVersion.of(b)));
    }

    @Test
    void comparesNumbersNotLetters() {
        assertEquals(-1, compare("0.2.9", "0.2.21"));
        assertEquals(1, compare("3.10.0", "3.9.9"));
        assertEquals(-1, compare("3.4.1", "3.5.0"));
        assertEquals(1, compare("3.3.2", "3.3"));
    }

    @Test
    void takesAMissingNumberAsZero() {
        assertEquals(0, compare("3.5", "3.5.0"));
        assertEquals(ModVersion.of("3.5"), ModVersion.of("3.5.0"));
        assertEquals(ModVersion.of("3.5").hashCode(), ModVersion.of("3.5.0").hashCode());
        assertNotEquals(ModVersion.of("3.5"), ModVersion.of("3.5.1"));
    }

    @Test
    void readsWhatModsWrite() {
        assertEquals("0.2.21", String.valueOf(ModVersion.parse("0.2.21-beta")));
        assertEquals("3.2.0", String.valueOf(ModVersion.parse("3.2.0-b-1.21.11")));
        assertEquals("1.10.6", String.valueOf(ModVersion.parse("1.10.6+build.42")));
        assertEquals("1.4", String.valueOf(ModVersion.parse("v1.4")));
        assertEquals("3.5.0", String.valueOf(ModVersion.parse(" 3.5.0.dev ")));
    }

    @Test
    void saysNothingOfWhatIsNoVersion() {
        for (String none : new String[]{null, "", "unknown", "${version}", "99999999999999"}) assertNull(ModVersion.parse(none), none);
    }

    @Test
    void neverGoesPastANumber() {
        assertTrue(compare("999999999", "1") > 0);
    }
}
