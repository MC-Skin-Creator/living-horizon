package fr.clixmods.livinghorizon.compat.mob;

import net.minecraft.world.entity.Entity;

/**
 * What tells two pictures (impostors) apart, beyond what the game's synched values show: a look its
 * mod picks from what no value says, a model of several, and how the figure is pictured. Each part
 * goes into the picture's key at a place of its own, so that a sheet kept on disk is found again.
 */
public interface LookCompat extends CreatureCompat {
    /** Whether its picture is taken from several heights, as a flyer seen from below often is. Any true wins. */
    default boolean picturedFromHeights(Entity entity) {
        return false;
    }

    /** A number that changes with the look its mod gives this entity, 0 for none. The first not 0 wins. */
    default int lookHash(Entity entity) {
        return 0;
    }

    /** Which of its models its mod gives this entity, when it gives its kind several: 0 for the only one. The first not 0 wins. */
    default int modelVariant(Entity entity) {
        return 0;
    }

    /** Resource packs were reloaded: what was learnt of their models is out of date. */
    default void reloaded() {
    }
}
