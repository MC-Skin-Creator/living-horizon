package fr.clixmods.livinghorizon.compat;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The optional lookups of {@link Links}, on a class whose public members name a class that is not
 * there, as Iris 1.12's {@code DHCompatInternal} names Distant Horizons' without it. To find one
 * member Java reads the types of them all, and fails: the lookup must answer "not there", never
 * throw, or the first frame that asks crashes the game.
 */
class LinksTest {
    /** A class {@link Holder} names, which {@link WithoutMissing} does not have. */
    public static final class Missing {
    }

    /** Public members of every kind, one of each naming {@link Missing}. */
    public static final class Holder {
        public static int value;
        public static Missing missing;

        public static int present() {
            return value;
        }

        public static void take(Missing missing) {
        }
    }

    /** {@link Holder} loaded on its own, without {@link Missing}: a mod's class without the mod it names. */
    private static final class WithoutMissing extends ClassLoader {
        WithoutMissing() {
            super(LinksTest.class.getClassLoader());
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            if (name.equals(Missing.class.getName())) throw new ClassNotFoundException(name);
            if (!name.equals(Holder.class.getName())) return super.loadClass(name, resolve);
            synchronized (getClassLoadingLock(name)) {
                Class<?> loaded = findLoadedClass(name);
                if (loaded != null) return loaded;
                try (InputStream in = getParent().getResourceAsStream(name.replace('.', '/') + ".class")) {
                    if (in == null) throw new ClassNotFoundException(name);
                    byte[] bytes = in.readAllBytes();
                    return defineClass(name, bytes, 0, bytes.length);
                } catch (IOException e) {
                    throw new ClassNotFoundException(name, e);
                }
            }
        }
    }

    private static Class<?> holderWithoutMissing() throws ClassNotFoundException {
        return Class.forName(Holder.class.getName(), true, new WithoutMissing());
    }

    @Test
    void theStandInFailsAsAModWithoutItsDependency() throws ClassNotFoundException {
        Class<?> holder = holderWithoutMissing();
        assertThrows(NoClassDefFoundError.class, () -> holder.getMethod("present"));
        assertThrows(NoClassDefFoundError.class, () -> holder.getField("value"));
    }

    @Test
    void aMethodOfAClassNamingAMissingOneIsNotThere() throws ClassNotFoundException {
        Class<?> holder = holderWithoutMissing();
        assertNull(assertDoesNotThrow(() -> Links.optionalMethod(holder, "present")));
        assertNull(assertDoesNotThrow(() -> Links.optionalMethod(holder, "take", Missing.class)));
        assertNull(assertDoesNotThrow(() -> Links.firstMethod(holder, "absent", "present")));
    }

    @Test
    void aFieldOfAClassNamingAMissingOneIsNotThere() throws ClassNotFoundException {
        Class<?> holder = holderWithoutMissing();
        assertNull(assertDoesNotThrow(() -> Links.optionalField(holder, "value")));
    }

    @Test
    void withEveryClassThereTheLookupsFindWhatIsThere() {
        assertNotNull(Links.optionalMethod(Holder.class, "present"));
        assertNotNull(Links.optionalMethod(Holder.class, "take", Missing.class));
        assertNotNull(Links.firstMethod(Holder.class, "absent", "present"));
        assertNotNull(Links.optionalField(Holder.class, "value"));
        assertNull(Links.optionalMethod(Holder.class, "absent"));
        assertNull(Links.optionalField(Holder.class, "absent"));
        assertNull(Links.optionalMethod(null, "present"));
    }
}
