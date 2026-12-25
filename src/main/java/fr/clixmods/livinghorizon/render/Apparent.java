package fr.clixmods.livinghorizon.render;

/**
 * How big and how near a distant figure is drawn: the arithmetic {@link GhostRenderer} shares
 * between a model, its picture and the box tested against the terrain, so that all three agree.
 * Asks the game nothing.
 */
final class Apparent {
    /**
     * Blocks a figure counts as at least, along its longest side: a player's height. A sleeper's
     * box is 0.2 blocks high and 0.6 wide, though it lies 1.8 blocks long.
     */
    static final double MIN_EXTENT = 1.8;

    /** A figure is drawn at most this many times its size, however far. */
    static final double MAX_BOOST = 400.0;

    /** How far in the far plane a figure past it is drawn, as a part of the plane's distance. */
    static final double REACH = 0.95;

    private Apparent() {
    }

    /** Blocks along a figure's longest side, as {@link #boost} counts it. */
    static double extent(double height, double width) {
        return extent(Math.max(height, width));
    }

    /** A figure's longest side, as {@link #boost} counts it: never less than {@link #MIN_EXTENT}. */
    static double extent(double longest) {
        return Math.max(MIN_EXTENT, longest);
    }

    /**
     * How many times larger a figure {@code extent} blocks long, this far away, is drawn so that it
     * is never smaller on screen than {@code minPixels}: 1 when it is already, or the minimum is off.
     */
    static double boost(double extent, double distance, double pixelsPerRadian, double minPixels) {
        if (minPixels <= 0 || distance <= 1e-3 || extent <= 0 || pixelsPerRadian <= 0) return 1.0;
        double apparent = extent / distance * pixelsPerRadian;
        return Math.max(1.0, Math.min(minPixels / apparent, MAX_BOOST));
    }

    /**
     * How much nearer a figure this far away is drawn, along its line of sight and smaller in
     * proportion, to stay inside the far plane: 1 within {@link #REACH} of it.
     */
    static double pull(double distance, double far) {
        double reach = far * REACH;
        return distance > reach ? reach / distance : 1.0;
    }

    /** How far past the corners of the screen the view is taken to reach, in radians: a quick turn of the head. */
    private static final double TURN = 0.15;

    /**
     * How far from where the camera looks the view reaches, in radians: the corners of a screen
     * {@code aspect} times wider than high, and a little more. Zoomed in, that little is less in
     * proportion, as the head turns slower through a spyglass.
     *
     * @param tan   the tangent of half the angle shown from top to bottom this frame
     * @param usual the same with nothing zooming
     */
    static double viewAngle(double tan, double usual, double aspect) {
        return Math.atan(tan * Math.sqrt(1 + aspect * aspect)) + margin(tan, usual);
    }

    /**
     * How far the picture reaches to one side of where the camera looks, as a tangent, the margin of
     * {@link #viewAngle} included.
     *
     * @param side the tangent of the angle shown to that side
     */
    static double viewSide(double side, double tan, double usual) {
        return Math.tan(Math.atan(side) + margin(tan, usual));
    }

    private static double margin(double tan, double usual) {
        return TURN * Math.min(1, tan / usual);
    }

    /**
     * Whether a ball is wholly past one side of the picture, or the side across from it.
     *
     * @param ahead  how far in front of the camera its middle is
     * @param aside  how far from the middle of the view, towards that side
     * @param radius of the ball
     * @param side   the tangent of the angle the view reaches there ({@link #viewSide})
     */
    static boolean pastSide(double ahead, double aside, double radius, double side) {
        return Math.abs(aside) - ahead * side > radius * Math.sqrt(1 + side * side);
    }

    /**
     * Whether a figure is outside the view. Its middle makes an angle with where the camera looks
     * whose cosine is {@code cosine}; the view reaches an angle whose cosine and sine are
     * {@code viewCos} and {@code viewSin}; the figure is {@code across} of its distance wide, and
     * reaches past its middle by the angle that spans. The same as
     * {@code acos(cosine) > view + asin(min(1, across))}, without a trigonometric call per figure.
     */
    static boolean outsideView(double cosine, double across, double viewCos, double viewSin) {
        double s = Math.min(1, across), c = Math.sqrt(1 - s * s);
        // The edge of the view widened by the figure: past half a turn, nothing is outside it.
        if (viewSin * c + viewCos * s < 0) return false;
        return cosine < viewCos * c - viewSin * s;
    }
}
