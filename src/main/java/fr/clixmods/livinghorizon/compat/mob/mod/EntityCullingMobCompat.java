package fr.clixmods.livinghorizon.compat.mob.mod;

import fr.clixmods.livinghorizon.compat.mob.MobDrawCompat;
import fr.clixmods.livinghorizon.compat.mob.ReflectiveMobCompat;

import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Entity Culling (tr7zw) gives an entity a shorter tick while the game does not draw it: it
 * holds every entity out of view until the game's own draw says otherwise. That tick moves a
 * mob's head without its angle of the tick before, and never its body, so a mob the mod draws
 * in the game's place had its head swing between an old angle and the new one every tick
 * (issue #184), and its picture kept facing where it had faced.
 * The mod says so for the entities it draws, as the game's draw does.
 */
public final class EntityCullingMobCompat extends ReflectiveMobCompat implements MobDrawCompat {
    private @Nullable MethodHandle setOutOfCamera;

    public EntityCullingMobCompat() {
        super("Entity Culling", "");
    }

    @Override
    protected boolean link() throws ReflectiveOperationException {
        Class<?> cullable = Class.forName("dev.tr7zw.entityculling.access.Cullable");
        setOutOfCamera = MethodHandles.publicLookup().findVirtual(cullable, "setOutOfCamera",
                MethodType.methodType(void.class, boolean.class));
        cover(cullable);
        return true;
    }

    /** The entity is drawn this frame: Entity Culling ticks it in full at the next tick. */
    @Override
    public void drawn(Entity entity) {
        if (!working()) return;
        MethodHandle handle = setOutOfCamera;
        if (handle == null) return;
        try {
            handle.invoke(entity, false);
        } catch (Throwable error) {
            fail(error);
        }
    }
}
