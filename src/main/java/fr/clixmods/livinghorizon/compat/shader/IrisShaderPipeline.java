package fr.clixmods.livinghorizon.compat.shader;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.compat.Links;
import net.minecraft.world.entity.EntityType;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Iris as a {@link ShaderPipeline}: everything the mod asks it, in one place. Reached by
 * reflection, so that the mod loads without it. Oculus, Iris's port to Forge, keeps Iris's
 * classes under another mod id: the classes are looked for, never the mod id, or a pack on Forge
 * reads as no pack. One instance, {@link ShaderPipelines#iris()}.
 *
 * <p>Only {@code isShaderPackInUse} is needed; anything else missing is a fallback, said in
 * {@code /livinghorizon lod}.
 */
public final class IrisShaderPipeline implements ShaderPipeline {
    private final Links.Status status = new Links.Status();
    /** Set once linked, the rest written before it: read without the lock by every call after. */
    private volatile boolean linked;
    private @Nullable Object api;
    private @Nullable Method packInUse, shadowPass;
    /** {@code DHCompat}: the planes Iris draws Distant Horizons' terrain with. */
    private @Nullable Method dhNear, dhFar;
    /** {@code DHCompatInternal}: the one of the current pack, and the depth it draws that terrain into. */
    private @Nullable Method dhCurrent, dhDepth;
    /** The current pack and its options, for its {@link ShaderPackProfile}. */
    private @Nullable Method currentPack, packOptions, optionValues, optionSet, booleanOption, stringOption;
    private @Nullable Method booleanOptions, stringOptions;

    IrisShaderPipeline() {
    }

    @Override
    public String name() {
        return "Iris";
    }

    private void link() {
        // Asked many times a frame: no lock once linked.
        if (!linked) linkOnce();
    }

    private synchronized void linkOnce() {
        if (linked) return;
        try {
            find();
        } finally {
            // Only once everything is found: a call that sees it set reads what was found.
            linked = true;
        }
    }

    private void find() {
        Class<?> type = Links.optionalClass("net.irisshaders.iris.api.v0.IrisApi");
        if (type == null) {
            status.set("not installed");
            return;
        }
        try {
            Object instance = type.getMethod("getInstance").invoke(null);
            packInUse = type.getMethod("isShaderPackInUse");
            api = instance;
            status.set("linked");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            packInUse = null;
            status.set("off: " + e);
            LivingHorizonClient.LOGGER.warn("Iris found, but not the version this mod knows: shader packs are read as off", e);
            return;
        }
        shadowPass = Links.optionalMethod(type, "isRenderingShadowPass");
        if (shadowPass == null) status.fallback("no shadow pass flag");
        Class<?> compat = Links.optionalClass("net.irisshaders.iris.compat.dh.DHCompat");
        dhNear = Links.optionalMethod(compat, "getNearPlane");
        dhFar = Links.optionalMethod(compat, "getFarPlane");
        if (dhNear == null || dhFar == null) {
            dhNear = dhFar = null;
            status.fallback("no Distant Horizons planes: its depth read as without a pack");
        }
        // Iris 1.12 and later: before, it drew that terrain into a depth with an OpenGL name only.
        Class<?> internal = Links.optionalClass("net.irisshaders.iris.compat.dh.DHCompatInternal");
        dhCurrent = Links.optionalMethod(internal, "current");
        dhDepth = Links.optionalMethod(internal, "getDepthTexture", boolean.class);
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
            status.fallback("no pack options: render scale read as 1");
        }
    }

    /** Whether Iris (or Oculus) is there, in a version this mod knows. */
    @Override
    public boolean installed() {
        link();
        return packInUse != null;
    }

    /** Whether Iris draws with a shader pack. */
    @Override
    public boolean packOn() {
        link();
        if (packInUse == null) return false;
        try {
            return (boolean) packInUse.invoke(api);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    /** The pipeline {@link #readsNormalMaps} was last read from, and what it said. */
    private @Nullable Object normalsPipeline;
    private boolean readsNormals;
    private boolean normalsUnknown;
    private java.lang.reflect.@Nullable Method pipelineManager, pipelineNullable;
    /** {@code shouldBindPBR}, for the pipeline class it was found on. */
    private java.lang.reflect.@Nullable Field bindsPbr;

    /**
     * Whether the shader pack on samples normal maps (Photon with its <em>Normal Mapping</em>,
     * labPBR packs): Iris works it out as it builds the pack's programs, in its pipeline's
     * {@code shouldBindPBR}, which is not its public API. False without a pack, or when it
     * cannot be read.
     */
    @Override
    public boolean readsNormalMaps() {
        if (!packOn() || normalsUnknown) return false;
        try {
            // Looked up once: asked for every picture drawn, a class and two methods looked up
            // by name each time were a good part of a millisecond a frame under a pack.
            Object pipeline = pipeline();
            if (pipeline == null) return false;
            if (pipeline != normalsPipeline) {
                // Under a pack that reads no normal maps the flag is read on every call: the field
                // is found once per pipeline class, not looked up and opened each time.
                if (bindsPbr == null || bindsPbr.getDeclaringClass() != pipeline.getClass()) {
                    java.lang.reflect.Field field = pipeline.getClass().getDeclaredField("shouldBindPBR");
                    field.setAccessible(true);
                    bindsPbr = field;
                }
                // Set as the programs are built: read again for each new pipeline, a moment after.
                readsNormals = bindsPbr.getBoolean(pipeline);
                if (readsNormals) normalsPipeline = pipeline;
            }
            return readsNormals;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            normalsUnknown = true;
            status.fallback("no normal map flag: impostors get none");
            return false;
        }
    }

    /** Iris's pipeline now, or null; the manager's methods looked up once. */
    private @Nullable Object pipeline() throws ReflectiveOperationException {
        if (pipelineManager == null) {
            pipelineManager = Class.forName("net.irisshaders.iris.Iris").getMethod("getPipelineManager");
        }
        Object manager = pipelineManager.invoke(null);
        if (pipelineNullable == null || pipelineNullable.getDeclaringClass() != manager.getClass()) {
            pipelineNullable = manager.getClass().getMethod("getPipelineNullable");
        }
        return pipelineNullable.invoke(manager);
    }

    /** The pipeline {@link #shadowLight} was last made for, and Iris's celestial uniforms made with its sun path. */
    private @Nullable Object lightPipeline, celestial;
    private @Nullable Method shadowLightAt;
    private boolean lightUnknown;

    /**
     * Where the pack's shadow light is, as Iris hands it to the pack ({@code shadowLightPosition}):
     * its sun or moon, turned by the pack's {@code sunPathRotation}. Iris's own
     * {@code CelestialUniforms} works it out, made once per pipeline with that rotation.
     */
    @Override
    public float @Nullable [] shadowLight() {
        if (!packOn() || lightUnknown) return null;
        try {
            Object pipeline = pipeline();
            if (pipeline == null) return null;
            if (pipeline != lightPipeline) {
                Class<?> type = Class.forName("net.irisshaders.iris.uniforms.CelestialUniforms");
                float rotation = (float) pipeline.getClass().getMethod("getSunPathRotation").invoke(pipeline);
                celestial = type.getConstructor(float.class).newInstance(rotation);
                shadowLightAt = type.getMethod("getShadowLightPositionInWorldSpace");
                lightPipeline = pipeline;
            }
            org.joml.Vector4f at = (org.joml.Vector4f) shadowLightAt.invoke(celestial);
            float length = (float) Math.sqrt(at.x * at.x + at.y * at.y + at.z * at.z);
            return length > 1e-6f ? new float[]{at.x / length, at.y / length, at.z / length} : null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            lightUnknown = true;
            status.fallback("no shadow light: simplified mobs shaded as without a pack");
            LivingHorizonClient.LOGGER.warn("Iris did not answer as expected: simplified mobs are shaded as without a shader pack", e);
            return null;
        }
    }

    /**
     * Whether Iris is drawing its shadow pass. From 26.2 that pass draws its entities through
     * the same steps as the world's, after the world's are submitted.
     */
    @Override
    public boolean shadowPass() {
        link();
        if (shadowPass == null) return false;
        try {
            return (boolean) shadowPass.invoke(api);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    /**
     * {@code {near, far}} of the projection Iris draws Distant Horizons' terrain with while a
     * shader pack is on; null without Iris, without a pack, or when its planes are not known yet.
     */
    @Override
    public float @Nullable [] farTerrainPlanes() {
        if (!packOn() || dhNear == null || dhFar == null) return null;
        try {
            float near = (float) dhNear.invoke(null), far = (float) dhFar.invoke(null);
            return near > 0.0f && far > near ? new float[]{near, far} : null;
        } catch (Throwable e) {
            dhNear = dhFar = null;
            status.fallback("Distant Horizons planes failed: its depth read as without a pack");
            LivingHorizonClient.LOGGER.warn("Iris did not answer as expected: Distant Horizons' depth is read as without a shader pack", e);
            return null;
        }
    }

    /**
     * The depth Iris draws Distant Horizons' terrain into while a shader pack is on, a view of the
     * game's GPU device: Distant Horizons draws nothing into its own then. Filled as the world's
     * pass opens, before the entities. Null without a pack, or when the pack leaves Distant
     * Horizons out, or with an Iris that has none.
     */
    @Override
    public @Nullable Object farTerrainDepthView() {
        if (!packOn() || dhCurrent == null || dhDepth == null) return null;
        try {
            Object current = dhCurrent.invoke(null);
            return current == null ? null : dhDepth.invoke(current, false);
        } catch (ReflectiveOperationException | RuntimeException e) {
            dhCurrent = dhDepth = null;
            status.fallback("Distant Horizons depth under a pack failed: distant mobs show through its terrain");
            LivingHorizonClient.LOGGER.warn("Iris did not answer as expected: Distant Horizons' depth is not read under a shader pack", e);
            return null;
        }
    }

    /** The pack Iris draws with, a new one whenever an option changes; null when it gives none. */
    @Override
    public @Nullable Object pack() {
        if (currentPack == null) return null;
        try {
            return ((Optional<?>) currentPack.invoke(null)).orElse(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** Its options, as the pack declares them and as they are set: for the {@link ShaderPackProfile}s. */
    @Override
    public @Nullable ShaderPackOptions options(Object pack) {
        if (currentPack == null) return null;
        try {
            Object values = optionValues.invoke(packOptions.invoke(pack));
            Object set = optionSet.invoke(values);
            return new Options(values, (Map<?, ?>) booleanOptions.invoke(set), (Map<?, ?>) stringOptions.invoke(set));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** One pack's options, read through Iris's {@code OptionValues}. */
    private final class Options implements ShaderPackOptions {
        private final Object values;
        private final Map<?, ?> booleans, strings;

        Options(Object values, Map<?, ?> booleans, Map<?, ?> strings) {
            this.values = values;
            this.booleans = booleans;
            this.strings = strings;
        }

        @Override
        public boolean hasBoolean(String name) {
            return booleans.containsKey(name);
        }

        @Override
        public boolean hasString(String name) {
            return strings.containsKey(name);
        }

        @Override
        public boolean bool(String name) {
            try {
                return (boolean) booleanOption.invoke(values, name);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        public @Nullable String string(String name) {
            try {
                return (String) stringOption.invoke(values, name);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    @Override
    public void handNormalMaps(Class<?> type, Function<Object, @Nullable Object> normals) {
        IrisNormalMaps.register(type, normals);
    }

    @Override
    public int beginEntity(EntityType<?> type) {
        return packOn() ? IrisEntityId.begin(type) : NO_ENTITY;
    }

    @Override
    public void endEntity(int before) {
        IrisEntityId.end(before);
    }

    /** For {@code /livinghorizon lod}. */
    @Override
    public String status() {
        link();
        return status.describe();
    }
}
