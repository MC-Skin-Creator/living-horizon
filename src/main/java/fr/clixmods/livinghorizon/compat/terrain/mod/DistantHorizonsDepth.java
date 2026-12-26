package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.compat.shader.ShaderPacks;
import fr.clixmods.livinghorizon.compat.terrain.FarTerrainFade;
import fr.clixmods.livinghorizon.compat.terrain.depth.FarDepth;
import fr.clixmods.livinghorizon.platform.Platform;
import fr.clixmods.livinghorizon.render.DepthMath;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;

/**
 * What {@link FarDepth} needs to know about Distant Horizons to use its depth: the GL
 * texture it draws its terrain's depth into, and the projection that depth is made with.
 * The texture and the depth range come from its public API; the projection from the
 * parameters of its last render, which only its internals keep. Each of the three has changed from
 * version to version, and is read as the installed one has it ({@link DistantHorizonsTexture},
 * {@link DistantHorizonsLayout}, {@link DistantHorizonsProjection}). All reached by reflection:
 * a version none of them reads turns this off for the session, and the mobs show through the
 * terrain as they did before.
 */
final class DistantHorizonsDepth {
    private static boolean ready, broken, started, linked;
    private static String reason = "not started";

    private static MethodHandle renderProxy;
    /** What changed from version to version, as the one installed has it. */
    private static DistantHorizonsTexture texture;
    private static DistantHorizonsLayout layout;
    private static DistantHorizonsProjection projection;

    private DistantHorizonsDepth() {
    }

    static boolean started() {
        return started;
    }

    /** Why {@link #read()} had nothing, for {@code /livinghorizon lod}. */
    static String reason() {
        return reason;
    }

    static synchronized boolean available() {
        if (broken) return false;
        if (!ready) {
            ready = true;
            if (!Platform.isModLoaded("distanthorizons")) {
                broken = true;
                return false;
            }
            try {
                if (!DistantHorizonsLink.linked()) throw new IllegalStateException("its API is not the one this mod knows");
                link();
                linked = true;
            } catch (Throwable e) {
                broken = true;
                reason = "Distant Horizons found, but too old or unknown (its depth needs 2.3 or newer): " + e;
                LivingHorizonClient.LOGGER.warn("Distant Horizons found, but its depth cannot be used: distant mobs show through its terrain", e);
                return false;
            }
        }
        started = true;
        return true;
    }

    /**
     * Distant Horizons' depth this frame as an OpenGL texture, and the projection it is made
     * with; null with the reason in {@link #reason()} when there is none this frame.
     */
    static @Nullable DistantHorizonsFrame read() {
        try {
            Object proxy = (Object) renderProxy.invokeExact();
            if (proxy == null) return none("Distant Horizons has not started");
            Object pack = ShaderPacks.farTerrainDepthView();
            if (pack != null) {
                // From Iris 1.12 its terrain goes into a depth of Iris's own with OpenGL too.
                int name = DistantHorizonsTexture.glId(pack.getClass().getMethod("texture").invoke(pack));
                return name <= 0 ? none("the shader pack's Distant Horizons depth is no OpenGL texture") : frame(proxy, name, null);
            }
            int own = texture.openGl(proxy);
            int name = own > 0 ? own : DistantHorizonsTexture.glId(texture.blaze(proxy));
            if (name <= 0) return none("Distant Horizons has no depth texture");
            return frame(proxy, name, null);
        } catch (Throwable e) {
            return failed(e);
        }
    }

    /**
     * As {@link #read()}, but with the game's own texture view of Distant Horizons' depth
     * instead of an OpenGL name: when it draws through Blaze3D, which works with Vulkan as with
     * OpenGL. Null with the reason when there is none.
     */
    static @Nullable DistantHorizonsFrame readView() {
        try {
            Object proxy = (Object) renderProxy.invokeExact();
            if (proxy == null) return none("Distant Horizons has not started");
            if (drawnByPack()) {
                // Iris draws its terrain itself, into a depth of its own.
                Object view = ShaderPacks.farTerrainDepthView();
                return view == null ? none("the shader pack gives no Distant Horizons depth") : frame(proxy, 0, view);
            }
            if (!texture.givesViews()) return none("Distant Horizons is too old to draw with Vulkan");
            Object view = texture.view(proxy);
            if (view == null) return none("Distant Horizons has no depth texture");
            return frame(proxy, 0, view);
        } catch (Throwable e) {
            return failed(e);
        }
    }

