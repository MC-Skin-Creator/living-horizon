package fr.clixmods.livinghorizon.compat.terrain;

import fr.clixmods.livinghorizon.compat.terrain.depth.DepthMerge;
import fr.clixmods.livinghorizon.compat.terrain.depth.FarDepth;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorld;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorldSource;

import org.jspecify.annotations.Nullable;

/**
 * One mod that draws terrain past the render distance, as Living Horizon knows it: its name, its
 * line in {@code /livinghorizon lod}, the reader of its world, and what it can do, each a
 * capability of its own that the mod has or not:
 *
 * <ul>
 *   <li>{@link #depth()}: its far terrain's depth merged under the entities ({@link DepthMerge});</li>
 *   <li>{@link #fade()}: it fades its terrain over the game's picture ({@link FarTerrainFade});</li>
 *   <li>{@link #fog()}: it changes the fog the entities get ({@link FarTerrainFog}).</li>
 * </ul>
 *
 * <p>{@link FarTerrainMods} holds them in order; {@link FarDepth} and {@link FarFog} only ever see
 * these interfaces, never a mod. An adapter reaches its mod through its {@code *Link} classes, by
 * reflection only: the mod loads with any of them or none. Only the client loads an adapter.
 */
public interface FarTerrainMod {
    /** Its mod, as {@code /livinghorizon lod} names it. */
    String name();

    /** Linked or not, its fallbacks and its hooks' counts, for {@code /livinghorizon lod}. */
    String status();

    /** The reader of its world, for {@link FarWorld}. */
    FarWorldSource source();

    /**
     * Why its depth is of no use this frame, where it has something to say (installed but too
     * old, most often, or a terrain that needs no merge); null otherwise, and the next mod of the
     * list is asked.
     */
    default @Nullable String whyNot() {
        return null;
    }

    /** Its depth merge, or null where its terrain needs none (drawn into the game's depth, or after the entities). */
    default @Nullable DepthMerge depth() {
        return null;
    }

    /** Its fade over the game's picture, or null where it has none. */
    default @Nullable FarTerrainFade fade() {
        return null;
    }

    /** Its fog on the world's entities, or null where it never changes theirs. */
    default @Nullable FarTerrainFog fog() {
        return null;
    }
}
