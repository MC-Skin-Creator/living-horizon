package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.compat.InstalledMod;
import fr.clixmods.livinghorizon.compat.VersionTable;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * How Voxy hands over its renderer, and the world it draws through it: for its depth
 * ({@link VoxyDepth}) and its world ({@link VoxyWorld}).
 */
abstract class VoxyRenderer {
    static final VersionTable<VoxyRenderer> VERSIONS = VersionTable.<VoxyRenderer>of("renderer")
            // The same method, its class renamed.
            .from("0.2.17", mod -> new ByItself(mod.find(VoxyLink.CORE + "IVoxyRenderSystemHolder")))
            .from("0.2.7", mod -> new ByItself(mod.find(VoxyLink.CORE + "IGetVoxyRenderSystem")))
            .from("0.2.4", mod -> {
                Method getter = mod.find(VoxyLink.CORE + "IGetVoxyRenderSystem").getMethod("getVoxyRenderSystem");
                return new ByTheGame(getter, called(getter.getReturnType(), "getEngine"));
            })
            .from("0.2.0", mod -> {
                Method getter = mod.find(VoxyLink.CORE + "IGetVoxyRenderSystem").getMethod("getVoxyRenderSystem");
                return new ByTheGame(getter, field(getter.getReturnType(), "worldIn"));
            })
            .older(mod -> {
                Method getter = mod.find(VoxyLink.CORE + "IGetVoxelCore").getMethod("getVoxelCore");
                return new ByTheGame(getter, called(getter.getReturnType(), "getWorldEngine"));
            });

    private final MethodHandle world;

    private VoxyRenderer(MethodHandle world) {
        // Erased to Object so that invokeExact works without Voxy's classes in sight.
        this.world = world.asType(MethodType.methodType(Object.class, Object.class));
    }

    /** Its renderer now, or null while it renders nothing. */
    final @Nullable Object now() throws Throwable {
        return renderer(Minecraft.getInstance().levelRenderer);
    }

    /** {@link #now}, given the game's level renderer. */
    abstract @Nullable Object renderer(Object levelRenderer) throws Throwable;

    /** The world a renderer draws. */
    final @Nullable Object world(Object renderer) throws Throwable {
        return (Object) world.invokeExact(renderer);
    }

    private static MethodHandle called(Class<?> type, String getter) throws ReflectiveOperationException {
        return MethodHandles.publicLookup().unreflect(type.getMethod(getter));
    }

    private static MethodHandle field(Class<?> type, String name) throws ReflectiveOperationException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return MethodHandles.lookup().unreflectGetter(field);
    }

    /** A static method of its own gives it. */
    private static final class ByItself extends VoxyRenderer {
        private final MethodHandle renderer;

        ByItself(Class<?> holder) throws ReflectiveOperationException {
            this(holder.getMethod("getNullable"));
        }

        private ByItself(Method getter) throws ReflectiveOperationException {
            super(called(getter.getReturnType(), "getEngine"));
            renderer = MethodHandles.publicLookup().unreflect(getter).asType(MethodType.methodType(Object.class));
        }

        @Override
        @Nullable Object renderer(Object levelRenderer) throws Throwable {
            return (Object) renderer.invokeExact();
        }
    }

    /** The game's level renderer, which Voxy makes one of its holders, gives it. */
    private static final class ByTheGame extends VoxyRenderer {
        private final MethodHandle renderer;

        ByTheGame(Method getter, MethodHandle world) throws ReflectiveOperationException {
            super(world);
            renderer = MethodHandles.publicLookup().unreflect(getter).asType(MethodType.methodType(Object.class, Object.class));
        }

        @Override
        @Nullable Object renderer(Object levelRenderer) throws Throwable {
            return (Object) renderer.invokeExact(levelRenderer);
        }
    }
}
