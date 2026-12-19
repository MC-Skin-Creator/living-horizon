package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.platform.Platform;
import fr.clixmods.livinghorizon.render.DepthFar;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/**
 * Everything the mod asks OmniGen (NeoForge 1.21.1), in one place. OmniGen has no API for its far
 * terrain: its classes ({@code fr.omnigen.omnigen}) are reached by reflection, never written to,
 * and a rename on its side turns this link off for the session.
 *
 * <p>OmniGen draws its voxel terrain into the game's own picture and depth, at NeoForge's
 * {@code AFTER_CUTOUT_BLOCKS} stage, before the entities, with the game's projection: it pushes
 * the game's far plane out to its own distance ({@code getDepthFar}, the larger of the two), and
 * draws with that projection as long as the game's plane reaches as far as its own. Our figures are
 * then hidden behind its hills like behind any block, with nothing to merge. Under a shader pack it
 * leaves the game's plane alone and draws with a farther one of its own: not matched yet.
 *
 * <p>It fogs its terrain with the game's linear fog, from {@code LodFog.range()}, and pushes the
 * game's own fog (the entities' too) out to 2048..4096 blocks: {@link #fog} gives the world's
 * entities the ramp its terrain gets.
 */
public final class OmniGenLink {
    static final String PACKAGE = "fr.omnigen.omnigen.client.";
    static final String MOD_ID = "omnigen";
    /** Where OmniGen's own handler of the game's fog event puts its start, its terrain being drawn. */
    static final float GAME_FOG_START = 2048f;
    private static final Links.Status STATUS = new Links.Status();
    private static boolean ready, linked;
    /** A call that threw: that part is off for the session, the rest goes on. */
    private static volatile boolean settingsBroken, fogBroken;

    /** {@code OmniGenConfig.get()}, then its {@code isLodEnabled()} and {@code getLodViewDistance()}. */
    private static MethodHandle config, enabled, viewDistance;
    /** {@code VoxelLodRenderer.lodDepthFar()}: the far plane it gives the game, 0 when it gives none. */
    private static @Nullable MethodHandle depthFar;
    /** {@code LodFog.range()} ({@code {start, end}}, not public) and {@code LodFog.ENABLED}, {@code SPHERICAL}. */
    private static @Nullable MethodHandle fogRange;
    private static @Nullable VarHandle fogOn, fogSpherical;

    private OmniGenLink() {
    }

    static boolean installed() {
        return Platform.isModLoaded(MOD_ID);
    }

