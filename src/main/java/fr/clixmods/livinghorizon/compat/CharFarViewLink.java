package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Char's Far View (Forge 1.20.1, alone or inside Char's Toolbox), through the API its author made
 * for this mod: {@code com.example.charlod.api.FarViewApi}, from Far View 1.3 (Toolbox 1.4),
 * reached by reflection so that the mod loads without it. A different mod from {@link FarViewLink}'s.
 *
 * <p>Far View keeps a height grid (tiles of 64 by 64 columns, 2 to 128 blocks a column), filled
 * from chunks, save files, a server or the world's seed: a top height, colour and flags per column,
 * no block and no biome. Without a shader pack it draws it right after the sky, into the game's
 * picture and depth with the game's view but planes of its own (near 4, far its distance times 1.5
 * plus 2048), then clears the depth: none of it is in the game's depth when the entities are
 * drawn, and our figures showed through its hills. It keeps a copy of that depth for us
 * ({@link #depthTexture()}, {@link #depthProjection}), which {@link FarDepth} writes into the
 * game's around the entities and takes back after, as it does Distant Horizons'.
 *
 * <p>Under an Oculus pack with far-land programs, the pack draws it, and the texture is the one
 * the pack reads its far depth from (near 8). Under a pack without them, Far View paints its land
 * over the finished picture and has no depth for us: our figures are not hidden by it there.
 */
public final class CharFarViewLink {
    private static final String API = "com.example.charlod.api.FarViewApi";
    /** The version of its API this link was written for. */
    static final int KNOWN_VERSION = 1;
    /** Its flags, as {@code FarViewApi} gives them. */
    static final int WATER = 1, TREES = 2;
    private static final Links.Status STATUS = new Links.Status();
    private static boolean ready, linked;
    /** A call that threw: off for the session from then on. */
    private static volatile boolean broken;

    private static MethodHandle drawing, drawnDistance, clearDistance, haze, height, flags, firstHit;
    private static MethodHandle depthTexture, depthProjection;
    private static final float[] MATRIX = new float[16];

    private CharFarViewLink() {
    }

    /** Whether Char's Far View is there, whatever its version: looked for once. */
    private static final class Installed {
        static final boolean FOUND = Links.optionalClass("com.example.charlod.CharLod") != null;
    }

    static boolean installed() {
        return Installed.FOUND;
    }

    /** Whether Char's Far View is there, with the API this mod knows. */
    static synchronized boolean linked() {
        if (ready) return linked;
        ready = true;
        if (!installed()) {
            STATUS.set("not installed");
            return false;
        }
        Class<?> api = Links.optionalClass(API);
        if (api == null) {
            STATUS.set("off: a version before its API (Far View 1.3, Char's Toolbox 1.4)");
            LivingHorizonClient.LOGGER.warn("Char's Far View found, but a version before its API (Far View 1.3, Char's Toolbox 1.4): its terrain does not hide distant figures");
            return false;
        }
        try {
            int version = api.getField("VERSION").getInt(null);
            if (version != KNOWN_VERSION) STATUS.fallback("its API is version " + version + ", this mod knows " + KNOWN_VERSION);
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            drawing = lookup.findStatic(api, "drawing", MethodType.methodType(boolean.class));
            drawnDistance = lookup.findStatic(api, "drawnDistance", MethodType.methodType(double.class));
            clearDistance = lookup.findStatic(api, "clearDistance", MethodType.methodType(double.class));
            haze = lookup.findStatic(api, "haze", MethodType.methodType(boolean.class, float[].class));
            height = lookup.findStatic(api, "height", MethodType.methodType(int.class, int.class, int.class));
            flags = lookup.findStatic(api, "flags", MethodType.methodType(int.class, int.class, int.class));
            firstHit = lookup.findStatic(api, "firstHit", MethodType.methodType(double.class,
                    double.class, double.class, double.class, double.class, double.class, double.class));
            depthTexture = lookup.findStatic(api, "depthTexture", MethodType.methodType(int.class));
            depthProjection = lookup.findStatic(api, "depthProjection", MethodType.methodType(boolean.class, float[].class));
            linked = true;
            STATUS.set("linked");
        } catch (ReflectiveOperationException | LinkageError e) {
            STATUS.set("off: " + e);
            LivingHorizonClient.LOGGER.warn("Char's Far View found, but not the version this mod knows: its terrain cannot be read", e);
        }
        return linked;
    }

    /** A call that threw: the link is off for the session, said once. */
    private static void failed(Throwable e) {
        if (broken) return;
        broken = true;
        STATUS.set("off: it did not answer as expected: " + e);
        LivingHorizonClient.LOGGER.warn("Char's Far View did not answer as expected: its terrain is read as not drawn", e);
    }

    private static boolean usable() {
        return linked() && !broken;
    }

    /** Whether it draws its terrain now: switched on, in this dimension, its renderer working. */
    static boolean drawing() {
        if (!usable()) return false;
        try {
            return (boolean) drawing.invokeExact();
        } catch (Throwable e) {
            failed(e);
            return false;
        }
    }

    /** Blocks across to which it draws its terrain; 0 when it draws nothing. */
    static double drawnDistance() {
        if (!usable()) return 0;
        try {
            return (double) drawnDistance.invokeExact();
        } catch (Throwable e) {
            failed(e);
            return 0;
        }
    }

    /** Where the game's own chunks end, in blocks; 0 when it cannot say. */
    static double clearDistance() {
        if (!usable()) return 0;
        try {
            return (double) clearDistance.invokeExact();
        } catch (Throwable e) {
            failed(e);
            return 0;
        }
    }

    /**
     * Its haze, the start and end in blocks, into {@code out}; false under a shader pack or when
     * it draws nothing. It sets that haze as the game's terrain fog, which the entities share.
     */
    static boolean haze(float[] out) {
        if (!usable()) return false;
        try {
            return (boolean) haze.invokeExact(out);
        } catch (Throwable e) {
            failed(e);
            return false;
        }
    }

    /** The top face of its land at a column; {@link Integer#MIN_VALUE} when unknown. Any thread. */
    static int height(int x, int z) throws Throwable {
        return (int) height.invokeExact(x, z);
    }

    /** Its flags at a column ({@link #WATER}, {@link #TREES}). Any thread. */
    static int flags(int x, int z) throws Throwable {
        return (int) flags.invokeExact(x, z);
    }

    /** The fraction along the line where it first goes under its land, or -1. Any thread. */
    static double firstHit(double x0, double y0, double z0, double x1, double y1, double z1) throws Throwable {
        return (double) firstHit.invokeExact(x0, y0, z0, x1, y1, z1);
    }

    /**
     * This frame's depth of its land, window depth 0..1, 1 where it drew nothing, the screen's
     * size; 0 when there is none this frame. Asking keeps it made: it stops copying its depth
     * two seconds after the last question. On the game's thread.
     */
    static int depthTexture() {
        if (!usable()) return 0;
        try {
            return (int) depthTexture.invokeExact();
        } catch (Throwable e) {
            failed(e);
            return 0;
        }
    }

    /** The projection {@link #depthTexture()} was drawn with, view bobbing in it, into {@code out}; null if none. */
    static @Nullable Matrix4f depthProjection(Matrix4f out) {
        if (!usable()) return null;
        try {
            if (!(boolean) depthProjection.invokeExact(MATRIX)) return null;
        } catch (Throwable e) {
            failed(e);
            return null;
        }
        // Its matrix, as JOML writes one: column by column.
        return out.set(MATRIX);
    }

    /**
     * Whether it draws now, but with no depth to hide our figures behind: under a shader pack
     * without far-land programs, it paints its land over the finished picture. Whether a figure is
     * hidden is then found along lines of sight through its terrain. On the game's thread.
     */
    public static boolean withoutDepth() {
        return usable() && IrisLink.shaderPackOn() && drawing() && depthTexture() == 0;
    }

    /** For {@code /livinghorizon lod}. */
    static String status() {
        if (!linked()) return STATUS.describe();
        StringBuilder text = new StringBuilder(STATUS.describe());
        if (!broken) {
            text.append(drawing() ? "; drawing to " + Math.round(drawnDistance()) + " blocks" : "; not drawing now");
            if (withoutDepth()) text.append("; no depth under this shader pack: hidden mobs found by lines of sight");
            float[] fog = new float[2];
            if (haze(fog)) text.append("; its haze ").append(Math.round(fog[0])).append("..").append(Math.round(fog[1]))
                    .append(" blocks, the entities' too");
        }
        return text.toString();
    }
}
