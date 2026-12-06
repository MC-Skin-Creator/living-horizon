package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.platform.Platform;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import org.jspecify.annotations.Nullable;

/**
 * FAUNA Engine (Book of Dragons' engine, Forge 1.20.1 and NeoForge 1.21.1) draws its creatures
 * itself, on the GPU: between the loader's "after sky" and "after entities" stages it only
 * queues them, and draws the queue at "after entities", with the matrices noted when queued.
 * That stage comes after the far terrain's depth is taken back, so a far dragon the mod drew
 * there showed through Voxy's and Distant Horizons' hills (issue #439). While the mod draws its
 * own figures, the engine is told it is outside that pass: they are drawn at once, where the
 * depth they need is in place. The creatures the game draws itself are queued as before.
 * Reached by reflection; any failure turns this off.
 */
public final class FaunaEngine {
    private static final String BATCHES = "net.magister.liberanimalium.render.gpu.SpeciesBatches";
    private static final Runnable NOTHING = () -> {
    };

    /** {@code SpeciesBatches.entityPass}: whether the engine queues what it is asked to draw. */
    private static @Nullable Field queueing;
    private static boolean looked;

    private FaunaEngine() {
    }

    /**
     * Has the engine draw at once until the returned task runs, which puts it back as it was.
     * Nothing to put back when the engine is absent or was not queueing.
     */
    public static Runnable drawingNow() {
        if (!looked) find();
        return drawingNow(queueing);
    }

    /** {@link #drawingNow()} for that flag, null when it is not known. */
    static Runnable drawingNow(@Nullable Field flag) {
        if (flag == null) return NOTHING;
        try {
            if (!flag.getBoolean(null)) return NOTHING;
            flag.setBoolean(null, false);
            return () -> {
                try {
                    flag.setBoolean(null, true);
                } catch (IllegalAccessException | RuntimeException error) {
                    failed(error);
                }
            };
        } catch (IllegalAccessException | RuntimeException error) {
            failed(error);
            return NOTHING;
        }
    }

    private static void find() {
        looked = true;
        if (!Platform.isModLoaded("faunaengine")) return;
        try {
            queueing = flag(Class.forName(BATCHES));
        } catch (ReflectiveOperationException | RuntimeException error) {
            failed(error);
        }
    }

    /** The engine's flag in that class, made writable. */
    static Field flag(Class<?> batches) throws NoSuchFieldException {
        Field field = batches.getDeclaredField("entityPass");
        if (field.getType() != boolean.class || !Modifier.isStatic(field.getModifiers())) {
            throw new NoSuchFieldException("entityPass is not a static boolean");
        }
        field.setAccessible(true);
        return field;
    }

    private static void failed(Throwable error) {
        LivingHorizonClient.LOGGER.warn("FAUNA Engine found, but not the version this mod knows", error);
        queueing = null;
    }
}
