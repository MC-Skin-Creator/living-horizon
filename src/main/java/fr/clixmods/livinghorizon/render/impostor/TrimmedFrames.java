package fr.clixmods.livinghorizon.render.impostor;

import org.jspecify.annotations.Nullable;

import java.util.Arrays;

/**
 * The frames of an octahedral sheet cut to what they show and packed together, instead of a whole
 * tile each: a frame is the figure seen from one side, a cow end on a third of its tile. Each frame
 * keeps the rectangle of its tile where some alpha shows, at any level, widened to whole multiples of
 * {@link #STEP} pixels so that its edges fall on texels at every level, and the rectangles are laid in
 * rows (shelves), the tallest first, across a strip as wide as a page; the sheet takes as many tile
 * rows as the strip is tall, about half of the untrimmed ones. Every octahedral sheet is trimmed,
 * whatever its texels hold: packed ({@link PackedTexels}), plain colours, or colours and a normal map,
 * both cut by the same rectangles. Where each frame went is a texel of its own in the sheet's row,
 * after the palette's colours (left empty when there is no palette) ({@link #rect}), read by the
 * shaders ({@code octaRect}) and kept on the CPU for the pictures a shader pack draws. Asks the game
 * nothing: any thread, and the unit tests.
 */
public final class TrimmedFrames {
    /** Pixels a rectangle's edges are a multiple of: a texel of the smallest level. */
    public static final int STEP = 1 << (ImpostorAtlas.MIPS - 1);

    /** Width of a sheet's row: its palette's colours, then a texel per frame. */
    public static final int ROW = PackedTexels.COLOURS + ImpostorViews.frames(fr.clixmods.livinghorizon.FarConfig.MAX_OCTA_GRID);

    /** A frame that shows nothing: never read. */
    static final int EMPTY = 1 << 26;

    /**
     * Pixels kept clear round what shows, inside each rectangle, for a sheet the game's sampler reads
     * (the pictures a shader pack draws): the quad stops {@link ImpostorRenderer#INSET} inside its
     * rectangle, half a texel of the smallest level, and the sampler's reach stays inside it. The
     * mod's shader reads one texel at a time and needs none.
     */
    public static final int MARGIN = STEP / 2;

    private TrimmedFrames() {
    }

    /**
     * An octahedral sheet's levels as its pages hold them, trimmed whatever they are: packed when
     * {@code pack} and its colours fit a palette ({@link PackedTexels#sheet}), its colours and normal
     * map apart otherwise; the colours alone without a normal map. A sheet a shader pack draws keeps
     * a {@link #MARGIN} round each figure for the game's sampler; the mod's shader reads texel by texel.
     */
    static int[][] sheet(ImpostorKey.Octahedral octa, int[][] levels, boolean pack) {
        if (trimmed(levels)) return levels;
        int mips = ImpostorAtlas.MIPS, frames = ImpostorViews.frames(octa.grid());
        if (pack && octa.shader() && levels.length == 2 * mips) return PackedTexels.sheet(levels, frames);
        int margin = octa.shader() ? 0 : MARGIN;
        int[] fills = levels.length == 2 * mips ? new int[]{0, octa.shader() ? ImpostorPixels.FRAME_FLAT : ImpostorPixels.FLAT} : new int[]{0};
        return trim(levels, fills, null, frames, margin);
    }

    /** Whether levels are an octahedral sheet's trimmed, its table last. */
    static boolean trimmed(int[][] levels) {
        int mips = ImpostorAtlas.MIPS;
        return levels.length == mips + 1 || levels.length == 2 * mips + 1;
    }

    /**
     * How levels worked out or read from disk are laid out ({@link ImpostorAtlas#PLAIN},
     * {@link ImpostorAtlas#NORMAL_MAPPED}, {@link ImpostorAtlas#PACKED}), by how many there are: with a
     * normal map, twice {@link ImpostorAtlas#MIPS} (and a table once trimmed); with one more than
     * {@link ImpostorAtlas#MIPS}, packed when its table holds a palette, whose colours are opaque,
     * plain colours trimmed otherwise.
     */
    static int layout(int[][] levels) {
        int mips = ImpostorAtlas.MIPS;
        if (levels.length >= 2 * mips) return ImpostorAtlas.NORMAL_MAPPED;
        if (levels.length == mips + 1) return levels[mips][0] >>> 24 != 0 ? ImpostorAtlas.PACKED : ImpostorAtlas.PLAIN;
        return ImpostorAtlas.PLAIN;
    }

