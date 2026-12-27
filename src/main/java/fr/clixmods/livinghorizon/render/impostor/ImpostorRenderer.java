package fr.clixmods.livinghorizon.render.impostor;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.compat.shader.ShaderPacks;
import fr.clixmods.livinghorizon.render.GhostRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.clixmods.livinghorizon.render.Sink;
import fr.clixmods.livinghorizon.render.Dissolve;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EntityType;
import org.jspecify.annotations.Nullable;
//? if >=1.21.9 && <26.2 {
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OutlineBufferSource;
//?}

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Draws the impostors: one picture per figure, always turned to the camera, submitted with
 * the entities so that shader packs and Voxy's depth treat it like one. A figure standing
 * on the ground is upright and only turns round; a bird, baked as seen from below or above,
 * faces the camera entirely.
 */
public final class ImpostorRenderer {
    /**
     * One figure to draw this frame. Kept and filled again from one frame to the next: a
     * frame allocates nothing once there are enough of them.
     */
    private static final class Billboard {
        /** Where the figure's origin is (the feet of an entity), from the camera, already pulled in past the far plane. */
        double x, y, z;
        /** Blocks along a side of its picture, scaled the same way. */
        double size;
        ImpostorAtlas.Sheet sheet;
        int view, light;
        /** The colour of its outline, 0 for none. */
        int outline;
        /** Turned to the camera up and down too, not only round: for a picture baked as seen from that height. */
        boolean facing;
        /** The way its body faces, in the game's yaw degrees: for an octahedral sheet, whose shader picks the frames. */
        float yaw;
        /** Its kind, when it gives itself light ({@code OwnLight}); null otherwise. */
        @Nullable EntityType<?> lit;
        /** The camera's right along the ground, and the picture's up, as it is submitted. */
        float rightX, rightZ;
        final float[] up = new float[3];
        /** Its slot in the live texture under a shader pack ({@link LiveTiles}), drawn this frame; -1 for none. */
        int live = -1;
        /** Whether it is drawn from a live tile this frame: one drawn before, its own or the one it took over from. */
        boolean fromTile;
        /** Where its quad reads that tile ({@link LiveTiles#tileUv}), and how much larger than its sheet now it is drawn. */
        final float[] tileUv = new float[4];
        float tileScale = 1f;
        /** Where its tile is drawn in the GUI pass: its corner (x, y << 16) and pixels along a side. */
        int tileOrigin, tilePixels;
        /** How much of it is there as it comes or goes ({@code Dissolve.code}), for the mod's shader. */
        int part = Dissolve.WHOLE;
        /** The pictures' generation its sheet was looked up in ({@link ImpostorAtlas#generation()}). */
        int generation;
    }

    /**
     * The billboards of one atlas page, handed to the game in one piece at the camera's pose,
     * each drawn at its own place from it. The game sorts what it is handed by render type,
     * one per page, so the order they are drawn in is the same as one piece per billboard;
     * one piece per billboard made the game copy the pose for each.
     */
    private static final class PageBatch implements Sink.Geometry {
        final List<Billboard> boards = new ArrayList<>();
        /** Whether one of them has a glow layer, drawn by {@link #glow}. */
        boolean glows;
        /**
         * Whether one of them is drawn from the page: the others are drawn from their live tiles, and are
         * there for their glow layer alone.
         */
        boolean pictures;
        /** Whether its figures are drawn from their live tiles ({@link LiveTiles}), whatever their page. */
        boolean live;
        /**
         * The kind of its figures when they give themselves light: a page's figures of such a kind, or
         * those drawn from live tiles, have a batch of their own per kind ({@link #litBatch}, {@link #liveBatch}).
         */
        @Nullable EntityType<?> lit;
        /** Its slot of {@link #byPage}, for a batch of one kind that gives itself light; -1 otherwise. */
        int slot = -1;
        /** The glow layers of the figures that have one, over their pictures. */
        final Sink.Geometry glow = (at, out) -> write(at, out, true);

        @Override
        public void draw(PoseStack.Pose at, VertexConsumer out) {
            write(at, out, false);
        }

        private void write(PoseStack.Pose at, VertexConsumer out, boolean glow) {
            for (Billboard board : boards) {
                if (live) {
                    liveQuad(at, out, board);
                    continue;
                }
                if (glow && !ImpostorAtlas.glows(board.sheet)) continue;
                if (board.live >= 0) {
                    // Drawn from its live tile: its glow layer alone is drawn from the page, the frame nearest
                    // the camera, as a shader pack draws it without live tiles.
                    if (glow && board.part == Dissolve.WHOLE) quad(at, out, board, true, Dissolve.WHOLE);
                    continue;
                }
                if (board.sheet.octahedral() && board.sheet.forShader() != ImpostorAtlas.octahedralShader()) continue;
                if (shaded(board.sheet)) octahedral(at, out, board, glow);
                else quad(at, out, board, glow, board.part);
            }
        }

