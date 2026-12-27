package fr.clixmods.livinghorizon.render;

import java.util.Arrays;

/**
 * The time the mod takes of a frame on the game's own thread, for {@link TargetFps}: its tick, its
 * extraction and every section timed there ({@code Profile}), one inside another counted once. What the
 * game then spends drawing the mod's figures, and the graphics card's work, are not in it: it is the least
 * the mod takes, never all of it. On the game's thread only.
 */
public final class FrameCost {
    /** What was timed since the last frame, in the order it ended, none inside another. */
    private static long[] starts = new long[64], lengths = new long[64];
    private static int count;
    /** Far more than a frame has: no world is drawn (a menu), and nothing asks for them. */
    private static final int MOST = 4096;

    private FrameCost() {
    }

    /** Something is over, timed by {@link System#nanoTime()}: it takes the place of whatever ran inside it. */
    public static void spent(long started, long ended) {
        while (count > 0 && starts[count - 1] - started >= 0) count--;
        if (count == MOST) count = 0;
        if (count == starts.length) {
            starts = Arrays.copyOf(starts, count * 2);
            lengths = Arrays.copyOf(lengths, count * 2);
        }
        starts[count] = started;
        lengths[count++] = Math.max(0, ended - started);
    }

    /** A frame is over: the nanoseconds it took of it. */
    static long frame() {
        long sum = 0;
        for (int i = 0; i < count; i++) sum += lengths[i];
        count = 0;
        return sum;
    }
}
