package fr.clixmods.livinghorizon.render.impostor;

import java.util.Arrays;

/**
 * What the figures of a frame ask of the live texture ({@link LiveSlots}), those left without a tile
 * included: how many there are by the pixels each would show, and with how many of those pixels they all
 * fit. Asks the game nothing.
 */
final class LiveDemand {
    /** The least share of their pixels tiles are drawn with, and the share of it each step down keeps. */
    static final double LEAST_DETAIL = 1.0 / 16, STEP = 0.9;

    /** This frame's figures by the pixels along a side they would show with every detail. */
    private final int[] figures = new int[LiveSlots.MOST + 1];

    /** A figure that would show {@code full} pixels along a side with every detail. */
    void add(int full) {
        figures[full]++;
    }

    void clear() {
        Arrays.fill(figures, 0);
    }

    /** The most detail that fits every figure in {@code cells} cells; {@link #LEAST_DETAIL} when none does. */
    double fitting(double cells) {
        double fits = 1;
        while (fits > LEAST_DETAIL && cells(fits) > cells) fits = Math.max(LEAST_DETAIL, fits * STEP);
        return fits;
    }

    /** Cells the figures fill, each tile drawn with {@code detail} of its pixels. */
    int cells(double detail) {
        int[] tiles = new int[LiveSlots.SIZES.length];
        for (int full = LiveSlots.SMALLEST; full < figures.length; full++) {
            tiles[LiveSlots.sizeFor(detailed(full, detail))] += figures[full];
        }
        int filled = 0;
        for (int size = 0; size < tiles.length; size++) filled += (tiles[size] + LiveSlots.perCell(size) - 1) / LiveSlots.perCell(size);
        return filled;
    }

    /** Pixels a tile shows of the {@code full} it would with every detail. */
    static int detailed(int full, double detail) {
        return detail >= 1 ? full : Math.max(LiveSlots.SMALLEST, (int) Math.ceil(full * detail));
    }
}
