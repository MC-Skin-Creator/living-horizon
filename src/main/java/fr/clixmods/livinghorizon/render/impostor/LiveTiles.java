package fr.clixmods.livinghorizon.render.impostor;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.compat.shader.ShaderPacks;
import fr.clixmods.livinghorizon.render.Sink;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * The octahedral figures under a shader pack, blended as without one. A pack draws every entity
 * with its own shaders, which know nothing of the mod's octahedral shader: drawn as a classic
 * picture, a figure showed the frame nearest the camera, and jumped to the next as the camera
 * went round it. Instead, once a frame, the mod's own shader draws each such figure (its three
 * frames blended, the parallax, its normal maps lit by the world's light) into a tile of a texture
 * of the mod's own, as it would draw it on screen; the pack then draws that tile as a classic
 * picture, one plain quad, and lights, fogs and cuts it out as it does those.
 *
 * <p>The tiles are drawn where the pictures are baked and the pack leaves the game's drawing alone:
 * in the GUI pass from 1.21.6, at the start of the next frame before. So a frame draws its
 * figures from the tiles of the frame before: what a
 * tile shows depends on where the camera stands, never on where it looks, and changes little in a
 * frame. A figure keeps its tile from one frame to the next ({@link LiveSlots}), and what was drawn
 * there stays until it is drawn again: a figure back in view after a few frames shows its last
 * picture for one frame, and one whose tile changes size shows the old one until the new one is
 * drawn. Only a figure new to its tiles, or one the texture has no room for, is its model for a frame.
 * Only on frames the world was drawn in: a menu or a loading screen draws no tile, and gives them back.
 *
 * <p>Only where the backend draws them ({@link BakeBackend#drawsLive}); elsewhere, or once they
 * failed, the pack draws the nearest frame as before ({@link ImpostorAtlas#octahedralLive()}).
 */
public final class LiveTiles {
    /**
     * Pixels along a side of the live texture: as it is made, and at most. It grows as the figures in view
     * ask for more room, and shrinks back once they are gone ({@link LiveSlots#side}): 4 MB for a few
     * hundred figures, 16 for about a thousand, 64 at most.
     */
    static final int SMALLEST = 1024, LARGEST = 4096;

    /** The live texture, as render types name it. */
    public static final Identifier ID = Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "impostors/live");

    private static final LiveSlots SLOTS = new LiveSlots(SMALLEST, LARGEST);
    private static @Nullable AbstractTexture texture;
    /** Pixels along a side of {@link #texture}, 0 without one: what the tiles are read by, until it is made again. */
    private static int side;
    private static @Nullable RenderType type;
    /** Set once drawing them threw: the pack draws the nearest frame for the rest of the game. */
    private static boolean failed;
    /** The fraction of the screen the pack draws the world to (Photon's TAAU), read once a frame. */
    private static float scale = 1f;
    /** Tiles drawn in the last frame, and since the game started. */
    private static int drawnLast;
    private static long drawnTotal;

    private LiveTiles() {
    }

    /** Whether the live tiles can be drawn on this version: the octahedral sheets stay the mod's shader's under a pack. */
    public static boolean usable() {
        return ImpostorAtlas.backend().drawsLive() && !failed;
    }

    /**
     * The slot of the tile of the figure whose id is {@code owner} this frame ({@link LiveSlots#claim}),
     * for a figure {@code pixels} across on screen; -1 when there is no room, the model drawn instead.
     */
    public static int claim(Object owner, int previous, double pixels) {
        return SLOTS.claim(owner, previous, pixels * scale);
    }

    /**
     * The slot whose tile the figure claiming {@code slot} is drawn from this frame ({@link LiveSlots#showing});
     * -1 for none, its model drawn instead.
     */
    public static int showing(int slot) {
        return SLOTS.showing(slot);
    }

    /** Whether the slot is someone's: what is drawn there is read. */
    static boolean held(int slot) {
        return SLOTS.held(slot);
    }

    /** Where this frame's tile of {@code slot} is drawn, in the live texture's pixels from its left and top, and its size. */
    static int x(int slot) {
        return SLOTS.x(slot);
    }

    static int y(int slot) {
        return SLOTS.y(slot);
    }

    static int pixels(int slot) {
        return SLOTS.wanted(slot);
    }

    /** The slot's tile is drawn this frame from a sheet {@code world} blocks across; false when it already was. */
    static boolean drawn(int slot, float world) {
        return SLOTS.drawn(slot, world);
    }

    /**
     * How much larger than its sheet now the quad of a figure drawn from the tile of {@code slot} is: the
     * tile shows the sheet it was drawn from, which a figure walking or a look baked again changes.
     */
    static float drawnScale(int slot, double world) {
        float drawnFor = SLOTS.drawnFor(slot);
        return drawnFor > 0 && world > 0 ? (float) (drawnFor / world) : 1f;
    }

    /**
     * Where the quad reads the slot's tile as drawn last: {u left, u right, v top, v bottom}, written
     * into {@code uv}. The top of the tile is the top of the figure, wherever the backend's rows put it.
     */
    static void tileUv(int slot, float[] uv) {
        int x = SLOTS.x(slot), y = SLOTS.y(slot), shown = SLOTS.shown(slot);
        float size = side;
        uv[0] = x / size;
        uv[1] = (x + shown) / size;
        if (ImpostorAtlas.backend().liveFlipped()) {
            uv[2] = 1f - y / size;
            uv[3] = 1f - (y + shown) / size;
        } else {
            uv[2] = y / size;
            uv[3] = (y + shown) / size;
        }
    }

    //? if <26.3 {
    /** The target the tiles are being drawn into, for their render type's output ({@link BakeBackend#liveTarget}). */
    static com.mojang.blaze3d.pipeline.@Nullable RenderTarget target() {
        return ImpostorAtlas.backend().liveTarget();
    }
    //?}

    /** The render type a shader pack draws the tiles with: a classic picture's, on the live texture. */
    static RenderType type() {
        if (type != null) return type;
        //? if >=26.1 {
        /*return type = RenderTypes.entityCutout(ID);
        *///?} else
        return type = RenderTypes.entityCutoutNoCull(ID);
    }

    /**
     * Draws this frame's tiles. Once a frame, in the GUI pass (before 1.21.6, at the start of the next
     * frame), before the pictures are baked, which may give the rows of a sheet drawn this frame to
     * another: the next frame's figures read them.
     */
    public static void render() {
        boolean extracted = ImpostorRenderer.takeExtracted();
        // No pack, or no live tiles: nothing claims a tile, nothing to sweep.
        if (failed || !ImpostorAtlas.octahedralLive()) {
            if (LiveTrace.on) LiveTrace.guiPass(0);
            drop();
            return;
        }
        // No world drawn since the last tiles (a menu, a loading screen, a world left): its figures are
        // drawn again by nobody, and their tiles given back, never shown in the next world. Before 1.21.6
        // the tiles are drawn at the start of the next frame, which a world left meanwhile has none of.
        if (!extracted || Minecraft.getInstance().level == null) {
            if (LiveTrace.on) LiveTrace.guiPass(0);
            drawnLast = 0;
            if (SLOTS.used() > 0) SLOTS.clear();
            return;
        }
        try {
            scale = ShaderPacks.renderScale();
            drawnLast = 0;
            boolean any = ImpostorRenderer.anyLive();
            // Shrunk with nobody left in view: its room is given back all the same.
            if (!any && texture == null) return;
            Minecraft minecraft = Minecraft.getInstance();
            if (side != SLOTS.side() && !make(SLOTS.side())) {
                failed = true;
                return;
            }
            if (!any) return;
            ImpostorAtlas.backend().drawLive(minecraft, texture, LiveTiles::submit);
            drawnTotal += drawnLast;
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            drawnLast = 0;
            LivingHorizonClient.LOGGER.warn("Drawing the live tiles failed: under a shader pack, octahedral pictures show the nearest frame", e);
            drop();
        } finally {
            if (LiveTrace.on) LiveTrace.guiPass(drawnLast);
            SLOTS.endFrame();
        }
    }

    /**
     * The live texture made, or made again at another size, just before this frame's tiles are drawn: the
     * world drew from the one before already, and the next frame's from this one, where every tile claimed
     * is by then. False when the backend makes none.
     */
    private static boolean make(int pixels) {
        AbstractTexture made = ImpostorAtlas.backend().createLive("living horizon live impostors", pixels, pixels);
        if (made == null) return false;
        if (texture != null) ImpostorAtlas.release(ID, texture);
        texture = made;
        side = pixels;
        ImpostorAtlas.register(ID, made);
        SLOTS.redraw();
        return true;
    }

    private static void submit(Sink sink) {
        drawnLast = ImpostorRenderer.submitLive(sink);
    }

    /** No pack, or no live tiles: their texture given back, every tile with it. */
    private static void drop() {
        if (texture != null) {
            ImpostorAtlas.release(ID, texture);
            texture = null;
            side = 0;
        }
        if (SLOTS.used() > 0) SLOTS.clear();
    }

    /** Bytes of video memory the live texture takes, once made. */
    public static long memory() {
        return (long) side * side * ImpostorAtlas.PIXEL_BYTES;
    }

    /** Tiles drawn in the last frame. */
    public static int drawnLastFrame() {
        return drawnLast;
    }

    /** Tiles drawn since the game started. */
    public static long drawnTotal() {
        return drawnTotal;
    }

    /** Tiles taken now. */
    public static int used() {
        return SLOTS.used();
    }

    /** The slots, for {@link LiveTrace}. */
    static LiveSlots slots() {
        return SLOTS;
    }

    /** Whether drawing them failed, the nearest frame shown instead. */
    public static boolean failed() {
        return failed;
    }

    /**
     * What the live texture holds, {@link #size} square, rows as {@link BakeBackend#read} gives them,
     * handed to {@code done} on the render thread, now or frames later; null without one. For the game tests.
     */
    public static void read(Consumer<int @Nullable []> done) {
        if (texture == null) {
            done.accept(null);
            return;
        }
        ImpostorAtlas.backend().read(texture, 0, side, side, done);
    }

    /** Pixels along a side of the live texture now, 0 without one. */
    public static int size() {
        return side;
    }
}
