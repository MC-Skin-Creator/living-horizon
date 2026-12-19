package fr.clixmods.livinghorizon.render.impostor;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** One RGBA8 texel holding a palette place, a normal, an alpha and a depth, and its palette. */
class PackedTexelsTest {
    @Test
    void aNormalInTenBitsStaysWithinFiveDegrees() {
        Random random = new Random(459);
        double worst = 0;
        for (int i = 0; i < 20_000; i++) {
            double x = random.nextGaussian(), y = random.nextGaussian(), z = Math.abs(random.nextGaussian());
            double length = Math.sqrt(x * x + y * y + z * z);
            x /= length;
            y /= length;
            z /= length;
            double[] back = PackedTexels.normal(PackedTexels.normal(x, y, z));
            worst = Math.max(worst, Math.toDegrees(Math.acos(Math.min(1, x * back[0] + y * back[1] + z * back[2]))));
        }
        assertTrue(worst < 5, "worst " + worst + " degrees");
    }

    @Test
    void theFacesOfABlockSeenStraightOnKeepTheirNormalExactly() {
        double[][] axes = {{0, 0, 1}, {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
        for (double[] axis : axes) {
            double[] back = PackedTexels.normal(PackedTexels.normal(axis[0], axis[1], axis[2]));
            for (int c = 0; c < 3; c++) assertEquals(axis[c], back[c], 1e-9);
        }
    }

    @Test
    void everyAlphaTheRampStoresComesBackExactlyBelowAFiftiethOfAPixel() {
        assertEquals(0, PackedTexels.alphaOf(PackedTexels.alpha(0)));
        assertEquals(255, PackedTexels.alphaOf(PackedTexels.alpha(255)));
        assertEquals(ImpostorPixels.CUT, PackedTexels.alphaOf(PackedTexels.alpha(ImpostorPixels.CUT)));
        for (int coverage = 0; coverage < 256; coverage++) {
            int alpha = ImpostorPixels.cut(new int[]{coverage << 24}, 1)[0] >>> 24;
            int back = PackedTexels.alphaOf(PackedTexels.alpha(alpha));
            if (alpha < 250) assertEquals(alpha, back, "coverage " + coverage);
            else assertEquals(255, back, "coverage " + coverage);
        }
        // Any other alpha within half a step.
        for (int alpha = 0; alpha < 256; alpha++) {
            assertTrue(Math.abs(PackedTexels.alphaOf(PackedTexels.alpha(alpha)) - alpha) <= 5, "alpha " + alpha);
        }
    }

    @Test
    void theShadersReadTheRampAsItIs() {
        // octaPackedAlpha reads code k as 4k - 2: the ramp's first value and step.
        for (int code = 1; code < PackedTexels.ALPHA_TOP; code++) assertEquals(4 * code - 2, PackedTexels.alphaOf(code));
    }

    @Test
    void aPaletteHoldsUpTo256ColoursExactly() {
        int[] level = new int[16 * 16];
        for (int i = 0; i < level.length; i++) level[i] = 0xFF000000 | i * 0x010101 ^ 0x123456;
        int[] palette = PackedTexels.palette(new int[][]{level});
        assertNotNull(palette);
        assertEquals(PackedTexels.COLOURS, palette.length);
        int[] packed = PackedTexels.pack(new int[][]{level}, new int[][]{new int[level.length]}, palette)[0];
        for (int i = 0; i < level.length; i++) assertEquals(level[i], PackedTexels.colour(packed[i], palette));
    }

    @Test
    void moreColoursThanAPaletteHoldsAreNotPacked() {
        int[] level = new int[17 * 17];
        for (int i = 0; i < level.length; i++) level[i] = 0xFF000000 | i * 7919;
        assertNull(PackedTexels.palette(new int[][]{level}));
    }

    @Test
    void seeThroughTexelsAddNoColourAndThePaletteIsAlwaysFull() {
        int[] level = {0xFF0000FF, 0x00FF0000, 0x0000FF00, 0xFF0000FF};
        int[] palette = PackedTexels.palette(new int[][]{level});
        assertNotNull(palette);
        assertEquals(PackedTexels.COLOURS, palette.length);
        assertEquals(0xFF0000FF, palette[0]);
        for (int i = 1; i < palette.length; i++) assertEquals(0xFF000000, palette[i]);
    }

    @Test
    void theSamePixelsGiveTheSamePalette() {
        int[] level = {0xFF112233, 0xFF445566, 0x80112233, 0xFF778899};
        assertArrayEquals(PackedTexels.palette(new int[][]{level}), PackedTexels.palette(new int[][]{level.clone()}));
    }

    /** A sheet one tile tall: its colour levels from a handful of colours, then flat normal maps with a depth. */
    private static int[][] sheet() {
        int mips = ImpostorAtlas.MIPS;
        int[][] levels = new int[2 * mips][];
        int[] colours = {0xFF2050A0, 0xFF103010, 0xFFC0C0C0, 0x80405060};
        for (int level = 0; level < mips; level++) {
            int tile = ImpostorViews.TILE >> level, size = tile * ImpostorViews.VIEWS * tile;
            levels[level] = new int[size];
            levels[mips + level] = new int[size];
            for (int i = 0; i < size; i++) {
                levels[level][i] = i % 7 == 0 ? 0 : colours[(i / 3 + level) % colours.length];
                levels[mips + level][i] = levels[level][i] >>> 24 << 24 | (i % 200) << 16 | 128 << 8 | 128;
            }
        }
        return levels;
    }

    @Test
    void aSheetPackedIsShownAgainAsItsColoursOnScreen() {
        int mips = ImpostorAtlas.MIPS;
        int[][] levels = sheet(), packed = PackedTexels.sheet(levels, ImpostorViews.VIEWS);
        assertEquals(mips + 1, packed.length);
        assertEquals(TrimmedFrames.ROW, packed[mips].length);
        // The palette beside its row, as the atlas writes it, and the frames laid out again a tile each.
        int width = ImpostorViews.TILE * ImpostorViews.VIEWS;
        int[] shown = TrimmedFrames.untrim(ImpostorPreview.decode(packed[0], packed[mips], width, ImpostorViews.TILE),
                packed[mips], ImpostorViews.VIEWS, 1, 0);
        int[] texels = TrimmedFrames.untrim(packed[0], packed[mips], ImpostorViews.VIEWS, 1, 128 << 24);
        for (int i = 0; i < shown.length; i++) {
            int alpha = levels[0][i] >>> 24;
            assertEquals(PackedTexels.alphaOf(PackedTexels.alpha(alpha)), shown[i] >>> 24, "alpha at " + i);
            if (alpha > 0) assertEquals(levels[0][i] & 0xFFFFFF, shown[i] & 0xFFFFFF, "colour at " + i);
            assertEquals(levels[mips][i] >> 16 & 255, texels[i] >>> 24, "depth at " + i);
        }
    }

    @Test
    void aSheetOfTooManyColoursIsTrimmedWithItsNormalMap() {
        int mips = ImpostorAtlas.MIPS;
        int[][] levels = sheet();
        for (int i = 0; i < levels[0].length; i++) levels[0][i] = i % 7 == 0 ? 0 : 0xFF000000 | i;
        int[][] trimmed = PackedTexels.sheet(levels, ImpostorViews.VIEWS);
        // Its colours and normal map apart, as baked, and its table last: the palette does not stop the trimming.
        assertEquals(2 * mips + 1, trimmed.length);
        assertEquals(ImpostorAtlas.NORMAL_MAPPED, TrimmedFrames.layout(trimmed));
        int[] colours = TrimmedFrames.untrim(trimmed[0], trimmed[2 * mips], ImpostorViews.VIEWS, 1, 0);
        for (int i = 0; i < colours.length; i++) {
            if (levels[0][i] >>> 24 > 0) assertEquals(levels[0][i], colours[i], "colour at " + i);
        }
    }

    @Test
    void aTexelKeepsItsAlphaNormalAndDepth() {
        int colour = 0x80336699, normal = 0x3F << 16 | 200 << 8 | 60;
        int[] palette = PackedTexels.palette(new int[][]{{colour}});
        assertNotNull(palette);
        int texel = PackedTexels.pack(new int[][]{{colour}}, new int[][]{{normal}}, palette)[0][0];
        assertEquals(PackedTexels.alphaOf(PackedTexels.alpha(0x80)), PackedTexels.alphaOfTexel(texel));
        assertEquals(0x3F, texel >>> 24);
        double x = (60 - 127.5) / 127.5, y = (200 - 127.5) / 127.5, z = Math.sqrt(Math.max(0, 1 - x * x - y * y));
        assertEquals(PackedTexels.normal(x, y, z), PackedTexels.normalOfTexel(texel));
        assertEquals(PackedTexels.alphaOf(PackedTexels.alpha(0x80)) << 24 | 0x336699, PackedTexels.colour(texel, palette));
    }
}
