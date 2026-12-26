package fr.clixmods.livinghorizon.render;

import java.util.Arrays;

/**
 * How far the settings are brought down for the game to run at the frame rate the player asked for
 * ({@code FarConfig.targetFps}): a number of steps, 0 for the settings as they are up to {@link #STEPS}
 * for the least ({@link AdjustedSettings}). It asks the game nothing: the frames are handed in with
 * their time, so that a test plays a game of its own.
 *
 * <p>Down fast, up slowly. The frames are judged two seconds at a time, a slow one left alone (a pause,
 * terrain loading) not counted. Under the target, it goes down, further the farther off. Once the target
 * is held it tries one step up now and then, since a game held to its limit never says how much room it
 * has: a step that does not hold is taken back, and tried again later and later.
 *
 * <p>Where bringing everything down gains nothing, the frames are spent elsewhere (a shader pack, the
 * render distance): the settings go back to where they were rather than empty the horizon for nothing,
 * then further up as long as it costs nothing, and stay there a while. Whatever gains a little is kept
 * down, short of the target or not: the frame rate is what the player asked for. The way back up says so
 * too, when the player had walked into a heavier place on the way down.
 */
public final class FrameTarget {
    /** The steps from the player's settings to the least. */
    public static final int STEPS = 12;
    private static final long SECOND = 1_000_000_000L;
    /** The frames judged together. */
    static final long WINDOW = 2 * SECOND;
    /** After a change, before the frames count again: mobs are chosen once a second. */
    static final long SETTLE = 2 * SECOND;
    /** After the game was paused, or another world opened. */
    static final long REST = 5 * SECOND;
    /** From a held target to the next try upwards; twice as long after each that did not hold. */
    static final long FIRST_CLIMB = 6 * SECOND, LAST_CLIMB = 120 * SECOND;
    /** How long it stays where it was once going down was no use; twice as long each time. */
    static final long FIRST_REFUSAL = 60 * SECOND, LAST_REFUSAL = 600 * SECOND;
    /** The share of the target that holds it: the game's own limit wavers a little under its number. */
    static final double HELD = 0.95;
    /** Under this share of the target, it does not wait for a second look. */
    private static final double FAR_OFF = 0.7;
    /** This much over the target, there is room: no need to wait for the next try. */
    private static final double ROOM = 1.25;
    /** What going all the way down must gain at least. */
    private static final double WORTH = 1.03;
    /** The most steps taken at once: each push that was not enough is followed by one twice as long. */
    private static final int LONGEST_PUSH = 6;
    /** What a step back up may lose at most, once the frames are spent elsewhere. */
    private static final double FREE = 0.97;
    /** Freezes left out: frames so many times the usual one, and no more than this share of them. */
    private static final double FREEZE = 5, FREEZES = 0.05;

    /** What it is doing, for the screens and the debug panel. */
    public enum State {
        /** No target. */
        OFF,
        /** The settings as the player chose them, the target held or not judged yet. */
        FULL,
        /** Brought down. */
        LOWERED,
        /** The target is missed, and the mod's settings are not what misses it. */
        ELSEWHERE
    }

    private int step, target;
    private int fps;
    private long[] frames = new long[256];
    private int count;
    private long total, last, settled;
    private boolean started, doubted;
    /** The step it came up from to try this one, -1 when not trying. */
    private int climbedFrom = -1;
    private long climb = FIRST_CLIMB, nextClimb;
    /** Where the way down began, and the frame rate there; -1 when not going down. */
    private int fellFrom = -1, fellAt;
    /** The steps last taken at once on the way down, 0 when not going down. */
    private int push;
    private long refusal = FIRST_REFUSAL, refusedUntil;
    /** The frame rate going down did not help, 0 for none. */
    private int refusedAt;
    /** Whether, that known, the last step up is being looked at; and whether one more may be tried. */
    private boolean returning, mayReturn;
    /** Just back up from the least, which seemed no use: not judged there yet. */
    private boolean backUp;

    /** How far down the settings are, 0 to {@link #STEPS}. */
    public int step() {
        return step;
    }

    /** The frame rate last judged, 0 before the first. */
    public int fps() {
        return fps;
    }

    public State state() {
        if (target <= 0) return State.OFF;
        if (refusedAt > 0) return State.ELSEWHERE;
        return step > 0 ? State.LOWERED : State.FULL;
    }

