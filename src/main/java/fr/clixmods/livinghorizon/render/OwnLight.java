package fr.clixmods.livinghorizon.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * The kinds that give themselves light: a blaze, an allay or a magma cube is as bright at midnight
 * as at noon, because its renderer answers for the light it stands in. A model drawn by its
 * renderer gets it; a picture, or a copy lit by the mod, has to ask.
 */
public final class OwnLight {
    /** Whether each kind's renderer answers for its light: few do, and the others are never asked again. */
    private static final Map<EntityType<?>, Boolean> KINDS = new IdentityHashMap<>();

    private OwnLight() {
    }

    /** Whether this entity's renderer gives it light of its own. On the render thread. */
    public static boolean has(Entity entity) {
        Boolean known = KINDS.get(entity.getType());
        if (known != null) return known;
        boolean own = answers(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity).getClass(), EntityRenderer.class);
        KINDS.put(entity.getType(), own);
        return own;
    }

    /** {@link #has}, for a kind already asked of: false for one never met. */
    static boolean known(EntityType<?> type) {
        return KINDS.getOrDefault(type, false);
    }

    /**
     * Whether a renderer class, or one between it and {@code base}, declares a light level of its
     * own ({@code getBlockLightLevel}): found by its shape, its name being the loader's.
     */
    static boolean answers(Class<?> renderer, Class<?> base) {
        try {
            for (Class<?> type = renderer; type != null && type != base; type = type.getSuperclass()) {
                for (Method method : type.getDeclaredMethods()) {
                    Class<?>[] takes = method.getParameterTypes();
                    if (method.getReturnType() == int.class && !Modifier.isStatic(method.getModifiers()) && takes.length == 2
                            && Entity.class.isAssignableFrom(takes[0]) && takes[1] == BlockPos.class) return true;
                }
            }
        } catch (LinkageError e) {
            // A renderer naming a class of a mod that is not there: lit as any other.
        }
        return false;
    }
}
