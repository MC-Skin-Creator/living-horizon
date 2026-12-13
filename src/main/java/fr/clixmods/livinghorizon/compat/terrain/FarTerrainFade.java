package fr.clixmods.livinghorizon.compat.terrain;

import fr.clixmods.livinghorizon.compat.terrain.depth.FarDepth;

/**
 * A far-terrain mod that fades its terrain over the game's picture, taking anything drawn past
 * the render distance for terrain left over: {@link FarDepth#beforeFade()} keeps our figures
 * out of it.
 */
public interface FarTerrainFade {
    /** Whether it fades this frame. */
    boolean active();

    /** A hook into its renderer says the fade is about to run, for its line in {@code /livinghorizon lod}. */
    default void hooked() {
    }
}
