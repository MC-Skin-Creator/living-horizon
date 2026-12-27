package fr.clixmods.livinghorizon.compat.shader;

import org.jspecify.annotations.Nullable;

/**
 * The options of the shader pack in use, as its pipeline reads them, for the {@link ShaderPackProfile}s:
 * which the pack declares, and their values. Asked for an option it does not declare, Iris logs a
 * warning and answers true: a profile asks {@link #hasBoolean} or {@link #hasString} first.
 */
interface ShaderPackOptions {
    /** Whether the pack declares this boolean option. */
    boolean hasBoolean(String name);

    /** Whether the pack declares this option of a list of values. */
    boolean hasString(String name);

    /** The value of a boolean option it declares. */
    boolean bool(String name);

    /** The value of an option of a list of values it declares, null when it has none. */
    @Nullable String string(String name);
}
