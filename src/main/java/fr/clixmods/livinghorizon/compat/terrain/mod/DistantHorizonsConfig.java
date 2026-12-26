package fr.clixmods.livinghorizon.compat.terrain.mod;

import org.jspecify.annotations.Nullable;

/** Distant Horizons' own settings, read through its API: the same in every version supported. */
final class DistantHorizonsConfig {
    private static final String CONFIG = DistantHorizonsLink.API + "interfaces.config.";

    private DistantHorizonsConfig() {
    }

    /** A page of its settings: an interface of its API, whose methods without arguments are its settings and pages. */
    record Page(String type, Object page) {
        /** The page inside this one, by its method and its interface's name. */
        Page page(String method, String type) throws ReflectiveOperationException {
            return new Page(CONFIG + "client." + type, call(this.type, page, method));
        }

        /** What one of its settings is set to. */
        Object value(String setting) throws ReflectiveOperationException {
            return call(CONFIG + "IDhApiConfigValue", call(type, page, setting), "getValue");
        }

        boolean on(String setting) throws ReflectiveOperationException {
            return (Boolean) value(setting);
        }

        double number(String setting) throws ReflectiveOperationException {
            return ((Number) value(setting)).doubleValue();
        }

        /** An enum's setting, by its name. */
        String name(String setting) throws ReflectiveOperationException {
            return String.valueOf(value(setting));
        }

        /** The page of its fog, of the graphics page. */
        Page fog() throws ReflectiveOperationException {
            return page("fog", "IDhApiFogConfig");
        }

        /** The page of its far fog, of the fog page. */
        Page farFog() throws ReflectiveOperationException {
            return page("farFog", "IDhApiFarFogConfig");
        }

        /** Its render distance in blocks, of the graphics page. */
        double renderDistance() throws ReflectiveOperationException {
            return number("chunkRenderDistance") * 16;
        }
    }

    /** Its graphics settings; null until it has started. */
    static @Nullable Page graphics() throws ReflectiveOperationException {
        Object configs = Class.forName(DistantHorizonsLink.API + "DhApi$Delayed").getField("configs").get(null);
        return configs == null ? null : new Page(CONFIG + "IDhApiConfig", configs).page("graphics", "IDhApiGraphicsConfig");
    }

    private static Object call(String type, Object on, String method) throws ReflectiveOperationException {
        return Class.forName(type).getMethod(method).invoke(on);
    }
}