        void clear() {
            boards.clear();
            glows = false;
            pictures = false;
            live = false;
            lit = null;
            slot = -1;
        }
    }

    /**
     * How much nearer the camera a glow layer is drawn than its picture, and as much smaller, so that
     * it looks the same and is never hidden by the picture it is drawn over.
     */
    private static final float GLOW_PULL = 0.996f;
    /** The light of a glow layer: full, wherever the figure stands. */
    private static final int FULL_LIGHT = 15 << 20 | 15 << 4;

    /**
     * Whether impostors can have an outline in this version: drawn into the game's outline
     * buffer next to the models', which only this range of versions lets in by the side.
     */
    //? if >=1.21.9 && <26.2 {
    public static final boolean OUTLINES = true;
    //?} else {
    /*public static final boolean OUTLINES = false;
    *///?}

    /** An outlined impostor as it was submitted, drawn again into the outline buffer, at the camera's pose. */
    private record Outlined(PoseStack.Pose at, Billboard board) {
    }

    /**
     * Fraction of a tile left out on each side: half a pixel of the smallest level, which
     * the filter would otherwise blend with the tile next to it, a speck beside the figure.
     * Above and below too: the tile above ends with another figure's feet, and the one
     * below starts empty and black. The quad is shrunk to match, so the picture keeps its size.
     */
    public static final float INSET = 0.5f / (ImpostorViews.TILE >> (ImpostorAtlas.MIPS - 1));

    /** This frame's billboards, the first {@link #count}; the others wait for a later frame. */
    private static final List<Billboard> FRAME = new ArrayList<>();
    private static int count;
    private static final List<Outlined> OUTLINED = new ArrayList<>();
    /**
     * The batches handed to the game this frame, the first {@link #batches}: the game draws
     * them later in the frame, so none is filled again before the next one.
     */
    private static final List<PageBatch> BATCHES = new ArrayList<>();
    private static int batches;
    /** The batch of each page in the submission going on, null for a page with none yet. */
    private static PageBatch[] byPage = new PageBatch[16];
    /**
     * The batches of the live tiles in the submission going on: one for the figures that give themselves
     * no light, one for each kind that does, for a shader pack to light it up as it does the mob.
     */
    private static final List<PageBatch> LIVE_BY_KIND = new ArrayList<>();
    /**
     * The batches of the figures that give themselves light in the submission going on, one per page and
     * kind: the pages are shared among kinds, and a shader pack lights a whole batch up as the kind it is
     * told, a cow beside a blaze too.
     */
    private static final List<PageBatch> LIT_BY_PAGE = new ArrayList<>();

    /** The live tiles of this frame, a batch per page, handed to the game in the GUI pass ({@link LiveTiles}). */
    private static final class LiveBatch implements Sink.Geometry {
        final List<Billboard> boards = new ArrayList<>();

        @Override
        public void draw(PoseStack.Pose at, VertexConsumer out) {
            for (Billboard board : boards) liveTile(at, out, board);
        }
    }

    private static final List<LiveBatch> LIVE_BATCHES = new ArrayList<>();
    private static LiveBatch[] liveByPage = new LiveBatch[16];
    /** Whether the world was extracted since the live tiles were last drawn: they are drawn for it alone. */
    private static boolean extracted;

    private ImpostorRenderer() {
    }

    public static void beginFrame() {
        for (int i = 0; i < count; i++) FRAME.get(i).sheet = null;
        count = 0;
        extracted = true;
        for (int i = 0; i < batches; i++) BATCHES.get(i).clear();
        batches = 0;
        OUTLINED.clear();
    }

    /**
     * One figure to draw this frame.
     *
     * @param x       where the figure's origin is (the feet of an entity), from the camera,
     *                already pulled in when past the far plane
     * @param size    blocks along a side of its picture, scaled the same way
     * @param outline the colour of its outline, 0 for none
     * @param facing  turned to the camera up and down too, not only round: for a picture baked
     *                as seen from that height
     */
    public static void add(double x, double y, double z, double size, ImpostorAtlas.Sheet sheet, int view, int light,
                           int outline, boolean facing) {
        add(x, y, z, size, sheet, view, light, outline, facing, 0f, null);
    }

    /**
     * The same, for a figure whose body faces {@code yaw}: read by the shader of an octahedral sheet.
     * {@code lit}: its kind, when it gives itself light, for a shader pack to light it up as it does the mob.
     */
    public static void add(double x, double y, double z, double size, ImpostorAtlas.Sheet sheet, int view, int light,
                           int outline, boolean facing, float yaw, @Nullable EntityType<?> lit) {
        add(x, y, z, size, sheet, view, light, outline, facing, yaw, lit, -1, -1);
    }

