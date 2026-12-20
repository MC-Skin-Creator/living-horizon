package fr.clixmods.livinghorizon.render.impostor;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The frames of an octahedral sheet cut to what they show, packed together, and read back where they
 * were: packed texels, plain colours, and colours with their normal map.
 */
class TrimmedFramesTest {
    private static final int GRID = 8, FRAMES = ImpostorViews.frames(GRID), TALL = ImpostorViews.tall(GRID);
    private static final int WIDE = ImpostorViews.TILE * ImpostorViews.VIEWS;

    /** A packed texel: a palette place, an alpha (0 to 255) and a depth. */
    private static int texel(int place, int alpha, int depth) {
        int code = PackedTexels.alpha(alpha);
        return depth << 24 | (code >> 3) << 21 | (code & 7) << 13 | place;
    }

    /** A packed sheet trimmed as the atlas trims it for the octahedral shader. */
    private static int[][] trim(int[][] packed) {
        int[] palette = new int[PackedTexels.COLOURS];
        java.util.Arrays.fill(palette, 0xFF000000);
        return TrimmedFrames.trim(packed, new int[]{PackedTexels.EMPTY}, palette, FRAMES, 0);
    }

    /**
     * The packed levels of an octahedral sheet of grid 8, frames a tile each: frame f shows a block
     * of its own size and place, every frame a different one, the first frame nothing at all; the
     * smaller levels hold the block where any of the pixels below shows.
     */
    private static int[][] sheet() {
        int[][] levels = new int[ImpostorAtlas.MIPS][];
        for (int level = 0; level < levels.length; level++) {
            int side = ImpostorViews.TILE >> level, w = WIDE >> level;
            levels[level] = new int[w * side * TALL];
            java.util.Arrays.fill(levels[level], texel(0, 0, 128));
            for (int frame = 1; frame < FRAMES; frame++) {
                int x0 = 3 + frame % 5 * 7, y0 = 1 + frame % 4 * 9, x1 = x0 + 5 + frame % 3 * 6, y1 = y0 + 9 + frame % 6 * 4;
                int fx = ImpostorViews.frameX(frame) >> level, fy = ImpostorViews.frameY(frame) >> level;
                for (int y = y0 >> level; y <= (y1 - 1) >> level; y++) {
                    for (int x = x0 >> level; x <= (x1 - 1) >> level; x++) {
                        levels[level][(fy + y) * w + fx + x] = texel((frame + x + y) % 200, 255 - level * 30, 40 + frame);
                    }
                }
            }
        }
        return levels;
    }

    @Test
    void everyFrameIsReadBackWhereItWas() {
        int[][] levels = sheet(), trimmed = trim(levels);
        int[] back = TrimmedFrames.untrim(trimmed[0], trimmed[ImpostorAtlas.MIPS], FRAMES, TALL, texel(0, 0, 128));
        for (int i = 0; i < back.length; i++) {
            if (PackedTexels.alphaOfTexel(levels[0][i]) > 0) assertEquals(levels[0][i], back[i], "texel " + i);
        }
    }

    @Test
    void trimmedFramesTakeFewerRows() {
        int[][] trimmed = trim(sheet());
        int rows = trimmed[0].length / (WIDE * ImpostorViews.TILE);
        assertTrue(rows < TALL, rows + " tile rows of " + TALL);
        // Every level is as many rows down.
        for (int level = 1; level < ImpostorAtlas.MIPS; level++) {
            int side = ImpostorViews.TILE >> level;
            assertEquals((WIDE >> level) * side * rows, trimmed[level].length);
        }
        assertTrue(ImpostorPixels.fitsTrimmed(trimmed, ImpostorAtlas.MIPS, TALL, TrimmedFrames.ROW));
    }

    @Test
    void theSmallerLevelsOfAFrameStayInItsRectangle() {
        int[][] levels = sheet(), trimmed = trim(levels);
        int last = ImpostorAtlas.MIPS - 1, side = ImpostorViews.TILE >> last, w = WIDE >> last;
        for (int frame = 0; frame < FRAMES; frame++) {
            int[] rect = TrimmedFrames.rect(trimmed[ImpostorAtlas.MIPS][PackedTexels.COLOURS + frame]);
            int fx = ImpostorViews.frameX(frame) >> last, fy = ImpostorViews.frameY(frame) >> last;
            for (int y = 0; y < side; y++) {
                for (int x = 0; x < side; x++) {
                    int texel = levels[last][(fy + y) * w + fx + x];
                    if (PackedTexels.alphaOfTexel(texel) == 0) continue;
                    int px = x << last, py = y << last;
                    assertTrue(rect != null && px >= rect[0] && py >= rect[1] && px < rect[0] + rect[2] && py < rect[1] + rect[3],
                            "frame " + frame + " at " + px + ", " + py);
                    int tx = (rect[4] + px - rect[0]) >> last, ty = (rect[5] + py - rect[1]) >> last;
                    assertEquals(texel, trimmed[last][ty * w + tx]);
                }
            }
        }
    }

