package fr.clixmods.livinghorizon.render;

import org.jspecify.annotations.Nullable;

import java.util.Arrays;

/**
 * How far the settings go for the game to run at the frame rate the player asked for
 * ({@code FarConfig.targetFps}): a number of steps, 0 for the settings as they are, down to {@link #STEPS}
 * for the least, up to minus {@link #RISES} for the most ({@link AdjustedSettings}). It asks the game nothing: the frames are handed in with
 * their time, so that a test plays a game of its own.
 *
 * <p>Down fast, up slowly. The frames are judged two seconds at a time, a slow one left alone (a pause,
 * terrain loading) not counted. Under the target, it goes down as far as the time the mod is known to
 * take says it must; where that says nothing (the graphics card's work is not measured), further each time
 * it was not enough. Once the target is held it tries one step up now and then, since a game held to its
 * limit never says how much room it has: a step that does not hold is taken back, and tried again later
 * and later. Past the player's own settings it goes on the same way, until the game slows down.
 *
 * <p>Where the least is still short of the target, something else takes the rest, and it feels its way
 * back up: whatever gains no frames is given back, up to the player's own settings when none does (a
 * shader pack, the render distance), rather than empty the horizon for nothing. Frame rates waver on their
 * own: a difference within what they waver by is looked at longer, then taken for none. It stays there a while,
 * unless the game gets slower or the mod takes more time than it did.
 */
public final class FrameTarget {
    /** The steps from the player's settings to the least. */
    public static final int STEPS = 12;
    /** Those from the player's settings to the most. */
    public static final int RISES = 12;
    /** No step. */
    private static final int NONE = Integer.MIN_VALUE;
    private static final long SECOND = 1_000_000_000L;
    /** The frames judged together. */
    static final long WINDOW = 2 * SECOND;
    /** After a change, before the frames count again: mobs are chosen once a second. */
    static final long SETTLE = 2 * SECOND;
    /** After the game was paused, or another world opened. */
    static final long REST = 5 * SECOND;
    /** From a held target to the next try upwards; twice as long after each that did not hold. */
    static final long FIRST_CLIMB = 6 * SECOND, LAST_CLIMB = 120 * SECOND;
    /** How long it stays where feeling its way back up ended; twice as long each time. */
    static final long FIRST_REFUSAL = 60 * SECOND, LAST_REFUSAL = 600 * SECOND;
    /** The share of the target that holds it: the game's own limit wavers a little under its number. */
    static final double HELD = 0.95;
    /** The same past the player's own settings, which only frames to spare pay for. */
    static final double SPARE = 0.97;
    /** Under this share of the target, it does not wait for a second look. */
    private static final double FAR_OFF = 0.7;
    /** This much over the target, there is room: no need to wait for the next try. */
    private static final double ROOM = 1.25;
    /** The frame rate, over the target, that no failed try up explains: the game changed since, no wait then. */
    static final double PLENTY = 1.6;
    /** What going all the way down must gain at least, as a share of a frame. */
    private static final double WORTH = 0.03;
    /** The most steps taken at once blindly: each push that was not enough is followed by one twice as long. */
    private static final int LONGEST_PUSH = 6;
    /** The share of the mod's time left at the least settings, about. */
    private static final double LEFT = 0.1;
    /** What the settings given back may add to a frame at the least settings, once those are short of the target. */
    static final double FREE = 0.02;
    /** Past so many times what the frames waver by, a difference is one; the most windows looked at to tell. */
    private static final double SURE = 3;
    private static final int LONGEST_LOOK = 3;
    /** This share of a frame more is seen at once. */
    private static final double PLAIN = 0.3;
    /** The parts of a look compared with each other, to tell how much the frames waver on their own. */
    private static final int PARTS = 4;
    /** The game got slower since: this share of a frame more. */
    private static final double HEAVIER = 0.13;
    /** The mod takes more time than it did: so many times as much, and this share of a frame more. */
    private static final double DEARER = 1.5, DEARER_BY = 0.03;
    /** Freezes left out: frames so many times the usual one, and no more than this share of them. */
    private static final double FREEZE = 5, FREEZES = 0.05;

    /**
     * What a look saw, in nanoseconds.
     *
     * @param frame  the usual frame, the slowest and the fastest quarters left out
     * @param wavers how far off that may be, from how much it changes during the look
     */
    private record Look(double frame, double wavers) {
        /** Whether a frame takes longer than {@code other}'s by more than {@code share} of it. */
        boolean slower(Look other, double share) {
            return frame - other.frame > other.frame * share;
        }

        /** Whether the frames waver too much for that difference to be one. */
        boolean unsure(Look other) {
            return Math.abs(frame - other.frame) <= SURE * Math.hypot(wavers, other.wavers);
        }
    }

    /** What it is doing, for the screens and the debug panel. */
    public enum State {
        /** No target. */
        OFF,
        /** The settings as the player chose them, the target held or not judged yet. */
        FULL,
        /** Brought down. */
        LOWERED,
        /** Past the player's own, the target held. */
        RAISED,
        /** The target is missed, and the mod's settings are not what misses it. */
        ELSEWHERE
    }

