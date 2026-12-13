package fr.clixmods.livinghorizon.compat.shader;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import it.unimi.dsi.fastutil.objects.Object2IntFunction;
import net.minecraft.world.entity.EntityType;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Tells Iris which mob a picture stands for while it is handed to the game, as Iris notes it itself
 * for a mob the game draws: a shader pack lights some kinds up by that number (a blaze, an allay;
 * its {@code entity.properties}), and a picture drawn without one stayed dark. Only what is noted
 * for our own figures changes, and it is put back right after.
 *
 * <p>Iris's own classes, not its public API: reached by reflection, and nothing happens without them.
 */
public final class IrisEntityId {
    /** No kind told: nothing to put back. */
    public static final int NONE = Integer.MIN_VALUE;

    private static boolean linked, failed;
    /** {@code CapturedRenderingState}: the number of the entity being drawn. */
    private static @Nullable Object captured;
    private static @Nullable Method current, set;
    /** {@code WorldRenderingSettings}: the pack's numbers, by {@code NamespacedId}. */
    private static @Nullable Object settings;
    private static @Nullable Method ids;
    private static @Nullable Constructor<?> name;
    private static final Map<EntityType<?>, Object> NAMES = new IdentityHashMap<>();

    private IrisEntityId() {
    }

    private static void link() {
        linked = true;
        if (!ShaderPipelines.iris().installed()) return;
        try {
            Class<?> state = Class.forName("net.irisshaders.iris.uniforms.CapturedRenderingState");
            Class<?> world = Class.forName("net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings");
            current = state.getMethod("getCurrentRenderedEntity");
            set = state.getMethod("setCurrentEntity", int.class);
            ids = world.getMethod("getEntityIds");
            name = Class.forName("net.irisshaders.iris.shaderpack.materialmap.NamespacedId").getConstructor(String.class, String.class);
            settings = world.getField("INSTANCE").get(null);
            captured = state.getField("INSTANCE").get(null);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    private static void fail(Throwable e) {
        failed = true;
        LivingHorizonClient.LOGGER.warn("Iris found, but not the version this mod knows: shader packs do not light up simplified blazes and allays", e);
    }

    /** From now on what is drawn is a {@code type}; what to hand {@link #end}, {@link #NONE} without a shader pack. */
    public static int begin(EntityType<?> type) {
        if (failed || !ShaderPacks.packPrograms()) return NONE;
        if (!linked) link();
        if (captured == null) return NONE;
        try {
            if (!(ids.invoke(settings) instanceof Object2IntFunction<?> numbers)) return NONE;
            Object known = NAMES.get(type);
            if (known == null) {
                String[] id = EntityType.getKey(type).toString().split(":", 2);
                NAMES.put(type, known = name.newInstance(id[0], id[1]));
            }
            int before = (int) current.invoke(captured);
            set.invoke(captured, numbers.getInt(known));
            return before;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail(e);
            return NONE;
        }
    }

    /** Puts back what {@link #begin} found. */
    public static void end(int before) {
        if (before == NONE || captured == null) return;
        try {
            set.invoke(captured, before);
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
    }
}