    /**
     * A frame's rectangle as one texel, in steps of {@link #STEP}: where it starts in its tile
     * ({@code x0}, {@code y0}, 3 bits each), its size less one (3 bits each), and where it went in the
     * sheet ({@code dx}, 6 bits, {@code dy}, 8 bits).
     */
    static int rect(int x0, int y0, int w, int h, int dx, int dy) {
        return x0 / STEP | y0 / STEP << 3 | (w / STEP - 1) << 6 | (h / STEP - 1) << 9 | dx / STEP << 12 | dy / STEP << 18;
    }

    /** The rectangle of a texel of {@link #rect}, in pixels: x0, y0, w, h, dx, dy; null for an empty frame. */
    public static int[] rect(int texel) {
        if ((texel & EMPTY) != 0) return null;
        return new int[]{(texel & 7) * STEP, (texel >> 3 & 7) * STEP, ((texel >> 6 & 7) + 1) * STEP, ((texel >> 9 & 7) + 1) * STEP,
                (texel >> 12 & 63) * STEP, (texel >> 18 & 255) * STEP};
    }

    /**
     * An octahedral sheet's levels ({@link ImpostorAtlas#MIPS} per set, frames a tile each, as
     * {@link ImpostorPixels#stack} lays them) trimmed: for each set, the levels of the strip the
     * rectangles are packed in, a whole number of tile rows, then the row of {@link #ROW} texels, the
     * palette's colours (empty without one) and each frame's rectangle. The first set's alpha says
     * where each frame shows; the others (a normal map) carry the same alpha and are cut alike.
     *
     * @param levels  the sets of levels one after the other: the colours, packed or not, then the normal map's if any
     * @param fills   what the strip holds where no frame is, per set
     * @param palette the palette of a packed sheet, null for plain colours
     * @param margin  pixels kept clear round what shows ({@link #MARGIN}, or 0)
     */
    public static int[][] trim(int[][] levels, int[] fills, int @Nullable [] palette, int frames, int margin) {
        int mips = ImpostorAtlas.MIPS, tile = ImpostorViews.TILE, wide = tile * ImpostorViews.VIEWS;
        boolean packed = palette != null;
        int[][] boxes = new int[frames][];
        for (int frame = 0; frame < frames; frame++) boxes[frame] = box(levels, frame, packed, margin);
        // The tallest first, each shelf as tall as its first, left to right.
        Integer[] order = new Integer[frames];
        for (int i = 0; i < frames; i++) order[i] = i;
        Arrays.sort(order, (a, b) -> Integer.compare(height(boxes[b]), height(boxes[a])));
        int[][] at = new int[frames][];
        int x = 0, y = 0, shelf = 0;
        for (int frame : order) {
            int[] box = boxes[frame];
            if (box == null) continue;
            int w = box[2] - box[0], h = box[3] - box[1];
            if (x + w > wide) {
                y += shelf;
                x = 0;
                shelf = 0;
            }
            at[frame] = new int[]{x, y};
            x += w;
            shelf = Math.max(shelf, h);
        }
        int rows = Math.max(1, (y + shelf + tile - 1) / tile);
        int[][] out = new int[fills.length * mips + 1][];
        for (int set = 0; set < fills.length; set++) {
            for (int level = 0; level < mips; level++) {
                int side = tile >> level, w = wide >> level;
                int[] from = levels[set * mips + level], to = new int[w * side * rows];
                Arrays.fill(to, fills[set]);
                for (int frame = 0; frame < frames; frame++) {
                    int[] box = boxes[frame];
                    if (box == null) continue;
                    int sx = (ImpostorViews.frameX(frame) + box[0]) >> level, sy = (ImpostorViews.frameY(frame) + box[1]) >> level;
                    int dx = at[frame][0] >> level, dy = at[frame][1] >> level;
                    int bw = (box[2] - box[0]) >> level, bh = (box[3] - box[1]) >> level;
                    for (int row = 0; row < bh; row++) System.arraycopy(from, (sy + row) * w + sx, to, (dy + row) * w + dx, bw);
                }
                out[set * mips + level] = to;
            }
        }
        int[] row = palette != null ? Arrays.copyOf(palette, ROW) : new int[ROW];
        for (int frame = 0; frame < ROW - PackedTexels.COLOURS; frame++) {
            int[] box = frame < frames ? boxes[frame] : null;
            row[PackedTexels.COLOURS + frame] = box == null ? EMPTY
                    : rect(box[0], box[1], box[2] - box[0], box[3] - box[1], at[frame][0], at[frame][1]);
        }
        out[fills.length * mips] = row;
        return out;
    }

