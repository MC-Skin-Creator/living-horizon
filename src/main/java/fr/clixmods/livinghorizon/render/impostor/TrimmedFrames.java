package fr.clixmods.livinghorizon.render.impostor;

import java.util.Arrays;

/**
 * The frames of a packed octahedral sheet ({@link PackedTexels}) cut to what they show and packed
 * together, instead of a whole tile each: a frame is the figure seen from one side, a cow end on a
 * third of its tile. Each frame keeps the rectangle of its tile where some alpha shows, at any level,
 * widened to whole multiples of {@link #STEP} pixels so that its edges fall on texels at every level,
 * and the rectangles are laid in rows (shelves), the tallest first, across a strip as wide as a page;
 * the sheet takes as many tile rows as the strip is tall, about half of the untrimmed ones. Where each
 * frame went is a texel of its own after the palette ({@link #rect}), read by the shaders
 * ({@code octaRect}). Asks the game nothing: any thread, and the unit tests.
 */
public final class TrimmedFrames {
    /** Pixels a rectangle's edges are a multiple of: a texel of the smallest level. */
    public static final int STEP = 1 << (ImpostorAtlas.MIPS - 1);

    /** Width of a sheet's palette row: its colours, then a texel per frame. */
    public static final int ROW = PackedTexels.COLOURS + ImpostorViews.frames(fr.clixmods.livinghorizon.FarConfig.MAX_OCTA_GRID);

    /** A frame that shows nothing: never read. */
    static final int EMPTY = 1 << 26;

    private TrimmedFrames() {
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
     * Packed levels ({@link ImpostorAtlas#MIPS}, frames a tile each, as {@link ImpostorPixels#stack}
     * lays them) and their palette of {@link PackedTexels#COLOURS}, trimmed: the levels of the strip
     * the rectangles are packed in, a whole number of tile rows, then the palette row of {@link #ROW}
     * with each frame's rectangle after the colours.
     */
    public static int[][] trim(int[][] packed, int[] palette, int frames) {
        int mips = ImpostorAtlas.MIPS, tile = ImpostorViews.TILE, wide = tile * ImpostorViews.VIEWS;
        int[][] boxes = new int[frames][];
        for (int frame = 0; frame < frames; frame++) boxes[frame] = box(packed, frame);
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
        int[][] out = new int[mips + 1][];
        for (int level = 0; level < mips; level++) {
            int side = tile >> level, w = wide >> level;
            int[] from = packed[level], to = new int[w * side * rows];
            // Empty texels: no colour, no alpha, the depth of the frame's plane.
            Arrays.fill(to, 128 << 24);
            for (int frame = 0; frame < frames; frame++) {
                int[] box = boxes[frame];
                if (box == null) continue;
                int sx = (ImpostorViews.frameX(frame) + box[0]) >> level, sy = (ImpostorViews.frameY(frame) + box[1]) >> level;
                int dx = at[frame][0] >> level, dy = at[frame][1] >> level;
                int bw = (box[2] - box[0]) >> level, bh = (box[3] - box[1]) >> level;
                for (int row = 0; row < bh; row++) System.arraycopy(from, (sy + row) * w + sx, to, (dy + row) * w + dx, bw);
            }
            out[level] = to;
        }
        int[] row = Arrays.copyOf(palette, ROW);
        for (int frame = 0; frame < ROW - PackedTexels.COLOURS; frame++) {
            int[] box = frame < frames ? boxes[frame] : null;
            row[PackedTexels.COLOURS + frame] = box == null ? EMPTY
                    : rect(box[0], box[1], box[2] - box[0], box[3] - box[1], at[frame][0], at[frame][1]);
        }
        out[mips] = row;
        return out;
    }

    private static int height(int[] box) {
        return box == null ? -1 : box[3] - box[1];
    }

    /**
     * Where some alpha shows in a frame at any level, in its tile's pixels, widened to {@link #STEP}:
     * left, top, right, bottom (exclusive); null when nothing shows.
     */
    private static int[] box(int[][] packed, int frame) {
        int tile = ImpostorViews.TILE, wide = tile * ImpostorViews.VIEWS;
        int left = tile, top = tile, right = 0, bottom = 0;
        for (int level = 0; level < ImpostorAtlas.MIPS; level++) {
            int side = tile >> level, w = wide >> level, scale = 1 << level;
            int fx = ImpostorViews.frameX(frame) >> level, fy = ImpostorViews.frameY(frame) >> level;
            int[] texels = packed[level];
            for (int y = 0; y < side; y++) {
                for (int x = 0; x < side; x++) {
                    if (PackedTexels.alphaOfTexel(texels[(fy + y) * w + fx + x]) == 0) continue;
                    left = Math.min(left, x * scale);
                    top = Math.min(top, y * scale);
                    right = Math.max(right, (x + 1) * scale);
                    bottom = Math.max(bottom, (y + 1) * scale);
                }
            }
        }
        if (right <= left) return null;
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
     * The bands of a trimmed sheet ({@link ImpostorPixels#bands}): each frame's strips read in its
     * rectangle.
     */
    public static long[] bands(int[] level0, int[] row, int grid) {
        int frames = ImpostorViews.frames(grid), wide = ImpostorViews.TILE * ImpostorViews.VIEWS, side = ImpostorViews.FRAME;
        int rows = side / ImpostorPixels.BANDS, columns = side / ImpostorPixels.BAND_COLUMNS;
        long[] out = new long[frames];
        for (int frame = 0; frame < frames; frame++) {
            int[] r = rect(row[PackedTexels.COLOURS + frame]);
            long packed = 0;
            for (int band = 0; band < ImpostorPixels.BANDS; band++) {
                int left = side, right = -1;
                for (int y = band * rows; y < (band + 1) * rows; y++) {
                    if (r == null || y < r[1] || y >= r[1] + r[3]) continue;
                    int at = (r[5] + y - r[1]) * wide + r[4];
                    for (int x = 0; x < r[2]; x++) {
                        if (PackedTexels.alphaOfTexel(level0[at + x]) == 0) continue;
                        left = Math.min(left, r[0] + x);
                        right = Math.max(right, r[0] + x);
                    }
                }
                int l = ImpostorPixels.BAND_COLUMNS - 1, rr = 0;
                if (right >= 0) {
                    l = Math.max(0, (left - 1) / columns);
                    rr = Math.min(ImpostorPixels.BAND_COLUMNS - 1, (right + 1) / columns);
                }
                packed |= (long) (l | rr << 4) << (8 * band);
            }
            out[frame] = packed;
        }
        return out;
    }
}
