package fr.clixmods.livinghorizon.debug;

import java.util.Arrays;

/**
 * Frame time statistics for {@link Benchmark} (frame times in nanoseconds) and {@link PerfLog}
 * (a histogram of tenths of a millisecond). Asks the game nothing.
 */
final class FrameStats {
    private FrameStats() {
    }

    /** The total of the frame times, in seconds. */
    static double seconds(long[] frames) {
        long total = 0;
        for (long frame : frames) total += frame;
        return total / 1e9;
    }

    static double fps(long[] frames) {
        return frames.length == 0 ? 0 : frames.length / seconds(frames);
    }

    static double averageMillis(long[] frames) {
        return frames.length == 0 ? 0 : seconds(frames) * 1000 / frames.length;
    }

    /** The frame time at this fraction of the sorted frames, in milliseconds. */
    static double percentileMillis(long[] frames, double fraction) {
        if (frames.length == 0) return 0;
        long[] sorted = frames.clone();
        Arrays.sort(sorted);
        return sorted[Math.min(sorted.length - 1, (int) Math.floor(fraction * sorted.length))] / 1e6;
    }

    /** The frame rate over the slowest one percent of the frames: how the stutters feel. */
    static double lowFps(long[] frames) {
        if (frames.length == 0) return 0;
        long[] sorted = frames.clone();
        Arrays.sort(sorted);
        int count = Math.max(1, sorted.length / 100);
        long total = 0;
        for (int i = sorted.length - count; i < sorted.length; i++) total += sorted[i];
        return count / (total / 1e9);
    }

    /**
     * The frame time below which {@code part} of {@code frames} frames fall, in milliseconds,
     * from a histogram of tenths of a millisecond; 0 with no frame.
     */
    static double percentile(int[] histogram, int frames, double part) {
        int wanted = (int) Math.ceil(frames * part), seen = 0;
        for (int i = 0; i < histogram.length; i++) {
            seen += histogram[i];
            if (seen >= wanted && wanted > 0) return i / 10.0;
        }
        return 0;
    }
}
