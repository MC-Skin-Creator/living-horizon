package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Entity Culling (tr7zw) gives an entity a shorter tick while the game does not draw it: it
 * holds every entity out of view until the game's own draw says otherwise. That tick moves a
 * mob's head without its angle of the tick before, so a mob the mod draws in the game's
 * place had its head swing between an old angle and the new one every tick (issue #184).
 * The mod says so for the entities it draws, as the game's draw does. Reached by reflection,
 * so that the mod loads without it; any failure turns this off.
 */
final class EntityCulling implements CreatureCompat {
    private @Nullable Class<?> cullable;
    private volatile @Nullable MethodHandle setOutOfCamera;
    private volatile boolean looked;

    @Override
    public boolean covers(Class<?> type) {
        if (!looked) find();
        Class<?> found = cullable;
        return found != null && found.isAssignableFrom(type);
    }

    /** The entity is drawn this frame: Entity Culling ticks it in full at the next tick. */
    @Override
    public void drawn(Entity entity) {
        if (!looked) find();
        MethodHandle handle = setOutOfCamera;
        Class<?> type = cullable;
        if (handle == null || type == null || !type.isInstance(entity)) return;
        try {
            handle.invoke(entity, false);
        } catch (Throwable error) {
            LivingHorizonClient.LOGGER.warn("Entity Culling found, but not the version this mod knows", error);
            setOutOfCamera = null;
        }
    }

    private synchronized void find() {
        if (looked) return;
        try {
            cullable = Class.forName("dev.tr7zw.entityculling.access.Cullable");
            setOutOfCamera = MethodHandles.publicLookup().findVirtual(cullable, "setOutOfCamera",
                    MethodType.methodType(void.class, boolean.class));
        } catch (ReflectiveOperationException | LinkageError error) {
            LivingHorizonClient.LOGGER.warn("Entity Culling found, but not the version this mod knows", error);
        } finally {
            looked = true;
        }
    }
}
