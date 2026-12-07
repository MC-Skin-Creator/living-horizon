package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.platform.Platform;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Method;

/**
 * Farfield (Fabric, NeoForge and Forge, 1.20.1 to 26.3), reached through its client API by
 * reflection: {@code io.lakio.farfield.api.client.FarfieldClientApi}, API version 1, Farfield
 * 1.2 and later. Nothing of it is linked against, and nothing of it is ever written.
 *
 * <p>Farfield draws its terrain into the game's main target after the sky and before the game's
 * terrain, with near and far planes of its own, then clears that depth for the game's terrain:
 * none of it is left in the game's depth when the entities are drawn. Asked once
 * ({@code requestLodDepth}), it copies that depth each frame right before the clear and hands it
 * out with the inverse of the view-projection it was drawn with ({@code lodFrame()}), valid
 * until the next frame starts. The depth is OpenGL's usual one (-1..1, empty at 1) as its API
 * says today, read from the frame's flags all the same. Under a shader pack, or before any of
 * its terrain is drawn, the frame is inactive.
 *
 * <p>Its other request, {@code requestGameDepth}, would have Farfield write its terrain into the
 * game's depth for every mod after the level: never asked (CLAUDE.md, "Never change another
 * mod's rendering").
 */
final class FarfieldLink {
    static final String MOD_ID = "farfield";
    private static final Links.Status STATUS = new Links.Status();
    private static boolean ready, linked;
    private static Method lodFrame, active, depthTexture, reverseZ, zeroToOne, inverse, viewDistance;
    private static final float[] INVERSE = new float[16];

    private FarfieldLink() {
    }

    /** Whether Farfield is there with the API this mod knows; asks it for its depth the first time. */
    static synchronized boolean linked() {
        if (ready) return linked;
        ready = true;
        if (!Platform.isModLoaded(MOD_ID)) {
            STATUS.set("not installed");
            return false;
        }
        try {
            Class<?> api = Class.forName("io.lakio.farfield.api.client.FarfieldClientApi");
            Class<?> frame = Class.forName("io.lakio.farfield.api.client.LodFrame");
            lodFrame = api.getMethod("lodFrame");
            active = frame.getMethod("active");
            depthTexture = frame.getMethod("depthTexture");
            reverseZ = frame.getMethod("reverseZ");
            zeroToOne = frame.getMethod("zeroToOne");
            inverse = frame.getMethod("inverseViewProjection", float[].class);
            viewDistance = frame.getMethod("viewDistance");
            // From now on Farfield copies its depth once a frame, for us to read.
            api.getMethod("requestLodDepth", String.class).invoke(null, LivingHorizonClient.MOD_ID);
            linked = true;
            STATUS.set("linked");
        } catch (ReflectiveOperationException | LinkageError e) {
            STATUS.set("off: " + e);
            LivingHorizonClient.LOGGER.warn("Farfield found, but not the version this mod knows", e);
        }
        return linked;
    }

    /** Farfield stopped answering as expected: off for the session. */
    static synchronized void fail(String what, Throwable e) {
        if (!linked) return;
        linked = false;
        STATUS.set("off: " + what + ": " + e);
        LivingHorizonClient.LOGGER.warn("Farfield stopped answering as expected ({}): its terrain no longer hides distant mobs", what, e);
    }

    /**
     * This frame's depth, or null where Farfield drew none: on the render thread, after Farfield
     * drew its terrain (anywhere around the entities).
     */
    static @Nullable Frame frame() {
        if (!linked()) return null;
        try {
            Object frame = lodFrame.invoke(null);
            if (frame == null || !(boolean) active.invoke(frame)) return null;
            int texture = (int) depthTexture.invoke(frame);
            if (texture == 0) return null;
            inverse.invoke(frame, (Object) INVERSE);
            return new Frame(texture, (boolean) reverseZ.invoke(frame), (boolean) zeroToOne.invoke(frame),
                    new Matrix4f().set(INVERSE), (float) viewDistance.invoke(frame));
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail("lodFrame", e);
            return null;
        }
    }

    /** Why Farfield gives no depth this frame, read on the render thread. */
    static String whyNoFrame() {
        if (!linked()) return "Farfield is not the version this mod knows";
        if (IrisLink.shaderPackOn()) return "Farfield shares no depth under a shader pack";
        return "Farfield has drawn no terrain yet";
    }

    static String status() {
        return STATUS.describe();
    }

    /**
     * Farfield's depth this frame: its texture (the size of the game's main target), its layout,
     * the inverse of the view-projection it was drawn with (to a position from the camera), and
     * the farthest of its terrain drawn, in blocks.
     */
    record Frame(int texture, boolean reverseZ, boolean zeroToOne, Matrix4f inverse, float viewDistance) {
        /** Its stored depth of nothing. */
        float nothing() {
            return reverseZ ? 0f : 1f;
        }
    }
}
