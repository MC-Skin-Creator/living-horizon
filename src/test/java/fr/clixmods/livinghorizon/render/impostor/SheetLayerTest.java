package fr.clixmods.livinghorizon.render.impostor;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** A sheet's layers read the same from a packed texel as from a colour and its normal map. */
class SheetLayerTest {
    private static final int COLOUR = 0xFF3060C0;
    /** A normal map's texel: the normal facing the camera, the depth 200. */
    private static final int NORMAL = 0xFF << 24 | 200 << 16 | 128 << 8 | 128;

    @Test
    void aPackedTexelAndANormalMapSayTheSame() {
        int[] palette = java.util.Arrays.copyOf(new int[]{0, COLOUR & 0xFFFFFF}, PackedTexels.COLOURS);
        int[][] colours = new int[ImpostorAtlas.MIPS][], normals = new int[ImpostorAtlas.MIPS][];
        for (int level = 0; level < colours.length; level++) {
            colours[level] = new int[]{COLOUR};
            normals[level] = new int[]{NORMAL};
        }
        int texel = PackedTexels.pack(colours, normals, palette)[0][0];
        for (SheetLayer layer : new SheetLayer[]{SheetLayer.ALPHA, SheetLayer.NORMALS, SheetLayer.DEPTH}) {
            int packed = layer.pixel(COLOUR, texel, true), apart = layer.pixel(COLOUR, NORMAL, false);
            for (int shift = 0; shift < 32; shift += 8) {
                // Ten bits of a normal are a few degrees off.
                assertEquals(apart >> shift & 255, packed >> shift & 255, 12, layer + " at " + shift);
            }
        }
    }

    @Test
    void whatIsNotThereShowsNothing() {
        assertEquals(0, SheetLayer.NORMALS.pixel(0x00FFFFFF, NORMAL, false));
        assertEquals(0, SheetLayer.DEPTH.pixel(0x00FFFFFF, NORMAL, false));
        assertEquals(0xFF000000, SheetLayer.ALPHA.pixel(0x00FFFFFF, 0, false));
        assertEquals(0xFFC8C8C8, SheetLayer.DEPTH.pixel(COLOUR, NORMAL, false));
        int[] colours = {COLOUR, 0};
        assertArrayEquals(colours, SheetLayer.COLOURS.pixels(colours, null, false));
        assertArrayEquals(new int[]{7, 9}, SheetLayer.GLOW.pixels(colours, new int[]{7, 9}, true));
    }
}
