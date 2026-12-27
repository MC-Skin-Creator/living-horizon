package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.platform.Platform;
import org.jspecify.annotations.Nullable;

/**
 * Another mod as it is installed here: its name, the number of its version where the loader says one,
 * and its classes, which a {@link VersionTable} looks for what each version has. The tests hand
 * stand-ins of each version instead.
 */
public record InstalledMod(String name, @Nullable ModVersion version, Classes classes) {
    /** Where its classes are found, by their full name. */
    @FunctionalInterface
    public interface Classes {
        Class<?> find(String name) throws ClassNotFoundException;
    }

    /**
     * The mod of that id. Its classes are found, never started: looking for what a version has must
     * not wake a part of it before it does so itself.
     */
    public static InstalledMod of(String name, String id) {
        ClassLoader loader = InstalledMod.class.getClassLoader();
        return new InstalledMod(name, ModVersion.parse(Platform.modVersion(id)), type -> Class.forName(type, false, loader));
    }

    /** One of its classes; throws where this version has none of that name. */
    public Class<?> find(String type) throws ClassNotFoundException {
        return classes.find(type);
    }
}