    /**
     * The same, for an octahedral figure under a shader pack, its tile {@code live} of the live texture
     * ({@link LiveTiles}) drawn this frame, and the figure drawn from the tile {@code from}, drawn
     * before (its own, or the one it took over from); none, -1, and it is not drawn this frame.
     */
    public static void add(double x, double y, double z, double size, ImpostorAtlas.Sheet sheet, int view, int light,
                           int outline, boolean facing, float yaw, @Nullable EntityType<?> lit, int live, int from) {
        if (count == FRAME.size()) FRAME.add(new Billboard());
        Billboard board = FRAME.get(count++);
        board.x = x;
        board.y = y;
        board.z = z;
        board.size = size;
        board.sheet = sheet;
        board.view = view;
        board.light = light;
        board.outline = outline;
        board.facing = facing;
        board.yaw = yaw;
        board.lit = lit;
        board.live = live;
        board.part = Dissolve.WHOLE;
        board.generation = ImpostorAtlas.generation();
        // Where the tile it is drawn from is read, worked out now: the slots change only as figures claim them.
        board.fromTile = live >= 0 && from >= 0;
        if (board.fromTile) {
            LiveTiles.tileUv(from, board.tileUv);
            board.tileScale = LiveTiles.drawnScale(from, sheet.worldSize());
        }
    }

    /** How much of the figure just added is there ({@code Dissolve.code}). */
    public static void dissolve(int part) {
        FRAME.get(count - 1).part = part;
    }

    /** From the entity submission, with the pose at the camera. */
    public static void submit(PoseStack pose, Sink collector) {
        long started = Profile.begin(Profile.Section.SUBMIT_IMPOSTORS);
        try {
            submitImpostors(pose, collector);
        } finally {
            Profile.end(Profile.Section.SUBMIT_IMPOSTORS, started);
        }
    }

    private static void submitImpostors(PoseStack pose, Sink collector) {
        int first = batches;
        PoseStack.Pose outlinePose = null;
        for (int i = 0; i < count; i++) {
            Billboard board = FRAME.get(i);
            double across = Math.sqrt(board.x * board.x + board.z * board.z);
            if (across < 1e-3) continue;
            boolean fromLive = board.live >= 0;
            if (fromLive) {
                // Its tile drawn from an earlier frame's camera: the model is drawn this frame until one is.
                if (!board.fromTile) continue;
                liveBatch(board.lit).boards.add(board);
                //? if >=1.21.9 && <26.2 {
                if (board.outline != 0) {
                    if (outlinePose == null) outlinePose = pose.last().copy();
                    OUTLINED.add(new Outlined(outlinePose, board));
                }
                //?}
                PolygonStats.impostor();
                // With a glow layer, into its page's batch too, which draws that layer alone over the tile.
                if (!ImpostorAtlas.glows(board.sheet)) continue;
            } else if (board.sheet.octahedral() && board.sheet.forShader() != ImpostorAtlas.octahedralShader()) {
                // A sheet baked for the octahedral shader (packed texels, frames trimmed to the texel) or for a
                // shader pack's sampler: left out the frame the other one took over.
                continue;
            }
            // The camera's right along the ground: forward is (x, z), and right is forward x up.
            board.rightX = (float) (-board.z / across);
            board.rightZ = (float) (board.x / across);
            up(board, board.up);
            int page = slot(board);
            PageBatch batch;
            if (board.lit != null && !fromLive) {
                // A kind that gives itself light, in a batch of its own: a page holds several kinds.
                batch = litBatch(page, board.lit);
            } else {
                if (page >= byPage.length) byPage = Arrays.copyOf(byPage, Math.max(page + 1, byPage.length * 2));
                batch = byPage[page];
                if (batch == null) {
                    if (batches == BATCHES.size()) BATCHES.add(new PageBatch());
                    byPage[page] = batch = BATCHES.get(batches++);
                }
            }
            batch.boards.add(board);
            batch.glows |= ImpostorAtlas.glows(board.sheet);
            if (fromLive) continue;
            batch.pictures = true;
            //? if >=1.21.9 && <26.2 {
            if (board.outline != 0 && !shaded(board.sheet)) {
                if (outlinePose == null) outlinePose = pose.last().copy();
                OUTLINED.add(new Outlined(outlinePose, board));
            }
            //?}
            PolygonStats.impostor();
        }
        for (int i = first; i < batches; i++) {
            PageBatch batch = BATCHES.get(i);
            if (batch.live) {
                int before = batch.lit == null ? ShaderPacks.NO_ENTITY : ShaderPacks.beginEntity(batch.lit);
                collector.draw(pose, LiveTiles.type(), batch);
                ShaderPacks.endEntity(before);
                continue;
            }
            ImpostorAtlas.Sheet sheet = batch.boards.get(0).sheet;
            int page = sheet.page();
            int look = look(batch.boards.get(0));
            // A batch of one kind that gives itself light was never in byPage, which may be too short for its slot.
            if (batch.slot < 0) byPage[page * LOOKS + look] = null;
            if (batch.pictures) {
                int before = batch.lit == null ? ShaderPacks.NO_ENTITY : ShaderPacks.beginEntity(batch.lit);
                collector.draw(pose, look == SHADED ? OctahedralImpostors.type(page, sheet.layout())
                        : look == FADING ? OctahedralImpostors.classicType(page) : ImpostorAtlas.type(page), batch);
                ShaderPacks.endEntity(before);
            }
            if (batch.glows) {
                collector.drawOver(pose, look == SHADED ? OctahedralImpostors.glowType(page, sheet.layout())
                        : look == FADING ? OctahedralImpostors.classicGlowType(page) : ImpostorAtlas.glowType(page), batch.glow);
            }
        }
        LIVE_BY_KIND.clear();
        LIT_BY_PAGE.clear();
    }

