package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.track.MobFlight;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/**
 * The copies of remembered mobs: made from their saved data, in no world, and never ticked. What a
 * mod sets in its mobs' tick, or sends from its server, a copy never gets: the most common reason
 * another mod's mob looks wrong far away.
 */
interface CopyCompat extends CreatureCompat {
    /** How a remembered mob of this type id flies far away; null for one of another mod, or that walks. Any thread. */
    default @Nullable MobFlight flight(String type) {
        return null;
    }

    /** Makes the copy of a remembered mob of this type id ready to be drawn as its mod draws it, once, as it is made. */
    default void prepareCopy(String type, Entity copy) {
    }

    /**
     * One tick of a copy's animation, which its mod would play from the tick a copy never runs:
     * {@code moving} as it walks. Every tick its animation moves it, and once as it comes to rest.
     */
    default void animate(Entity copy, boolean moving) {
    }
}
