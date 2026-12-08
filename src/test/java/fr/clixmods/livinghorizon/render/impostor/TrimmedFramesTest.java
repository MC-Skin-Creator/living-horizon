package fr.clixmods.livinghorizon.render.impostor;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The frames of a packed sheet cut to what they show, packed together, and read back where they were. */
class TrimmedFramesTest {
    private static final int GRID = 8, FRAMES = ImpostorViews.frames(GRID), TALL = ImpostorViews.tall(GRID);
    private static final int WIDE = ImpostorViews.TILE * ImpostorViews.VIEWS;

    /** A packed texel: a palette place, an alpha (0 to 255) and a depth. */
    private static int texel(int place, int alpha, int depth) {
        int code = PackedTexels.alpha(alpha);
        return depth << 24 | (code >> 3) << 21 | (code & 7) << 13 | place;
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
        int[][] levels = sheet(), trimmed = TrimmedFrames.trim(levels, new int[PackedTexels.COLOURS], FRAMES);
        int[] back = TrimmedFrames.untrim(trimmed[0], trimmed[ImpostorAtlas.MIPS], FRAMES, TALL, texel(0, 0, 128));
        for (int i = 0; i < back.length; i++) {
            if (PackedTexels.alphaOfTexel(levels[0][i]) > 0) assertEquals(levels[0][i], back[i], "texel " + i);
        }
    }

    @Test
    void trimmedFramesTakeFewerRows() {
        int[][] trimmed = TrimmedFrames.trim(sheet(), new int[PackedTexels.COLOURS], FRAMES);
        int rows = trimmed[0].length / (WIDE * ImpostorViews.TILE);
        assertTrue(rows < TALL, rows + " tile rows of " + TALL);
        // Every level is as many rows down.
        for (int level = 1; level < ImpostorAtlas.MIPS; level++) {
            int side = ImpostorViews.TILE >> level;
            assertEquals((WIDE >> level) * side * rows, trimmed[level].length);
        }
        assertTrue(ImpostorPixels.fitsPacked(trimmed, TALL, TrimmedFrames.ROW));
    }

    @Test
    void theSmallerLevelsOfAFrameStayInItsRectangle() {
        int[][] levels = sheet(), trimmed = TrimmedFrames.trim(levels, new int[PackedTexels.COLOURS], FRAMES);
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
        int[][] trimmed = TrimmedFrames.trim(sheet(), new int[PackedTexels.COLOURS], FRAMES);
        assertNull(TrimmedFrames.rect(trimmed[ImpostorAtlas.MIPS][PackedTexels.COLOURS]));
        // Past the last frame too.
        assertNull(TrimmedFrames.rect(trimmed[ImpostorAtlas.MIPS][TrimmedFrames.ROW - 1]));
    }

    @Test
    void theBandsAreTheUntrimmedOnes() {
        int[][] levels = sheet(), trimmed = TrimmedFrames.trim(levels, new int[PackedTexels.COLOURS], FRAMES);
        assertArrayEquals(ImpostorPixels.bands(levels[0], GRID, true), TrimmedFrames.bands(trimmed[0], trimmed[ImpostorAtlas.MIPS], GRID));
    }

    @Test
    void aRectangleKeepsItsEdgesToTheLast() {
        int[] rect = TrimmedFrames.rect(TrimmedFrames.rect(56, 48, 8, 16, 504, 2040));
        assertArrayEquals(new int[]{56, 48, 8, 16, 504, 2040}, rect);
        rect = TrimmedFrames.rect(TrimmedFrames.rect(0, 0, 64, 64, 0, 0));
        assertArrayEquals(new int[]{0, 0, 64, 64, 0, 0}, rect);
    }
}
