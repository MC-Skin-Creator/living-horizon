package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.compat.shader.ShaderPacks;
import fr.clixmods.livinghorizon.compat.terrain.FarFog;
import fr.clixmods.livinghorizon.compat.terrain.FarTerrainMod;
import fr.clixmods.livinghorizon.compat.terrain.FarTerrainMods;
import fr.clixmods.livinghorizon.compat.terrain.mod.EcstaticLink;
import fr.clixmods.livinghorizon.compat.terrain.mod.FarViewLink;

import org.jspecify.annotations.Nullable;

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
 * versions may not have, and keeping a word of what each link found, for {@code /livinghorizon
 * lod}. A missing piece the mod can do without is a fallback: the link notes it once, and the
 * line in {@code lod} says it.
 */
public final class Links {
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

    /** What one link found: linked or not, and the fallbacks it runs on. */
    public static final class Status {
        private String state = "not looked at yet";
        private final Set<String> fallbacks = new LinkedHashSet<>();

        public synchronized void set(String state) {
            this.state = state;
        }

        /** Something the mod does without on this version, said once however often it is noted. */
        public synchronized void fallback(String what) {
            fallbacks.add(what);
        }

        /** {@code "linked"}, {@code "linked, fallbacks: …"}, {@code "not installed"}, or why it is off. */
        public synchronized String describe() {
            return fallbacks.isEmpty() ? state : state + ", fallbacks: " + String.join("; ", fallbacks);
        }
    }
}