    /**
     * What draws a page's figures, each in batches of its own: the game's shader the classic pictures, the
     * mod's the octahedral ones ({@link #shaded}) and the classic ones coming in or going out.
     */
    private static final int PLAIN = 0, SHADED = 1, FADING = 2, LOOKS = 3;

    private static int look(Billboard board) {
        if (shaded(board.sheet)) return SHADED;
        return board.part != Dissolve.WHOLE && !board.sheet.octahedral() && ImpostorAtlas.classicShader() ? FADING : PLAIN;
    }

    /** Where the batch of a figure is in {@link #byPage}. */
    private static int slot(Billboard board) {
        return board.sheet.page() * LOOKS + look(board);
    }

    /** The batch of the figures of kind {@code lit}, which gives itself light, on the page of {@link #byPage} slot {@code slot}. */
    private static PageBatch litBatch(int slot, EntityType<?> lit) {
        for (PageBatch batch : LIT_BY_PAGE) {
            if (batch.slot == slot && batch.lit == lit) return batch;
        }
        if (batches == BATCHES.size()) BATCHES.add(new PageBatch());
        PageBatch batch = BATCHES.get(batches++);
        batch.slot = slot;
        batch.lit = lit;
        LIT_BY_PAGE.add(batch);
        return batch;
    }

    /** The batch of the live tiles of the figures of kind {@code lit} (null: those that give themselves no light). */
    private static PageBatch liveBatch(@Nullable EntityType<?> lit) {
        for (PageBatch batch : LIVE_BY_KIND) {
            if (batch.lit == lit) return batch;
        }
        if (batches == BATCHES.size()) BATCHES.add(new PageBatch());
        PageBatch batch = BATCHES.get(batches++);
        batch.live = true;
        batch.lit = lit;
        LIVE_BY_KIND.add(batch);
        return batch;
    }

    /**
     * The outlines of this frame's impostors, once the world's models have written theirs:
     * the same quads, through the picture's cutout, into the outline buffer. Once a frame.
     */
    public static void drawOutlines() {
        //? if >=1.21.9 && <26.2 {
        if (OUTLINED.isEmpty()) return;
        OutlineBufferSource buffers = Minecraft.getInstance().renderBuffers().outlineBufferSource();
        for (Outlined outlined : OUTLINED) {
            Billboard board = outlined.board;
            buffers.setColor(board.outline);
            // Under a shader pack, through the cutout of the live tile it is drawn from.
            if (board.live >= 0) liveQuad(outlined.at, buffers.getBuffer(LiveTiles.type()), board);
            else quad(outlined.at, buffers.getBuffer(ImpostorAtlas.type(board.sheet.page())), board, false, Dissolve.WHOLE);
        }
        OUTLINED.clear();
        //?}
    }

    /**
     * The picture's up: straight up for an upright one; for one facing the camera, straight
     * up as the camera sees it, square to its line of sight, the way the picture was baked.
     */
    private static void up(Billboard board, float[] up) {
        up[0] = 0f;
        up[1] = 1f;
        up[2] = 0f;
        if (!board.facing) return;
        double length = Math.sqrt(board.x * board.x + board.y * board.y + board.z * board.z);
        double fx = board.x / length, fy = board.y / length, fz = board.z / length;
        double ux = -fx * fy, uy = 1 - fy * fy, uz = -fz * fy;
        double u = Math.sqrt(ux * ux + uy * uy + uz * uz);
        // Straight above or below: the picture is seen edge-on whatever is up; keep it upright.
        if (u < 1e-6) return;
        up[0] = (float) (ux / u);
        up[1] = (float) (uy / u);
        up[2] = (float) (uz / u);
    }

    /** The corners of the quad being written, x, y, z each: one quad at a time, on the render thread. */
    private static final float[] CORNERS = new float[12];

