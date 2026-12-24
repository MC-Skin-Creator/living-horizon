package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.compat.Links;
import fr.clixmods.livinghorizon.compat.shader.ShaderPacks;
import fr.clixmods.livinghorizon.compat.terrain.depth.FarDepth;
import fr.clixmods.livinghorizon.platform.Platform;
import fr.clixmods.livinghorizon.render.DepthFar;
import fr.clixmods.livinghorizon.render.DepthMath;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/**
 * What {@link FarDepth} needs to know about Distant Horizons to use its depth: the GL
 * texture it draws its terrain's depth into, and the projection that depth is made with.
 * The texture and the depth range come from its public API; the projection from the
 * parameters of its last render, which only its internals keep. All reached by reflection:
 * anything missing turns this off for the session, and the mobs show through the terrain
 * as they did before.
 */
final class DistantHorizonsDepth {
    private static boolean ready, broken, started, linked;
    private static String reason = "not started";

    private static MethodHandle renderProxy;
    private static Field projection, m22, m23, m32;
    private static Method depthTexture, name;
    /** All sixteen numbers of a matrix of Distant Horizons', row by row; null where it is missing. */
    private static @Nullable Method valuesAsArray;
    /**
     * From Distant Horizons 3.3.2: the layout of its depth. Before, null: OpenGL's usual one,
     * -1 to 1 with nothing at 1.
     */
    private static @Nullable Method depthRange, depthDirection;
    private static @Nullable Field farDepth;
    /** From 3.2: the parameters of its last render. Before, null: its projection is rebuilt from its planes. */
    private static @Nullable Field renderParams;
    /** Before 3.2: where its near and far planes come from, the override that changes the near one. */
    private static @Nullable Method nearPlane, farPlane, nearOverride;
    /** From API 7.1, Distant Horizons may draw through Blaze3D, without a shader pack: its depth is reached through a wrapper. */
    private static @Nullable Method blazeDepthTexture, wrappedObject;
    /**
     * Not API, before 7.1 (3.0 to 3.2, from 26.1): where its Blaze3D renderer keeps its depth, which its API
     * did not say yet: its renderer (one object, a static field), the wrapper it holds and the game's texture in it.
     */
    private static @Nullable Field olderRenderer, olderWrapper, olderTexture;
    /** Not API, from 3.1 to 3.3.1: its renderer's definition, which end of its depth is far, and the depth there. */
    private static @Nullable Field olderDefinition, olderNothing;
    private static @Nullable Method olderDirection;

