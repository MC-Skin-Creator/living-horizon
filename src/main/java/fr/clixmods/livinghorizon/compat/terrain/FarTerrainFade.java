package fr.clixmods.livinghorizon.compat.terrain;

import fr.clixmods.livinghorizon.compat.terrain.depth.FarDepth;
import fr.clixmods.livinghorizon.render.DepthFar;

/**
 * A far-terrain mod that fades its terrain over the game's picture, taking anything drawn past
 * the render distance for terrain left over: {@link FarDepth#beforeFade()} keeps our figures
 * out of it.
 */
public interface FarTerrainFade {
    /** Whether it fades this frame. */
    boolean active();

    /**
     * The depth its fade takes for sky in the game's picture, and leaves alone. The game's own, unless that
     * version reads the game's depth another way: our figures are then given this while it runs, and
     * otherwise a depth in front of where it starts.
     */
    default float empty() {
        return gameSky();
    }

    /** Whether a fade that takes {@code empty} for sky reads the game's depth another way than the game lays it out. */
    static boolean misreads(float empty) {
        return empty != gameSky();
    }

    /** The depth of the game's sky this frame. */
    static float gameSky() {
        return DepthFar.reversed() ? 0.0f : 1.0f;
    }

    /** A hook into its renderer says the fade is about to run, for its line in {@code /livinghorizon lod}. */
    default void hooked() {
    }
}
