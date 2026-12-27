package fr.clixmods.livinghorizon.compat.terrain.depth;

import org.joml.Matrix4fc;

/**
 * What a {@link DepthMerge} is handed by {@link FarDepth} for this frame: the framebuffer it
 * draws into, the copies made around its merge, the part of the picture worked on and the shared
 * full-screen triangle. Everything here is the render thread's, for the time of one merge.
 */
public interface MergeFrame {
    /** Our own framebuffer around the game's depth texture, attached again just now; 0 when there is none. */
    int ownTarget();

    /**
     * The framebuffer the merge draws into, and its depth texture: ours, or the mod's own, whose
     * depth attachment must be a texture. False, the reason noted, where there is none or it has
     * no size.
     */
    boolean useTarget(int framebuffer);

    /** The framebuffer of this frame's merge, kept for its translucent step. */
    int target();

    int targetWidth();

    int targetHeight();

    /**
     * The merge starts: the copies are made at the target's size, the picture noted (at most
     * {@code pictureW} by {@code pictureH}), the part worked on worked out (the solid step only),
     * and the depth saved as it is. Returns the copy it was saved to.
     */
    int begin(boolean late, int pictureW, int pictureH) throws ReflectiveOperationException;

    /** The far terrain's depth was drawn in: it is copied for the restore. True. */
    boolean written(boolean late);

    /** Nothing merged this frame, and why. False. */
    boolean skip(String why);

    /** The mod writes its depth into the game's itself this frame: nothing to merge. False. */
    boolean notNeeded();

    /** How much of the depth texture the world is drawn to this frame. */
    int pictureWidth();

    int pictureHeight();

    /** This frame's view-projection, relative to the camera, as the world is drawn. */
    Matrix4fc viewProjection();

    /** Draws only inside this frame's part of the texture. */
    void scissor();

    /** Whether this frame works on less than all of the texture. */
    boolean partial();

    /** Scissors to a rectangle held to this frame's part of the copies; false where nothing is left. */
    boolean scissorWithin(int x, int y, int w, int h);

    /** A merge wrote outside the scissor once: from the next frame on, all of the texture is worked on. */
    boolean unscissored();

    void unscissor();

    /** The rectangles our far figures cover on a picture {@code w} by {@code h}. */
    int figureRectangles(int[] rectangles, int w, int h);

    /** The copies of the solid step, before and after the entities. */
    int writtenCopy();

    int drawnCopy();

    /** The shared vertex array of the screen-filling triangles. */
    int vertexArray();

    /** A framebuffer of our own around a depth texture: see {@link FarDepth#attachDepth}. */
    int attachDepth(int framebuffer, int depth);
}
