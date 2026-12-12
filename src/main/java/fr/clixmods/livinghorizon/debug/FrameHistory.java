package fr.clixmods.livinghorizon.debug;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * The last frames, for the debug panel: how long each took, which of the mod's sections took
 * the most in it, and the spikes of the last half minute with what each section cost in that
 * very frame, so that a spike can still be read once it is over. It asks the game nothing:
 * times and section costs are handed in, {@code now} included, so that a test can move it.
 */
public final class FrameHistory {
    /** Frames kept for the graph: four seconds at 150 FPS. */
    public static final int FRAMES = 600;
    /** How long a spike is kept. */
    public static final long SPIKE_KEEP_NANOS = 30_000_000_000L;
    /** How many spikes are kept at most; the oldest go first. */
    public static final int SPIKES_KEPT = 64;
    /** How many sections a spike keeps, costliest first. */
    public static final int TOP = 3;
    private static final long SECOND = 1_000_000_000L;
    /** The worst frame is over this many seconds. */
    public static final int WORST_SECONDS = 10;
    /** A spike is a frame this many times as long as the usual one... */
    private static final double SPIKE_RATIO = 2;
    /** ...and this much longer at least: at 500 FPS, twice as long is not yet a spike. */
    private static final long SPIKE_MIN_EXTRA = 8_000_000L;
    /** A frame longer than this (the game paused, the window dragged) is not a frame of play. */
    private static final long LONGEST = 5 * SECOND;
    private static final double SMOOTHING = 0.98;

    /** A frame that took far longer than the usual one, and the sections that cost the most in it. */
    public record Spike(long at, long frameNanos, long usualNanos, int[] sections, long[] sectionNanos) {
    }

    /** What the header says: frames in the last second, their average, the slowest 1 % of the kept frames, the worst of ten seconds. */
    public record Summary(int fps, long averageNanos, long slowNanos, long worstNanos, long usualNanos) {
    }

    private final long[] frames = new long[FRAMES];
    private final long[] at = new long[FRAMES];
    private final long[] top = new long[FRAMES];
    private final boolean[] spiked = new boolean[FRAMES];
    private final long[] worst = new long[WORST_SECONDS];
    private final long[] worstSecond = new long[WORST_SECONDS];
    private final ArrayDeque<Spike> spikes = new ArrayDeque<>();
    private int head, count;
    private double usual;

    /**
     * A frame is over. {@code sectionNanos} is what each section cost in it, by its index; it is
     * read, not kept.
     */
    public synchronized void record(long frameNanos, long[] sectionNanos, long now) {
        if (frameNanos <= 0 || frameNanos > LONGEST) return;
        int costliest = -1;
        for (int i = 0; i < sectionNanos.length; i++) {
            if (sectionNanos[i] > 0 && (costliest < 0 || sectionNanos[i] > sectionNanos[costliest])) costliest = i;
        }
        boolean spike = count > 0 && frameNanos > usual * SPIKE_RATIO && frameNanos > usual + SPIKE_MIN_EXTRA;
        frames[head] = frameNanos;
        at[head] = now;
        top[head] = costliest < 0 ? 0 : sectionNanos[costliest];
        spiked[head] = spike;
        head = (head + 1) % FRAMES;
        count = Math.min(count + 1, FRAMES);

        long second = Math.floorDiv(now, SECOND);
        int slot = (int) Math.floorMod(second, WORST_SECONDS);
        if (worstSecond[slot] != second) {
            worstSecond[slot] = second;
            worst[slot] = 0;
        }
        worst[slot] = Math.max(worst[slot], frameNanos);

        if (spike) {
            spikes.addLast(spikeOf(frameNanos, sectionNanos, now));
            while (spikes.size() > SPIKES_KEPT) spikes.removeFirst();
        } else {
            // The usual frame leaves the spikes out, or one would raise the bar for the next.
            usual = usual == 0 ? frameNanos : usual * SMOOTHING + frameNanos * (1 - SMOOTHING);
        }
        while (!spikes.isEmpty() && now - spikes.peekFirst().at() > SPIKE_KEEP_NANOS) spikes.removeFirst();
    }

    private Spike spikeOf(long frameNanos, long[] sectionNanos, long now) {
        int[] best = new int[TOP];
        long[] nanos = new long[TOP];
        Arrays.fill(best, -1);
        for (int i = 0; i < sectionNanos.length; i++) {
            long cost = sectionNanos[i];
            if (cost <= 0) continue;
            for (int place = 0; place < TOP; place++) {
                if (best[place] < 0 || cost > nanos[place]) {
                    System.arraycopy(best, place, best, place + 1, TOP - place - 1);
                    System.arraycopy(nanos, place, nanos, place + 1, TOP - place - 1);
                    best[place] = i;
                    nanos[place] = cost;
                    break;
                }
            }
        }
        int kept = 0;
        while (kept < TOP && best[kept] >= 0) kept++;
        return new Spike(now, frameNanos, (long) usual, Arrays.copyOf(best, kept), Arrays.copyOf(nanos, kept));
    }

    /** The header's numbers. */
    public synchronized Summary summary(long now) {
        int fps = 0;
        long total = 0;
        long[] kept = new long[count];
        for (int i = 0; i < count; i++) {
            int index = Math.floorMod(head - 1 - i, FRAMES);
            kept[i] = frames[index];
            if (now - at[index] <= SECOND) {
                fps++;
                total += frames[index];
            }
        }
        Arrays.sort(kept);
        long slow = count == 0 ? 0 : kept[Math.min(count - 1, (int) Math.floor(count * 0.99))];
        long second = Math.floorDiv(now, SECOND);
        long worstOf = 0;
        for (int i = 0; i < WORST_SECONDS; i++) {
            if (second - worstSecond[i] < WORST_SECONDS) worstOf = Math.max(worstOf, worst[i]);
        }
        return new Summary(fps, fps == 0 ? 0 : total / fps, slow, worstOf, (long) usual);
    }

    /** The spikes of the last half minute, the worst first, {@code most} at most. */
    public synchronized List<Spike> worst(long now, int most) {
        List<Spike> out = new ArrayList<>();
        for (Spike spike : spikes) {
            if (now - spike.at() <= SPIKE_KEEP_NANOS) out.add(spike);
        }
        out.sort(Comparator.comparingLong(Spike::frameNanos).reversed());
        return out.size() > most ? new ArrayList<>(out.subList(0, most)) : out;
    }

    /** The kept frames for the graph, oldest first: each frame's time, its costliest section's, and whether it was a spike. */
    public synchronized Graph graph() {
        long[] times = new long[count], tops = new long[count];
        boolean[] spikes = new boolean[count];
        for (int i = 0; i < count; i++) {
            int index = Math.floorMod(head - count + i, FRAMES);
            times[i] = frames[index];
            tops[i] = top[index];
            spikes[i] = spiked[index];
        }
        return new Graph(times, tops, spikes);
    }

    /** Forgets everything. */
    public synchronized void clear() {
        head = count = 0;
        usual = 0;
        spikes.clear();
        Arrays.fill(worst, 0);
        Arrays.fill(worstSecond, 0);
    }

    /** The frames a graph draws, oldest first. */
    public record Graph(long[] frames, long[] top, boolean[] spikes) {
    }
}