    /**
     * An octahedral sheet's glow layer ({@link ImpostorAtlas#MIPS} levels, frames a tile each) cut by
     * the rectangles of its sheet once trimmed ({@code sheet}, its table last) and put where they went,
     * in a strip as tall as the sheet's: the shaders and the pictures a shader pack draws read it at the
     * same texels as the colours, empty elsewhere. As it is when the sheet is not trimmed.
     */
    public static int[][] cut(int[][] glow, int[][] sheet, int frames) {
        if (!trimmed(sheet)) return glow;
        int mips = ImpostorAtlas.MIPS, tile = ImpostorViews.TILE, wide = tile * ImpostorViews.VIEWS;
        int[] row = sheet[sheet.length - 1];
        int rows = Math.max(1, sheet[0].length / (wide * tile));
        int[][] out = new int[mips][];
        for (int level = 0; level < mips; level++) {
            int side = tile >> level, w = wide >> level;
            int[] from = glow[level], to = out[level] = new int[w * side * rows];
            for (int frame = 0; frame < frames; frame++) {
                int[] r = rect(row[PackedTexels.COLOURS + frame]);
                if (r == null) continue;
                int sx = (ImpostorViews.frameX(frame) + r[0]) >> level, sy = (ImpostorViews.frameY(frame) + r[1]) >> level;
                int dx = r[4] >> level, dy = r[5] >> level, bw = r[2] >> level, bh = r[3] >> level;
                for (int y = 0; y < bh; y++) System.arraycopy(from, (sy + y) * w + sx, to, (dy + y) * w + dx, bw);
            }
        }
        return out;
    }

    private static int height(int[] box) {
        return box == null ? -1 : box[3] - box[1];
    }

    /** A texel's alpha, 0 to 255: a packed texel's as the shaders read it, a colour's its own. */
    static int alpha(int texel, boolean packed) {
        return packed ? PackedTexels.alphaOfTexel(texel) : texel >>> 24;
    }

    /**
     * Where some alpha shows in a frame at any level, in its tile's pixels, {@code margin} pixels
     * wider on every side within its tile, then widened to {@link #STEP}: left, top, right, bottom
     * (exclusive); null when nothing shows.
     */
    private static int[] box(int[][] levels, int frame, boolean packed, int margin) {
        int tile = ImpostorViews.TILE, wide = tile * ImpostorViews.VIEWS;
        int left = tile, top = tile, right = 0, bottom = 0;
        for (int level = 0; level < ImpostorAtlas.MIPS; level++) {
            int side = tile >> level, w = wide >> level, scale = 1 << level;
            int fx = ImpostorViews.frameX(frame) >> level, fy = ImpostorViews.frameY(frame) >> level;
            int[] texels = levels[level];
            for (int y = 0; y < side; y++) {
                for (int x = 0; x < side; x++) {
                    if (alpha(texels[(fy + y) * w + fx + x], packed) == 0) continue;
                    left = Math.min(left, x * scale);
                    top = Math.min(top, y * scale);
                    right = Math.max(right, (x + 1) * scale);
                    bottom = Math.max(bottom, (y + 1) * scale);
                }
            }
        }
        if (right <= left) return null;
        left = Math.max(0, left - margin);
        top = Math.max(0, top - margin);
        right = Math.min(tile, right + margin);
        bottom = Math.min(tile, bottom + margin);
        return new int[]{left / STEP * STEP, top / STEP * STEP, (right + STEP - 1) / STEP * STEP, (bottom + STEP - 1) / STEP * STEP};
    }