    @Test
    void aFrameThatShowsNothingIsEmpty() {
        int[][] trimmed = trim(sheet());
        assertNull(TrimmedFrames.rect(trimmed[ImpostorAtlas.MIPS][PackedTexels.COLOURS]));
        // Past the last frame too.
        assertNull(TrimmedFrames.rect(trimmed[ImpostorAtlas.MIPS][TrimmedFrames.ROW - 1]));
    }

    @Test
    void theBandsAreTheUntrimmedOnes() {
        int[][] levels = sheet(), trimmed = trim(levels);
        assertArrayEquals(ImpostorPixels.bands(levels[0], GRID, true), TrimmedFrames.bands(trimmed[0], trimmed[ImpostorAtlas.MIPS], GRID, true));
    }

    @Test
    void aRectangleKeepsItsEdgesToTheLast() {
        int[] rect = TrimmedFrames.rect(TrimmedFrames.rect(56, 48, 8, 16, 504, 2040));
        assertArrayEquals(new int[]{56, 48, 8, 16, 504, 2040}, rect);
        rect = TrimmedFrames.rect(TrimmedFrames.rect(0, 0, 64, 64, 0, 0));
        assertArrayEquals(new int[]{0, 0, 64, 64, 0, 0}, rect);
    }

    /**
     * The same sheet in plain colours (0xAABBGGRR) and its normal map, as the atlas bakes it for a
     * look of too many colours or for a shader pack: the alpha of both is the colours'.
     */
    private static int[][] colourSheet() {
        int mips = ImpostorAtlas.MIPS;
        int[][] packed = sheet(), levels = new int[2 * mips][];
        for (int level = 0; level < mips; level++) {
            levels[level] = new int[packed[level].length];
            levels[mips + level] = new int[packed[level].length];
            for (int i = 0; i < packed[level].length; i++) {
                int alpha = PackedTexels.alphaOfTexel(packed[level][i]);
                levels[level][i] = alpha == 0 ? 0 : alpha << 24 | (i * 2654435761L % 0xFFFFFF > 0 ? (int) (i * 2654435761L % 0xFFFFFF) : 1);
                levels[mips + level][i] = alpha == 0 ? ImpostorPixels.FRAME_FLAT : alpha << 24 | (i % 251) << 16 | (i % 13) << 8 | i % 7;
            }
        }
        return levels;
    }

    @Test
    void plainColoursAreTrimmedToo() {
        int mips = ImpostorAtlas.MIPS;
        int[][] levels = java.util.Arrays.copyOf(colourSheet(), mips);
        int[][] trimmed = TrimmedFrames.trim(levels, new int[]{0}, null, FRAMES, 0);
        assertEquals(mips + 1, trimmed.length);
        assertTrue(ImpostorPixels.fitsTrimmed(trimmed, mips, TALL, TrimmedFrames.ROW));
        assertTrue(trimmed[0].length < levels[0].length, "fewer rows");
        // No palette: its table's colours are empty, and the atlas tells it from a packed sheet by that.
        for (int i = 0; i < PackedTexels.COLOURS; i++) assertEquals(0, trimmed[mips][i]);
        assertEquals(ImpostorAtlas.PLAIN, TrimmedFrames.layout(trimmed));
        int[] back = TrimmedFrames.untrim(trimmed[0], trimmed[mips], FRAMES, TALL, 0);
        for (int i = 0; i < back.length; i++) {
            if (levels[0][i] >>> 24 > 0) assertEquals(levels[0][i], back[i], "texel " + i);
        }
        assertArrayEquals(ImpostorPixels.bands(levels[0], GRID, false), TrimmedFrames.bands(trimmed[0], trimmed[mips], GRID, false));
    }

    @Test
    void aNormalMapIsCutByTheColoursRectangles() {
        int mips = ImpostorAtlas.MIPS;
        int[][] levels = colourSheet();
        int[][] trimmed = TrimmedFrames.trim(levels, new int[]{0, ImpostorPixels.FRAME_FLAT}, null, FRAMES, 0);
        assertEquals(2 * mips + 1, trimmed.length);
        assertTrue(ImpostorPixels.fitsTrimmed(trimmed, 2 * mips, TALL, TrimmedFrames.ROW));
        assertEquals(ImpostorAtlas.NORMAL_MAPPED, TrimmedFrames.layout(trimmed));
        int[] row = trimmed[2 * mips];
        int[] colours = TrimmedFrames.untrim(trimmed[0], row, FRAMES, TALL, 0);
        int[] normals = TrimmedFrames.untrim(trimmed[mips], row, FRAMES, TALL, ImpostorPixels.FRAME_FLAT);
        for (int i = 0; i < colours.length; i++) {
            if (levels[0][i] >>> 24 == 0) continue;
            assertEquals(levels[0][i], colours[i], "colour " + i);
            assertEquals(levels[mips][i], normals[i], "normal " + i);
        }
        // Where no frame is, the normal map holds a flat normal at the frame's plane.
        assertEquals(ImpostorPixels.FRAME_FLAT, trimmed[mips][trimmed[mips].length - 1]);
    }

