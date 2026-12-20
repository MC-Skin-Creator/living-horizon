package fr.clixmods.livinghorizon.compat.terrain.depth;

import fr.clixmods.livinghorizon.compat.terrain.mod.DistantHorizonsFrame;

import org.jspecify.annotations.Nullable;

/**
 * A far-terrain mod's depth as the game's own GPU device reads it ({@code FarDepthGpu}): with
 * Vulkan, and with OpenGL where straight OpenGL calls in the world's pass leave smears.
 */
public interface GpuDepth {
    /** Whether the far terrain's depth should go through the game's device with OpenGL too: see {@link FarDepth#gpuPath()}. */
    boolean preferred();

    /** Whether it has a depth the game's device can read this frame. */
    boolean ready();

    /** Its depth this frame as the game's texture view, and the projection it is made with; null with {@link #why()}. */
    @Nullable DistantHorizonsFrame read();

    /** Why {@link #read()} had nothing. */
    String why();
}
