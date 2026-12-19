package fr.clixmods.livinghorizon.render.impostor;

import fr.clixmods.livinghorizon.render.Sink;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import org.jspecify.annotations.Nullable;

/**
 * How {@link ImpostorAtlas} draws the views of a figure into a texture, reads them back and
 * writes a sheet into a page, which the game changed twice. One file per range of versions,
 * each wrapped whole in a Stonecutter guard, as {@code render/state/} is:
 * <ul>
 *   <li>{@code OverrideBake}, from 1.21.6: the game's GPU device, pointed at our target with
 *       its output overrides, in the GUI pass; read back a frame or two later.</li>
 *   <li>{@code DeviceBake}, 1.21.5: the device without overrides, our target standing in for
 *       the main one while a figure is drawn; read back a frame or two later.</li>
 *   <li>{@code GlBake}, before 1.21.5: plain OpenGL, the eight views side by side in our
 *       target, standing in for the main one, read back at once.</li>
 * </ul>
 * What every backend shares (which row, the queue, staging a figure, what is done with the
 * pictures) stays in {@link ImpostorAtlas}.
 */
interface BakeBackend {
    /** What comes of a figure's views: handed over at once, or frames later once read back. */
    interface ReadBack {
        /** Whether the pictures are still wanted: false once the pages they were for are thrown away. */
        boolean wanted();

        /**
         * The views, bottom row first, {@code render * render} pixels each; null when they
         * could not be read, with why, or are no longer wanted. With them, while
         * {@link ImpostorAtlas#relief()}, the depth of each pixel as drawn, in the same order;
         * null from a backend that does not read it. A figure with glowing parts drawn by
         * {@link BakeThread} has twice as many pictures: its views, then each again with everything
         * that does not glow black, without a depth.
         */
        void done(int @Nullable [][] pictures, float @Nullable [][] depths, @Nullable Throwable error);

        /** The views without their depth. */
        default void done(int @Nullable [][] pictures, @Nullable Throwable error) {
            done(pictures, null, error);
        }
    }

    /**
     * Whether this backend reads back the depth of the views too, from which the pictures'
     * normal maps are made ({@link ImpostorAtlas#relief()}).
     */
    default boolean reliefs() {
        return false;
    }

    /**
     * Whether this backend reads back the depth of the views, from which the octahedral sheets'
     * normal maps are made for the mod's own shader ({@code impostorOctaNormals}).
     */
    default boolean readsDepth() {
        return reliefs();
    }

    /**
     * A texture showing what {@code texture} holds without owning it, to hand to Iris, which
     * closes the textures it is handed when it reloads: closing this one leaves ours whole.
     */
    default AbstractTexture borrowed(AbstractTexture texture) {
        return texture;
    }

    /** Called at the start of each frame's baking: what earlier writes left to free is freed here. */
    default void beginFrame() {
    }

    /** A new page texture with {@link ImpostorAtlas#MIPS} levels, empty at each. */
    default AbstractTexture create(String label, int width, int height) {
        return create(label, width, height, ImpostorAtlas.MIPS);
    }

    /**
     * A new texture laid out as a page, with {@code mips} levels, empty at each: a packed page's
     * palettes and the impostor screen's pictures have one.
     */
    AbstractTexture create(String label, int width, int height, int mips);

    /**
     * What a texture made by {@link #create} holds at {@code level}, {@code width} by
     * {@code height} texels, rows as {@link #write} writes them, handed to {@code done} on the render
     * thread, now or frames later; null when it could not be read. For the impostor screen.
     */
    void read(AbstractTexture texture, int level, int width, int height, java.util.function.Consumer<int @Nullable []> done);

    /**
     * Draws a figure's {@link ImpostorViews#VIEWS} views, each {@code request.render()} pixels
     * square and {@code size} blocks across, and hands them to {@code readBack}, now or frames
     * later. Throws when nothing was sent: {@code readBack} is then never called.
     */
    void drawViews(Minecraft minecraft, ImpostorAtlas.Request request, double size, ReadBack readBack);

    /**
     * Starts drawing a figure's views, a few at a time ({@link #resume}), for a figure with many
     * (an octahedral sheet's 64): drawn at once, they took a frame of 40 ms. A backend that draws
     * them all at once draws them here, and hands back null.
     */
    default @Nullable Object start(Minecraft minecraft, ImpostorAtlas.Request request, double size, ReadBack readBack) {
        drawViews(minecraft, request, size, readBack);
        return null;
    }

    /**
     * Draws up to {@code count} more views of what {@link #start} began; true once all are drawn,
     * the last copy handing them to its read back. Throws when nothing was sent: what was started
     * is then given back.
     */
    default boolean resume(Minecraft minecraft, Object started, int count) {
        return true;
    }

    /** Gives back what {@link #start} took, its views no longer wanted. */
    default void abandon(Object started) {
    }

    /** Writes a strip of pixels into one level of a page, top row first. */
    void write(AbstractTexture page, int level, int x, int y, int width, int height, int[] pixels);

    /**
     * Whether this backend draws the live tiles ({@link LiveTiles}): the octahedral figures blended
     * by the mod's shader into a texture a shader pack then draws. Every version's backend does: plain
     * OpenGL up to 1.21.4, the game's GPU device from 1.21.5 (OpenGL, or Vulkan from 26.2). Without it,
     * or once drawing them failed, a pack draws the nearest frame.
     */
    default boolean drawsLive() {
        return false;
    }

    /**
     * A texture the live tiles are drawn into, {@code width} by {@code height}, one level, read
     * texel by texel; null from a backend that draws none ({@link #drawsLive}).
     */
    default @Nullable AbstractTexture createLive(String label, int width, int height) {
        return null;
    }

    /**
     * Draws into {@code live} what {@code drawing} hands the sink, with an orthographic projection
     * in its pixels (y down) and the light of the world; what it held elsewhere stays. On the
     * render thread, once a frame the world is drawn: in the GUI pass from 1.21.6, at the start of
     * the next frame before.
     */
    default void drawLive(Minecraft minecraft, AbstractTexture live, java.util.function.Consumer<Sink> drawing) {
        throw new UnsupportedOperationException("this backend draws no live tiles");
    }

    //? if <26.3 {
    /**
     * The target the live tiles are being drawn into, the output of their render type
     * ({@link OctahedralImpostors#liveType}): before 26.3 a render type opens a pass of its own, on its
     * output's target. Only while {@link #drawLive} draws; null otherwise, and from a backend that draws none.
     */
    default com.mojang.blaze3d.pipeline.@Nullable RenderTarget liveTarget() {
        return null;
    }
    //?}

    /**
     * Whether a texture drawn into with that projection keeps the top of the picture at the
     * bottom of its rows, its v running the other way: a picture read back comes bottom row first.
     */
    default boolean liveFlipped() {
        return true;
    }

    /**
     * Bytes of video memory this backend holds now to draw and read back views: the targets they
     * are drawn in (kept, one per size) and the read-back buffers the game has not closed yet. Not
     * the pages, which {@link ImpostorAtlas} counts. On the render thread.
     */
    default long memory() {
        return 0;
    }

    /** The backend of this game version. */
    static BakeBackend of() {
        //? if >=1.21.6 {
        return new OverrideBake();
        //?} elif >=1.21.5 {
        /*return new DeviceBake();
        *///?} else {
        /*return new GlBake();
        *///?}
    }
}
