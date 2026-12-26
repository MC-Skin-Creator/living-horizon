package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.compat.InstalledMod;
import fr.clixmods.livinghorizon.compat.Links;
import fr.clixmods.livinghorizon.compat.VersionTable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Voxy's own settings: whether it draws, how far, and its fog. Read at each call, since players change them. */
abstract class VoxySettings {
    static final VersionTable<VoxySettings> VERSIONS = VersionTable.<VoxySettings>of("settings")
            .from("0.2.19", FogModes::new)
            // Its fog's limit changed there, under the same names: known by the setting that went with it.
            .from("0.2.7", mod -> Links.optionalField(type(mod), "renderVanillaFog") != null ? null
                    : new OneFog(mod, FogLimit.AT_LEAST_320))
            .from("0.2.4", mod -> new OneFog(mod, FogLimit.VIEW_AND_HALF))
            .from("0.2.0", TwoSwitches::new)
            .from("0.1.2", Chunks::new)
            .older(NoLimit::new);

    /** Where Voxy stops its fog growing, from the game's render distance in blocks. */
    enum FogLimit {
        /** From 0.2.7. */
        AT_LEAST_320 {
            @Override
            float blocks(float view) {
                return Math.max(view, 320f) * (float) Math.sqrt(3);
            }
        },
        /** Up to 0.2.6. */
        VIEW_AND_HALF {
            @Override
            float blocks(float view) {
                return view * 1.5f;
            }
        };

        abstract float blocks(float view);
    }

    /** What 0.1 draws to with no limit: the reach of its outermost ring. */
    private static final double RINGS = 65536;
    /** What the setting {@code sectionRenderDistance} counts, in blocks. */
    private static final double SECTIONS = 512;

    private final Field config;
    private final FogLimit limit;

    private VoxySettings(InstalledMod mod, FogLimit limit) throws ReflectiveOperationException {
        config = type(mod).getField("CONFIG");
        this.limit = limit;
    }

    private static Class<?> type(InstalledMod mod) throws ClassNotFoundException {
        return mod.find("me.cortex.voxy.client.config.VoxyConfig");
    }

    /** How far Voxy draws, in blocks; 0 while it does not. */
    final double drawn() throws ReflectiveOperationException {
        Object now = config.get(null);
        return now == null || !drawing(now) ? 0 : distance(now);
    }

    /** How far its terrain is seen clear of its fog: half of it while its fog or fade is on, which hides the far part. */
    final double clear() throws ReflectiveOperationException {
        double drawn = drawn();
        if (drawn == 0) return 0;
        Object now = config.get(null);
        return drawn * (fog(now) || fade(now) ? 0.5 : 0.9);
    }

    /** Blocks past which Voxy's fog stops growing, or NaN where it draws none. {@code view} is the game's render distance in blocks. */
    final float fogLimit(float view) throws ReflectiveOperationException {
        Object now = config.get(null);
        return now == null || !drawing(now) || !fog(now) ? Float.NaN : limit.blocks(view);
    }

    abstract boolean drawing(Object config) throws ReflectiveOperationException;

    abstract double distance(Object config) throws ReflectiveOperationException;

    /** Whether it fogs its terrain as the game fogs the world. */
    abstract boolean fog(Object config) throws ReflectiveOperationException;

    /** Whether its terrain fades out at its end. */
    boolean fade(Object config) throws ReflectiveOperationException {
        return false;
    }

    /** From 0.2.0: its distance in sections of 512 blocks, a whole number up to 0.2.10. */
    private abstract static class Sections extends VoxySettings {
        private final Field sections;

        Sections(InstalledMod mod, FogLimit limit) throws ReflectiveOperationException {
            super(mod, limit);
            sections = type(mod).getField("sectionRenderDistance");
        }

        @Override
        final double distance(Object config) throws ReflectiveOperationException {
            return sections.getFloat(config) * SECTIONS;
        }
    }

    /** From 0.2.19: fog, fade, both or neither. */
    private static final class FogModes extends Sections {
        private final Method enabled, mode;
        private final Field hasFog, hasFade;

        FogModes(InstalledMod mod) throws ReflectiveOperationException {
            super(mod, FogLimit.AT_LEAST_320);
            enabled = type(mod).getMethod("isRenderingEnabled");
            mode = type(mod).getMethod("getFogMode");
            hasFog = mode.getReturnType().getField("hasFog");
            hasFade = mode.getReturnType().getField("hasFade");
        }

        @Override
        boolean drawing(Object config) throws ReflectiveOperationException {
            return (boolean) enabled.invoke(config);
        }

        @Override
        boolean fog(Object config) throws ReflectiveOperationException {
            return hasFog.getBoolean(mode.invoke(config));
        }

        @Override
        boolean fade(Object config) throws ReflectiveOperationException {
            return hasFade.getBoolean(mode.invoke(config));
        }
    }

    /** From 0.2.4: one method says whether it draws, one setting whether it fogs. */
    private static final class OneFog extends Sections {
        private final Method enabled;
        private final Field fog;

        OneFog(InstalledMod mod, FogLimit limit) throws ReflectiveOperationException {
            super(mod, limit);
            enabled = type(mod).getMethod("isRenderingEnabled");
            fog = type(mod).getField("useEnvironmentalFog");
        }

        @Override
        boolean drawing(Object config) throws ReflectiveOperationException {
            return (boolean) enabled.invoke(config);
        }

        @Override
        boolean fog(Object config) throws ReflectiveOperationException {
            return fog.getBoolean(config);
        }
    }

    /** From 0.2.0: two switches, and nothing that sums them up. */
    private static final class TwoSwitches extends Sections {
        private final Field enabled, rendering, fog;

        TwoSwitches(InstalledMod mod) throws ReflectiveOperationException {
            super(mod, FogLimit.VIEW_AND_HALF);
            enabled = type(mod).getField("enabled");
            rendering = type(mod).getField("enableRendering");
            fog = type(mod).getField("useEnvironmentalFog");
        }

        @Override
        boolean drawing(Object config) throws ReflectiveOperationException {
            return enabled.getBoolean(config) && rendering.getBoolean(config);
        }

        @Override
        boolean fog(Object config) throws ReflectiveOperationException {
            return fog.getBoolean(config);
        }
    }

    /** 0.1: one switch, and no fog of its own. */
    private abstract static class First extends VoxySettings {
        private final Field enabled;

        First(InstalledMod mod) throws ReflectiveOperationException {
            super(mod, FogLimit.VIEW_AND_HALF);
            mod.find(VoxyLink.CORE + "IGetVoxelCore");
            enabled = type(mod).getField("enabled");
        }

        @Override
        final boolean drawing(Object config) throws ReflectiveOperationException {
            return enabled.getBoolean(config);
        }

        @Override
        final boolean fog(Object config) {
            return false;
        }
    }

    /** From 0.1.2: in chunks, below zero for no limit. */
    private static final class Chunks extends First {
        private final Field chunks;

        Chunks(InstalledMod mod) throws ReflectiveOperationException {
            super(mod);
            chunks = type(mod).getField("renderDistance");
        }

        @Override
        double distance(Object config) throws ReflectiveOperationException {
            int set = chunks.getInt(config);
            return set < 0 ? RINGS : set * 16.0;
        }
    }

    /** 0.1.0 and 0.1.1: no such setting, always all of its rings. */
    private static final class NoLimit extends First {
        NoLimit(InstalledMod mod) throws ReflectiveOperationException {
            super(mod);
        }

        @Override
        double distance(Object config) {
            return RINGS;
        }
    }
}
