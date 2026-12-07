package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.track.MobFlight;
import net.minecraft.nbt.CompoundTag;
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

    /**
     * Adds to the data a copy will be made from, {@code tag}, what its mod's own save leaves out on
     * the client, read from the live entity. Render thread.
     */
    default void saved(Entity entity, CompoundTag tag) {
    }

    /** Gives a copy just loaded from {@code tag} what its mod's own load threw away on the client. Render thread. */
    default void loaded(Entity copy, CompoundTag tag) {
    }

    /**
     * How the copy of a remembered mob flies far away, whatever its kind, once it was
     * {@link #prepareCopy made ready}: one left in the air; null for one that walks. Every tick of
     * every copy it covers.
     */
    default @Nullable MobFlight copyFlight(Entity copy) {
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
