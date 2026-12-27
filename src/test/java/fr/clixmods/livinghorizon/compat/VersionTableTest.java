package fr.clixmods.livinghorizon.compat;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** One behaviour per range of another mod's versions, chosen by what the installed one has. */
class VersionTableTest {
    /** A mod that has the classes named, of a version its loader says, or not. */
    private static InstalledMod mod(String version, String... classes) {
        Set<String> has = Set.of(classes);
        return new InstalledMod("Hills", ModVersion.parse(version), name -> {
            if (!has.contains(name)) throw new ClassNotFoundException(name);
            return Object.class;
        });
    }

    /** Three ways, as a mod that renamed a class in 2.0 and another in 3.0. */
    private static final VersionTable<String> TABLE = VersionTable.<String>of("hills")
            .from("3.0", mod -> mod.find("Newest").getSimpleName() + " newest")
            .from("2.0", mod -> mod.find("Middle").getSimpleName() + " middle")
            .older(mod -> "oldest");

    private static VersionTable.Chosen<String> choose(InstalledMod mod) throws ReflectiveOperationException {
        return TABLE.choose(mod);
    }

    @Test
    void readsEachVersionItsOwnWay() throws ReflectiveOperationException {
        assertEquals("Object newest", choose(mod("3.1", "Newest")).reading());
        assertEquals("Object middle", choose(mod("2.5", "Middle")).reading());
        assertEquals("oldest", choose(mod("1.0")).reading());
    }

    @Test
    void saysWhichVersionsItIsReadAs() throws ReflectiveOperationException {
        assertEquals("from 3.0", choose(mod("3.1", "Newest")).versions());
        assertEquals("from 2.0, before 3.0", choose(mod("2.5", "Middle")).versions());
        assertEquals("before 2.0", choose(mod("1.0")).versions());
        assertEquals("hills", choose(mod("1.0")).part());
    }

    @Test
    void goesByWhatTheVersionHasNotByItsNumber() throws ReflectiveOperationException {
        // A fork, a test build, or a loader that says no version.
        assertEquals("Object newest", choose(mod("1.0", "Newest")).reading());
        assertEquals("Object middle", choose(mod("", "Middle")).reading());
        assertNull(choose(mod("", "Middle")).renamed(), "nothing says it is a new one");
    }

    @Test
    void takesTheNewestThatFits() throws ReflectiveOperationException {
        // A version that keeps the older class beside the newer one.
        assertEquals("Object newest", choose(mod("3.0", "Newest", "Middle")).reading());
    }

    @Test
    void tellsANewVersionThatChangedAgain() throws ReflectiveOperationException {
        VersionTable.Chosen<String> chosen = choose(mod("4.0", "Middle"));
        assertEquals("Object middle", chosen.reading());
        assertInstanceOf(ClassNotFoundException.class, chosen.renamed());
        assertNull(choose(mod("3.1", "Newest")).renamed());
        assertNull(choose(mod("2.5", "Middle")).renamed(), "an old version is not a changed one");
        assertNull(choose(mod("1.0")).renamed());
    }

    @Test
    void passesOnWhereAReadingSaysNo() throws ReflectiveOperationException {
        VersionTable<String> byValue = VersionTable.<String>of("holes").from("3.5", mod -> null).from("2.4", mod -> "left");
        assertEquals("left", byValue.choose(mod("3.4")).reading());
        assertNull(byValue.choose(mod("3.4")).renamed());
        assertNotNull(byValue.choose(mod("3.5")).renamed());
    }

    @Test
    void passesOnWhereAClassDoesNotLink() throws ReflectiveOperationException {
        VersionTable<String> table = VersionTable.<String>of("hills").from("2.0", mod -> {
            throw new NoClassDefFoundError("another mod");
        }).older(mod -> "older");
        assertEquals("older", table.choose(mod("1.0")).reading());
    }

    @Test
    void doesNotHideAMistakeOfItsOwn() {
        VersionTable<String> table = VersionTable.<String>of("hills").from("2.0", mod -> {
            throw new IllegalStateException("a bug");
        }).older(mod -> "older");
        assertThrows(IllegalStateException.class, () -> table.choose(mod("2.0")));
    }

    @Test
    void saysAVersionItDoesNotKnow() {
        VersionTable<String> table = VersionTable.<String>of("hills").from("2.0", mod -> mod.find("Middle").getName());
        ReflectiveOperationException e = assertThrows(ReflectiveOperationException.class, () -> table.choose(mod("1.0")));
        assertTrue(e.getMessage().startsWith("Hills 1.0 has its hills as no version this mod knows"), e.getMessage());
        assertInstanceOf(ClassNotFoundException.class, e.getCause());
    }

    @Test
    void isWrittenFromTheNewestToTheOldest() {
        VersionTable<String> table = VersionTable.<String>of("hills").from("2.0", mod -> "");
        assertThrows(IllegalArgumentException.class, () -> table.from("3.0", mod -> ""));
        assertThrows(IllegalArgumentException.class, () -> table.from("2.0.0", mod -> ""));
        table.older(mod -> "");
        assertThrows(IllegalArgumentException.class, () -> table.from("1.0", mod -> ""));
        assertThrows(IllegalArgumentException.class, () -> table.older(mod -> ""));
        assertThrows(IllegalArgumentException.class, () -> VersionTable.of("hills").older(mod -> ""));
    }

    @Test
    void isSaidInTheStatus() throws ReflectiveOperationException {
        Links.Status status = new Links.Status();
        status.set("linked");
        Links.choose(TABLE, mod("2.5", "Middle"), status);
        assertEquals("linked, version 2.5, read as: hills from 2.0, before 3.0", status.describe());
        VersionTable<String> none = VersionTable.<String>of("fog").from("2.0", mod -> null);
        assertNull(Links.chooseOptional(none, mod("2.5"), status, "no fog"));
        assertEquals("linked, version 2.5, read as: hills from 2.0, before 3.0, fallbacks: no fog", status.describe());
    }
}