    /** Whether OmniGen is there, in a version whose classes this mod knows. */
    static synchronized boolean linked() {
        if (ready) return linked;
        ready = true;
        if (!installed()) {
            STATUS.set("not installed");
            return false;
        }
        try {
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            Class<?> settings = Class.forName(PACKAGE + "OmniGenConfig");
            config = lookup.findStatic(settings, "get", MethodType.methodType(settings)).asType(MethodType.methodType(Object.class));
            enabled = lookup.findVirtual(settings, "isLodEnabled", MethodType.methodType(boolean.class))
                    .asType(MethodType.methodType(boolean.class, Object.class));
            viewDistance = lookup.findVirtual(settings, "getLodViewDistance", MethodType.methodType(int.class))
                    .asType(MethodType.methodType(int.class, Object.class));
            linked = true;
            STATUS.set("linked");
            try {
                Class<?> renderer = Class.forName(PACKAGE + "lod.VoxelLodRenderer");
                depthFar = lookup.findStatic(renderer, "lodDepthFar", MethodType.methodType(float.class));
            } catch (ReflectiveOperationException | LinkageError e) {
                STATUS.fallback("its far plane unknown, the game's taken");
            }
            try {
                Class<?> fog = Class.forName(PACKAGE + "lod.LodFog");
                MethodHandles.Lookup inside = MethodHandles.privateLookupIn(fog, MethodHandles.lookup());
                // Not public: read like Ecstatic's far plane.
                fogRange = inside.findStatic(fog, "range", MethodType.methodType(float[].class));
                fogOn = inside.findStaticVarHandle(fog, "ENABLED", boolean.class);
                fogSpherical = inside.findStaticVarHandle(fog, "SPHERICAL", boolean.class);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                fogRange = null;
                STATUS.fallback("its fog unknown, distant mobs get the game's");
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            STATUS.set("off: " + e);
            LivingHorizonClient.LOGGER.warn("OmniGen found, but not the version this mod knows", e);
        }
        return linked;
    }

    /**
     * Whether OmniGen draws its far terrain here: its terrain is on (off when the player chose
     * Distant Horizons or Voxy for the far terrain instead), in a level without a ceiling. On the
     * game's thread or a reader's.
     */
    static boolean draws(Minecraft minecraft) {
        if (!linked() || settingsBroken) return false;
        if (minecraft.level == null || minecraft.level.dimensionType().hasCeiling()) return false;
        try {
            return (boolean) enabled.invokeExact((Object) config.invokeExact());
        } catch (Throwable e) {
            settingsFailed(e);
            return false;
        }
    }

    /** Blocks across to which OmniGen draws its terrain; 0 when it draws none here. */
    static double drawnDistance(Minecraft minecraft) {
        if (!draws(minecraft)) return 0;
        try {
            return (int) viewDistance.invokeExact((Object) config.invokeExact()) * 16.0;
        } catch (Throwable e) {
            settingsFailed(e);
            return 0;
        }
    }

    private static void settingsFailed(Throwable e) {
        if (settingsBroken) return;
        settingsBroken = true;
        STATUS.set("off: its settings could not be read: " + e);
        LivingHorizonClient.LOGGER.warn("OmniGen's settings could not be read: its far terrain is left alone", e);
    }

    /**
     * The far plane OmniGen gives the game's projection this frame, in blocks, for ours to reach
     * as far: then it draws its terrain with the very projection the entities are drawn with. 0
     * when it gives none (its terrain off, or a shader pack on). On the game's thread.
     */
    public static float farPlane() {
        MethodHandle handle = depthFar;
        if (handle == null || !draws(Minecraft.getInstance())) return 0f;
        try {
            float far = (float) handle.invokeExact();
            return far > 0f ? far : 0f;
        } catch (Throwable e) {
            depthFar = null;
            STATUS.fallback("its far plane unknown, the game's taken");
            LivingHorizonClient.LOGGER.warn("OmniGen's far plane could not be read", e);
            return 0f;
        }
    }

    /**
     * OmniGen's fog for the world's entities this frame, from where the game's starts; null where
     * it is not OmniGen's to give. While it draws, its handler of the game's fog event moves the
     * terrain fog (the entities' too) out to {@link #GAME_FOG_START}, and its terrain is fogged with
     * the game's linear fog from its own ramp: the entities' shaders fog the same way, given the
     * same start, end and shape. Under water, lava or blindness it keeps the game's, as here.
     */
    static DhFog.@Nullable Smooth fog(float gameStart) {
        Minecraft minecraft = Minecraft.getInstance();
        if (fogBroken || !draws(minecraft)) return null;
        if (!(gameStart >= GAME_FOG_START - 1f)) return null;
        float[] ramp = fogRamp();
        if (ramp == null) return null;
        VarHandle shape = fogSpherical;
        boolean spherical = shape == null || (boolean) shape.get();
        return new DhFog.Smooth(ramp[0], ramp[1], spherical, 1f);
    }

    /** Where OmniGen's fog on its terrain starts and ends, {@code {start, end}}; null when it has none or cannot say. */
    static float @Nullable [] fogRamp() {
        MethodHandle range = fogRange;
        VarHandle on = fogOn;
        if (range == null || fogBroken) return null;
        try {
            if (on != null && !(boolean) on.get()) return null;
            float[] ramp = (float[]) range.invokeExact();
            return ramp != null && ramp.length >= 2 && ramp[1] > ramp[0] ? ramp : null;
        } catch (Throwable e) {
            fogBroken = true;
            STATUS.fallback("its fog unknown, distant mobs get the game's");
            LivingHorizonClient.LOGGER.warn("OmniGen's fog could not be read: distant mobs get the game's", e);
            return null;
        }
    }

    /** Something {@link OmniGenSource} does without on this version. */
    static void fallback(String what) {
        STATUS.fallback(what);
    }

    /**
     * For {@code /livinghorizon lod}: OmniGen's far plane against the game's, as the game's
     * projection takes it. OmniGen's hook into {@code getDepthFar} may answer before ours, so the
     * game's plane is asked of the game itself.
     */
    static String status() {
        linked();
        if (!linked) return STATUS.describe();
        Minecraft minecraft = Minecraft.getInstance();
        if (!draws(minecraft)) return STATUS.describe() + "; draws nothing here (its far terrain off, or a level with a ceiling)";
        float omnigen = farPlane(), game = DepthFar.of(minecraft);
        if (omnigen <= 0f) return STATUS.describe() + "; its far plane not given to the game (a shader pack on?): its terrain may not hide distant mobs";
        return STATUS.describe() + String.format(java.util.Locale.ROOT, "; far plane %.0f blocks, the game's %.0f: %s", omnigen, game,
                game >= omnigen - 0.5f ? "matched" : "nearer, its terrain may be drawn over distant mobs");
    }
}
