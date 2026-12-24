package fr.clixmods.livinghorizon.compat.terrain.depth;

/**
 * What the GPU last said of one mob, and what to make of it while the next answer is on its way
 * ({@link OcclusionQueries}). Answers come a few frames late, and none comes for a mob out of view:
 * one that was hidden, or that has just come into view, stays hidden until it is answered.
 * Drawn instead, a whole crowd behind a hill was, each time the camera moved fast.
 *
 * <p>Only for so long: should the GPU stop answering, the mobs are drawn.
 */
final class Sighting {
    /** An answer older than this many frames is not trusted. */
    static final int MAX_AGE = 8;
    /** How long a mob waits hidden for its answer, when that is more than {@link #MAX_AGE} frames. */
    static final long WAIT = 250_000_000L;
    /**
     * How long a mob that showed is still drawn once the GPU says it is hidden, in nanoseconds. At the
     * edge of a hill a mob shows by a pixel or two, and the answer turns several times a second, or
     * once a second as the player walks by. Drawn meanwhile, it is hidden by the depth all the same.
     */
    static final long LINGER = 2_000_000_000L;

    boolean answered, visible;
    /**
     * No longer the one kept for its mob ({@code OcclusionQueries.ANSWERS}): whoever held on to it
     * asks for the mob's again, since the next answers go to another.
     */
    boolean gone;
    /** The frame the answer was asked in. */
    long frame;
    /** The last frame the mob was looked at, 0 for a probe, which is no mob. */
    long lookedAt;
    private boolean waiting, showed;
    /** When it was last drawn for showing, if it ever {@link #showed}. */
    private long showedAt;
    private long waitFrame, waitTime;

    boolean fresh(long now) {
        return answered && now - frame <= MAX_AGE;
    }

    void answer(boolean visible, long askedIn) {
        answered = true;
        this.visible = visible;
        frame = askedIn;
    }

    /**
     * Its box is outside the screen: nothing was learnt, so one that showed is still taken to show
     * as it comes back, and one never answered waits hidden.
     */
    void offScreen(long askedIn) {
        answer(answered && visible, askedIn);
    }

    /**
     * Whether the mob is left out this frame.
     *
     * @param now      this frame
     * @param time     when it started, in nanoseconds
     * @param waits without any answer yet, it waits for one hidden; else it is drawn, as one the
     *              player was looking at already must be
     */
    boolean hidden(long now, long time, boolean waits) {
        boolean back = now - lookedAt > 1;
        lookedAt = now;
        if (fresh(now)) {
            waiting = false;
            if (visible) {
                showed = true;
                showedAt = time;
                return false;
            }
            return !showed || time - showedAt > LINGER;
        }
        if (answered ? visible : !waits) return false;
        if (!waiting || back) {
            waiting = true;
            waitFrame = now;
            waitTime = time;
        }
        return now - waitFrame <= MAX_AGE || time - waitTime <= WAIT;
    }
}