    /**
     * The trimmed sheet back as {@link ImpostorPixels#stack} lays a sheet out, its frames a tile each
     * ({@code tall} tile rows), level 0: for the impostor screen.
     */
    public static int[] untrim(int[] level0, int[] row, int frames, int tall, int fill) {
        int tile = ImpostorViews.TILE, wide = tile * ImpostorViews.VIEWS;
        int[] out = new int[wide * tile * tall];
        Arrays.fill(out, fill);
        for (int frame = 0; frame < frames; frame++) {
            int[] r = rect(row[PackedTexels.COLOURS + frame]);
            // A rectangle past the strip read belongs to no sheet of it.
            if (r == null || (r[5] + r[3]) * wide > level0.length) continue;
            int tx = ImpostorViews.frameX(frame) + r[0], ty = ImpostorViews.frameY(frame) + r[1];
            for (int y = 0; y < r[3]; y++) System.arraycopy(level0, (r[5] + y) * wide + r[4], out, (ty + y) * wide + tx, r[2]);
        }
        return out;
    }

    /**
     * The rectangles of a sheet's frames, one texel of {@link #rect} each, out of its row: kept on the
     * CPU for the pictures a shader pack draws ({@link ImpostorRenderer}).
     */
    public static int[] rects(int[] row, int frames) {
        return Arrays.copyOfRange(row, PackedTexels.COLOURS, PackedTexels.COLOURS + frames);
    }

    /**
     * A trimmed normal map's level 0 with its sheet's rectangles in its alpha, which the mod's shader
     * never reads otherwise: a page with a normal map has no room for a table of its own. The four
     * bytes of frame {@code f}'s texel of {@link #rect}, lowest first, go into the alpha of texels
     * {@code 4f} to {@code 4f + 3} of the strip, counted row by row from its first; the shaders read
     * them back the same way.
     */
    public static int[] inAlpha(int[] level0, int[] row, int frames) {
        int[] out = level0.clone();
        for (int frame = 0; frame < frames; frame++) {
            int texel = row[PackedTexels.COLOURS + frame];
            for (int k = 0; k < 4; k++) {
                int i = 4 * frame + k;
                out[i] = out[i] & 0x00FFFFFF | (texel >>> 8 * k & 255) << 24;
            }
        }
        return out;
    }

    /**
     * The bands of a trimmed sheet ({@link ImpostorPixels#bands}): each frame's strips read in its
     * rectangle, its texels packed or plain colours.
     */
    public static long[] bands(int[] level0, int[] row, int grid, boolean packed) {
        int frames = ImpostorViews.frames(grid), wide = ImpostorViews.TILE * ImpostorViews.VIEWS, side = ImpostorViews.FRAME;
        int rows = side / ImpostorPixels.BANDS, columns = side / ImpostorPixels.BAND_COLUMNS;
        long[] out = new long[frames];
        for (int frame = 0; frame < frames; frame++) {
            int[] r = rect(row[PackedTexels.COLOURS + frame]);
            long bands = 0;
            for (int band = 0; band < ImpostorPixels.BANDS; band++) {
                int left = side, right = -1;
                for (int y = band * rows; y < (band + 1) * rows; y++) {
                    if (r == null || y < r[1] || y >= r[1] + r[3]) continue;
                    int at = (r[5] + y - r[1]) * wide + r[4];
                    for (int x = 0; x < r[2]; x++) {
                        if (alpha(level0[at + x], packed) == 0) continue;
                        left = Math.min(left, r[0] + x);
                        right = Math.max(right, r[0] + x);
                    }
                }
                int l = ImpostorPixels.BAND_COLUMNS - 1, rr = 0;
                if (right >= 0) {
                    l = Math.max(0, (left - 1) / columns);
                    rr = Math.min(ImpostorPixels.BAND_COLUMNS - 1, (right + 1) / columns);
                }
                bands |= (long) (l | rr << 4) << (8 * band);
            }
            out[frame] = bands;
        }
        return out;
    }
}
