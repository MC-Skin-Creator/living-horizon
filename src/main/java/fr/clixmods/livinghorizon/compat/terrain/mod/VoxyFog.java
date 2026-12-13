package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.compat.terrain.FarFog;
import fr.clixmods.livinghorizon.compat.terrain.FarTerrainFog;
import fr.clixmods.livinghorizon.platform.Platform;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Voxy's fog on the entities. Voxy fogs its terrain the way the game fogs the world (the
 * environmental fog: none at its start, full at its end, 1024 blocks in a clear overworld),
 * but stops it growing past a distance of its own: the render distance, at least 320 blocks,
 * times the square root of 3 (1.5 render distances before 0.2.6). The game's fog on entities
 * keeps growing: a mob past that distance was paler than the hill it stood on, down to a flat
 * patch of fog colour near the fog's end.
 *
 * <p>The game's shaders mix an entity's colour with the fog colour by the fog times that
 * colour's alpha, the fog going linearly from its start to its end. Ending it at Voxy's
 * distance and scaling the alpha by the fog Voxy reaches there gives Voxy's curve exactly: the
 * same fog up to that distance, all the way from the camera, and Voxy's from there on. Only
 * the enchantment glint and lightning, which read the fog without its alpha, fade a little
 * sooner. Voxy moves the game's render distance fog to a billion blocks; it is not there
 * before 1.21.6. It caps the game's fog, so it is asked after the mods that replace it, and
 * answers whatever is installed: the fallback.
 */
final class VoxyFog implements FarTerrainFog {
    static final VoxyFog INSTANCE = new VoxyFog();

    private VoxyFog() {
    }

    @Override
    public boolean replaces() {
        return false;
    }

    @Override
    public DistantHorizonsFog.@Nullable Ramps ramps(float environmentalStart, float environmentalEnd,
                                      float renderDistanceStart, float renderDistanceEnd, Note note) {
        // A fog that ends close (water, lava, blindness) is left alone, as Voxy leaves it.
        if (!FarConfig.get().optVoxyFog) return note.game("Voxy Fog Fix off");
        if (renderDistanceStart < FarFog.NO_RENDER_DISTANCE_FOG || environmentalEnd < 10
                || environmentalEnd - environmentalStart <= 1) return note.game("its own fog is on");
        float[] far = FarFog.limited(environmentalStart, environmentalEnd, voxyLimit());
        if (far == null) return note.game("neither Voxy's nor Distant Horizons' fog");
        note.source("Voxy's, stopping at " + Math.round(far[0]) + " blocks");
        return new DistantHorizonsFog.Ramps(environmentalStart, far[0], renderDistanceStart, renderDistanceEnd, far[1]);
    }

    private static boolean linked, broken;
    private static @Nullable Field config, environmentalFog, hasFog;
    private static @Nullable Method renderingEnabled, fogMode;
    /** A Voxy before 0.2.6, which stops its fog at 1.5 render distances. */
    private static boolean early;

    /** Blocks past which Voxy's fog stops growing, or NaN where Voxy draws no fog. */
    private static float voxyLimit() {
        if (!linked) link();
        if (broken || config == null) return Float.NaN;
        try {
            Object settings = config.get(null);
            if (settings == null) return Float.NaN;
            if (renderingEnabled != null && !(boolean) renderingEnabled.invoke(settings)) return Float.NaN;
            boolean fog = fogMode != null && hasFog != null
                    ? hasFog.getBoolean(fogMode.invoke(settings))
                    : environmentalFog != null && environmentalFog.getBoolean(settings);
            if (!fog) return Float.NaN;
            float view = Minecraft.getInstance().options.getEffectiveRenderDistance() * 16f;
            return early ? view * 1.5f : Math.max(view, 320f) * (float) Math.sqrt(3);
        } catch (ReflectiveOperationException | RuntimeException e) {
            broken = true;
            LivingHorizonClient.LOGGER.warn("Voxy's fog settings could not be read: distant mobs keep the game's fog", e);
            return Float.NaN;
        }
    }

    private static void link() {
        linked = true;
        if (!Platform.isModLoaded("voxy")) return;
        try {
            Class<?> type = Class.forName("me.cortex.voxy.client.config.VoxyConfig");
            config = type.getField("CONFIG");
            try {
                renderingEnabled = type.getMethod("isRenderingEnabled");
            } catch (NoSuchMethodException e) {
                renderingEnabled = null;
            }
            try {
                // From 0.2.19: fog, fade, both or neither.
                fogMode = type.getMethod("getFogMode");
                hasFog = Class.forName("me.cortex.voxy.client.core.NormalRenderPipeline$FogMode").getField("hasFog");
            } catch (NoSuchMethodException | ClassNotFoundException | NoSuchFieldException e) {
                fogMode = null;
                hasFog = null;
                environmentalFog = type.getField("useEnvironmentalFog");
            }
            try {
                type.getField("renderVanillaFog");
                early = true;
            } catch (NoSuchFieldException e) {
                early = false;
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            broken = true;
            LivingHorizonClient.LOGGER.warn("Voxy found, but not its fog settings: distant mobs keep the game's fog", e);
        }
    }
}

