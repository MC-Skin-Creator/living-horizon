package fr.clixmods.trailer;

import net.minecraft.util.TimeSource;
import net.minecraft.util.Util;

/**
 * The game's clock. While a take is filmed, one frame lasts exactly one frame, however long the
 * computer took to draw it; the rest of the time it runs as the real one does. It never goes back
 * nor leaps: from one to the other it goes on from where it was.
 *
 * <p>The client, its server and Iris all read it, so the three of them live in the film's time.
 */
public final class Clock implements TimeSource.NanoTimeSource {
    public static final Clock INSTANCE = new Clock();

    /** From the computer's clock to the game's, while no take is filmed. */
    private static volatile long offset;
    /** That same difference when the clock was installed. */
    private static volatile long first;
    private static volatile long now;
    private static volatile boolean rolling;
    private static boolean installed;

    private Clock() {
    }

    /** Stands in for the game's clock, from the same hour. */
    static void install() {
        if (installed) return;
        installed = true;
        first = offset = Util.getNanos() - System.nanoTime();
        Util.setTimeSource(INSTANCE);
    }

    static void roll() {
        now = nanos();
        rolling = true;
    }

    static void advance(long nanos) {
        now += nanos;
    }

    static void cut() {
        offset = now - System.nanoTime();
        rolling = false;
    }

    public static boolean rolling() {
        return rolling;
    }

    public static long nanos() {
        return rolling ? now : System.nanoTime() + offset;
    }

    /**
     * The same time for whoever counted from the computer's clock until now. Iris does: seen from the
     * game's clock it would go back by hours at once, and the exposure Photon carries from one frame
     * to the next never comes back from that: black for good.
     */
    public static long computerNanos() {
        return nanos() - first;
    }

    @Override
    public long getAsLong() {
        return nanos();
    }
}
