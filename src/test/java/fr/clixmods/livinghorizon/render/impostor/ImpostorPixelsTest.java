package fr.clixmods.livinghorizon.render.impostor;

import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImpostorPixelsTest {
    private static final int RED = 0xFF0000FF, CLEAR = 0;

    private static int alpha(int pixel) {
        return pixel >>> 24;
    }

    private static int red(int pixel) {
        return pixel & 0xFF;
    }

    @Test
    void halvingWeighsColoursByHowOpaqueTheyAre() {
        // One red pixel and three see-through black ones: a quarter opaque, and red.
        int[] half = ImpostorPixels.halve(new int[]{RED, CLEAR, CLEAR, CLEAR}, 2);
        assertEquals(1, half.length);
        assertEquals(255, red(half[0]));
        assertEquals(64, alpha(half[0]));
    }

    @Test
    void whatWasBlendedOverTheEmptyPictureKeepsItsOwnColour() {
        // A slime's outer layer, green at 60 % over nothing: drawn as green times 0.6 beside an alpha
        // of 0.6, which read as a dark green edge. Straightened, it is its own green again; a solid
        // pixel and an empty one are left as they are.
        int green = 200, a = 153;
        int blended = a << 24 | (green * a / 255) << 8;
        int[][] views = {{blended, RED, CLEAR}};
        ImpostorPixels.straighten(views);
        assertEquals(green, views[0][0] >> 8 & 0xFF, 1);
        assertEquals(a, alpha(views[0][0]));
        assertEquals(RED, views[0][1]);
        assertEquals(CLEAR, views[0][2]);
    }

    @Test
    void seeThroughPixelsTakeTheColourOfTheFigureNextToThem() {
        int[] pixels = {RED, CLEAR, CLEAR, CLEAR};
        ImpostorPixels.bleed(pixels, 2);
        for (int pixel : pixels) assertEquals(255, red(pixel));
        assertEquals(0, alpha(pixels[1]));
    }

    @Test
    void everyLevelIsHalfTheOneBefore() {
        int[] picture = new int[128 * 128];
        int[][] levels = ImpostorPixels.mips(picture, 128, 64, 4);
        assertEquals(4, levels.length);
        for (int level = 0; level < 4; level++) assertEquals((64 >> level) * (64 >> level), levels[level].length);
    }

    @Test
    void theCutFallsAtHalfCoverage() {
        // The shader keeps what is at least CUT: exactly half covered is kept, a little less is not.
        assertEquals(ImpostorPixels.CUT, alpha(ImpostorPixels.cut(new int[]{128 << 24}, 1)[0]));
        assertTrue(alpha(ImpostorPixels.cut(new int[]{120 << 24}, 1)[0]) < ImpostorPixels.CUT);
        assertEquals(255, alpha(ImpostorPixels.cut(new int[]{0xFF000000}, 1)[0]));
        assertEquals(0, alpha(ImpostorPixels.cut(new int[]{0}, 1)[0]));
    }

    @Test
    void aSolidSquareStaysSolidAllTheWayDown() {
        int[] picture = new int[128 * 128];
        // A 64-pixel opaque square in the middle.
        for (int y = 32; y < 96; y++) for (int x = 32; x < 96; x++) picture[y * 128 + x] = RED;
        int[][] levels = ImpostorPixels.mips(picture, 128, 64, 4);
        for (int[] level : levels) {
            int side = (int) Math.sqrt(level.length);
            assertEquals(255, alpha(level[side / 2 * side + side / 2]));
            assertEquals(0, alpha(level[0]));
        }
    }

    @Test
    void theEdgesOfAFigureAreThoseOfEveryPixelRead() {
        Random random = new Random(7);
        for (int round = 0; round < 500; round++) {
            int size = 1 + random.nextInt(24);
            int[] picture = new int[size * size];
            // From nothing at all to a crowded picture, with pixels too faint to count.
            for (int i = random.nextInt(size * 2); i > 0; i--) {
                picture[random.nextInt(picture.length)] = random.nextInt(256) << 24 | 0xFF;
            }
            assertArrayEquals(everyPixel(picture, size), ImpostorPixels.bounds(picture, size), "round " + round);
        }
    }

    /** Left, right, bottom and top of what shows, every pixel looked at; null for nothing. */
    private static int[] everyPixel(int[] picture, int size) {
        int left = size, right = -1, bottom = size, top = -1;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (alpha(picture[y * size + x]) < 128) continue;
                left = Math.min(left, x);
                right = Math.max(right, x);
                bottom = Math.min(bottom, y);
                top = Math.max(top, y);
            }
        }
        return right < 0 ? null : new int[]{left, right, bottom, top};
    }

    @Test
    void aFigureWithinWhatItsTileShowsNeedsNoLargerPicture() {
        int[] picture = new int[16 * 16];
        picture[4 * 16 + 8] = RED;
        picture[12 * 16 + 3] = RED;
        assertEquals(1.0, ImpostorPixels.growth(picture, 16, 2, 4, 1.3));
        assertEquals(1.0, ImpostorPixels.growth(new int[16 * 16], 16, 2, 4, 1.3));
    }

    @Test
    void aFigureInTheHiddenStripGrowsJustEnough() {
        // Reaching column 1: 7 pixels left of the centre, where 5 are shown.
        int[] picture = new int[16 * 16];
        picture[4 * 16 + 1] = RED;
        assertEquals(7 / 5.0, ImpostorPixels.growth(picture, 16, 2, 4, 1.3), 1e-9);
        // Reaching row 14: 11 pixels above the feet, where 9 are shown.
        picture = new int[16 * 16];
        picture[14 * 16 + 8] = RED;
        assertEquals(11 / 9.0, ImpostorPixels.growth(picture, 16, 2, 4, 1.3), 1e-9);
    }

    /** A 16 by 16 picture with the figure in column 8, from row {@code from} to row {@code to}. */
    private static int[] column(int from, int to) {
        int[] picture = new int[16 * 16];
        for (int y = from; y <= to; y++) picture[y * 16 + 8] = RED;
        return picture;
    }

    @Test
    void aFigureAboveItsMiddleIsMovedDownItsPicturesUntilItFits() {
        // A mast from row 9 to row 14, round a middle at row 8: row 14 is in the hidden strip.
        int[][] pictures = {column(9, 14), column(10, 12)};
        assertTrue(ImpostorPixels.growth(pictures[0], 16, 2, 8, 1.3) > 1);
        ImpostorPixels.Fit fit = ImpostorPixels.centred(pictures, 16, 2, 8, 2, 14, 1.3);
        // Rows 5 to 10 once moved four down: within the shown rows, nothing larger.
        assertEquals(4, fit.feet());
        assertEquals(1.0, fit.growth(), 1e-9);
    }

    @Test
    void aFigureInTheMiddleOfItsPicturesStaysThere() {
        ImpostorPixels.Fit fit = ImpostorPixels.centred(new int[][]{column(6, 9)}, 16, 2, 8, 2, 14, 1.3);
        assertEquals(8, fit.feet());
        assertEquals(1.0, fit.growth(), 1e-9);
        assertEquals(8, ImpostorPixels.centred(new int[][]{new int[16 * 16]}, 16, 2, 8, 2, 14, 1.3).feet());
    }

    @Test
    void aFigureIsMovedNoFurtherThanItsLimitAndStillGrowsWhereItWasCut() {
        // Reaching the very top: how far it goes on is not known, so it still grows by the step.
        ImpostorPixels.Fit fit = ImpostorPixels.centred(new int[][]{column(12, 15)}, 16, 2, 8, 5, 14, 1.3);
        assertEquals(5, fit.feet());
        assertEquals(1.3, fit.growth(), 1e-9);
    }

    @Test
    void aFigureCutByTheVeryEdgeGrowsAtLeastByTheGivenStep() {
        int[] picture = new int[16 * 16];
        picture[4 * 16 + 15] = RED;
        assertEquals(1.6, ImpostorPixels.growth(picture, 16, 2, 4, 1.6), 1e-9);
    }

    @Test
    void aSheetHasItsViewsSideBySideTheRightWayUp() {
        // Two views of 4 pixels, read back bottom row first: a red bottom row in the first,
        // a red top row in the second.
        int[] first = new int[4 * 4], second = new int[4 * 4];
        for (int x = 0; x < 4; x++) {
            first[x] = RED;
            second[3 * 4 + x] = RED;
        }
        int[][] levels = ImpostorPixels.sheet(new int[][]{first, second}, 4, 4, 2);
        assertEquals(2, levels.length);
        assertEquals(8 * 4, levels[0].length);
        assertEquals(4 * 2, levels[1].length);
        // Top row first: the first view's red row is now at the bottom, the second's at the top.
        assertEquals(255, alpha(levels[0][3 * 8]));
        assertEquals(0, alpha(levels[0][0]));
        assertEquals(255, alpha(levels[0][4]));
        assertEquals(0, alpha(levels[0][3 * 8 + 4]));
    }

    @Test
    void onlyLevelsOfASheetsSizeFit() {
        int[][] levels = new int[4][];
        for (int level = 0; level < 4; level++) {
            int tile = ImpostorViews.TILE >> level;
            levels[level] = new int[tile * ImpostorViews.VIEWS * tile];
        }
        assertTrue(ImpostorPixels.fits(levels, 4));
        assertFalse(ImpostorPixels.fits(levels, 3));
        levels[2] = new int[1];
        assertFalse(ImpostorPixels.fits(levels, 4));
        levels[2] = null;
        assertFalse(ImpostorPixels.fits(levels, 4));
    }

    @Test
    void picturesDrawnTheSameHashTheSame() {
        int[] picture = new int[64];
        Arrays.fill(picture, RED);
        assertEquals(ImpostorPixels.hash(picture), ImpostorPixels.hash(picture.clone()));
        int[] other = picture.clone();
        other[10] = CLEAR;
        assertNotEquals(ImpostorPixels.hash(picture), ImpostorPixels.hash(other));
    }

    @Test
    void viewsReadBackOneAfterTheOther() {
        ByteBuffer data = ByteBuffer.allocate(2 * 2 * 2 * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < 8; i++) data.putInt(i * 4, i == 5 ? RED : i);
        // Read in the order the game packs pixels, whatever order the buffer came in.
        data.order(ByteOrder.BIG_ENDIAN);
        int[][] views = ImpostorPixels.views(data, 2, 2);
        assertArrayEquals(new int[]{0, 1, 2, 3}, views[0]);
        assertArrayEquals(new int[]{4, RED, 6, 7}, views[1]);
    }

    @Test
    void onlyWhatIsLitInTheDarkGoesInTheGlowLayer() {
        // As drawn with everything that does not glow black: an eye, the body, nothing.
        int[][] glow = ImpostorPixels.glow(new int[][]{{RED, 0xFF000000, CLEAR, 0xFF000000}});
        assertArrayEquals(new int[]{RED, CLEAR, CLEAR, CLEAR}, glow[0]);
        assertNull(ImpostorPixels.glow(new int[][]{{0xFF000000, CLEAR}}), "nothing glows: no layer");
    }

    @Test
    void aGlowLayerKeepsHowMuchOfAPixelGlows() {
        // One lit pixel of the four a tile's pixel averages: a quarter, where a picture's cut-out keeps none.
        int render = 2 * ImpostorViews.TILE;
        int[] picture = new int[render * render];
        picture[0] = RED;
        int[] level = ImpostorPixels.glowSheet(new int[][]{picture}, render, ImpostorViews.TILE, 1)[0];
        int corner = level[(ImpostorViews.TILE - 1) * ImpostorViews.TILE];
        assertEquals(64, alpha(corner));
        assertEquals(255, red(corner));
    }

    @Test
    void aGlowLayerFitsAsASheetOfItsOwn() {
        int[][] levels = new int[3 * ImpostorAtlas.MIPS][];
        for (int level = 0; level < levels.length; level++) {
            int tile = ImpostorViews.TILE >> level % ImpostorAtlas.MIPS;
            levels[level] = new int[tile * ImpostorViews.VIEWS * tile];
        }
        // Kept apart from the colours and the normal map: three sets are no sheet.
        assertFalse(ImpostorPixels.fits(levels, 2 * ImpostorAtlas.MIPS));
        assertTrue(ImpostorPixels.fits(java.util.Arrays.copyOf(levels, ImpostorAtlas.MIPS), ImpostorAtlas.MIPS));
    }

    @Test
    void crispLevelsKeepATexelsColourWhole() {
        // Two texels side by side, each two pixels wide at 4 by 4: halved, every pixel is one of them.
        int red = 0xFF0000FF, blue = 0xFFFF0000;
        int[] picture = new int[16];
        for (int i = 0; i < 16; i++) picture[i] = i % 4 < 2 ? red : blue;
        // Shifted by one pixel, so that each pixel of the half straddles both, as an edge of a texel does.
        int[] shifted = new int[16];
        for (int i = 0; i < 16; i++) shifted[i] = i % 4 == 0 || i % 4 == 3 ? red : blue;
        for (int pixel : ImpostorPixels.crisp(shifted, 4)) assertTrue(pixel == red || pixel == blue, Integer.toHexString(pixel));
        for (int pixel : ImpostorPixels.halve(shifted, 4)) assertTrue(pixel != red && pixel != blue, Integer.toHexString(pixel));
        // The outline's coverage stays averaged.
        int[] edge = {red, 0, red, 0};
        assertEquals(128, ImpostorPixels.crisp(edge, 2)[0] >>> 24, 1);
        assertEquals(red & 0xFFFFFF, ImpostorPixels.crisp(edge, 2)[0] & 0xFFFFFF);
    }
}