    /**
     * What {@link #read()} and {@link #readView()} call on every frame, as handles linked once:
     * through {@code Method.invoke} and {@code Field.getFloat} each call checked access and boxed,
     * about a fiftieth of the game's thread with Distant Horizons. Null where the method is missing.
     */
    private static MethodHandle depthTextureCall, nameCall, projectionGet, m22Get, m23Get, m32Get;
    private static @Nullable MethodHandle valuesCall, depthRangeCall, depthDirectionCall, farDepthGet, renderParamsGet,
            blazeCall, wrappedCall, olderRendererGet, olderWrapperGet, olderTextureGet,
            olderDefinitionGet, olderDirectionCall, olderNothingGet;
    /** The last projection inverted, and its inverse: the same while the camera's projection does not change. */
    private static final float[] INVERTED = new float[16];
    private static final Matrix4f INVERSE = new Matrix4f();
    private static boolean inverted, invertedRowByRow;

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
                int texture = glId(pack.getClass().getMethod("texture").invoke(pack));
                return texture <= 0 ? none("the shader pack's Distant Horizons depth is no OpenGL texture") : frame(proxy, texture, null);
            }
            Object result = (Object) depthTextureCall.invokeExact(proxy);
            int own = DistantHorizonsLink.success(result) && DistantHorizonsLink.payload(result) instanceof Integer id ? id : 0;
            int texture = own > 0 ? own : blazeTexture(proxy);
            if (texture <= 0) return none("Distant Horizons has no depth texture");
            return frame(proxy, texture, null);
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
            if (blazeCall == null || wrappedCall == null) return none("Distant Horizons is too old to draw with Vulkan");
            Object result = (Object) blazeCall.invokeExact(proxy);
            if (!DistantHorizonsLink.success(result)) return none("Distant Horizons has no depth texture");
            Object wrapper = DistantHorizonsLink.payload(result);
            // The texture, its view and its sampler.
            if (wrapper == null || !((Object) wrappedCall.invokeExact(wrapper) instanceof Object[] objects) || objects.length < 2
                    || objects[1] == null) {
                return none("Distant Horizons has no depth texture");
            }
            return frame(proxy, 0, objects[1]);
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
    private static @Nullable DistantHorizonsFrame frame(Object proxy, int texture, @Nullable Object view) throws Throwable {
        // Its layout: the depth where it drew nothing says whether it is reversed. Before 3.3.2 its API
        // says neither: which end is far comes from its renderer, and the range is the one the game
        // sets OpenGL to, 0..1 from 26.2.
        float nothing = depthDirectionCall == null || farDepthGet == null ? olderNothing()
                : (float) farDepthGet.invokeExact((Object) depthDirectionCall.invokeExact(proxy));
        boolean reversed = nothing < 0.5f;
        boolean signed = depthRangeCall == null ? !DepthFar.REVERSED
                : "NEG_ONE_TO_POS_ONE".equals((Object) nameCall.invokeExact((Object) depthRangeCall.invokeExact(proxy)));
        float a, b;
        Matrix4f inverse = null;
        if (renderParamsGet != null) {
            Object params = (Object) renderParamsGet.invokeExact();
            Object matrix = params == null ? null : (Object) projectionGet.invokeExact(params);
            if (matrix == null) return none("Distant Horizons has not drawn yet");
            float c = (float) m23Get.invokeExact(matrix);
            // The matrix is stored one way or the other: see DepthMath.rowByRow.
            float[] read = DepthMath.fromMatrix((float) m22Get.invokeExact(matrix), c, (float) m32Get.invokeExact(matrix));
            a = read[0];
            b = read[1];
            inverse = invert(matrix, DepthMath.rowByRow(c));
        } else {
            float[] planes = planes(proxy);
            if (planes == null) return none("Distant Horizons has no clip planes yet");
            float[] read = DepthMath.terms(planes[0], planes[1], reversed, !signed);
            a = read[0];
            b = read[1];
        }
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
        return new DistantHorizonsFrame(texture, view, a, b, signed, nothing, inverse);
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
    private static @Nullable Matrix4f invert(Object matrix, boolean rowByRow) {
        if (valuesCall == null) return null;
        try {
            if (!((Object) valuesCall.invokeExact(matrix) instanceof float[] values) || values.length != 16) return null;
            // Standing still, the projection is the same frame after frame: its inverse is kept.
            if (inverted && invertedRowByRow == rowByRow && java.util.Arrays.equals(values, INVERTED)) return new Matrix4f(INVERSE);
            inverted = DepthMath.invert(values, rowByRow, INVERSE);
            if (!inverted) return null;
            System.arraycopy(values, 0, INVERTED, 0, 16);
            invertedRowByRow = rowByRow;
            return new Matrix4f(INVERSE);
        } catch (Throwable e) {
            valuesCall = null;
            DistantHorizonsLink.fallback("its projection could not be read whole: its depth may move with view bobbing");
            LivingHorizonClient.LOGGER.warn("Distant Horizons' projection could not be read whole: its depth may move with view bobbing", e);
            return null;
        }
    }

    /**
     * {@code {near, far}} as Distant Horizons sets them on its projection before 3.2, which
     * keeps no copy of it: its near plane, held to 7.5 blocks unless the height-based
     * override is on, and its far plane. Null when they are not known yet.
     */
    private static float @Nullable [] planes(Object proxy) throws ReflectiveOperationException {
        if (nearPlane == null || farPlane == null) return null;
        float partialTick = net.minecraft.client.Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
        float near = ((Number) nearPlane.invoke(proxy, partialTick)).floatValue();
        if (nearOverride == null || ((Number) nearOverride.invoke(null)).floatValue() == -1.0f) near = Math.min(near, 7.5f);
        float far = ((Number) farPlane.invoke(null)).floatValue();
        return near > 0.0f && far > near ? new float[]{near, far} : null;
    }

    /** The depth where Distant Horizons drew nothing, before its API said it: 0 when reversed, else 1. */
    private static float olderNothing() throws Throwable {
        if (olderDefinitionGet == null || olderDirectionCall == null || olderNothingGet == null) return 1.0f;
        Object definition = (Object) olderDefinitionGet.invokeExact();
        Object direction = definition == null ? null : (Object) olderDirectionCall.invokeExact(definition);
        return direction == null ? 1.0f : (float) olderNothingGet.invokeExact(direction);
    }

    /**
     * The OpenGL name of the depth texture Distant Horizons draws into through Blaze3D, which
     * it does without a shader pack from 26.1; 0 when there is none, or not on OpenGL.
     */
    private static int blazeTexture(Object proxy) throws Throwable {
        if (olderRendererGet != null && olderWrapperGet != null && olderTextureGet != null) {
            Object renderer = (Object) olderRendererGet.invokeExact();
            Object own = renderer == null ? null : (Object) olderWrapperGet.invokeExact(renderer);
            Object texture = own == null ? null : (Object) olderTextureGet.invokeExact(own);
            return texture == null ? 0 : glId(texture);
        }
        if (blazeCall == null || wrappedCall == null) return 0;
        Object result = (Object) blazeCall.invokeExact(proxy);
        if (!DistantHorizonsLink.success(result)) return 0;
        Object wrapper = DistantHorizonsLink.payload(result);
        // The texture, its view and its sampler; the texture is the game's own GpuTexture.
        if (wrapper == null || !((Object) wrappedCall.invokeExact(wrapper) instanceof Object[] objects) || objects.length == 0
                || objects[0] == null) {
            return 0;
        }
        return glId(objects[0]);
    }

    /** The OpenGL name of one of the game's textures; 0 when it has none (Vulkan). */
    private static int glId(Object texture) throws Throwable {
        Class<?> type = texture.getClass();
        if (type != glIdOwner) {
            // Looked up once per class of texture, not on every frame.
            glIdOwner = type;
            Method method = Links.optionalMethod(type, "glId");
            glId = method == null ? null : call(method);
        }
        return glId == null ? 0 : (int) (Object) glId.invokeExact(texture); // none: not an OpenGL texture, Vulkan
    }

    /** The class of the last texture asked for its OpenGL name, and its {@code glId}; null with Vulkan. */
    private static @Nullable Class<?> glIdOwner;
    private static @Nullable MethodHandle glId;

    /**
     * Whether Distant Horizons draws its terrain with OpenGL itself rather than through the
     * game's GPU device: its rendering engine setting, which it turns to OpenGL whenever Iris
     * is installed. Its depth is then an OpenGL texture, and no texture of the game's.
     */
    static boolean drawsWithOpenGl() {
        if (broken || !linked) return false;
        try {
            Object proxy = (Object) renderProxy.invokeExact();
            if (proxy == null) return false;
            Object result = (Object) depthTextureCall.invokeExact(proxy);
            return DistantHorizonsLink.success(result) && DistantHorizonsLink.payload(result) instanceof Integer id && id > 0;
        } catch (Throwable e) {
            return false;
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
        String api = DistantHorizonsLink.API;
        Class<?> proxy = Class.forName(api + "interfaces.render.IDhApiRenderProxy");
        Class<?> param = Class.forName(api + "methods.events.sharedParameterObjects.DhApiRenderParam");
        Class<?> matrix = Class.forName(api + "objects.math.DhApiMat4f");
        renderProxy = DistantHorizonsLink.delayed("renderProxy", proxy);
        depthTexture = Links.optionalMethod(proxy, "getDhDepthTextureGlId");
        if (depthTexture == null) {
            depthTexture = proxy.getMethod("getDhDepthTextureId"); // before 3.3
            DistantHorizonsLink.fallback("depth texture by its older name (before 3.3)");
        }
        depthRange = Links.optionalMethod(proxy, "getDepthRange");
        depthDirection = Links.optionalMethod(proxy, "getDepthDirection");
        farDepth = Links.optionalField(Links.optionalClass(api + "enums.config.EDhApiDepthDirection"), "farDepth");
        if (depthRange == null || depthDirection == null || farDepth == null) {
            depthRange = depthDirection = null; // before 3.3.2: OpenGL's usual depth
            farDepth = null;
            olderLayout();
            DistantHorizonsLink.fallback(olderNothing == null ? "no depth layout, OpenGL's usual one (before 3.1)"
                    : "its depth layout by its renderer's definition (before 3.3.2)");
        }
        name = Enum.class.getMethod("name");
        projection = param.getField("dhProjectionMatrix");
        m22 = matrix.getField("m22");
        m23 = matrix.getField("m23");
        m32 = matrix.getField("m32");
        valuesAsArray = Links.optionalMethod(matrix, "getValuesAsArray");
        if (valuesAsArray == null) DistantHorizonsLink.fallback("its two depth terms only: its depth may move with view bobbing");
        // Not API: the last parameters Distant Horizons rendered with, from 3.2.
        try {
            renderParams = Class.forName("com.seibel.distanthorizons.core.api.internal.ClientApi").getDeclaredField("RENDER_PARAMS");
            renderParams.setAccessible(true);
        } catch (NoSuchFieldException e) {
            renderParams = null;
            DistantHorizonsLink.fallback("no render parameters, projection rebuilt from its planes (before 3.2)");
            // Before 3.2, its planes: the near one through the API, the far one and the override not.
            nearPlane = proxy.getMethod("getNearClipPlaneDistanceInBlocks", float.class);
            Class<?> util = Class.forName("com.seibel.distanthorizons.core.util.RenderUtil");
            farPlane = util.getMethod("getFarClipPlaneDistanceInBlocks");
            nearOverride = Links.firstMethod(util, "getHeightBasedNearClipOverride", "getHeightBasedNearClipOverrideBlockDistance");
        }
        blazeDepthTexture = Links.optionalMethod(proxy, "getDhDepthTextureBlazeWrapper");
        wrappedObject = Links.optionalMethod(Links.optionalClass(api + "interfaces.IDhApiUnsafeWrapper"), "getWrappedMcObject");
        if (blazeDepthTexture == null || wrappedObject == null) {
            blazeDepthTexture = null; // before API 7.1: OpenGL, or its renderer's own fields
            olderBlaze();
            DistantHorizonsLink.fallback(olderTexture == null ? "OpenGL depth only (before API 7.1)"
                    : "its Blaze3D depth by its renderer's fields (before API 7.1)");
        }
        handles();
    }

    /** Its Blaze3D renderer's fields before API 7.1; left null where it has no such renderer (before 26.1). */
    private static void olderBlaze() {
        try {
            // Never initialized from here: that waits until it is read, once Distant Horizons draws.
            Class<?> renderer = Class.forName("com.seibel.distanthorizons.common.render.blaze.BlazeDhMetaRenderer", false,
                    DistantHorizonsDepth.class.getClassLoader());
            olderRenderer = renderer.getField("INSTANCE");
            olderWrapper = renderer.getField("dhDepthTextureWrapper");
            olderTexture = olderWrapper.getType().getField("texture");
        } catch (ReflectiveOperationException | LinkageError e) {
            olderRenderer = olderWrapper = olderTexture = null;
        }
    }

    /** Which way round its renderer lays its depth, before 3.3.2; left null where it does not know (before 3.1). */
    private static void olderLayout() {
        String core = "com.seibel.distanthorizons.core.";
        ClassLoader loader = DistantHorizonsDepth.class.getClassLoader();
        try {
            Class<?> definition = Class.forName(core + "wrapperInterfaces.render.AbstractDhRenderApiDefinition", false, loader);
            Method direction = definition.getMethod("getRenderDepth");
            Field nothing = direction.getReturnType().getField("farDepth");
            // Named RENDER_API_DEF, then RENDER_DEF from 3.3; read once Distant Horizons draws, as above.
            for (Field field : Class.forName(core + "util.RenderUtil", false, loader).getDeclaredFields()) {
                if (field.getType() != definition || !Modifier.isStatic(field.getModifiers())) continue;
                field.setAccessible(true);
                olderDefinition = field;
                olderDirection = direction;
                olderNothing = nothing;
                return;
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            // Before 3.1: OpenGL's usual depth.
        }
    }

    /** The handles of what {@link #link()} found, called on every frame. */
    private static void handles() throws IllegalAccessException {
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        MethodType reading = MethodType.methodType(float.class, Object.class);
        depthTextureCall = call(depthTexture);
        nameCall = call(name);
        projectionGet = lookup.unreflectGetter(projection).asType(MethodType.methodType(Object.class, Object.class));
        m22Get = lookup.unreflectGetter(m22).asType(reading);
        m23Get = lookup.unreflectGetter(m23).asType(reading);
        m32Get = lookup.unreflectGetter(m32).asType(reading);
        valuesCall = valuesAsArray == null ? null : call(valuesAsArray);
        depthRangeCall = depthRange == null ? null : call(depthRange);
        depthDirectionCall = depthDirection == null ? null : call(depthDirection);
        farDepthGet = farDepth == null ? null : lookup.unreflectGetter(farDepth).asType(reading);
        // Not API, made accessible: unreflected from here.
        renderParamsGet = renderParams == null ? null
                : MethodHandles.lookup().unreflectGetter(renderParams).asType(MethodType.methodType(Object.class));
        blazeCall = blazeDepthTexture == null ? null : call(blazeDepthTexture);
        wrappedCall = blazeDepthTexture == null || wrappedObject == null ? null : call(wrappedObject);
        if (olderTexture != null) {
            MethodType read = MethodType.methodType(Object.class, Object.class);
            olderRendererGet = lookup.unreflectGetter(olderRenderer).asType(MethodType.methodType(Object.class));
            olderWrapperGet = lookup.unreflectGetter(olderWrapper).asType(read);
            olderTextureGet = lookup.unreflectGetter(olderTexture).asType(read);
        }
        if (olderNothing != null) {
            olderDefinitionGet = lookup.unreflectGetter(olderDefinition).asType(MethodType.methodType(Object.class));
            olderDirectionCall = call(olderDirection);
            olderNothingGet = lookup.unreflectGetter(olderNothing).asType(MethodType.methodType(float.class, Object.class));
        }
    }

    /** A method of no arguments as a handle taking its receiver and giving an {@code Object}. */
    private static MethodHandle call(Method method) throws IllegalAccessException {
        return MethodHandles.publicLookup().unreflect(method).asType(MethodType.methodType(Object.class, Object.class));
    }
}
