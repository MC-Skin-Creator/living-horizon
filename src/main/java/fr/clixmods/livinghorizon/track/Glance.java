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
 * <p>A copy in view but behind terrain is left out the same way: its row also keeps what the
 * hidden-mob test holds of it ({@code OcclusionQueries.sight}) and whether terrain is known under
 * it, so that the test is made from the row and the copy read only once it shows.
 *
 * <p>And a copy standing still that is drawn as a picture keeps, for a few ticks, what its picture
 * was drawn from ({@code GhostRenderer.Pictured}: its sheet, its light, the way it faces): the
 * frames in between draw it again from the row, where each went to the entity for a dozen things
 * that had not changed (what it rides, whether it glides, its picture's key, its sheet).
 *
 * <p>The tick reads the rows too: a copy resting between two looks ({@code MobMemory.tick}, one
 * look in sixteen ticks) is marked so until its next look, and passed over without being read.
 * Reading a field or two of each of thousands of remembered mobs, to find nearly all of them
 * resting, was most of what moving them cost a tick.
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
    /**
     * Ticks a picture is drawn again from its row before the copy is read again, two to four, each
     * row at a moment of its own: its sheet counted as used, its key and light looked at again, and
     * the copy told it was drawn (within the 250 ms a copy forgotten in view is given its puff of
     * smoke). All at the same tick, a crowd was read again in one frame.
     */
    private static final int PICTURE_KEPT = 2, PICTURE_SPREAD = 3;

    /** The list of copies these are the rows of. */
    final List<MobMemory.Remembered> of;
    private final double[] x, y, z;
    private final float[] middleX, middleY, middleZ, low, width, tall;
    /** The mob's id, and what the hidden-mob test keeps of it; null until it was hidden once. */
    private final Object[] key, sight;
    /** Terrain is known under it where it stands ({@code DrawnGround.known}). */
    private final boolean[] grounded;
    /** What its picture was last drawn from, the way it faced then, and the tick that is good until. */
    private final Object[] picture;
    private final float[] facing;
    private final int[] pictureUntil;
    /**
     * The tick each copy rests untouched until, 0 when the tick must read it; and the last tick its
     * rest was counted up to ({@code Remembered.owed}), the ticks since being made up when it is
     * next looked at or drawn as a model.
     */
    private final int[] restUntil, restedTo;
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
        low = new float[rows];
        width = new float[rows];
        tall = new float[rows];
        key = new Object[rows];
        sight = new Object[rows];
        grounded = new boolean[rows];
        picture = new Object[rows];
        facing = new float[rows];
        pictureUntil = new int[rows];
        restUntil = new int[rows];
        restedTo = new int[rows];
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
            if (was < 0 || was >= until.length || of.get(was) != mob) continue;
            next.restUntil[row] = restUntil[was];
            next.restedTo[row] = restedTo[was];
            if (until[was] == 0) continue;
            next.x[row] = x[was];
            next.y[row] = y[was];
            next.z[row] = z[was];
            next.middleX[row] = middleX[was];
            next.middleY[row] = middleY[was];
            next.middleZ[row] = middleZ[was];
            next.low[row] = low[was];
            next.width[row] = width[was];
            next.tall[row] = tall[was];
            next.key[row] = key[was];
            next.sight[row] = sight[was];
            next.grounded[row] = grounded[was];
            next.picture[row] = picture[was];
            next.facing[row] = facing[was];
            next.pictureUntil[row] = pictureUntil[was];
            next.until[row] = until[was];
            next.creature[row] = creature[was];
        }
        return next;
    }

    /** Its copy was moved, built again or let go: read from the copy itself next time. */
    void forget(MobMemory.Remembered mob) {
        int row = mob.row;
        if (row < 0 || row >= until.length || of.get(row) != mob) return;
        until[row] = 0;
        picture[row] = null;
        restUntil[row] = 0;
    }

    // --- Resting between two looks of the tick ---------------------------------------------------

    /** Whether the copy of a row rests untouched at this tick: the tick passes it over without reading it. */
    boolean resting(int row, int tick) {
        return restUntil[row] > tick;
    }

    /** The tick found a copy resting, and counted this tick of its rest: left alone until {@code until}. */
    void rest(int row, int tick, int until) {
        restUntil[row] = until;
        restedTo[row] = tick;
    }

    /**
     * The tick reads the copy of a row again: the ticks it was passed over, not counted yet, before
     * this one. It rests no longer until the tick says so again.
     */
    int woken(int row, int tick) {
        if (restUntil[row] == 0) return 0;
        int more = Math.min(tick, restUntil[row]) - 1 - restedTo[row];
        restUntil[row] = 0;
        return Math.max(0, more);
    }

    /** The same for a mob, whose rest something ended before its next look: read again from the next tick. */
    int woken(MobMemory.Remembered mob, int tick) {
        int row = mob.row;
        if (row < 0 || row >= until.length || of.get(row) != mob || restUntil[row] == 0) return 0;
        // Ended between two ticks: the last one passed it over, and counts.
        int more = Math.min(tick, restUntil[row] - 1) - restedTo[row];
        restUntil[row] = 0;
        return Math.max(0, more);
    }

    /**
     * The ticks a resting copy was passed over and that were not counted yet, counted now: its
     * clocks are about to be made up ({@code MobMemory.catchUp}), between two ticks. It rests on.
     */
    int owed(MobMemory.Remembered mob, int tick) {
        int row = mob.row;
        if (row < 0 || row >= until.length || of.get(row) != mob || restUntil[row] == 0) return 0;
        int upTo = Math.min(tick, restUntil[row] - 1);
        int more = upTo - restedTo[row];
        if (more <= 0) return 0;
        restedTo[row] = upTo;
        return more;
    }

    /**
     * The tick looked at a copy: its row is forgotten if the copy no longer stands where the row
     * has it, kept otherwise, as most are (a copy that stands still, one that only turned). One
     * that turned keeps its row but not its picture, which shows the way it faced.
     *
     * @param yaw the way its body faces now
     */
    void looked(MobMemory.Remembered mob, double x, double y, double z, float yaw) {
        int row = mob.row;
        if (row < 0 || row >= until.length || until[row] == 0 || of.get(row) != mob) return;
        if (this.x[row] != x || this.y[row] != y || this.z[row] != z) {
            until[row] = 0;
            picture[row] = null;
        } else if (picture[row] != null && facing[row] != yaw) {
            picture[row] = null;
        }
    }

    /** The way a copy's body faces, as its picture shows it: a mob's body, anything else's own yaw. */
    public static float facing(net.minecraft.world.entity.Entity copy) {
        return copy instanceof net.minecraft.world.entity.LivingEntity living ? living.yBodyRot : copy.getYRot();
    }

    /** Whether the row says where its copy stands, at this tick of {@link MobMemory#clock}. */
    public boolean known(int row, int tick) {
        return until[row] > tick;
    }

    /**
     * Fills a row from a copy just left out of the frame. What is known of the ground under it is
     * only kept where it stood already.
     *
     * @param x       where the copy stands, with {@code y} and {@code z}
     * @param middleX the middle of its culling box from there, with {@code middleY} and {@code middleZ}
     * @param low     the bottom of that box from where it stands
     * @param width   the wider of the box's two sides across, {@code tall} its height
     */
    public void keep(int row, int tick, double x, double y, double z, double middleX, double middleY, double middleZ,
                     double low, double width, double tall, boolean creature) {
        if (this.x[row] != x || this.y[row] != y || this.z[row] != z) {
            grounded[row] = false;
            picture[row] = null;
        }
        this.x[row] = x;
        this.y[row] = y;
        this.z[row] = z;
        this.middleX[row] = (float) middleX;
        this.middleY[row] = (float) middleY;
        this.middleZ[row] = (float) middleZ;
        this.low[row] = (float) low;
        this.width[row] = (float) width;
        this.tall[row] = (float) tall;
        this.creature[row] = creature;
        until[row] = tick + KEPT + (row & SPREAD);
    }

    /** The copy of a row just kept was left out for being hidden: what the test holds of its mob. */
    public void hid(int row, Object key, Object sight) {
        this.key[row] = key;
        this.sight[row] = sight;
    }

    /** Whether terrain is known under the copy of a row just looked at, where it stands. */
    public void ground(int row, boolean known) {
        grounded[row] = known;
    }

    public boolean grounded(int row) {
        return grounded[row];
    }

    /**
     * The copy of a row just kept was drawn as a picture, standing still: what it was drawn from,
     * handed back by {@link #picture(int, int)} for a few ticks.
     *
     * @param yaw the way its body faces
     */
    public void pictured(int row, int tick, Object from, float yaw) {
        picture[row] = from;
        facing[row] = yaw;
        pictureUntil[row] = tick + PICTURE_KEPT + (row + tick) % PICTURE_SPREAD;
    }

    /** What the picture of a row's copy was last drawn from, while it is good; null otherwise. */
    public Object picture(int row, int tick) {
        return pictureUntil[row] > tick ? picture[row] : null;
    }

    /** The mob's id, as given to {@link #hid}; null when it was never hidden. */
    public Object key(int row) {
        return key[row];
    }

    public Object sight(int row) {
        return sight[row];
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

    /** The bottom of its culling box from where it stands. */
    public float low(int row) {
        return low[row];
    }

    public float width(int row) {
        return width[row];
    }

    public float tall(int row) {
        return tall[row];
    }

    /** A mob, rather than a boat, a vehicle or a mannequin. */
    public boolean creature(int row) {
        return creature[row];
    }
}
