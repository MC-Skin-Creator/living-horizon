package fr.clixmods.livinghorizon.compat.mob;

import fr.clixmods.livinghorizon.track.RestingPuppet;

/**
 * The tick of a player who logged off, whose puppet is never added to the level and lives by a
 * tick of its own: the hooks a mod would get from the level around it.
 */
public interface OfflinePlayerTickCompat extends MobCompat {
    /** At the head of its tick, before it moves or keeps its old position. */
    default void beforePuppetTick(RestingPuppet puppet) {
    }

    /** At every end of its tick. */
    default void afterPuppetTick(RestingPuppet puppet) {
    }
}
