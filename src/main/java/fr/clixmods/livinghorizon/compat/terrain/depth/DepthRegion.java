package fr.clixmods.livinghorizon.compat.terrain.depth;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.render.DepthMath;
import org.joml.Matrix4fc;
import org.lwjgl.opengl.GL11C;

/**
 * Where on the picture the far terrain's depth is worked on this frame: what is drawn past the
 * render distance hands its place over ({@link #figure}, {@link #around}, or
 * {@link #neededAnywhere()} with none), and the copies and passes of {@link FarDepth} are held to
 * one rectangle round all of it ({@link #region}, {@code optDepthRegion}, <i>Local Far Depth</i>).
 * Outside it the game's depth is never written, so there is nothing to put back. The render
 * thread only.
 */
final class DepthRegion {
    /** Pixels added round the figures' rectangle: a model outgrows its sphere a little (a tail, a wing). */
    private static final int REGION_MARGIN = 8;
    /** Past this share of the picture, all of the texture is worked on: a rectangle saves little then. */
    private static final float REGION_MOST = 0.75f;
    /** Past this many spheres in a frame, all of the texture is worked on. */
    private static final int SPHERES_MAX = 8192;

    /** Something is drawn past the render distance this frame, where the far terrain could hide it. */
    private static boolean needed;
    /** Something is drawn past the render distance this frame whose place on screen is not known. */
    private static boolean anywhere;
    /**
     * The part of the depth texture this frame's copies and passes cover, from its bottom left
     * corner: {@code x, y, width, height}. See {@link #region}.
     */
    private static final int[] REGION = new int[4];
    private static final int[] BOUNDS = new int[4], NEAR_BOUNDS = new int[4];
    /** The size of the texture the region was worked out for. */
    private static int width, height;
    /** This frame works on all of the texture: see {@link #region}. */
    private static boolean whole;
    /** Every figure of this frame was handed over before the entities are drawn: see {@link #figuresKnown()}. */
    private static boolean figuresKnown;
    /** Our figures drawn past the render distance this frame: a sphere each, around the camera. */
    private static float[] figuresAt = new float[4 * 512];
    private static int figures;
    /** Something else the far terrain's depth must cover this frame: a sphere each, around the camera. */
    private static float[] around = new float[4 * 256];
    private static int arounds;
    /** A mod's merge turned the scissor off once: the depth is not scissored again. */
    private static boolean unscissored;

    private DepthRegion() {
    }

    // --- What is drawn hands its place over ----------------------------------------------------

    static void needed() {
        needed = true;
    }

    static void neededAnywhere() {
        needed = true;
        anywhere = true;
    }

    /**
     * The figures of this frame were all handed over, and the entities are not drawn yet. From
     * 1.21.9 the figures, birds and impostors are submitted before the entities are drawn; before
     * that, they are drawn after {@code FarDepth.before()}, which then does not know where they are
     * and works on the whole texture.
     */
    static void figuresKnown() {
        figuresKnown = true;
    }

    /** A new frame: the figures of the last one are forgotten. */
    static void beginFigures() {
        figures = 0;
        arounds = 0;
        figuresKnown = false;
    }

    /**
     * A figure drawn past the render distance this frame: a sphere {@code radius} blocks wide
     * around {@code (x, y, z)} from the camera. Only there is a mod's own depth ever written, and
     * the far terrain's depth covers it.
     */
    static void figure(double x, double y, double z, double radius) {
        if (figures * 4 >= figuresAt.length) {
            if (figuresAt.length >= 4 * SPHERES_MAX) {
                anywhere = true;
                return;
            }
            figuresAt = java.util.Arrays.copyOf(figuresAt, figuresAt.length * 2);
        }
        int i = figures++ * 4;
        figuresAt[i] = (float) x;
        figuresAt[i + 1] = (float) y;
        figuresAt[i + 2] = (float) z;
        figuresAt[i + 3] = (float) radius;
    }

    /**
     * Something drawn this frame that the far terrain's depth must cover, but not written into
     * a mod's own depth: a figure nearer than the render distance, a bird, a box the occlusion
     * queries test. A sphere {@code radius} blocks wide around {@code (x, y, z)} from the camera.
     */
    static void around(double x, double y, double z, double radius) {
        if (arounds * 4 >= around.length) {
            if (around.length >= 4 * SPHERES_MAX) {
                anywhere = true;
                return;
            }
            around = java.util.Arrays.copyOf(around, around.length * 2);
        }
        int i = arounds++ * 4;
        around[i] = (float) x;
        around[i + 1] = (float) y;
        around[i + 2] = (float) z;
        around[i + 3] = (float) radius;
    }

    /** How many figures past the render distance were handed over this frame. */
    static int figureCount() {
        return figures;
    }

    // --- The region ----------------------------------------------------------------------------

    /**
     * The entities are about to be drawn: whether the far terrain's depth is wanted this frame
     * (something far was drawn, lazy depth off, or the depth view on), and whether all of the
     * texture is worked on. What was handed over before is taken.
     */
    static boolean startFrame(FarConfig config) {
        // The depth view shows the far terrain merged even when nothing far is drawn this frame.
        boolean wanted = needed || !config.optLazyDepth || config.debugDepthView != 0;
        // The depth view shows the copies whole.
        whole = anywhere || !figuresKnown || !config.optDepthRegion || config.debugDepthView != 0;
        needed = false;
        anywhere = false;
        return wanted;
    }