    private int step, target;
    /** The steps up there are: none when nothing can go past the player's settings. */
    private int rises = RISES;
    private int fps;
    /** The time the mod took of a frame, on the game's thread, in nanoseconds; -1 when it is not known. */
    private long cost = -1;
    private long[] frames = new long[256];
    private int count;
    private long total, costs, last, settled;
    private boolean started, doubted;
    /** Whether the mod's time is known for every frame judged. */
    private boolean measured = true;
    /** The step it came up from to try this one, {@link #NONE} when not trying. */
    private int climbedFrom = NONE;
    private long climb = FIRST_CLIMB, nextClimb;
    /** Where the way down began, and what was seen there; {@link #NONE} when not going down. */
    private int fellFrom = NONE;
    private @Nullable Look fell;
    /** The frames being judged, and how many windows of them. */
    private Look look = new Look(0, 0);
    private int windows = 1;
    /** The steps last taken at once, down or, feeling its way, back up; 0 when it does neither, or goes between two. */
    private int push;
    /** Feeling its way back up: what was seen at the least settings, null when it is not. */
    private @Nullable Look least;
    /** The least step known to be as fast as the least settings, and the last known to be slower, -1 for none. */
    private int fast, slow;
    /** Where that ended: the least settings' frames, which it must keep, null when it did not, and what the mod took there. */
    private @Nullable Look resting;
    private long restCost, restUntil, rest = FIRST_REFUSAL;

    /** How far down the settings are, to {@link #STEPS}, or up when negative, to {@link #RISES}. */
    public int step() {
        return step;
    }

    /** The frame rate last judged, 0 before the first. */
    public int fps() {
        return fps;
    }

    /** The milliseconds a frame took when last judged, 0 before the first. */
    public double frameMillis() {
        return fps > 0 ? 1000.0 / fps : 0;
    }

    /** Those of them the mod took on the game's thread, negative when that is not known. */
    public double costMillis() {
        return cost < 0 ? -1 : cost / 1e6;
    }

    public State state() {
        if (target <= 0) return State.OFF;
        if (step != 0) return step > 0 ? State.LOWERED : State.RAISED;
        return resting != null || least != null ? State.ELSEWHERE : State.FULL;
    }

    /**
     * A frame is over, at {@code now} nanoseconds.
     *
     * @param target the frames a second wanted, 0 for none; never more than the game may draw
     * @param counts whether it says something of the game: not while paused, in the background...
     * @param mod    the nanoseconds the mod took of it on the game's thread, -1 when that is not known
     */
    public void frame(long now, int target, boolean counts, long mod) {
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
        if (mod < 0) measured = false;
        else costs += mod;
        if (total < WINDOW * windows) return;
        fps = (int) Math.round(usual());
        cost = measured ? costs / count : -1;
        look = look();
        if (windows < enough()) {
            windows++;
            return;
        }
        empty();
        if (holds()) held(now);
        else missed(now);
    }

    private boolean holds() {
        return fps >= target * (climbedFrom != NONE && step < 0 ? SPARE : HELD);
    }

    /** Frames a second without the freezes: uneven frames count, as they do on the game's own counter. */
    private double usual() {
        long[] frames = Arrays.copyOf(this.frames, count);
        Arrays.sort(frames);
        int kept = count, least = count - (int) (count * FREEZES);
        double freeze = frames[count / 2] * FREEZE;
        while (kept > least && frames[kept - 1] > freeze) kept--;
        long sum = 0;
        for (int i = 0; i < kept; i++) sum += frames[i];
        return (double) kept * SECOND / sum;
    }

    /** The windows it takes to tell what this look says. */
    private int enough() {
        if (holds()) return 1;
        // The least settings, which the others are compared with.
        if (least == null) return step == STEPS && resting == null ? 2 : 1;
        if (!look.slower(least, FREE) || look.slower(least, PLAIN)) return 1;
        return look.unsure(least) ? LONGEST_LOOK : 2;
    }

    private Look look() {
        double frame = middle(0, count), apart = 0;
        for (int i = 0; i < PARTS; i++) {
            double off = middle(count * i / PARTS, count * (i + 1) / PARTS) - frame;
            apart += off * off;
        }
        return new Look(frame, Math.sqrt(apart / (PARTS - 1) / PARTS));
    }

    /** The mean of the frames from one to another, the slowest and the fastest quarters left out. */
    private double middle(int from, int to) {
        if (from >= to) return (double) total / count;
        long[] some = Arrays.copyOfRange(frames, from, to);
        Arrays.sort(some);
        int cut = some.length / 4;
        long sum = 0;
        for (int i = cut; i < some.length - cut; i++) sum += some[i];
        return (double) sum / (some.length - 2 * cut);
    }

