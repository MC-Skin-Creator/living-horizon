package fr.clixmods.livinghorizon.ui;

/**
 * A picture larger than the box it is shown in: how much it is enlarged and which part of it shows.
 * The wheel zooms round the pointer, a drag moves it, and it never leaves the box: a picture
 * narrower than the box is centred in it. Asks the game nothing.
 */
final class PanZoom {
    private static final double MOST = 16;
    private int boxX, boxY, boxWidth, boxHeight, width, height;
    private double least = 1, scale = 1;
    /** The picture's left and top edges, from the box's. */
    private double left, top;

    /**
     * The box on screen and the picture's size, in its own pixels. A new size of either shows the
     * whole picture again, or, with {@code across}, its whole width from the row {@code from} on.
     *
     * @return whether it started over
     */
    boolean fit(int boxX, int boxY, int boxWidth, int boxHeight, int width, int height, boolean across, int from) {
        boolean same = this.boxWidth == boxWidth && this.boxHeight == boxHeight && this.width == width && this.height == height;
        this.boxX = boxX;
        this.boxY = boxY;
        if (same) return false;
        this.boxWidth = boxWidth;
        this.boxHeight = boxHeight;
        this.width = width;
        this.height = height;
        double whole = Math.min(boxWidth / (double) width, boxHeight / (double) height);
        least = whole;
        scale = across ? Math.max(whole, Math.min(1, boxWidth / (double) width)) : whole;
        left = 0;
        top = -from * scale;
        keepInside();
        return true;
    }

    /** The next {@link #fit} starts over. */
    void forget() {
        width = 0;
    }

    void zoom(double steps, double mouseX, double mouseY) {
        double x = contentX(mouseX), y = contentY(mouseY);
        scale = Math.max(least, Math.min(Math.max(MOST, least), scale * Math.pow(1.25, steps)));
        left = mouseX - boxX - x * scale;
        top = mouseY - boxY - y * scale;
        keepInside();
    }

    /** {@code times} larger, its top left corner staying where it is. */
    void enlarge(double times) {
        scale = Math.max(least, Math.min(Math.max(MOST, least), scale * times));
        keepInside();
    }

    void pan(double right, double down) {
        left += right;
        top += down;
        keepInside();
    }

    private void keepInside() {
        left = inside(left, width * scale, boxWidth);
        top = inside(top, height * scale, boxHeight);
    }

    private static double inside(double at, double size, double box) {
        return size <= box ? (box - size) / 2 : Math.max(box - size, Math.min(0, at));
    }

    boolean over(double mouseX, double mouseY) {
        return mouseX >= boxX && mouseX < boxX + boxWidth && mouseY >= boxY && mouseY < boxY + boxHeight
                && contentX(mouseX) >= 0 && contentX(mouseX) < width && contentY(mouseY) >= 0 && contentY(mouseY) < height;
    }

    /** The picture's pixel at a place on screen. */
    double contentX(double x) {
        return (x - boxX - left) / scale;
    }

    double contentY(double y) {
        return (y - boxY - top) / scale;
    }

    /** Where a pixel of the picture is on screen. */
    int screenX(double x) {
        return (int) Math.round(boxX + left + x * scale);
    }

    int screenY(double y) {
        return (int) Math.round(boxY + top + y * scale);
    }

    double scale() {
        return scale;
    }
}