    /**
     * Works out the part of a depth texture {@code w} by {@code h} this frame's copies and passes
     * cover, the world drawn to {@code pictureW} by {@code pictureH} of it: the rectangle around
     * the figures, the birds and the occlusion queries' boxes, a few pixels wider. Outside it the
     * game's depth is never written, so there is nothing to put back, and the copies hold an older
     * frame that nothing reads there. All of the texture when the figures were not known in time,
     * something far was drawn somewhere unknown, a sphere reaches behind the camera, the rectangle
     * covers most of the picture, the depth view is on (it shows the copies whole) or
     * {@code optDepthRegion} is off. Called once the picture's size is known, before any copy.
     */
    static void region(Matrix4fc viewProjection, int w, int h, int pictureW, int pictureH) {
        width = w;
        height = h;
        REGION[0] = REGION[1] = 0;
        REGION[2] = w;
        REGION[3] = h;
        if (whole || unscissored) return;
        int pw = Math.min(pictureW, w), ph = Math.min(pictureH, h);
        if (pw <= 0 || ph <= 0) return;
        int[] near = NEAR_BOUNDS;
        if (!DepthMath.bounds(viewProjection, figuresAt, figures, BOUNDS, pw, ph, REGION_MARGIN)
                || !DepthMath.bounds(viewProjection, around, arounds, near, pw, ph, REGION_MARGIN)) return;
        if (near[2] > 0 && near[3] > 0) {
            if (BOUNDS[2] > 0 && BOUNDS[3] > 0) {
                int x1 = Math.max(BOUNDS[0] + BOUNDS[2], near[0] + near[2]);
                int y1 = Math.max(BOUNDS[1] + BOUNDS[3], near[1] + near[3]);
                BOUNDS[0] = Math.min(BOUNDS[0], near[0]);
                BOUNDS[1] = Math.min(BOUNDS[1], near[1]);
                BOUNDS[2] = x1 - BOUNDS[0];
                BOUNDS[3] = y1 - BOUNDS[1];
            } else {
                System.arraycopy(near, 0, BOUNDS, 0, 4);
            }
        }
        if ((float) BOUNDS[2] * BOUNDS[3] > REGION_MOST * pw * ph) return;
        System.arraycopy(BOUNDS, 0, REGION, 0, 4);
    }

    static int x() {
        return REGION[0];
    }

    static int y() {
        return REGION[1];
    }

    static int width() {
        return REGION[2];
    }

    static int height() {
        return REGION[3];
    }

    /** Whether the last region holds nothing: whatever wanted the far terrain's depth is off the screen. */
    static boolean empty() {
        return REGION[2] <= 0 || REGION[3] <= 0;
    }

    /** Whether this frame works on less than all of the texture. */
    static boolean partial() {
        return REGION[0] != 0 || REGION[1] != 0 || REGION[2] != width || REGION[3] != height;
    }

    /** Whether the last region covers less than a texture {@code w} by {@code h}, for {@code /livinghorizon lod}. */
    static boolean partialOf(int w, int h) {
        return REGION[0] != 0 || REGION[1] != 0 || REGION[2] != w || REGION[3] != h;
    }

    /** Draws only inside this frame's part of the texture. */
    static void scissor() {
        GL11C.glEnable(GL11C.GL_SCISSOR_TEST);
        GL11C.glScissor(REGION[0], REGION[1], REGION[2], REGION[3]);
    }

    /** Scissors to a rectangle held to this frame's part of the copies; false where nothing is left. */
    static boolean scissorWithin(int x, int y, int w, int h) {
        int x0 = Math.max(x, REGION[0]), y0 = Math.max(y, REGION[1]);
        int x1 = Math.min(x + w, REGION[0] + REGION[2]), y1 = Math.min(y + h, REGION[1] + REGION[3]);
        if (x1 <= x0 || y1 <= y0) return false;
        GL11C.glScissor(x0, y0, x1 - x0, y1 - y0);
        return true;
    }

    /** The rectangles our far figures cover on a picture {@code w} by {@code h}: see {@link DepthMath#rectangles}. */
    static int figureRectangles(Matrix4fc viewProjection, int[] rectangles, int w, int h) {
        return DepthMath.rectangles(viewProjection, figuresAt, figures, rectangles, w, h);
    }

    /** A merge wrote outside the scissor once: from the next frame on, all of the texture is worked on. */
    static boolean unscissored() {
        return unscissored;
    }

    static void unscissor() {
        unscissored = true;
    }

    /**
     * For the game tests, between two frames: the last frame's part of the texture
     * ({@code x, y, width, height}), the texture's size, how many spheres were handed over, and
     * how many of their rectangles on screen reach out of that part (none, or a figure there
     * showed through the far terrain).
     */
    static int[] report(Matrix4fc viewProjection, int w, int h, int pictureW, int pictureH) {
        int pw = Math.min(pictureW, w), ph = Math.min(pictureH, h);
        int[] one = new int[4];
        float[] sphere = new float[4];
        int outside = 0;
        for (int list = 0; list < 2; list++) {
            float[] spheres = list == 0 ? figuresAt : around;
            int count = list == 0 ? figures : arounds;
            for (int i = 0; i < count; i++) {
                System.arraycopy(spheres, i * 4, sphere, 0, 4);
                if (DepthMath.rectangles(viewProjection, sphere, 1, one, pw, ph) == 0) continue;
                if (one[0] < REGION[0] || one[1] < REGION[1] || one[0] + one[2] > REGION[0] + REGION[2]
                        || one[1] + one[3] > REGION[1] + REGION[3]) outside++;
            }
        }
        return new int[]{REGION[0], REGION[1], REGION[2], REGION[3], w, h, figures + arounds, outside};
    }
}
