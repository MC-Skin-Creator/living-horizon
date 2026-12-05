package fr.clixmods.livinghorizon.debug;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The frame statistics of the benchmark's report and of the performance log. */
class FrameStatsTest {
    private static final long MS = 1_000_000L;

    @Test
    void steadyFramesGiveTheirRate() {
        long[] frames = new long[120];
        java.util.Arrays.fill(frames, 10 * MS);
        assertEquals(1.2, FrameStats.seconds(frames), 1e-9);
        assertEquals(100, FrameStats.fps(frames), 1e-9);
        assertEquals(10, FrameStats.averageMillis(frames), 1e-9);
        assertEquals(100, FrameStats.lowFps(frames), 1e-9);
        assertEquals(10, FrameStats.percentileMillis(frames, 0.99), 1e-9);
    }

    @Test
    void lowFpsIsTheSlowestPercent() {
        // 990 frames of 10 ms and 10 of 50 ms: the slowest percent runs at 20 fps.
        long[] frames = new long[1000];
        for (int i = 0; i < frames.length; i++) frames[i] = (i % 100 == 0 ? 50 : 10) * MS;
        assertEquals(20, FrameStats.lowFps(frames), 1e-9);
        assertEquals(10.4, FrameStats.averageMillis(frames), 1e-9);
    }

    @Test
    void lowFpsTakesOneFrameAtLeast() {
        long[] frames = {10 * MS, 10 * MS, 40 * MS};
        assertEquals(25, FrameStats.lowFps(frames), 1e-9);
    }

    @Test
    void percentilesReadTheSortedFrames() {
        long[] frames = new long[100];
        for (int i = 0; i < frames.length; i++) frames[(i * 37) % 100] = (i + 1) * MS;
        assertEquals(51, FrameStats.percentileMillis(frames, 0.5), 1e-9);
        assertEquals(100, FrameStats.percentileMillis(frames, 0.99), 1e-9);
        assertEquals(100, FrameStats.percentileMillis(frames, 1.0), 1e-9, "the worst, never past the end");
        assertEquals(1, FrameStats.percentileMillis(frames, 0), 1e-9);
    }

    @Test
    void percentilesLeaveTheFramesAsGiven() {
        long[] frames = {30 * MS, 10 * MS, 20 * MS};
        FrameStats.percentileMillis(frames, 0.5);
        FrameStats.lowFps(frames);
        assertEquals(30 * MS, frames[0]);
    }

    @Test
    void noFramesGiveZeros() {
        long[] none = {};
        assertEquals(0, FrameStats.fps(none));
        assertEquals(0, FrameStats.averageMillis(none));
        assertEquals(0, FrameStats.lowFps(none));
        assertEquals(0, FrameStats.percentileMillis(none, 0.99));
        assertEquals(0, FrameStats.percentile(new int[1001], 0, 0.5));
    }

    @Test
    void histogramPercentilesAreInTenthsOfAMillisecond() {
        int[] histogram = new int[1001];
        histogram[83] = 90;   // 8.3 ms
        histogram[166] = 9;   // 16.6 ms
        histogram[1000] = 1;  // 100 ms or more
        assertEquals(8.3, FrameStats.percentile(histogram, 100, 0.50), 1e-9);
        assertEquals(8.3, FrameStats.percentile(histogram, 100, 0.90), 1e-9);
        assertEquals(16.6, FrameStats.percentile(histogram, 100, 0.95), 1e-9);
        assertEquals(16.6, FrameStats.percentile(histogram, 100, 0.99), 1e-9);
        assertEquals(100, FrameStats.percentile(histogram, 100, 1.0), 1e-9);
    }
}
