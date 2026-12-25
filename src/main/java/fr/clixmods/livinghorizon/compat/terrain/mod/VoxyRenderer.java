package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.compat.Links;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.Supplier;

/**
 * How the Voxy installed hands over its renderer, and its world through it: one place to follow its
 * renames, for the depth ({@link VoxyLink}) and the world ({@link VoxyWorld}).
 *
 * <ul>
 * <li>from 0.2.17, {@code IVoxyRenderSystemHolder.getNullable()}; from 0.2.7, the same on
 * {@code IGetVoxyRenderSystem};</li>
 * <li>before, {@code IGetVoxyRenderSystem} has no such method: the game's level renderer is one, and
 * gives it; and until 0.2.2 the renderer keeps its world in a field alone;</li>
 * <li>in 0.1 (Minecraft 1.20.4) the renderer is {@code VoxelCore}, the level renderer an
 * {@code IGetVoxelCore}.</li>
 * </ul>
 */
final class VoxyRenderer {
    private static final String CORE = "me.cortex.voxy.client.core.";
    /** The class of its renderer. */
    final Class<?> type;
    /** The class of its world. */
    final Class<?> worldType;
    /** Whether it is handed over by the level renderer, not by a static method: a Voxy before 0.2.7. */
    final boolean early;
    private final MethodHandle renderer, world;

    private VoxyRenderer(Class<?> type, boolean early, MethodHandle renderer, MethodHandle world) {
        this.type = type;
        this.worldType = world.type().returnType();
        this.early = early;
        // Erased to Object so that invokeExact works without Voxy's classes in sight.
        this.renderer = renderer.asType(MethodType.methodType(Object.class));
        this.world = world.asType(MethodType.methodType(Object.class, Object.class));
    }

    static VoxyRenderer find() throws ReflectiveOperationException {
        for (String holder : new String[]{"IVoxyRenderSystemHolder", "IGetVoxyRenderSystem", "IGetVoxelCore"}) {
            Class<?> found = Links.optionalClass(CORE + holder);
            if (found != null) return of(found, () -> Minecraft.getInstance().levelRenderer);
        }
        throw new ClassNotFoundException(CORE + "IVoxyRenderSystemHolder, nor the names it had before");
    }

    /** From the class that hands the renderer over; {@code levelRenderer} is one of them before 0.2.7. */
    static VoxyRenderer of(Class<?> holder, Supplier<@Nullable Object> levelRenderer) throws ReflectiveOperationException {
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        Method given = Links.optionalMethod(holder, "getNullable");
        if (given != null) return new VoxyRenderer(given.getReturnType(), false, lookup.unreflect(given), world(given.getReturnType()));
        Method getter = Links.firstMethod(holder, "getVoxyRenderSystem", "getVoxelCore");
        if (getter == null) throw new NoSuchMethodException(holder.getName() + " hands no renderer over");
        MethodHandle holding = MethodHandles.lookup().findVirtual(Supplier.class, "get", MethodType.methodType(Object.class)).bindTo(levelRenderer);
        MethodHandle from = lookup.unreflect(getter).asType(MethodType.methodType(Object.class, Object.class));
        return new VoxyRenderer(getter.getReturnType(), true, MethodHandles.filterReturnValue(holding, from), world(getter.getReturnType()));
    }

    /** Its world: {@code getEngine()}, {@code getWorldEngine()} in 0.1, a field between the two. */
    private static MethodHandle world(Class<?> type) throws ReflectiveOperationException {
        Method getter = Links.firstMethod(type, "getEngine", "getWorldEngine");
        if (getter != null) return MethodHandles.publicLookup().unreflect(getter);
        Field field = type.getDeclaredField("worldIn");
        field.setAccessible(true);
        return MethodHandles.lookup().unreflectGetter(field);
    }

    /** Its renderer now, or null while it renders nothing. */
    @Nullable Object renderer() throws Throwable {
        return (Object) renderer.invokeExact();
    }

    /** The world that renderer draws. */
    @Nullable Object world(Object from) throws Throwable {
        return (Object) world.invokeExact(from);
    }
}