    private void held(long now) {
        doubted = false;
        fellFrom = NONE;
        fell = null;
        push = 0;
        least = resting = null;
        rest = FIRST_REFUSAL;
        boolean room = fps >= target * (climb == FIRST_CLIMB ? ROOM : PLENTY);
        if (climbedFrom != NONE) {
            // The step up holds: the next one may be tried as soon.
            climbedFrom = NONE;
            climb = FIRST_CLIMB;
            nextClimb = now + climb;
        } else if (nextClimb == 0) {
            nextClimb = now + climb;
        }
        if (step <= -rises || !room && now < nextClimb || step <= 0 && fps < target * SPARE) return;
        climbedFrom = step;
        move(step - (step > 1 && fps >= target * ROOM * ROOM ? 2 : 1), now);
    }

    private void missed(long now) {
        if (climbedFrom != NONE) {
            // It held a step lower: back there, for longer.
            int back = climbedFrom;
            climbedFrom = NONE;
            climb = Math.min(climb * 2, LAST_CLIMB);
            nextClimb = now + climb;
            move(back, now);
            return;
        }
        if (least != null) {
            // Not sure, even so: the player's settings have the benefit of the doubt.
            if (!look.slower(least, FREE) || look.unsure(least)) {
                // From the first one on, a step, then twice as many each time.
                push = fast == STEPS ? 1 : push * 2;
                fast = step;
            } else {
                slow = step;
                push = 0;
            }
            feel(now);
            return;
        }
        if (resting != null) {
            if (restCost < 0) restCost = cost;
            boolean heavier = look.slower(resting, HEAVIER) && !look.unsure(resting)
                    || cost > restCost * DEARER && cost - restCost > look.frame * DEARER_BY;
            boolean again = heavier && doubted;
            doubted = heavier;
            if (!again && now < restUntil) return;
            resting = null;
            if (!again && step < STEPS) {
                // The same question asked again, straight away: is it still something else?
                fall(STEPS, now);
                return;
            }
        }
        if (step == STEPS) {
            // Something else takes the rest: what gained nothing is given back.
            least = look;
            fast = STEPS;
            boolean gained = fell != null && fell.slower(look, WORTH) && !fell.unsure(look);
            // Never past the player's own settings while the target is missed.
            slow = gained ? Math.max(-1, fellFrom) : -1;
            // Straight back to where it came from when that was as fast.
            push = fell != null && !gained ? STEPS - Math.max(0, fellFrom) : 1;
            fellFrom = NONE;
            fell = null;
            feel(now);
            return;
        }
        // One slow look says little: terrain loading, a turn of the head. On the way down, it is enough.
        if (!doubted && push == 0 && fps >= target * FAR_OFF) {
            doubted = true;
            return;
        }
        double off = (double) target / Math.max(1, fps);
        push = Math.min(LONGEST_PUSH, Math.max(off > 1.5 ? 4 : off > 1.2 ? 2 : 1, push * 2));
        fall(Math.max(push, known()), now);
    }

    /** The steps down that the time the mod takes says are needed, 0 when it cannot be enough or is not known. */
    private int known() {
        double over = (double) SECOND / Math.max(1, fps) - (double) SECOND / target;
        // Each step takes off the same share of what is left.
        return cost <= over ? 0 : (int) Math.ceil(STEPS * Math.log(1 - over / cost) / Math.log(LEFT));
    }

    private void fall(int steps, long now) {
        if (fellFrom == NONE) {
            fellFrom = step;
            fell = look;
        }
        nextClimb = 0;
        move(step + steps, now);
    }

    /**
     * The next try back up: from the least, a step, then twice as many while that costs no frames, so that a
     * slow game is not made to stall; once one does, between the two. Ends on the most that costs none.
     */
    private void feel(long now) {
        if (fast - slow > 1) {
            move(push > 0 ? Math.max(fast - push, slow + 1) : (fast + slow) / 2, now);
            return;
        }
        resting = least;
        least = null;
        push = 0;
        restCost = -1;
        restUntil = now + rest;
        rest = Math.min(rest * 2, LAST_REFUSAL);
        if (step != fast) move(fast, now);
    }

    /** The player changed their settings, or what it may do with them: from those again, and past them or not. */
    public void restart(boolean mayRise) {
        rises = mayRise ? RISES : 0;
        step = 0;
        forget();
    }

    private void move(int to, long now) {
        step = Math.max(-rises, Math.min(STEPS, to));
        doubted = false;
        settle(now + SETTLE);
    }

    private void settle(long until) {
        settled = Math.max(settled, until);
        empty();
    }

    private void empty() {
        count = 0;
        total = 0;
        costs = 0;
        windows = 1;
        measured = true;
    }

    /** Another target: nothing learnt for the one before holds, but the settings stay where they are. */
    private void forget() {
        doubted = false;
        climbedFrom = NONE;
        climb = FIRST_CLIMB;
        nextClimb = 0;
        fellFrom = NONE;
        fell = null;
        push = 0;
        least = resting = null;
        rest = FIRST_REFUSAL;
        settled = 0;
        fps = 0;
        cost = -1;
        empty();
    }
}
