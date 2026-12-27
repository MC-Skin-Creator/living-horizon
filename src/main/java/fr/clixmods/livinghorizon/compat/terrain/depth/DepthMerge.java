package fr.clixmods.livinghorizon.compat.terrain.depth;

import fr.clixmods.livinghorizon.compat.gl.GlState;
import fr.clixmods.livinghorizon.compat.shader.ShaderPacks;

import org.jspecify.annotations.Nullable;

/**
 * A far-terrain mod's depth written into the game's around the entities, and given back after by
 * {@link FarDepth}. The merge is done through the {@link MergeFrame} it is handed, never through
 * {@link FarDepth} itself.
 */
public interface DepthMerge {
    /**
     * Whether it has a depth to merge this frame: {@link #merge} would try. Asked once a frame
     * ({@link FarDepth#noteView}), never per figure: a cached answer, no reflection.
     */
    boolean usable();

    /**
     * The GL state its {@link #merge} touches, as {@link GlState#needs}: the bracket around the
     * merge and the occlusion test saves that much, and a step asking for more throws.
     */
    default int glSave() {
        return GlState.needs(1, GlState.SCISSOR_BOX);
    }

    /**
     * Writes its far terrain's depth into the game's, for the solid step or for the translucent
     * one ({@code late}): {@link MergeFrame#useTarget}, {@link MergeFrame#begin}, its own drawing,
     * {@link MergeFrame#written}. False where it did not, the reason given to {@link MergeFrame#skip}.
     */
    boolean merge(MergeFrame frame, boolean late) throws ReflectiveOperationException;

    /**
     * How much of the depth texture, {@code w} by {@code h}, the world is drawn to this frame,
     * from its bottom left corner, into {@code size}: a shader pack's render scale, which a mod
     * may know better than Iris (when the pack tells the mod itself).
     */
    default void picture(int w, int h, int[] size) throws ReflectiveOperationException {
        packScaled(w, h, size);
    }

    /** {@code w} by {@code h} under the shader pack's render scale, as Iris gives it. */
    static void packScaled(int w, int h, int[] size) {
        float fraction = ShaderPacks.renderScale();
        size[0] = Math.round(w * fraction);
        size[1] = Math.round(h * fraction);
    }

    /**
     * A hook into the mod's renderer says it is about to draw its terrain into whatever is bound
     * ({@link FarDepth#noteTarget()}); {@code chosen} when this is the merge of the frame.
     */
    default void beforeTerrain(boolean chosen) {
    }

    /** The game's depth texture was made again (the window resized): what was noted of it is stale. */
    default void depthChanged() {
    }

    /** Whether its depth was ever worked with this session, for {@link FarDepth#state()}. */
    default boolean started() {
        return false;
    }

    /** Compiles and deletes the OpenGL programs only it uses, throwing at the first that fails: for the game tests. */
    default void compile() {
    }

    /** Our far figures written into its own depth too, or null where nothing reads its depth. */
    default @Nullable FigureDepth figures() {
        return null;
    }

    /** Its depth through the game's own GPU device ({@code FarDepthGpu}), or null where it has none. */
    default @Nullable GpuDepth gpu() {
        return null;
    }
}
