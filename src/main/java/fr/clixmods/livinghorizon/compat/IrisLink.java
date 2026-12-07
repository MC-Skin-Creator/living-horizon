package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;

/**
 * Everything the mod asks Iris, in one place: whether a shader pack is on, whether its shadow
 * pass is drawing, the planes it draws Distant Horizons with, and the render scale of the pack.
 * Reached by reflection, so that the mod loads without it. Oculus, Iris's port to Forge, keeps
 * Iris's classes under another mod id: the classes are looked for, never the mod id, or a pack
 * on Forge reads as no pack.
 *
 * <p>Only {@code isShaderPackInUse} is needed; anything else missing is a fallback, said in
 * {@code /livinghorizon lod}.
 */
final class IrisLink {
    private static final Links.Status STATUS = new Links.Status();
    /** Set once linked, the rest written before it: read without the lock by every call after. */
    private static volatile boolean linked;
    private static @Nullable Object api;
    private static @Nullable Method packInUse, shadowPass;
    /** {@code DHCompat}: the planes Iris draws Distant Horizons' terrain with. */
    private static @Nullable Method dhNear, dhFar;
    /** The current pack's options, for its render scale. */
    private static @Nullable Method currentPack, packOptions, optionValues, optionSet, booleanOption, stringOption;
    private static @Nullable Method booleanOptions, stringOptions;
    /**
     * The methods asked every frame, bound once: called through {@link Method#invoke}, the access
     * checks ran a few dozen times a frame. Null where a handle cannot be made: the method then.
     */
    private static @Nullable MethodHandle packInUseCall, shadowPassCall, dhNearCall, dhFarCall, currentPackCall;
    /** The pack the scale was read from, and the scale: Iris builds a new pack when an option changes. */
    private static @Nullable Object scaledPack;
    private static float scale = 1f;

    private IrisLink() {
    }

    private static void link() {
        // Asked many times a frame: no lock once linked.
        if (!linked) linkOnce();
    }

    private static synchronized void linkOnce() {
        if (linked) return;
        try {
            find();
        } finally {
            // Only once everything is found: a call that sees it set reads what was found.
            linked = true;
        }
    }

    private static void find() {
        Class<?> type = Links.optionalClass("net.irisshaders.iris.api.v0.IrisApi");
        if (type == null) {
            STATUS.set("not installed");
            return;
        }
        try {
            Object instance = type.getMethod("getInstance").invoke(null);
            packInUse = type.getMethod("isShaderPackInUse");
            api = instance;
            packInUseCall = handle(packInUse, instance, boolean.class);
            STATUS.set("linked");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            packInUse = null;
            STATUS.set("off: " + e);
            LivingHorizonClient.LOGGER.warn("Iris found, but not the version this mod knows: shader packs are read as off", e);
            return;
        }
        shadowPass = Links.optionalMethod(type, "isRenderingShadowPass");
        if (shadowPass == null) STATUS.fallback("no shadow pass flag");
        shadowPassCall = handle(shadowPass, api, boolean.class);
        Class<?> compat = Links.optionalClass("net.irisshaders.iris.compat.dh.DHCompat");
        dhNear = Links.optionalMethod(compat, "getNearPlane");
        dhFar = Links.optionalMethod(compat, "getFarPlane");
        if (dhNear == null || dhFar == null) {
            dhNear = dhFar = null;
            STATUS.fallback("no Distant Horizons planes: its depth read as without a pack");
        }
        dhNearCall = handle(dhNear, null, float.class);
        dhFarCall = handle(dhFar, null, float.class);
        Class<?> values = Links.optionalClass("net.irisshaders.iris.shaderpack.option.values.OptionValues");
        Class<?> set = Links.optionalClass("net.irisshaders.iris.shaderpack.option.OptionSet");
        currentPack = Links.optionalMethod(Links.optionalClass("net.irisshaders.iris.Iris"), "getCurrentPack");
        packOptions = Links.optionalMethod(Links.optionalClass("net.irisshaders.iris.shaderpack.ShaderPack"), "getShaderPackOptions");
        optionValues = Links.optionalMethod(Links.optionalClass("net.irisshaders.iris.shaderpack.option.ShaderPackOptions"), "getOptionValues");
        optionSet = Links.optionalMethod(values, "getOptionSet");
        booleanOption = Links.optionalMethod(values, "getBooleanValueOrDefault", String.class);
        stringOption = Links.optionalMethod(values, "getStringValueOrDefault", String.class);
        booleanOptions = Links.optionalMethod(set, "getBooleanOptions");
        stringOptions = Links.optionalMethod(set, "getStringOptions");
        if (currentPack == null || packOptions == null || optionValues == null || optionSet == null || booleanOption == null
                || stringOption == null || booleanOptions == null || stringOptions == null) {
            currentPack = null;
            STATUS.fallback("no pack options: render scale read as 1");
        }
        currentPackCall = handle(currentPack, null, Object.class);
    }

    /** {@code method} bound to {@code receiver} (null for a static one), taking nothing and giving {@code returns}. */
    private static @Nullable MethodHandle handle(@Nullable Method method, @Nullable Object receiver, Class<?> returns) {
        if (method == null) return null;
        try {
            MethodHandle handle = MethodHandles.publicLookup().unreflect(method);
            if (receiver != null) handle = handle.bindTo(receiver);
            return handle.asType(MethodType.methodType(returns));
        } catch (IllegalAccessException | RuntimeException e) {
            return null;
        }
    }