    /**
     * The quad of one billboard, at {@code at}, the camera's pose: the billboard is placed from it.
     * {@code part}: how much of the figure is there, left to the mod's shader, or cut out of the quad here.
     */
    private static void quad(PoseStack.Pose at, VertexConsumer out, Billboard board, boolean glow, int part) {
        float rightX = board.rightX, rightZ = board.rightZ;
        float[] up = board.up;
        ImpostorAtlas.Sheet sheet = board.sheet;
        float size = (float) board.size;
        float feet = sheet.feet();
        // The whole tile's edges, INSET in: the lean is worked out from them.
        float bottom = -(1 - feet - INSET) * size;
        float top = (feet - INSET) * size;
        float left = -(0.5f - INSET) * size, right = (0.5f - INSET) * size, low = bottom, high = top;
        // A tile of the page, the top of the picture at the top.
        float uSpan = sheet.uSpan(), vSpan = sheet.vSpan(), uLeft = sheet.u(board.view), vUp = sheet.v();
        float u0 = uLeft + INSET * uSpan, u1 = u0 + (1f - 2 * INSET) * uSpan;
        float vTop = vUp + INSET * vSpan, vBottom = vUp + (1f - INSET) * vSpan;
        if (sheet.octahedral()) {
            // Under a shader pack: the frame nearest the camera, picked here, as the shader would pick it.
            int frame = ImpostorViews.pick(sheet.grid(), board.yaw, -board.x, -board.y, -board.z, WEIGHTS)[0];
            int[] rects = sheet.rects();
            if (rects == null) {
                uSpan = sheet.frameUSpan();
                vSpan = sheet.frameVSpan();
                u0 = sheet.frameU(frame) + INSET * uSpan;
                u1 = u0 + (1f - 2 * INSET) * uSpan;
                vTop = sheet.frameV(frame) + INSET * vSpan;
                vBottom = sheet.frameV(frame) + (1f - INSET) * vSpan;
            } else {
                // Its frame trimmed (TrimmedFrames): the quad covers its rectangle, INSET in, and reads
                // it where it went; the margin round the figure keeps the sampler inside it.
                int texel = rects[frame];
                if ((texel & TrimmedFrames.EMPTY) != 0) return;
                float tile = ImpostorViews.TILE, step = TrimmedFrames.STEP;
                float x0 = (texel & 7) * step, y0 = (texel >> 3 & 7) * step;
                float w = ((texel >> 6 & 7) + 1) * step, h = ((texel >> 9 & 7) + 1) * step;
                float dx = (texel >> 12 & 63) * step, dy = (texel >> 18 & 255) * step;
                float a0 = x0 / tile + INSET, a1 = (x0 + w) / tile - INSET, b0 = y0 / tile + INSET, b1 = (y0 + h) / tile - INSET;
                if (a1 <= a0 || b1 <= b0) return;
                left = (a0 - 0.5f) * size;
                right = (a1 - 0.5f) * size;
                high = (feet - b0) * size;
                low = (feet - b1) * size;
                float pageWidth = sheet.pageWidth(), pageHeight = sheet.pageHeight();
                u0 = (dx + a0 * tile - x0) / pageWidth;
                u1 = (dx + a1 * tile - x0) / pageWidth;
                vTop = sheet.v() + (dy + b0 * tile - y0) / pageHeight;
                vBottom = sheet.v() + (dy + b1 * tile - y0) / pageHeight;
            }
        }
        float lx = rightX * left, lz = rightZ * left, rx = rightX * right, rz = rightZ * right;
        float bx = up[0] * low, by = up[1] * low, bz = up[2] * low;
        float tx = up[0] * high, ty = up[1] * high, tz = up[2] * high;
        float[] corners = CORNERS;
        corners[0] = lx + bx;
        corners[1] = by;
        corners[2] = lz + bz;
        corners[3] = rx + bx;
        corners[4] = by;
        corners[5] = rz + bz;
        corners[6] = rx + tx;
        corners[7] = ty;
        corners[8] = rz + tz;
        corners[9] = lx + tx;
        corners[10] = ty;
        corners[11] = lz + tz;
        // Leant back round the middle of the figure, so that shader packs light it from above too:
        // half way up from the feet, or the middle of the picture for one facing the camera.
        float middle = board.facing ? (top + bottom) / 2 : top / 2;
        // The glow layer of a figure drawn from its live tile stays upright, in front of the tile's quad.
        if (!(glow && board.live >= 0)) ImpostorLean.lean(board.x, board.y, board.z, board.x + up[0] * middle, board.y + up[1] * middle,
                board.z + up[2] * middle, corners);
        float ox = (float) board.x, oy = (float) board.y, oz = (float) board.z, pull = glow ? GLOW_PULL : 1f;
        int light = glow ? FULL_LIGHT : board.light;
        if (part != Dissolve.WHOLE && look(board) != FADING) {
            for (int i = 0; i < 12; i += 3) {
                corners[i] = (ox + corners[i]) * pull;
                corners[i + 1] = (oy + corners[i + 1]) * pull;
                corners[i + 2] = (oz + corners[i + 2]) * pull;
            }
            squares(at, out, light, corners, u0, u1, vTop, vBottom, part);
            return;
        }
        alpha = part;
        vertex(at, out, light, (ox + corners[0]) * pull, (oy + corners[1]) * pull, (oz + corners[2]) * pull, u0, vBottom);
        vertex(at, out, light, (ox + corners[3]) * pull, (oy + corners[4]) * pull, (oz + corners[5]) * pull, u1, vBottom);
        vertex(at, out, light, (ox + corners[6]) * pull, (oy + corners[7]) * pull, (oz + corners[8]) * pull, u1, vTop);
        vertex(at, out, light, (ox + corners[9]) * pull, (oy + corners[10]) * pull, (oz + corners[11]) * pull, u0, vTop);
        alpha = Dissolve.WHOLE;
    }

