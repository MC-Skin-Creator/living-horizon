package fr.clixmods.livinghorizon.ambient;

/**
 * How a small light far away is drawn: at its own size, so that it grows as one comes near or zooms
 * in. Too small to be drawn, it is held at a few pixels and fades instead.
 *
 * @param across   blocks across it is drawn
 * @param strength how bright it is left, from 1 at its own size to 0
 */
record LightSize(float across, float strength) {
    /** A light {@code blocks} across, held at {@code leastPixels}, where a pixel is {@code blocksPerPixel} across. */
    static LightSize of(double blocks, double leastPixels, double blocksPerPixel) {
        double across = Math.max(blocks, leastPixels * blocksPerPixel);
        return new LightSize((float) across, (float) (blocks / across));
    }
}
