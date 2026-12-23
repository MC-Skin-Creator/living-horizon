package fr.clixmods.livinghorizon.compat.mob.mod;

import fr.clixmods.livinghorizon.compat.mob.MobDrawCompat;
import fr.clixmods.livinghorizon.compat.mob.ReflectiveMobCompat;

import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/**
 * FAUNA Engine (Book of Dragons' engine, Forge 1.20.1 and NeoForge 1.21.1) draws its creatures
 * itself, on the GPU: between the loader's "after sky" and "after entities" stages it only queues
 * them, and draws the queue at "after entities", with the matrices noted when queued. That stage
 * comes after the far terrain's depth is taken back, so a far dragon the mod drew there showed
 * through Voxy's and Distant Horizons' hills (issue #439). Around each figure the mod draws, the
 * engine is told it is outside that pass: the figure is drawn at once, where the depth it needs is
 * in place. The creatures the game draws itself are queued as before.
 */
public final class FaunaEngineMobCompat extends ReflectiveMobCompat implements MobDrawCompat {
    static final String BATCHES = "net.magister.liberanimalium.render.gpu.SpeciesBatches";

    /** {@code SpeciesBatches.entityPass}, read and written: whether the engine queues what it is asked to draw. */
    private @Nullable MethodHandle queueing, setQueueing;
    private final Runnable queueAgain = this::queueAgain;
    private final String batches;

    public FaunaEngineMobCompat() {
        this(BATCHES);
    }

    /** With another class in the engine's place, for the tests. */
    FaunaEngineMobCompat(String batches) {
        super("FAUNA Engine", "far dragons drawn as models may show through the far terrain");
        this.batches = batches;
    }

    @Override
    protected boolean link() throws ReflectiveOperationException {
        Field field = Class.forName(batches).getDeclaredField("entityPass");
        if (field.getType() != boolean.class || !Modifier.isStatic(field.getModifiers())) {
            throw new NoSuchFieldException("entityPass is not a static boolean");
        }
        field.setAccessible(true);
        MethodHandles.Lookup lookup = MethodHandles.lookup();
        queueing = lookup.unreflectGetter(field);
        setQueueing = lookup.unreflectSetter(field);
        return true;
    }

    /** Told around every figure: its flag is not about one kind of entity. */
    @Override
    public boolean covers(Class<?> type) {
        return false;
    }

    /** Draws at once until the figure is drawn, then queues again; nothing while it was not queueing. */
    @Override
    public @Nullable Runnable drawing(Object state, int light) {
        if (!ready()) return null;
        try {
            if (!(boolean) queueing.invokeExact()) return null;
            setQueueing.invokeExact(false);
            return queueAgain;
        } catch (Throwable error) {
            fail(error);
            return null;
        }
    }

    private void queueAgain() {
        try {
            setQueueing.invokeExact(true);
        } catch (Throwable error) {
            fail(error);
        }
    }
}