    /**
     * A picture coming in or going out that the mod's shader does not draw (a shader pack's does): its quad
     * cut into squares of two pixels of the screen or more, drawn or left out by the same matrix.
     */
    private static void squares(PoseStack.Pose at, VertexConsumer out, int light, float[] corners,
                                float u0, float u1, float vTop, float vBottom, int part) {
        float x = corners[0], y = corners[1], z = corners[2];
        // Along the bottom, and up the left side: the quad is a parallelogram.
        float ax = corners[3] - x, ay = corners[4] - y, az = corners[5] - z;
        float bx = corners[9] - x, by = corners[10] - y, bz = corners[11] - z;
        double perBlock = GhostRenderer.pixelsPerRadian() / Math.max(1e-3, Math.sqrt(x * x + y * y + z * z));
        int across = Squares.along(Math.sqrt(ax * ax + ay * ay + az * az) * perBlock);
        int up = Squares.along(Math.sqrt(bx * bx + by * by + bz * bz) * perBlock);
        for (int j = 0; j < up; j++) {
            float b0 = j / (float) up, b1 = (j + 1) / (float) up;
            float low = vBottom + (vTop - vBottom) * b0, high = vBottom + (vTop - vBottom) * b1;
            for (int i = 0; i < across; i++) {
                if (!Squares.drawn(part, i, j)) continue;
                float a0 = i / (float) across, a1 = (i + 1) / (float) across;
                float left = u0 + (u1 - u0) * a0, right = u0 + (u1 - u0) * a1;
                vertex(at, out, light, x + ax * a0 + bx * b0, y + ay * a0 + by * b0, z + az * a0 + bz * b0, left, low);
                vertex(at, out, light, x + ax * a1 + bx * b0, y + ay * a1 + by * b0, z + az * a1 + bz * b0, right, low);
                vertex(at, out, light, x + ax * a1 + bx * b1, y + ay * a1 + by * b1, z + az * a1 + bz * b1, right, high);
                vertex(at, out, light, x + ax * a0 + bx * b1, y + ay * a0 + by * b1, z + az * a0 + bz * b1, left, high);
            }
        }
    }

    /** The alpha of the quad being written: what there is of the figure, for the mod's shader alone. */
    private static int alpha = Dissolve.WHOLE;

    /** Whether a sheet is drawn by the octahedral shader on screen: an octahedral one, without a shader pack. */
    private static boolean shaded(ImpostorAtlas.Sheet sheet) {
        return sheet.octahedral() && ImpostorAtlas.octahedralShader() && !ImpostorAtlas.octahedralLive();
    }

    /** Whether any figure of this frame has a live tile to draw ({@link LiveTiles}). */
    static boolean anyLive() {
        for (int i = 0; i < count; i++) {
            if (FRAME.get(i).live >= 0) return true;
        }
        return false;
    }

    /**
     * This frame's figures follow their tiles to where they went ({@link LiveSlots#settle}), by the slot
     * they had; -1 for one let go. Once the world is drawn: only the tiles themselves are drawn after.
     */
    static void moveLive(int[] went) {
        for (int i = 0; i < count; i++) {
            Billboard board = FRAME.get(i);
            if (board.live >= 0) board.live = went[board.live];
        }
    }

    /**
     * Whether the world was extracted since the last call: the live tiles are drawn for its figures, never
     * again for a world left (a menu, a loading screen), whose slots are not claimed any more.
     */
    static boolean takeExtracted() {
        boolean was = extracted;
        extracted = false;
        return was;
    }

    /**
     * Hands {@code sink} this frame's live tiles, a batch per page, each drawn by the octahedral shader
     * into the figure's tile ({@link OctahedralImpostors#liveType}); how many. In the GUI pass, once the
     * world is drawn: the boards are still this frame's.
     */
    static int submitLive(Sink sink) {
        int drawn = 0, used = 0;
        float[] light = ShaderPacks.shadowLight();
        if (light == null) light = NO_LIGHT;
        liveLight = light;
        PoseStack pose = new PoseStack();
        for (int i = 0; i < count; i++) {
            Billboard board = FRAME.get(i);
            // Where it is drawn worked out here, before the game prepares the batch: nothing may throw there.
            if (board.live < 0 || !LiveTiles.held(board.live)) continue;
            // Its sheet thrown away since it was looked up (a reload, before 1.21.6 a tick between the two):
            // its page gone, or its rows another's. Its tile is drawn again from the next frame's.
            if (board.generation != ImpostorAtlas.generation()) continue;
            board.tileOrigin = LiveTiles.x(board.live) | LiveTiles.y(board.live) << 16;
            board.tilePixels = LiveTiles.pixels(board.live);
            // Drawn once, by the first figure of its owner this frame (a copy and its mob both pictured).
            if (!LiveTiles.drawn(board.live, (float) board.sheet.worldSize())) continue;
            int page = board.sheet.page();
            if (page >= liveByPage.length) liveByPage = Arrays.copyOf(liveByPage, Math.max(page + 1, liveByPage.length * 2));
            LiveBatch batch = liveByPage[page];
            if (batch == null) {
                if (used == LIVE_BATCHES.size()) LIVE_BATCHES.add(new LiveBatch());
                liveByPage[page] = batch = LIVE_BATCHES.get(used++);
                batch.boards.clear();
            }
            batch.boards.add(board);
            if (LiveTrace.on) LiveTrace.tileDrawn(board.live, board.sheet);
            drawn++;
        }
        for (int i = 0; i < used; i++) {
            LiveBatch batch = LIVE_BATCHES.get(i);
            ImpostorAtlas.Sheet sheet = batch.boards.get(0).sheet;
            liveByPage[sheet.page()] = null;
            sink.draw(pose, OctahedralImpostors.liveType(sheet.page(), sheet.layout()), batch);
        }
        return drawn;
    }

