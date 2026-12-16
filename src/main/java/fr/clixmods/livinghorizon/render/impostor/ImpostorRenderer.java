package fr.clixmods.livinghorizon.render.impostor;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.compat.IrisEntity;
import fr.clixmods.livinghorizon.render.GhostRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.clixmods.livinghorizon.render.Sink;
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
         * The kind of its figures when they give themselves light: a page's figures of such a kind have a
         * batch of their own per kind ({@link #litBatch}).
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
                if (glow && !ImpostorAtlas.glows(board.sheet)) continue;
                if (board.sheet.octahedral() && board.sheet.forShader() != ImpostorAtlas.octahedralShader()) continue;
                if (shaded(board.sheet)) octahedral(at, out, board, glow);
                else quad(at, out, board, glow);
            }
        }

        void clear() {
            boards.clear();
            glows = false;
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
     * The batches of the figures that give themselves light in the submission going on, one per page and
     * kind: the pages are shared among kinds, and a shader pack lights a whole batch up as the kind it is
     * told, a cow beside a blaze too.
     */
    private static final List<PageBatch> LIT_BY_PAGE = new ArrayList<>();

    private ImpostorRenderer() {
    }

    public static void beginFrame() {
        for (int i = 0; i < count; i++) FRAME.get(i).sheet = null;
        count = 0;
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
            // A sheet baked for the octahedral shader (packed texels, frames trimmed to the texel) or for a
            // shader pack's sampler: left out the frame the other one took over.
            if (board.sheet.octahedral() && board.sheet.forShader() != ImpostorAtlas.octahedralShader()) continue;
            // The camera's right along the ground: forward is (x, z), and right is forward x up.
            board.rightX = (float) (-board.z / across);
            board.rightZ = (float) (board.x / across);
            up(board, board.up);
            // An octahedral sheet is drawn by a render type of its own, its page's number doubled.
            int page = board.sheet.page() * 2 + (shaded(board.sheet) ? 1 : 0);
            PageBatch batch;
            if (board.lit != null) {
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
            ImpostorAtlas.Sheet sheet = batch.boards.get(0).sheet;
            int page = sheet.page();
            byPage[page * 2 + (shaded(sheet) ? 1 : 0)] = null;
            boolean shaded = shaded(sheet);
            int before = batch.lit == null ? IrisEntity.NONE : IrisEntity.begin(batch.lit);
            collector.draw(pose, shaded ? OctahedralImpostors.type(page, sheet.layout()) : ImpostorAtlas.type(page), batch);
            IrisEntity.end(before);
            if (batch.glows) {
                collector.drawOver(pose, shaded ? OctahedralImpostors.glowType(page, sheet.layout()) : ImpostorAtlas.glowType(page),
                        batch.glow);
            }
        }
        LIT_BY_PAGE.clear();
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
            quad(outlined.at, buffers.getBuffer(ImpostorAtlas.type(board.sheet.page())), board, false);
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

    /** The quad of one billboard, at {@code at}, the camera's pose: the billboard is placed from it. */
    private static void quad(PoseStack.Pose at, VertexConsumer out, Billboard board, boolean glow) {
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
        ImpostorLean.lean(board.x, board.y, board.z, board.x + up[0] * middle, board.y + up[1] * middle,
                board.z + up[2] * middle, corners);
        float ox = (float) board.x, oy = (float) board.y, oz = (float) board.z, pull = glow ? GLOW_PULL : 1f;
        int light = glow ? FULL_LIGHT : board.light;
        vertex(at, out, light, (ox + corners[0]) * pull, (oy + corners[1]) * pull, (oz + corners[2]) * pull, u0, vBottom);
        vertex(at, out, light, (ox + corners[3]) * pull, (oy + corners[4]) * pull, (oz + corners[5]) * pull, u1, vBottom);
        vertex(at, out, light, (ox + corners[6]) * pull, (oy + corners[7]) * pull, (oz + corners[8]) * pull, u1, vTop);
        vertex(at, out, light, (ox + corners[9]) * pull, (oy + corners[10]) * pull, (oz + corners[11]) * pull, u0, vTop);
    }

    /** Whether a sheet is drawn by the octahedral shader: an octahedral one, without a shader pack. */
    private static boolean shaded(ImpostorAtlas.Sheet sheet) {
        return sheet.octahedral() && ImpostorAtlas.octahedralShader();
    }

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
                    .setColor(yaw >> 8, yaw & 0xFF, board.sheet.grid(), 255)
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
                .setColor(255, 255, 255, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(at, 0f, 1f, 0f);
    }
}
