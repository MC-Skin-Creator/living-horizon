package fr.clixmods.livinghorizon.compat.mob;

import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/**
 * A figure drawn by the mod rather than by the game: through its renderer, outside the game's own
 * draw of an entity, so that another mod's hooks on that draw never run. In the order of a frame:
 * whether the mod may draw the entity at all, that it draws it, each figure drawn, and the end of
 * the batch.
 */
public interface MobDrawCompat extends MobCompat {
    /** Whether the game alone may draw this entity, never the mod far away: its mod places it itself, or hides it. */
    default boolean leftToGame(Entity entity) {
        return false;
    }

    /** The mod draws this live entity this frame, in the game's place: told as the game's own draw tells it. */
    default void drawn(Entity entity) {
    }

    /**
     * A figure is about to be drawn through its renderer, from this state (the entity's stand-in
     * before 1.21.2), in this light: told to its mod as the game's draw would tell it. Gives back
     * what undoes it once drawn, or null. Before 1.21.9 only, where the mod draws figures that way.
     */
    default @Nullable Runnable drawing(Object state, int light) {
        return null;
    }

    /**
     * Whether the figure its mod is animating right now is one the mod draws seated, which the entity
     * does not say (it rides nothing the game knows of): asked by its mod as it reads whether the
     * entity rides. Any true wins.
     */
    default boolean animatesSeated() {
        return false;
    }

    /**
     * Draws now what its mod queued to draw later, with the target and matrices in use: after each
     * view of a picture is baked, and after the far figures, before the far terrain's depth is
     * taken back.
     */
    default void drawDeferred() {
    }
}
