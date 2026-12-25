package fr.clixmods.livinghorizon.client.compat;

import cpw.mods.fml.common.Loader;
import fr.clixmods.livinghorizon.LivingHorizon;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Distant Horizons on 1.7.10 (from 3.4.0, API 7.3.0, the API the newer versions' adapter reads),
 * reached by reflection only: its depth texture, how it lays its depth out, and the projection it
 * drew this frame with. It draws its terrain into a framebuffer of its own before the game's
 * terrain and lays the colours over the game's picture, never its depth: the game's depth is
 * empty over its hills, which {@link DepthMerge} fills around the distant figures. Nothing of it
 * is ever written. Missing pieces turn it off for the session, said once in the log.
 */
public final class DistantHorizons {
    private static final String API = "com.seibel.distanthorizons.api.";
    private static boolean ready, linked;
    private static Field renderProxy, renderParams, projection, success, payload, farDepth, m22, m23, m32;
    private static Method depthTexture, depthRange, depthDirection;
    private static String status = "not installed";

    /** What it drew with this frame. */
    public static final class Frame {
        public final int texture;
        public final boolean zeroToOne;
        /** The value of a pixel it did not draw. */
        public final float nothing;
        public final float m22, m23, m32;

        Frame(int texture, boolean zeroToOne, float nothing, float m22, float m23, float m32) {
            this.texture = texture;
            this.zeroToOne = zeroToOne;
            this.nothing = nothing;
            this.m22 = m22;
            this.m23 = m23;
            this.m32 = m32;
        }
    }

    private DistantHorizons() {
    }

    /** Whether Distant Horizons is there, in a version whose API this mod knows. */
    public static synchronized boolean linked() {
        if (ready) return linked;
        ready = true;
        if (!Loader.isModLoaded("distanthorizons")) return false;
        try {
            Class<?> proxy = Class.forName(API + "interfaces.render.IDhApiRenderProxy");
            Class<?> result = Class.forName(API + "objects.DhApiResult");
            Class<?> matrix = Class.forName(API + "objects.math.DhApiMat4f");
            renderProxy = Class.forName(API + "DhApi$Delayed").getField("renderProxy");
            depthTexture = proxy.getMethod("getDhDepthTextureGlId");
            depthRange = proxy.getMethod("getDepthRange");
            depthDirection = proxy.getMethod("getDepthDirection");
            farDepth = Class.forName(API + "enums.config.EDhApiDepthDirection").getField("farDepth");
            success = result.getField("success");
            payload = result.getField("payload");
            projection = Class.forName(API + "methods.events.sharedParameterObjects.DhApiRenderParam")
                    .getField("dhProjectionMatrix");
            m22 = matrix.getField("m22");
            m23 = matrix.getField("m23");
            m32 = matrix.getField("m32");
            // Not API: the parameters it drew this frame with.
            renderParams = Class.forName("com.seibel.distanthorizons.core.api.internal.ClientApi")
                    .getDeclaredField("RENDER_PARAMS");
            renderParams.setAccessible(true);
            linked = true;
            status = "linked";
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            status = "off: " + e;
            LivingHorizon.LOG.warn("Living Horizon: Distant Horizons found, but not the version this mod knows", e);
        }
        return linked;
    }

    /** What it drew this frame, or null when it drew nothing the mod can use. */
    public static Frame frame() {
        if (!linked()) return null;
        try {
            Object proxy = renderProxy.get(null);
            if (proxy == null) return null;
            Object answer = depthTexture.invoke(proxy);
            if (!success.getBoolean(answer) || !(payload.get(answer) instanceof Integer)) return null;
            int texture = (Integer) payload.get(answer);
            if (texture <= 0) return null;
            boolean zeroToOne = "ZERO_TO_POS_ONE".equals(((Enum<?>) depthRange.invoke(proxy)).name());
            float nothing = farDepth.getFloat(depthDirection.invoke(proxy));
            Object params = renderParams.get(null);
            Object matrix = params == null ? null : projection.get(params);
            if (matrix == null) return null;
            return new Frame(texture, zeroToOne, nothing, m22.getFloat(matrix), m23.getFloat(matrix), m32.getFloat(matrix));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** For a test or the log. */
    public static String status() {
        linked();
        return status;
    }
}
