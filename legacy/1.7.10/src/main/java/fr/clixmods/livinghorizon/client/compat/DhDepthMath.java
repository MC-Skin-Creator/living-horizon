package fr.clixmods.livinghorizon.client.compat;

/**
 * Distant Horizons' depth turned into the game's, with no class of the game nor of Distant
 * Horizons: the arithmetic {@link DepthMerge}'s shader does for each pixel, here to be tested.
 *
 * <p>Its projection is read as its API gives it, row by column ({@code m22}, {@code m23},
 * {@code m32}: clip z is {@code m22 z + m23}, clip w {@code m32 z}); the game's as OpenGL keeps it,
 * column-major ({@code m[10]}, {@code m[14]}, with -1 in {@code m[11]}).
 */
public final class DhDepthMath {
    private DhDepthMath() {
    }

    /**
     * The eye-space z (negative ahead) of a pixel of Distant Horizons' depth texture.
     *
     * @param window    the texture's value, 0 to 1
     * @param zeroToOne its depth range is 0 to 1 ({@code ZERO_TO_POS_ONE}), not -1 to 1
     */
    public static double eyeZ(double window, boolean zeroToOne, double m22, double m23, double m32) {
        double ndc = zeroToOne ? window : window * 2 - 1;
        return m23 / (ndc * m32 - m22);
    }

    /**
     * Where that eye-space z lands in the game's depth buffer, with a projection whose depth terms
     * are {@code a} ({@code m[10]}) and {@code b} ({@code m[14]}), into the depth range {@code lo}
     * to {@code hi}; past its far plane, more than {@code hi}.
     */
    public static double gameDepth(double eyeZ, double a, double b, double lo, double hi) {
        double ndc = (a * eyeZ + b) / -eyeZ;
        double window = (ndc + 1) / 2;
        return lo + (hi - lo) * Math.max(0, window);
    }
}
