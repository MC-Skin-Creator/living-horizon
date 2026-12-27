package fr.clixmods.livinghorizon.render.impostor;

import fr.clixmods.livinghorizon.render.Dissolve;

/**
 * The squares a picture coming in or going out is cut into where the mod's shader cannot leave its pixels
 * out ({@link ImpostorRenderer}): how many, and which are drawn.
 */
final class Squares {
    /** A square's side in pixels of the screen, at least, and the most along an edge. */
    private static final int SMALLEST = 2, MOST = 32;

    private Squares() {
    }

    /** Into how many squares an edge this many pixels long is cut. */
    static int along(double pixels) {
        return (int) Math.max(1, Math.min(MOST, Math.round(pixels / SMALLEST)));
    }

    /** Whether a square is drawn, {@code part} of 254 of them being: {@code octaDissolved}, by squares. */
    static boolean drawn(int part, int x, int y) {
        int m = x ^ y;
        int order = (m & 1) << 5 | (y & 1) << 4 | (m & 2) << 2 | (y & 2) << 1 | (m & 4) >> 1 | (y & 4) >> 2;
        return order + 0.5f < part * (64f / (Dissolve.WHOLE - 1));
    }
}
