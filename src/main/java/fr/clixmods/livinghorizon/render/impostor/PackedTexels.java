package fr.clixmods.livinghorizon.render.impostor;

import org.jspecify.annotations.Nullable;

import java.util.Arrays;

/**
 * The texels of an octahedral sheet drawn by the mod's shader with normal maps, four values in the
 * 32 bits of one RGBA8 texel instead of two textures: red the colour's place in the sheet's palette,
 * green and blue the normal (five bits each, {@link #normal}) and the alpha (six bits, three over
 * each, {@link #alpha}), alpha the depth, which the parallax reads filtered as it read it from the normal
 * map. Half the video memory of a colour texture and a normal map side by side. Every int is laid
 * out as the pages' are, 0xAABBGGRR. Asks the game nothing: any thread, and the unit tests. The
 * shaders read it with {@code octaPacked} ({@code include/octahedral_impostor.glsl}).
 *
 * <p>The colours are those of the figure's own textures: the octahedral levels are crisp (each
 * pixel one of the colours below it, {@link ImpostorPixels#crisp}), so a figure has as many as its
 * textures, 3 to 116 for most of the game's mobs, and a palette of 256 holds them exactly. A figure
 * with more (see-through layers blended over others, a skin of many shades: the creeper's 576) is not
 * packed: {@link #palette}
 * gives none, and its sheet keeps its colours and its normal map.
 */
public final class PackedTexels {
    /** Colours a palette holds, and texels across a palette row. */
    public static final int COLOURS = 256;

    /** Steps across each axis of a normal's square, 0 to 30, five bits: 15 is its middle. */
    static final int STEPS = 30;

    /**
     * The alpha's last code, six bits. The ramp ({@link ImpostorPixels#cut}) stores only the values
     * {@code CUT + STEEP * n}: code {@code k} is the {@code k}th of them, the cut exact, and the last
     * code is everything from 250 up (a pixel's coverage within a fiftieth of whole). In four bits,
     * spread evenly, texels a hundredth of a pixel from the cut fell on its other side: the outline
     * of a sheep moved by a pixel here and there.
     */
    static final int ALPHA_TOP = 63;

    /** The least alpha the ramp stores above 0, and its step. */
    private static final int ALPHA_FIRST = ImpostorPixels.CUT % ImpostorPixels.STEEP, ALPHA_STEP = ImpostorPixels.STEEP;

    private PackedTexels() {
    }

    /**
     * A normal facing the camera (z at least 0), unit length, in ten bits: its hemi-octahedral
     * place, five bits across and five down, 31 steps each so that the middle is one of them. Seen
     * straight on, a face keeps its normal exactly; any other within five degrees. In eight bits (15
     * steps) the game's two lights changed a picture's colours by less than half a level on average.
     */
    public static int normal(double x, double y, double z) {
        z = Math.max(0, z);
        double sum = Math.abs(x) + Math.abs(y) + z;
        if (sum < 1e-9) return encodeSquare(0, 0);
        double u = x / sum, v = y / sum;
        return encodeSquare(u + v, u - v);
    }

    private static int encodeSquare(double a, double b) {
        int qa = (int) Math.round((Math.clamp(a, -1, 1) * 0.5 + 0.5) * STEPS);
        int qb = (int) Math.round((Math.clamp(b, -1, 1) * 0.5 + 0.5) * STEPS);
        return qa | qb << 5;
    }

    /** The normal {@link #normal} stored, unit length: as the shaders read it back ({@code octaNormal}). */
    public static double[] normal(int code) {
        double a = Math.min(code & 31, STEPS) / (double) STEPS * 2 - 1, b = Math.min(code >> 5 & 31, STEPS) / (double) STEPS * 2 - 1;
        double u = (a + b) / 2, v = (a - b) / 2, z = 1 - Math.abs(u) - Math.abs(v);
        double length = Math.sqrt(u * u + v * v + z * z);
        return new double[]{u / length, v / length, z / length};
    }

    /** An alpha (0 to 255) in six bits: the nearest of the values the ramp stores. */
    static int alpha(int alpha) {
        if (alpha <= 0) return 0;
        if (alpha >= alphaOf(ALPHA_TOP - 1) + ALPHA_STEP) return ALPHA_TOP;
        return Math.clamp(Math.round((alpha - ALPHA_FIRST) / (float) ALPHA_STEP) + 1, 1, ALPHA_TOP - 1);
    }

    /** The alpha (0 to 255) a code of {@link #alpha} stands for: as the shaders read it back ({@code octaPackedAlpha}). */
    static int alphaOf(int code) {
        return code <= 0 ? 0 : code >= ALPHA_TOP ? 255 : ALPHA_FIRST + ALPHA_STEP * (code - 1);
    }

    /**
     * A sheet's palette, {@link #COLOURS} wide: every colour of a texel some alpha shows (above 0),
     * opaque, in the order first met, then black. Null when there are more: the sheet is then kept
     * as it is, its colours exact.
     *
     * @param levels the colour levels, 0xAABBGGRR
     */
    public static int @Nullable [] palette(int[][] levels) {
        Places places = new Places();
        int[] palette = new int[COLOURS];
        int count = 0;
        for (int[] level : levels) {
            for (int pixel : level) {
                if (pixel >>> 24 == 0) continue;
                int colour = pixel & 0xFFFFFF;
                if (places.get(colour) >= 0) continue;
                if (count == COLOURS) return null;
                places.put(colour, count);
                palette[count++] = 0xFF000000 | colour;
            }
        }
        for (int i = count; i < COLOURS; i++) palette[i] = 0xFF000000;
        return palette;
    }