    @Test
    void aGlowLayerIsCutByTheColoursRectangles() {
        int mips = ImpostorAtlas.MIPS;
        int[][] levels = java.util.Arrays.copyOf(colourSheet(), mips);
        int[][] trimmed = TrimmedFrames.trim(levels, new int[]{0}, null, FRAMES, 0);
        // What glows: every other shown texel, at each level.
        int[][] glow = new int[mips][];
        for (int level = 0; level < mips; level++) {
            glow[level] = new int[levels[level].length];
            for (int i = 0; i < glow[level].length; i++) {
                if (levels[level][i] >>> 24 != 0 && i % 2 == 0) glow[level][i] = 0xFF00FF00 | i % 200;
            }
        }
        int[][] cut = TrimmedFrames.cut(glow, trimmed, FRAMES);
        assertEquals(mips, cut.length);
        for (int level = 0; level < mips; level++) assertEquals(trimmed[level].length, cut[level].length, "level " + level);
        // Read back where it was, as the colours are: the same texels glow.
        int[] back = TrimmedFrames.untrim(cut[0], trimmed[mips], FRAMES, TALL, 0);
        for (int i = 0; i < back.length; i++) {
            if (levels[0][i] >>> 24 != 0) assertEquals(glow[0][i], back[i], "texel " + i);
        }
        // An untrimmed sheet keeps its glow layer as it is.
        assertTrue(glow == TrimmedFrames.cut(glow, levels, FRAMES));
    }

    @Test
    void aMarginKeepsTheFigureClearOfItsRectanglesEdges() {
        int mips = ImpostorAtlas.MIPS, margin = TrimmedFrames.MARGIN, tile = ImpostorViews.TILE;
        int[][] levels = java.util.Arrays.copyOf(colourSheet(), mips);
        int[][] tight = TrimmedFrames.trim(levels, new int[]{0}, null, FRAMES, 0);
        int[][] wide = TrimmedFrames.trim(levels, new int[]{0}, null, FRAMES, margin);
        assertTrue(wide[0].length >= tight[0].length);
        for (int frame = 0; frame < FRAMES; frame++) {
            int[] rect = TrimmedFrames.rect(wide[mips][PackedTexels.COLOURS + frame]);
            int fx = ImpostorViews.frameX(frame), fy = ImpostorViews.frameY(frame);
            for (int y = 0; y < tile; y++) {
                for (int x = 0; x < tile; x++) {
                    if (levels[0][(fy + y) * WIDE + fx + x] >>> 24 == 0) continue;
                    // At least the margin in from an edge of its rectangle, unless that edge is its tile's.
                    assertTrue(rect[0] == 0 || x - rect[0] >= margin, "frame " + frame + " left");
                    assertTrue(rect[1] == 0 || y - rect[1] >= margin, "frame " + frame + " top");
                    assertTrue(rect[0] + rect[2] == tile || rect[0] + rect[2] - 1 - x >= margin, "frame " + frame + " right");
                    assertTrue(rect[1] + rect[3] == tile || rect[1] + rect[3] - 1 - y >= margin, "frame " + frame + " bottom");
                }
            }
        }
    }

    @Test
    void theRectanglesRideInTheNormalMapsAlpha() {
        int mips = ImpostorAtlas.MIPS;
        int[][] trimmed = TrimmedFrames.trim(colourSheet(), new int[]{0, ImpostorPixels.FRAME_FLAT}, null, FRAMES, 0);
        int[] row = trimmed[2 * mips], normals = trimmed[mips];
        int[] carried = TrimmedFrames.inAlpha(normals, row, FRAMES);
        for (int frame = 0; frame < FRAMES; frame++) {
            int texel = 0;
            for (int k = 0; k < 4; k++) texel |= (carried[4 * frame + k] >>> 24) << 8 * k;
            assertEquals(row[PackedTexels.COLOURS + frame], texel, "frame " + frame);
        }
        // Only the alpha changes: the normal and the depth the shader reads stay.
        for (int i = 0; i < normals.length; i++) assertEquals(normals[i] & 0xFFFFFF, carried[i] & 0xFFFFFF, "texel " + i);
        // The level it was handed is left as it was: it is saved to disk and hashed as baked.
        assertArrayEquals(TrimmedFrames.trim(colourSheet(), new int[]{0, ImpostorPixels.FRAME_FLAT}, null, FRAMES, 0)[mips], normals);
    }
}
