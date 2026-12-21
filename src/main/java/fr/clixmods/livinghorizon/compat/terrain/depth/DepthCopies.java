package fr.clixmods.livinghorizon.compat.terrain.depth;

import fr.clixmods.livinghorizon.compat.gl.GlCache;
import fr.clixmods.livinghorizon.compat.gl.GlCalls;

import org.lwjgl.opengl.GL11C;

/**
 * The copies of the game's depth {@link FarDepth} makes each frame, all at the size and format of
 * the game's depth texture, and the full-screen triangle's vertex array the passes share. Each
 * copy covers this frame's part of the texture only ({@link DepthRegion}); outside it a copy
 * holds an older frame that nothing reads. The render thread only.
 */
final class DepthCopies {
    /** Before the far terrain is merged, with it merged, after the entities, and during a mod's fade. */
    static int saved, written, drawn, faded;
    /** The translucent step's copies: before it, the far terrain's in it, after it. Made when first needed. */
    static int lateSaved, lateWritten, lateDrawn;
    /**
     * The game's depth once the whole world is drawn, for the depth view's fourth picture only:
     * made the first time that picture is chosen, copied only while it is.
     */
    static int finished;
    /** The copies' size and format; the size the GPU path worked on there. */
    static int width, height, format;
    /** A vertex array for the screen-filling triangles, made once. */
    static int vertexArray;

    private DepthCopies() {
    }

    /**
     * The copies at {@code w} by {@code h} in format {@code f}: made again, the old ones deleted,
     * when the game's depth texture changed. True when they were made again.
     */
    static boolean prepare(int w, int h, int f) {
        if (vertexArray == 0) vertexArray = GlCalls.createVertexArray();
        if (saved != 0 && w == width && h == height && f == format) return false;
        for (int texture : new int[]{saved, written, drawn, faded, lateSaved, lateWritten, lateDrawn, finished}) {
            if (texture == 0) continue;
            GL11C.glDeleteTextures(texture);
            GlCache.deleted(texture);
        }
        lateSaved = lateWritten = lateDrawn = finished = 0;
        width = w;
        height = h;
        format = f;
        saved = texture();
        written = texture();
        drawn = texture();
        faded = texture();
        return true;
    }

    /** The translucent step's copies, made the first time they are needed. */
    static void prepareLate() {
        if (lateSaved != 0) return;
        lateSaved = texture();
        lateWritten = texture();
        lateDrawn = texture();
    }

    /** The size the GPU path worked on, which makes no copy here, for {@code /livinghorizon lod}. */
    static void showSize(int w, int h) {
        width = w;
        height = h;
    }

    /** Copies this frame's part of the texture: see {@link DepthRegion}. */
    static void copy(int from, int to) {
        GlCalls.copyDepth(from, to, DepthRegion.x(), DepthRegion.y(), DepthRegion.width(), DepthRegion.height(), format);
    }

    /** A depth texture like the copies. */
    static int texture() {
        int texture = GlCalls.depthTexture(format, width, height);
        GlCache.made(texture, width, height, format);
        return texture;
    }
}