    /**
     * Colours to their places, without a boxed map: a sheet has a third of a million texels, and
     * boxing each colour took tens of milliseconds a sheet. Open addressing, a quarter full at most.
     */
    private static final class Places {
        private int[] keys = new int[1024], values = new int[1024];
        private int size;

        Places() {
            java.util.Arrays.fill(keys, -1);
        }

        /** The place of a colour (0xBBGGRR), -1 for none. */
        int get(int colour) {
            int mask = keys.length - 1;
            for (int i = hash(colour) & mask; ; i = i + 1 & mask) {
                if (keys[i] == colour) return values[i];
                if (keys[i] == -1) return -1;
            }
        }

        void put(int colour, int place) {
            if (4 * (size + 1) > keys.length) grow();
            int mask = keys.length - 1;
            for (int i = hash(colour) & mask; ; i = i + 1 & mask) {
                if (keys[i] == colour) {
                    values[i] = place;
                    return;
                }
                if (keys[i] == -1) {
                    keys[i] = colour;
                    values[i] = place;
                    size++;
                    return;
                }
            }
        }

        private void grow() {
            int[] oldKeys = keys, oldValues = values;
            keys = new int[oldKeys.length * 2];
            values = new int[oldKeys.length * 2];
            java.util.Arrays.fill(keys, -1);
            size = 0;
            for (int i = 0; i < oldKeys.length; i++) if (oldKeys[i] != -1) put(oldKeys[i], oldValues[i]);
        }

        private static int hash(int colour) {
            int h = colour * 0x9E3779B1;
            return h ^ h >>> 16;
        }
    }

    /**
     * The packed levels of a sheet: for each texel of each level, its colour's place in
     * {@code palette}, its normal, its alpha and its depth, from the colour levels and the normal
     * maps {@link ImpostorPixels#frameNormals} made (red and green the normal across and up, blue the
     * depth), the same size level for level. A texel no alpha shows takes the place of the nearest
     * colour: never drawn, its colour is never seen.
     */
    public static int[][] pack(int[][] colours, int[][] normals, int[] palette) {
        Places places = new Places();
        for (int i = COLOURS - 1; i >= 0; i--) places.put(palette[i] & 0xFFFFFF, i);
        int[][] out = new int[colours.length][];
        for (int level = 0; level < colours.length; level++) {
            int[] colour = colours[level], normal = normals[level], packed = new int[colour.length];
            for (int i = 0; i < colour.length; i++) {
                int c = colour[i], n = normal[i];
                double x = ((n & 255) - 127.5) / 127.5, y = ((n >> 8 & 255) - 127.5) / 127.5;
                int code = normal(x, y, Math.sqrt(Math.max(0, 1 - x * x - y * y)));
                int alpha = alpha(c >>> 24), depth = n >> 16 & 255;
                int place = places.get(c & 0xFFFFFF);
                if (place < 0) {
                    place = nearest(c, palette);
                    places.put(c & 0xFFFFFF, place);
                }
                packed[i] = depth << 24 | ((code >> 5 & 31) | (alpha >> 3) << 5) << 16 | ((code & 31) | (alpha & 7) << 5) << 8 | place;
            }
            out[level] = packed;
        }
        return out;
    }

    /**
     * An octahedral sheet's colour levels and their normal maps ({@link ImpostorAtlas#MIPS} each,
     * {@code frames} frames a tile each) packed and trimmed ({@link TrimmedFrames}): its levels, then
     * its palette row. When the colours do not fit a palette, trimmed all the same, its colours and
     * normal map apart ({@code 2 * MIPS} levels, then a row without colours): a resource pack of many
     * shades loses the palette, never the trimming.
     */
    public static int[][] sheet(int[][] levels, int frames) {
        int mips = ImpostorAtlas.MIPS;
        int[][] colours = Arrays.copyOf(levels, mips), normals = Arrays.copyOfRange(levels, mips, 2 * mips);
        int[] palette = palette(colours);
        if (palette == null) return TrimmedFrames.trim(levels, new int[]{0, ImpostorPixels.FRAME_FLAT}, null, frames, 0);
        return TrimmedFrames.trim(pack(colours, normals, palette), new int[]{EMPTY}, palette, frames, 0);
    }

    private static int nearest(int colour, int[] palette) {
        int best = 0;
        long bestDistance = Long.MAX_VALUE;
        for (int i = 0; i < palette.length; i++) {
            long dr = (colour & 255) - (palette[i] & 255), dg = (colour >> 8 & 255) - (palette[i] >> 8 & 255),
                    db = (colour >> 16 & 255) - (palette[i] >> 16 & 255);
            long distance = dr * dr + dg * dg + db * db;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = i;
            }
        }
        return best;
    }

    /** A packed texel where nothing shows: no colour, no alpha, the depth of the frame's plane. */
    static final int EMPTY = 128 << 24;

    /** A packed texel's alpha, 0 to 255, as the shaders read it: for the bands and the impostor screen. */
    public static int alphaOfTexel(int texel) {
        return alphaOf((texel >> 13 & 7) | (texel >> 21 & 7) << 3);
    }

    /** A packed texel's normal code, for {@link #normal(int)}. */
    public static int normalOfTexel(int texel) {
        return (texel >> 8 & 31) | (texel >> 16 & 31) << 5;
    }

    /**
     * A packed texel back as the colour the shader shows (0xAABBGGRR, its alpha the stored ramp):
     * for the impostor screen and the tests.
     */
    public static int colour(int texel, int[] palette) {
        return alphaOfTexel(texel) << 24 | palette[texel & 255] & 0xFFFFFF;
    }
}