    /**
     * One figure's tile in the live texture: the four vertices of its octahedral quad (as
     * {@link #octahedralRect} writes them, the whole quad), the corner and the tile's size in
     * {@code UV1}, where the tile starts in {@code UV2}.
     */
    private static void liveTile(PoseStack.Pose at, VertexConsumer out, Billboard board) {
        ImpostorAtlas.Sheet sheet = board.sheet;
        int yaw = (int) Math.round(Math.floorMod(Math.round(board.yaw * 1000.0), 360_000L) / 360_000.0 * 65536.0) & 0xFFFF;
        float code = sheet.row() + 256 * (sheet.tiles() - 1) + 65536 * sheet.tall();
        float x = (float) board.x, y = (float) board.y, z = (float) board.z;
        float[] light = liveLight;
        for (int corner = 0; corner < 4; corner++) {
            out.addVertex(at, x, y, z)
                    .setColor(yaw >> 8, yaw & 0xFF, sheet.grid(), board.part)
                    .setUv((float) board.size, code)
                    .setOverlay(corner | board.tilePixels << 16)
                    .setLight(board.tileOrigin)
                    .setNormal(at, light[0], light[1], light[2]);
        }
    }

    /**
     * An octahedral figure under a shader pack, drawn from its live tile as a classic picture: the
     * octahedral shader's quad, square to the line of sight through the figure's middle and as large
     * as the frames the tile was drawn from ({@code octaCorner}), which it shows whole.
     */
    private static void liveQuad(PoseStack.Pose at, VertexConsumer out, Billboard board) {
        double mx = board.x, my = board.y, mz = board.z;
        double length = Math.sqrt(mx * mx + my * my + mz * mz);
        if (length < 1e-6) return;
        double fx = mx / length, fy = my / length, fz = mz / length;
        // The camera's right along the ground, and up square to the line of sight: octaCorner's.
        double sx = -fz, sz = fx, s = Math.sqrt(sx * sx + sz * sz);
        if (s < 1e-4) {
            sx = 1;
            sz = 0;
        } else {
            sx /= s;
            sz /= s;
        }
        double ux = -sz * fy, uy = sz * fx - sx * fz, uz = sx * fy;
        double half = board.size * board.tileScale * 0.5;
        float[] corners = CORNERS;
        for (int corner = 0; corner < 4; corner++) {
            double across = corner == 1 || corner == 2 ? half : -half, up = corner >= 2 ? half : -half;
            corners[corner * 3] = (float) (sx * across + ux * up);
            corners[corner * 3 + 1] = (float) (uy * up);
            corners[corner * 3 + 2] = (float) (sz * across + uz * up);
        }
        // Not leant back as the classic pictures are: square to the line of sight, the quad faces as the
        // visible sides of the model do on average, and the tile's shading (octaPackShade) makes up each side.
        float[] uv = board.tileUv;
        float ox = (float) mx, oy = (float) my, oz = (float) mz;
        vertex(at, out, board.light, ox + corners[0], oy + corners[1], oz + corners[2], uv[0], uv[3]);
        vertex(at, out, board.light, ox + corners[3], oy + corners[4], oz + corners[5], uv[1], uv[3]);
        vertex(at, out, board.light, ox + corners[6], oy + corners[7], oz + corners[8], uv[1], uv[2]);
        vertex(at, out, board.light, ox + corners[9], oy + corners[10], oz + corners[11], uv[0], uv[2]);
    }

    /** No light known: a zero normal, which the shader reads as such. */
    private static final float[] NO_LIGHT = {0f, 0f, 0f};
    /**
     * Where the shader pack's sun or moon is this frame ({@link ShaderPacks#shadowLight}), handed to the
     * live tiles' shader in their normal: it shades each pixel of a figure as the pack will light that
     * side of its model, against the light the pack gives the tile's quad. {@link #NO_LIGHT} when the
     * pack's light is not known: the figure is shaded by the game's light instead.
     */
    private static float[] liveLight = NO_LIGHT;

