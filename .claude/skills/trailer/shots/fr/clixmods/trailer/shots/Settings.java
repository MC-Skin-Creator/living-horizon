package fr.clixmods.trailer.shots;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.trailer.Director;
import net.fabricmc.loader.api.FabricLoader;

import java.lang.reflect.Field;

/** The mods' settings for a take: in memory only, never written to their files. */
final class Settings {
    /**
     * How the mod is filmed: everything it can draw, as whole models that move at any size. The
     * pictures it draws far mobs with are for the frame rate, which a film has no use for.
     */
    private static final String FILMED = """
            {"enabled": true, "distantMobs": true, "distantEntities": true, "offlinePlayers": true, "skyBirds": true,
             "maxDistantMobs": 3500, "maxDistantEntities": 1000, "mobMaxDistance": 0, "entityMaxDistance": 0, "playerMaxDistance": 0,
             "seedMobs": false, "easterEggs": false, "onlyOverTerrain": true, "depthOcclusion": true, "vanishPuff": false,
             "impostors": "OFF", "impostorEntities": "OFF", "impostorPlayers": "OFF", "impostorBirds": "OFF",
             "minApparentPixels": 0, "animationMinPixels": 0, "animationMaxDistance": 0, "hideOccludedMobs": false,
             "optTinyCulling": false, "optLazyDepth": false, "optDepthRegion": false, "optStillTiny": false, "optFreezeHidden": false,
             "birdDensity": 100, "birdMaxDistance": 3000, "offlineNames": false, "offlineTag": false}
            """;

    private Settings() {
    }

    static void apply(JsonObject wanted, boolean voxy, boolean fog) throws Exception {
        JsonObject all = com.google.gson.JsonParser.parseString(FILMED).getAsJsonObject();
        if (wanted != null) wanted.entrySet().forEach(e -> all.add(e.getKey(), e.getValue()));
        Director.client(minecraft -> {
            FarConfig.get().stillMobTypes = new FarConfig().stillMobTypes;
            all.entrySet().forEach(e -> set(FarConfig.get(), e.getKey(), e.getValue()));
            if (FabricLoader.getInstance().isModLoaded("voxy")) {
                VoxyTerrain.fog(fog);
                VoxyTerrain.draw(voxy);
            }
            return null;
        });
    }

    private static void set(Object config, String name, JsonElement value) {
        try {
            Field field = config.getClass().getField(name);
            Class<?> type = field.getType();
            if (value.isJsonArray()) {
                field.set(config, new java.util.ArrayList<>(value.getAsJsonArray().asList().stream().map(JsonElement::getAsString).toList()));
                return;
            }
            JsonPrimitive v = value.getAsJsonPrimitive();
            field.set(config, type == boolean.class ? (Object) v.getAsBoolean() : type == int.class ? (Object) v.getAsInt()
                    : type == double.class ? (Object) v.getAsDouble() : type == float.class ? (Object) v.getAsFloat()
                    : type.isEnum() ? constant(type, v.getAsString()) : v.getAsString());
        } catch (ReflectiveOperationException e) {
            throw new IllegalArgumentException("no such setting: " + name, e);
        }
    }

    private static Object constant(Class<?> type, String name) {
        for (Object constant : type.getEnumConstants()) if (((Enum<?>) constant).name().equals(name)) return constant;
        throw new IllegalArgumentException(name + " is none of " + type.getSimpleName());
    }
}
