package fr.clixmods.livinghorizon.render;

/**
 * The view of one frame, as the tests of what is worth drawing read it: where the camera is and
 * looks, how wide it sees, how many pixels a radian is, and the switches of those tests. Asks the
 * game nothing, so that the copy threads ({@link FramePlan}) test with it as the render thread does.
 *
 * @param viewCulling the view test is on ({@code optViewCulling})
 * @param tinyCulling the sub-pixel test is on: {@code optTinyCulling}, and no minimum size set
 */
record Sight(double eyeX, double eyeY, double eyeZ, double lookX, double lookY, double lookZ,
             double viewCos, double viewSin, double pixelsPerRadian, boolean viewCulling, boolean tinyCulling) {
    /** In view, or too near to be left out. */
    static final byte SEEN = 0;
    /** Outside the view. */
    static final byte OUTSIDE = 1;
    /** Smaller than about half a pixel. */
    static final byte TINY = 2;

    /**
     * Whether something {@code size} blocks across around a point this far from the camera is
     * outside the view ({@link #OUTSIDE}), smaller than about half a pixel ({@link #TINY}, only
     * for {@code mayVanish}), or neither ({@link #SEEN}).
     */
    byte why(double dx, double dy, double dz, double size, boolean mayVanish) {
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (distance < size * 2 + 4) return SEEN;
        if (viewCulling && Apparent.outsideView((dx * lookX + dy * lookY + dz * lookZ) / distance, size / distance, viewCos, viewSin)) {
            return OUTSIDE;
        }
        if (mayVanish && tinyCulling && size / distance * pixelsPerRadian < 0.6) return TINY;
        return SEEN;
    }

    /**
     * {@link #why} of a box given by its corners: its middle, and its longest side (half a block
     * at least).
     */
    byte why(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, boolean mayVanish) {
        double size = Math.max(0.5, Math.max(maxY - minY, Math.max(maxX - minX, maxZ - minZ)));
        return why((minX + maxX) * 0.5 - eyeX, (minY + maxY) * 0.5 - eyeY, (minZ + maxZ) * 0.5 - eyeZ, size, mayVanish);
    }
}