    /** The weights {@link ImpostorViews#pick} writes: one frame at a time, on the render thread. */
    private static final double[] WEIGHTS = new double[3];

    /**
     * An octahedral billboard for its shader: four vertices at the figure's middle that differ only
     * in which corner they are, or four for each of its bands ({@code impostorOctaBands}), fitted to
     * the outline of the frames the shader blends. Its shader places the corners and picks the frames.
     */
    private static void octahedral(PoseStack.Pose at, VertexConsumer out, Billboard board, boolean glow) {
        ImpostorAtlas.Sheet sheet = board.sheet;
        float pull = glow ? GLOW_PULL : 1f;
        float x = (float) board.x * pull, y = (float) board.y * pull, z = (float) board.z * pull;
        int yaw = (int) Math.round(Math.floorMod(Math.round(board.yaw * 1000.0), 360_000L) / 360_000.0 * 65536.0) & 0xFFFF;
        // Where its rows are on the page: its first row, the page's rows less one, and its own rows,
        // 8 bits, 8 bits, the rest (at most 2.2 million: whole in a float).
        float code = sheet.row() + 256 * (sheet.tiles() - 1) + 65536 * sheet.tall();
        // A glow layer is few pixels: the whole quad, without the bands of the figure's outline.
        long[] bands = !glow && FarConfig.get().impostorOctaBands ? ImpostorAtlas.bands(sheet) : null;
        if (bands == null) {
            octahedralRect(at, out, board, x, y, z, pull, yaw, code, 0, ImpostorPixels.BANDS, 0, ImpostorPixels.BAND_COLUMNS - 1);
            return;
        }
        // The frames the shader picks, picked the same way: their bands, side by side, cover what it draws.
        FarConfig config = FarConfig.get();
        int[] picked = ImpostorViews.pick(sheet.grid(), board.yaw, -board.x, -board.y, -board.z, WEIGHTS);
        long union0 = config.impostorOctaBlend ? 0 : bands[picked[0]];
        int[] left = new int[ImpostorPixels.BANDS], right = new int[ImpostorPixels.BANDS];
        for (int band = 0; band < ImpostorPixels.BANDS; band++) {
            left[band] = ImpostorPixels.BAND_COLUMNS;
            right[band] = -1;
            for (int i = 0; i < 3; i++) {
                long packed = config.impostorOctaBlend ? bands[picked[1 + i]] : union0;
                int l = (int) (packed >>> (8 * band)) & 0xF, r = (int) (packed >>> (8 * band + 4)) & 0xF;
                if (l > r) continue;
                left[band] = Math.min(left[band], l);
                right[band] = Math.max(right[band], r);
            }
        }
        // Small on screen, the bands go two by two, then four, then one: thin strips cost more than they save.
        double distance = Math.sqrt(board.x * board.x + board.y * board.y + board.z * board.z);
        double pixels = distance < 1e-3 ? Double.MAX_VALUE : board.size / distance * GhostRenderer.pixelsPerRadian();
        int strips = pixels < 8 ? 8 : pixels < 16 ? 4 : pixels < 32 ? 2 : 1;
        for (int first = 0; first < ImpostorPixels.BANDS; first += strips) {
            int l = ImpostorPixels.BAND_COLUMNS, r = -1;
            for (int band = first; band < first + strips; band++) {
                if (left[band] > right[band]) continue;
                l = Math.min(l, left[band]);
                r = Math.max(r, right[band]);
            }
            // An empty strip is not drawn at all.
            if (l > r) continue;
            octahedralRect(at, out, board, x, y, z, pull, yaw, code, first, strips, l, r);
        }
    }

    private static void octahedralRect(PoseStack.Pose at, VertexConsumer out, Billboard board, float x, float y, float z,
                                       float pull, int yaw, float code, int first, int strips, int left, int right) {
        int band = left | right << 4 | strips << 8;
        for (int corner = 0; corner < 4; corner++) {
            out.addVertex(at, x, y, z)
                    .setColor(yaw >> 8, yaw & 0xFF, board.sheet.grid(), board.part)
                    .setUv((float) board.size * pull, code)
                    .setOverlay(corner + 4 * first | band << 16)
                    .setLight(board.light)
                    .setNormal(at, 0f, 1f, 0f);
        }
    }

    private static void vertex(PoseStack.Pose at, VertexConsumer out, int light, float x, float y, float z,
                               float u, float v) {
        // Lit as a top face, which the game's light leaves at full brightness: the pictures
        // already carry the shading a model gets in the world. Only the light where the
        // figure stands (sky, torches, night) is applied on top. Shader packs never see this
        // normal: Iris takes the quad's own, which ImpostorLean turns up.
        out.addVertex(at, x, y, z)
                .setColor(255, 255, 255, alpha)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(at, 0f, 1f, 0f);
    }
}
