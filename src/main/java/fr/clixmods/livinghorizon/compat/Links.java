package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.compat.shader.ShaderPacks;
import fr.clixmods.livinghorizon.compat.terrain.FarFog;
import fr.clixmods.livinghorizon.compat.terrain.FarTerrainMod;
import fr.clixmods.livinghorizon.compat.terrain.FarTerrainMods;
import fr.clixmods.livinghorizon.compat.terrain.mod.EcstaticLink;
import fr.clixmods.livinghorizon.compat.terrain.mod.FarViewLink;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * What the links to other mods share ({@code VoxyLink}, {@code DistantHorizonsLink}, {@code LodistanceLink},
 * {@link FarViewLink}, {@link EcstaticLink}, {@code IrisShaderPipeline}), the low-level reflection layer
 * the far-terrain adapters ({@link FarTerrainMod}) are built on: looking up what older or newer
 * versions may not have, choosing how each part of a mod is read in the version installed
 * ({@link VersionTable}), and keeping a word of what each link found, for {@code /livinghorizon
 * lod}. A missing piece the mod can do without is a fallback: the link notes it once, and the
 * line in {@code lod} says it.
 */
public final class Links {
    private static final Logger LOGGER = LoggerFactory.getLogger("Living Horizon");

    private Links() {
    }

    /** One link, as {@code /livinghorizon lod} says it. */
    public record Report(String mod, String status) {
    }

    /**
     * Each link: linked or not, the fallbacks it runs on, and how often its optional hooks ran:
     * a hook into another mod that finds nothing to hook says nothing, and never ran then.
     */
    public static List<Report> report() {
        List<Report> reports = new ArrayList<>(FarTerrainMods.reports());
        reports.addAll(ShaderPacks.reports());
        reports.add(new Report("Fog on distant figures", FarFog.status()));
        return reports;
    }

    /** A class some versions do not have: null there. */
    public static @Nullable Class<?> optionalClass(String name) {
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException | LinkageError e) {
            return null;
        }
    }

    /**
     * A public method some versions do not have: null there, and null too when its class cannot be
     * read without a mod that is not installed. Looking up one method reads every method of the
     * class: Iris 1.12's {@code DHCompatInternal} names classes of Distant Horizons' in some of them,
     * and without Distant Horizons the lookup threw {@code NoClassDefFoundError} as the game started.
     */
    public static @Nullable Method optionalMethod(@Nullable Class<?> owner, String name, Class<?>... parameters) {
        if (owner == null) return null;
        try {
            return owner.getMethod(name, parameters);
        } catch (NoSuchMethodException | LinkageError e) {
            return null;
        }
    }

    /** The first of several names a public method of no arguments went by: null when none is there. */
    public static @Nullable Method firstMethod(Class<?> owner, String... names) {
        for (String name : names) {
            Method method = optionalMethod(owner, name);
            if (method != null) return method;
        }
        return null;
    }

    /** A public field some versions do not have: null there. */
    public static @Nullable Field optionalField(@Nullable Class<?> owner, String name) {
        if (owner == null) return null;
        try {
            return owner.getField(name);
        } catch (NoSuchFieldException | LinkageError e) {
            return null;
        }
    }

    /** A method some versions do not have, as a handle: null there. */
    public static @Nullable MethodHandle optional(MethodHandles.Lookup lookup, Class<?> owner, String name, MethodType type)
            throws IllegalAccessException {
        try {
            return lookup.findVirtual(owner, name, type);
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    /** A method of no arguments as a handle taking its receiver and giving an {@code Object}: linked once, called every frame. */
    public static MethodHandle call(Method method) throws IllegalAccessException {
        return MethodHandles.publicLookup().unreflect(method).asType(MethodType.methodType(Object.class, Object.class));
    }

    /** A public field as a handle taking the object it is read from. */
    public static MethodHandle get(Field field, Class<?> as) throws IllegalAccessException {
        return MethodHandles.publicLookup().unreflectGetter(field).asType(MethodType.methodType(as, Object.class));
    }

    /** A static field, public or not, as a handle giving its value of the moment. */
    public static MethodHandle getStatic(Field field) throws IllegalAccessException {
        field.setAccessible(true);
        return MethodHandles.lookup().unreflectGetter(field).asType(MethodType.methodType(Object.class));
    }

    /**
     * The behaviour of a {@link VersionTable} for the version installed, noted in the link's status and
     * the log. A warning when that version should have been read as the newest and is not: it changed
     * again, and the table wants a line for it.
     */
    public static <T> T choose(VersionTable<T> table, InstalledMod mod, Status status) throws ReflectiveOperationException {
        VersionTable.Chosen<T> chosen = table.choose(mod);
        status.version(mod.version());
        status.readAs(chosen.part() + " " + chosen.versions());
        LOGGER.info("{} {}: {} read as {}", mod.name(), mod.version(), chosen.part(), chosen.versions());
        if (chosen.renamed() != null) {
            LOGGER.warn("{} {} is newer than the versions this mod knows: its {} is read as {}", mod.name(), mod.version(),
                    chosen.part(), chosen.versions(), chosen.renamed());
        }
        return chosen.reading();
    }

    /** {@link #choose}, for a part the mod can do without: null, and a fallback noted, where no line reads this version. */
    public static <T> @Nullable T chooseOptional(VersionTable<T> table, InstalledMod mod, Status status, String without) {
        try {
            return choose(table, mod, status);
        } catch (ReflectiveOperationException e) {
            status.fallback(without);
            return null;
        }
    }

    /** What one link found: linked or not, in which version, how each part is read, and the fallbacks it runs on. */
    public static final class Status {
        private String state = "not looked at yet";
        private @Nullable ModVersion version;
        private final Set<String> readAs = new LinkedHashSet<>();
        private final Set<String> fallbacks = new LinkedHashSet<>();

        public synchronized void set(String state) {
            this.state = state;
        }

        synchronized void version(@Nullable ModVersion version) {
            this.version = version;
        }

        synchronized void readAs(String line) {
            readAs.add(line);
        }

        /** Something the mod does without on this version, said once however often it is noted. */
        public synchronized void fallback(String what) {
            fallbacks.add(what);
        }

        /**
         * {@code "linked"}, {@code "not installed"}, or why it is off; then its version, the line of each
         * {@link VersionTable} it is read as, and the fallbacks.
         */
        public synchronized String describe() {
            StringBuilder words = new StringBuilder(state);
            if (version != null) words.append(", version ").append(version);
            if (!readAs.isEmpty()) words.append(", read as: ").append(String.join("; ", readAs));
            if (!fallbacks.isEmpty()) words.append(", fallbacks: ").append(String.join("; ", fallbacks));
            return words.toString();
        }
    }
}
