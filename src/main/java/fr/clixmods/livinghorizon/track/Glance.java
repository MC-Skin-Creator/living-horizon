package fr.clixmods.livinghorizon.track;

import java.util.List;

/**
 * What a frame needs to know of each copy shown to leave it out when it is out of view, side by
 * side in a few arrays: where it stands, the middle and the size of the box the game culls it by.
 *
 * <p>Most copies are behind the camera or specks, and telling so took going to each one: the
 * remembered mob, its copy, the copy's position, its culling box, four or five places in memory
 * read for each of thousands of copies every frame. Nearly all of the extraction's time went
 * there, in waiting for memory, not in working anything out. A row is read in passing instead,
 * and the copy itself only once it may be in view.
 *
 * <p>The frame fills a row when it leaves a copy out, and the tick forgets it once the copy it
 * looked at stands elsewhere; a copy resting between two looks does not move. A row is kept a
 * second or two at most all the same, since the box may change (a mob that grew up). A row is the row of the copy at the same place in
 * {@link MobMemory#shown}: made again with that list, the rows of the copies still shown kept.
 * Game's thread only.
 */
public final class Glance {
    static final Glance NONE = new Glance(List.of());
    /** Ticks a row is kept, and the spread round that: each asked again at a moment of its own. */
    private static final int KEPT = 20, SPREAD = 15;

    /** The list of copies these are the rows of. */
    final List<MobMemory.Remembered> of;
    private final double[] x, y, z;
    private final float[] middleX, middleY, middleZ, size;
    /** The tick each row is good until; 0 when nothing is known of the copy. */
    private final int[] until;
    private final boolean[] creature;

    private Glance(List<MobMemory.Remembered> of) {
        this.of = of;
        int rows = of.size();
        x = new double[rows];
        y = new double[rows];
        z = new double[rows];
        middleX = new float[rows];
        middleY = new float[rows];
        middleZ = new float[rows];
        size = new float[rows];
        until = new int[rows];
        creature = new boolean[rows];
    }

    /** The rows of another list of copies: those of the copies this one held already are kept. */
    Glance onto(List<MobMemory.Remembered> list) {
        Glance next = new Glance(list);
        for (int row = 0; row < list.size(); row++) {
            MobMemory.Remembered mob = list.get(row);
            int was = mob.row;
            mob.row = row;
            if (was < 0 || was >= until.length || until[was] == 0 || of.get(was) != mob) continue;
            next.x[row] = x[was];
            next.y[row] = y[was];
            next.z[row] = z[was];
            next.middleX[row] = middleX[was];
            next.middleY[row] = middleY[was];
            next.middleZ[row] = middleZ[was];
            next.size[row] = size[was];
            next.until[row] = until[was];
            next.creature[row] = creature[was];
        }
        return next;
    }

    /** Its copy was moved, built again or let go: read from the copy itself next time. */
    void forget(MobMemory.Remembered mob) {
        int row = mob.row;
        if (row >= 0 && row < until.length && of.get(row) == mob) until[row] = 0;
    }

    /**
     * The tick looked at a copy: its row is forgotten if the copy no longer stands where the row
     * has it, kept otherwise, as most are (a copy that stands still, one that only turned).
     */
    void looked(MobMemory.Remembered mob, double x, double y, double z) {
        int row = mob.row;
        if (row < 0 || row >= until.length || until[row] == 0 || of.get(row) != mob) return;
        if (this.x[row] != x || this.y[row] != y || this.z[row] != z) until[row] = 0;
    }

    /** Whether the row says where its copy stands, at this tick of {@link MobMemory#clock}. */
    public boolean known(int row, int tick) {
        return until[row] > tick;
    }

    /**
     * Fills a row from a copy just left out of the frame.
     *
     * @param x       where the copy stands, with {@code y} and {@code z}
     * @param middleX the middle of its culling box from there, with {@code middleY} and {@code middleZ}
     * @param size    the longest side of that box
     */
    public void keep(int row, int tick, double x, double y, double z, double middleX, double middleY, double middleZ,
                     double size, boolean creature) {
        this.x[row] = x;
        this.y[row] = y;
        this.z[row] = z;
        this.middleX[row] = (float) middleX;
        this.middleY[row] = (float) middleY;
        this.middleZ[row] = (float) middleZ;
        this.size[row] = (float) size;
        this.creature[row] = creature;
        until[row] = tick + KEPT + (row & SPREAD);
    }

    public double x(int row) {
        return x[row];
    }

    public double y(int row) {
        return y[row];
    }

    public double z(int row) {
        return z[row];
    }

    public float middleX(int row) {
        return middleX[row];
    }

    public float middleY(int row) {
        return middleY[row];
    }

    public float middleZ(int row) {
        return middleZ[row];
    }

    public float size(int row) {
        return size[row];
    }

    /** A mob, rather than a boat, a vehicle or a mannequin. */
    public boolean creature(int row) {
        return creature[row];
    }
}
