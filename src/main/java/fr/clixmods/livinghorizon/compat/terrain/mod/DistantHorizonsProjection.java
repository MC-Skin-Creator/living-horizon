package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.compat.InstalledMod;
import fr.clixmods.livinghorizon.compat.Links;
import fr.clixmods.livinghorizon.compat.VersionTable;
import fr.clixmods.livinghorizon.render.DepthMath;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.Arrays;

/** The projection Distant Horizons draws its terrain with, which turns its depth back into a distance. Not API in any version. */
interface DistantHorizonsProjection {
    VersionTable<DistantHorizonsProjection> VERSIONS = VersionTable.<DistantHorizonsProjection>of("projection")
            .from("3.1", LastRender::new)
            .older(FromPlanes::new);

    /**
     * The projection of a frame.
     *
     * @param a       the first of its two terms that matter to depth
     * @param b       the second
     * @param inverse the inverse of the whole of it, see {@link DistantHorizonsFrame#inverse}; null where only the terms are known
     */
    record Terms(float a, float b, @Nullable Matrix4f inverse) {
    }

    /** This frame's; null when there is none yet ({@link #notYet}). */
    @Nullable Terms read(Object proxy, boolean reversed, boolean signed) throws Throwable;

    /** Why {@link #read} has none. */
    String notYet();

    /** From 3.1 it keeps the parameters of its last render, its projection among them. */
    final class LastRender implements DistantHorizonsProjection {
        private final MethodHandle parameters, projection, m22, m23, m32;
        /** All sixteen numbers of a matrix, row by row; null where it is missing. */
        private @Nullable MethodHandle values;
        /** The last projection inverted, and its inverse: the same while the camera's projection does not change. */
        private final float[] inverted = new float[16];
        private final Matrix4f inverse = new Matrix4f();
        private boolean known, knownRowByRow;

        LastRender(InstalledMod mod) throws ReflectiveOperationException {
            Class<?> matrix = mod.find(DistantHorizonsLink.API + "objects.math.DhApiMat4f");
            parameters = Links.getStatic(mod.find(DistantHorizonsLink.CORE + "api.internal.ClientApi").getDeclaredField("RENDER_PARAMS"));
            projection = Links.get(mod.find(DistantHorizonsLink.API + "methods.events.sharedParameterObjects.DhApiRenderParam")
                    .getField("dhProjectionMatrix"), Object.class);
            m22 = Links.get(matrix.getField("m22"), float.class);
            m23 = Links.get(matrix.getField("m23"), float.class);
            m32 = Links.get(matrix.getField("m32"), float.class);
            Method all = Links.optionalMethod(matrix, "getValuesAsArray");
            values = all == null ? null : Links.call(all);
            if (all == null) DistantHorizonsLink.fallback("its two depth terms only: its depth may move with view bobbing");
        }

        @Override
        public @Nullable Terms read(Object proxy, boolean reversed, boolean signed) throws Throwable {
            Object last = (Object) parameters.invokeExact();
            Object matrix = last == null ? null : (Object) projection.invokeExact(last);
            if (matrix == null) return null;
            float c = (float) m23.invokeExact(matrix);
            // The matrix is stored one way or the other: see DepthMath.rowByRow.
            float[] read = DepthMath.fromMatrix((float) m22.invokeExact(matrix), c, (float) m32.invokeExact(matrix));
            return new Terms(read[0], read[1], invert(matrix, DepthMath.rowByRow(c)));
        }

        @Override
        public String notYet() {
            return "Distant Horizons has not drawn yet";
        }

        /**
         * The inverse of Distant Horizons' whole projection this frame, from its depth back to the
         * view: a point at {@code (x, y, depth)} in its clip space, through it, gives {@code p} with
         * {@code -1 / p.w} the view-space {@code z} the game's own (bobbed) projection divides by.
         * It is the game's - view bobbing, nausea and all - with only its depth terms replaced by
         * Distant Horizons' own planes: the bobbing then moves its depth in a way the two terms
         * alone do not say, and a step made its terrain come and go in front of the mobs. Null when
         * it could not be read whole.
         */
        private @Nullable Matrix4f invert(Object matrix, boolean rowByRow) {
            if (values == null) return null;
            try {
                if (!((Object) values.invokeExact(matrix) instanceof float[] read) || read.length != 16) return null;
                // Standing still, the projection is the same frame after frame: its inverse is kept.
                if (known && knownRowByRow == rowByRow && Arrays.equals(read, inverted)) return new Matrix4f(inverse);
                known = DepthMath.invert(read, rowByRow, inverse);
                if (!known) return null;
                System.arraycopy(read, 0, inverted, 0, 16);
                knownRowByRow = rowByRow;
                return new Matrix4f(inverse);
            } catch (Throwable e) {
                values = null;
                DistantHorizonsLink.fallback("its projection could not be read whole: its depth may move with view bobbing");
                LivingHorizonClient.LOGGER.warn("Distant Horizons' projection could not be read whole: its depth may move with view bobbing", e);
                return null;
            }
        }
    }

    /**
     * Before 3.1 it keeps no copy of it: rebuilt from the planes it sets on it, its near one (by its
     * API), held to 7.5 blocks unless the height-based override is on, and its far one.
     */
    final class FromPlanes implements DistantHorizonsProjection {
        private final MethodHandle near, far;
        private final @Nullable MethodHandle nearOverride;

        FromPlanes(InstalledMod mod) throws ReflectiveOperationException {
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            Class<?> util = mod.find(DistantHorizonsLink.CORE + "util.RenderUtil");
            near = lookup.unreflect(DistantHorizonsTexture.renderProxy(mod).getMethod("getNearClipPlaneDistanceInBlocks", float.class))
                    .asType(MethodType.methodType(Object.class, Object.class, float.class));
            far = lookup.unreflect(util.getMethod("getFarClipPlaneDistanceInBlocks")).asType(MethodType.methodType(Object.class));
            // Renamed in 3.0.
            Method override = Links.firstMethod(util, "getHeightBasedNearClipOverride", "getHeightBasedNearClipOverrideBlockDistance");
            nearOverride = override == null ? null : lookup.unreflect(override).asType(MethodType.methodType(Object.class));
        }

        @Override
        public @Nullable Terms read(Object proxy, boolean reversed, boolean signed) throws Throwable {
            float partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
            float nearest = ((Number) (Object) near.invokeExact(proxy, partialTick)).floatValue();
            if (nearOverride == null || ((Number) (Object) nearOverride.invokeExact()).floatValue() == -1.0f) nearest = Math.min(nearest, 7.5f);
            float farthest = ((Number) (Object) far.invokeExact()).floatValue();
            if (nearest <= 0.0f || farthest <= nearest) return null;
            float[] read = DepthMath.terms(nearest, farthest, reversed, !signed);
            return new Terms(read[0], read[1], null);
        }

        @Override
        public String notYet() {
            return "Distant Horizons has no clip planes yet";
        }
    }
}