    /**
     * A frame is over, at {@code now} nanoseconds.
     *
     * @param target the frames a second wanted, 0 for none; never more than the game may draw
     * @param counts whether it says something of the game: not while paused, in the background...
     */
    public void frame(long now, int target, boolean counts) {
        long took = now - last;
        boolean first = !started;
        last = now;
        started = true;
        if (target != this.target) {
            forget();
            this.target = target;
            if (target <= 0) step = 0;
        }
        if (target <= 0) return;
        if (!counts) {
            settle(now + REST);
            return;
        }
        if (first || now < settled || took <= 0) return;
        if (count == frames.length) frames = Arrays.copyOf(frames, count * 2);
        frames[count++] = took;
        total += took;
        if (total < WINDOW) return;
        fps = (int) Math.round(usual());
        count = 0;
        total = 0;
        if (fps >= target * HELD) held(now);
        else missed(now);
    }

    /** Frames a second without the freezes: uneven frames count, as they do on the game's own counter. */
    private double usual() {
        Arrays.sort(frames, 0, count);
        int kept = count, least = count - (int) (count * FREEZES);
        double freeze = frames[count / 2] * FREEZE;
        while (kept > least && frames[kept - 1] > freeze) kept--;
        long sum = 0;
        for (int i = 0; i < kept; i++) sum += frames[i];
        return (double) kept * SECOND / sum;
    }

    private void held(long now) {
        doubted = false;
        fellFrom = -1;
        push = 0;
        refusedAt = 0;
        returning = backUp = false;
        refusal = FIRST_REFUSAL;
        boolean room = fps >= target * ROOM && climb == FIRST_CLIMB;
        if (climbedFrom >= 0) {
            // The step up holds: the next one may be tried as soon.
            climbedFrom = -1;
            climb = FIRST_CLIMB;
            nextClimb = now + climb;
        } else if (nextClimb == 0) {
            nextClimb = now + climb;
        }
        if (step == 0 || !room && now < nextClimb) return;
        climbedFrom = step;
        move(step - (fps >= target * ROOM * ROOM ? 2 : 1), now);
    }

    private void missed(long now) {
        if (climbedFrom >= 0) {
            // It held a step lower: back there, for longer.
            int back = climbedFrom;
            climbedFrom = -1;
            climb = Math.min(climb * 2, LAST_CLIMB);
            nextClimb = now + climb;
            move(back, now);
            return;
        }
        if (refusedAt > 0) {
            if (backUp && fps < refusedAt * FREE) {
                // Slower than at the least: going down did help, the game got heavier meanwhile.
                backUp = false;
                refusedAt = 0;
                refusal = FIRST_REFUSAL;
                move(STEPS, now);
                return;
            }
            backUp = false;
            if (returning && fps < refusedAt * FREE) {
                // That step did cost something: it was taken for a reason.
                returning = mayReturn = false;
                move(step + 1, now);
                return;
            }
            returning = false;
            if (now < refusedUntil && fps >= refusedAt * HELD * HELD) {
                // What an older slowness took off, given back as long as it costs nothing.
                if (step > 0 && mayReturn) {
                    returning = true;
                    move(step - 1, now);
                }
                return;
            }
            refusedAt = 0;
        }
        if (step == STEPS) {
            push = 0;
            if (fellFrom >= 0 && fellFrom < STEPS && fps < fellAt * WORTH) {
                int back = fellFrom;
                refusedAt = fps;
                refusedUntil = now + refusal;
                refusal = Math.min(refusal * 2, LAST_REFUSAL);
                fellFrom = -1;
                returning = false;
                mayReturn = backUp = true;
                move(back, now);
            }
            return;
        }
        // One slow look says little: terrain loading, a turn of the head. On the way down, it is enough.
        if (!doubted && push == 0 && fps >= target * FAR_OFF) {
            doubted = true;
            return;
        }
        if (fellFrom < 0) {
            fellFrom = step;
            fellAt = fps;
        }
        nextClimb = 0;
        double off = (double) target / Math.max(1, fps);
        push = Math.min(LONGEST_PUSH, Math.max(off > 1.5 ? 4 : off > 1.2 ? 2 : 1, push * 2));
        move(step + push, now);
    }

    private void move(int to, long now) {
        step = Math.max(0, Math.min(STEPS, to));
        doubted = false;
        settle(now + SETTLE);
    }

    private void settle(long until) {
        settled = Math.max(settled, until);
        count = 0;
        total = 0;
    }

    /** Another target: nothing learnt for the one before holds, but the settings stay where they are. */
    private void forget() {
        doubted = false;
        climbedFrom = -1;
        climb = FIRST_CLIMB;
        nextClimb = 0;
        fellFrom = -1;
        push = 0;
        refusal = FIRST_REFUSAL;
        refusedAt = 0;
        returning = backUp = false;
        refusedUntil = 0;
        settled = 0;
        fps = 0;
        count = 0;
        total = 0;
    }
}