    /** Whether Iris (or Oculus) is there, in a version this mod knows. */
    static boolean installed() {
        link();
        return packInUse != null;
    }

    /** Whether Iris draws with a shader pack. */
    static boolean shaderPackOn() {
        link();
        if (packInUse == null) return false;
        try {
            MethodHandle call = packInUseCall;
            return call != null ? (boolean) call.invokeExact() : (boolean) packInUse.invoke(api);
        } catch (Throwable e) {
            return false;
        }
    }

    /** The pipeline {@link #readsNormalMaps} was last read from, and what it said. */
    private static @Nullable Object normalsPipeline;
    private static boolean readsNormals;
    private static boolean normalsUnknown;
    private static java.lang.reflect.@Nullable Method pipelineManager, pipelineNullable;

    /**
     * Whether the shader pack on samples normal maps (Photon with its <em>Normal Mapping</em>,
     * labPBR packs): Iris works it out as it builds the pack's programs, in its pipeline's
     * {@code shouldBindPBR}, which is not its public API. False without a pack, or when it
     * cannot be read.
     */
    static boolean readsNormalMaps() {
        if (!shaderPackOn() || normalsUnknown) return false;
        try {
            // Looked up once: asked for every picture drawn, a class and two methods looked up
            // by name each time were a good part of a millisecond a frame under a pack.
            if (pipelineManager == null) {
                pipelineManager = Class.forName("net.irisshaders.iris.Iris").getMethod("getPipelineManager");
            }
            Object manager = pipelineManager.invoke(null);
            if (pipelineNullable == null || pipelineNullable.getDeclaringClass() != manager.getClass()) {
                pipelineNullable = manager.getClass().getMethod("getPipelineNullable");
            }
            Object pipeline = pipelineNullable.invoke(manager);
            if (pipeline == null) return false;
            if (pipeline != normalsPipeline) {
                java.lang.reflect.Field field = pipeline.getClass().getDeclaredField("shouldBindPBR");
                field.setAccessible(true);
                // Set as the programs are built: read again for each new pipeline, a moment after.
                readsNormals = field.getBoolean(pipeline);
                if (readsNormals) normalsPipeline = pipeline;
            }
            return readsNormals;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            normalsUnknown = true;
            STATUS.fallback("no normal map flag: impostors get none");
            return false;
        }
    }

    /**
     * Whether Iris is drawing its shadow pass. From 26.2 that pass draws its entities through
     * the same steps as the world's, after the world's are submitted.
     */
    static boolean shadowPass() {
        link();
        if (shadowPass == null) return false;
        try {
            MethodHandle call = shadowPassCall;
            return call != null ? (boolean) call.invokeExact() : (boolean) shadowPass.invoke(api);
        } catch (Throwable e) {
            return false;
        }
    }

    /**
     * {@code {near, far}} of the projection Iris draws Distant Horizons' terrain with while a
     * shader pack is on; null without Iris, without a pack, or when its planes are not known yet.
     */
    static float @Nullable [] dhPlanes() {
        if (!shaderPackOn() || dhNear == null || dhFar == null) return null;
        try {
            MethodHandle nearCall = dhNearCall, farCall = dhFarCall;
            float near = nearCall != null ? (float) nearCall.invokeExact() : (float) dhNear.invoke(null);
            float far = farCall != null ? (float) farCall.invokeExact() : (float) dhFar.invoke(null);
            return near > 0.0f && far > near ? new float[]{near, far} : null;
        } catch (Throwable e) {
            dhNear = dhFar = null;
            dhNearCall = dhFarCall = null;
            STATUS.fallback("Distant Horizons planes failed: its depth read as without a pack");
            LivingHorizonClient.LOGGER.warn("Iris did not answer as expected: Distant Horizons' depth is read as without a shader pack", e);
            return null;
        }
    }

    /**
     * The fraction of the screen a shader pack draws the world to, from the bottom left corner:
     * Photon's TAAU shrinks it in its vertex shaders and stretches it afterwards. Voxy is told
     * through the pack's {@code voxy.json}; Distant Horizons is not, so the pack's own option is
     * read, once per pack. 1 without a pack, or with a pack that draws to all of the screen.
     */
    static float packScale() {
        if (!shaderPackOn() || currentPack == null) return 1f;
        try {
            MethodHandle call = currentPackCall;
            Object current = call != null ? (Object) call.invokeExact() : currentPack.invoke(null);
            Object pack = ((Optional<?>) current).orElse(null);
            if (pack == null) return 1f;
            if (pack == scaledPack) return scale;
            scaledPack = pack;
            scale = 1f;
            Object values = optionValues.invoke(packOptions.invoke(pack));
            Object set = optionSet.invoke(values);
            // Asked for an option it does not have, Iris logs a warning and answers true.
            if (!((Map<?, ?>) booleanOptions.invoke(set)).containsKey("TAAU")
                    || !((Map<?, ?>) stringOptions.invoke(set)).containsKey("TAAU_RENDER_SCALE")
                    || !(boolean) booleanOption.invoke(values, "TAAU")) return scale;
            float read = Float.parseFloat((String) stringOption.invoke(values, "TAAU_RENDER_SCALE"));
            if (read >= 0.25f && read <= 1f) scale = read;
            return scale;
        } catch (Throwable e) {
            return 1f;
        }
    }

    /** For {@code /livinghorizon lod}. */
    static String status() {
        link();
        return STATUS.describe();
    }
}
