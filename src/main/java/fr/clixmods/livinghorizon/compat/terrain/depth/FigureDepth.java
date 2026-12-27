package fr.clixmods.livinghorizon.compat.terrain.depth;

/**
 * Our far figures written into a far-terrain mod's own depth, after the entities, where a shader
 * pack reads that depth past the game's (for its shadows there): only the pixels where one of our
 * figures was just drawn, never a pixel more ({@code optVoxyShadows} turns it off).
 */
public interface FigureDepth {
    /** Whether a shader pack reads the mod's own depth this frame. Asked of the merged mod only. */
    boolean wanted() throws ReflectiveOperationException;

    /** Writes them, from the frame's copies before and after the entities. */
    void write(MergeFrame frame) throws ReflectiveOperationException;
}
