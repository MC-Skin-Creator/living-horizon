package fr.clixmods.livinghorizon.render.impostor;

import org.jspecify.annotations.Nullable;

/**
 * What a sheet holds besides its colours, each of which the impostor screen shows as a picture of
 * its own: wrong shading comes from the normals, a wrong relief from the depth, an edge eaten or
 * haloed from the alpha. Worked out from the texels read back, whatever the page's layout
 * ({@link ImpostorAtlas#PLAIN}, {@link ImpostorAtlas#NORMAL_MAPPED}, {@link ImpostorAtlas#PACKED}).
 * Asks the game nothing. Every int is laid out as the pages' are, 0xAABBGGRR.
 */
public enum SheetLayer {
    COLOURS {
        @Override
        int pixel(int colour, int texel, boolean packed) {
            return colour;
        }
    },
    /** The alpha in grey, black where nothing shows. */
    ALPHA {
        @Override
        int pixel(int colour, int texel, boolean packed) {
            return grey(colour >>> 24);
        }
    },
    /** The normals as a normal map shows them: red across, green up, blue towards the camera. */
    NORMALS {
        @Override
        int pixel(int colour, int texel, boolean packed) {
            if (colour >>> 24 == 0) return 0;
            double x, y, z;
            if (packed) {
                double[] normal = PackedTexels.normal(PackedTexels.normalOfTexel(texel));
                x = normal[0];
                y = normal[1];
                z = normal[2];
            } else {
                x = ((texel & 255) - 127.5) / 127.5;
                y = ((texel >> 8 & 255) - 127.5) / 127.5;
                z = Math.sqrt(Math.max(0, 1 - x * x - y * y));
            }
            return 0xFF000000 | channel(z) << 16 | channel(y) << 8 | channel(x);
        }
    },
    /** How far in front of the frame's plane each texel is, lighter towards the camera. */
    DEPTH {
        @Override
        int pixel(int colour, int texel, boolean packed) {
            return colour >>> 24 == 0 ? 0 : grey(packed ? texel >>> 24 : texel >> 16 & 255);
        }
    },
    /** What shines in the dark (a spider's eyes), alone. */
    GLOW {
        @Override
        int pixel(int colour, int texel, boolean packed) {
            return texel;
        }
    };

    /**
     * One texel as the layer shows it.
     *
     * @param colour its colour and alpha
     * @param texel  what the layer is read from: the packed texel itself, the normal map's or the glow layer's
     */
    abstract int pixel(int colour, int texel, boolean packed);

    /** A strip of texels as the layer shows them; {@code texels} null for the layers read from the colours. */
    int[] pixels(int[] colours, int @Nullable [] texels, boolean packed) {
        if (this == COLOURS) return colours;
        int[] out = new int[colours.length];
        for (int i = 0; i < out.length; i++) out[i] = pixel(colours[i], texels == null ? 0 : texels[i], packed);
        return out;
    }

    private static int grey(int value) {
        return 0xFF000000 | value << 16 | value << 8 | value;
    }

    private static int channel(double value) {
        return Math.clamp((int) Math.round(value * 127.5 + 127.5), 0, 255);
    }
}