    private static @Nullable DistantHorizonsFrame failed(Throwable e) {
        broken = true;
        reason = "Distant Horizons did not answer as expected: " + e;
        LivingHorizonClient.LOGGER.warn("Using Distant Horizons' depth turned off: it did not answer as expected", e);
        return null;
    }

    /** The projection Distant Horizons' depth is made with, around its texture or view. */
    private static @Nullable DistantHorizonsFrame frame(Object proxy, int name, @Nullable Object view) throws Throwable {
        // Its layout: the depth where it drew nothing says whether it is reversed.
        float nothing = layout.nothing(proxy);
        boolean reversed = nothing < 0.5f, signed = layout.signed(proxy);
        DistantHorizonsProjection.Terms terms = projection.read(proxy, reversed, signed);
        if (terms == null) return none(projection.notYet());
        float a = terms.a(), b = terms.b();
        Matrix4f inverse = terms.inverse();
        float[] iris = ShaderPacks.farTerrainPlanes();
        if (iris != null) {
            inverse = null;
            // A shader pack draws Distant Horizons' terrain with Iris's own projection, whose
            // near plane is not the one Distant Horizons clamps for itself: OpenGL's -1..1.
            //? if >=26.2 {
            /*// From 26.2 Iris draws Distant Horizons' terrain with Iris's planes but in Distant
            // Horizons' own depth layout - reversed and 0..1 as the game's, empty at 0 - which it
            // reports: Iris's planes, in the layout Distant Horizons gives (read above).
            float[] read = DepthMath.terms(iris[0], iris[1], reversed, !signed);
            *///?} else {
            signed = true;
            float[] read = DepthMath.terms(iris[0], iris[1], false, false);
            //?}
            a = read[0];
            b = read[1];
        }
        if (Math.abs(b) < 1.0e-6f) return none("Distant Horizons has no projection yet");
        return new DistantHorizonsFrame(name, view, a, b, signed, nothing, inverse);
    }

    /**
     * Whether Distant Horizons draws its terrain with OpenGL itself rather than through the
     * game's GPU device: its rendering engine setting, which it turns to OpenGL whenever Iris
     * is installed. Its depth is then an OpenGL texture, and no texture of the game's.
     */
    static boolean drawsWithOpenGl() {
        if (broken || !linked) return false;
        try {
            Object proxy = (Object) renderProxy.invokeExact();
            return proxy != null && texture.openGl(proxy) > 0;
        } catch (Throwable e) {
            return false;
        }
    }

    /** The depth its fade takes for sky in the game's ({@link DistantHorizonsLayout#sky}). */
    static float sky() {
        if (broken || !linked) return FarTerrainFade.gameSky();
        try {
            Object proxy = (Object) renderProxy.invokeExact();
            return proxy == null ? FarTerrainFade.gameSky() : layout.sky(proxy);
        } catch (Throwable e) {
            return FarTerrainFade.gameSky();
        }
    }

    /** Whether a shader pack draws its terrain: Distant Horizons then does not fade the game's picture. */
    static boolean drawnByPack() {
        return linked && ShaderPacks.drawsFarTerrain();
    }

    private static @Nullable DistantHorizonsFrame none(String why) {
        reason = why;
        return null;
    }

    private static void link() throws ReflectiveOperationException {
        renderProxy = DistantHorizonsLink.delayed("renderProxy", DistantHorizonsTexture.renderProxy(DistantHorizonsLink.mod()));
        texture = DistantHorizonsLink.choose(DistantHorizonsTexture.VERSIONS);
        layout = DistantHorizonsLink.choose(DistantHorizonsLayout.VERSIONS);
        projection = DistantHorizonsLink.choose(DistantHorizonsProjection.VERSIONS);
    }
}
