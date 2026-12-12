package fr.clixmods.livinghorizon.debug;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FrameHistoryTest {
    private static final long MS = 1_000_000L, SECOND = 1_000_000_000L;
    private static final long FRAME = 16_666_667L;

    /** Steady frames from {@code start} for {@code seconds}; the time after the last. */
    private static long steady(FrameHistory history, long start, double seconds) {
        long now = start;
        for (int i = 0; i < seconds * 60; i++) {
            now += FRAME;
            history.record(FRAME, new long[]{MS, 0, 0, 0}, now);
        }
        return now;
    }

    @Test
    void countsTheFramesOfTheLastSecondAndTheirTime() {
        FrameHistory history = new FrameHistory();
        long now = steady(history, 100 * SECOND, 3);
        FrameHistory.Summary summary = history.summary(now);
        assertTrue(summary.fps() >= 59 && summary.fps() <= 61, String.valueOf(summary.fps()));
        assertEquals(FRAME, summary.averageNanos());
        assertEquals(FRAME, summary.slowNanos());
        assertEquals(FRAME, summary.usualNanos(), MS);
        assertTrue(history.worst(now, 8).isEmpty(), "no spike in steady frames");
    }

    @Test
    void keepsASpikeWithTheSectionsThatCostTheMostInIt() {
        FrameHistory history = new FrameHistory();
        long now = steady(history, 100 * SECOND, 2);
        now += 60 * MS;
        history.record(60 * MS, new long[]{2 * MS, 40 * MS, 0, 9 * MS, 1 * MS}, now);
        long spikeAt = now;
        now = steady(history, now, 2);

        List<FrameHistory.Spike> spikes = history.worst(now, 8);
        assertEquals(1, spikes.size());
        FrameHistory.Spike spike = spikes.get(0);
        assertEquals(60 * MS, spike.frameNanos());
        assertEquals(spikeAt, spike.at());
        // The three costliest sections of that very frame, the costliest first.
        assertArrayEquals(new int[]{1, 3, 0}, spike.sections());
        assertArrayEquals(new long[]{40 * MS, 9 * MS, 2 * MS}, spike.sectionNanos());
        // The spike did not raise the usual frame.
        assertEquals(FRAME, history.summary(now).usualNanos(), MS);
        assertEquals(60 * MS, history.summary(now).worstNanos());
        assertTrue(history.graph().spikes()[history.graph().spikes().length - 121]);
    }

    @Test
    void aSpikeIsKeptHalfAMinuteAndTheWorstFrameTenSeconds() {
        FrameHistory history = new FrameHistory();
        long now = steady(history, 100 * SECOND, 1);
        now += 80 * MS;
        history.record(80 * MS, new long[]{0, 0, 0, 0}, now);
        assertEquals(80 * MS, history.summary(now + 9 * SECOND).worstNanos());
        assertEquals(0, history.summary(now + 11 * SECOND).worstNanos());
        assertEquals(1, history.worst(now + 29 * SECOND, 8).size());
        assertTrue(history.worst(now + 31 * SECOND, 8).isEmpty());
    }

    @Test
    void aSpikeWhereNothingOfTheModRanSaysSo() {
        FrameHistory history = new FrameHistory();
        long now = steady(history, 100 * SECOND, 1);
        history.record(50 * MS, new long[]{0, 0, 0, 0}, now + 50 * MS);
        assertEquals(0, history.worst(now + 50 * MS, 8).get(0).sections().length);
    }

    @Test
    void aFrameASlightlyLongerThanUsualIsNoSpike() {
        FrameHistory history = new FrameHistory();
        long now = steady(history, 100 * SECOND, 1);
        // Twice as long at 500 FPS is not yet a spike: 8 ms more at least.
        history.record(22 * MS, new long[]{MS}, now + 22 * MS);
        assertTrue(history.worst(now + 22 * MS, 8).isEmpty());
    }

    @Test
    void listsTheWorstSpikesFirst() {
        FrameHistory history = new FrameHistory();
        long now = steady(history, 100 * SECOND, 1);
        for (long ms : new long[]{40, 90, 55}) {
            now += ms * MS;
            history.record(ms * MS, new long[]{MS}, now);
            now = steady(history, now, 1);
        }
        List<FrameHistory.Spike> spikes = history.worst(now, 2);
        assertEquals(2, spikes.size());
        assertEquals(90 * MS, spikes.get(0).frameNanos());
        assertEquals(55 * MS, spikes.get(1).frameNanos());
    }

    @Test
    void aFrameOfSecondsIsAPauseNotAFrame() {
        FrameHistory history = new FrameHistory();
        long now = steady(history, 100 * SECOND, 1);
        history.record(20 * SECOND, new long[]{0}, now + 20 * SECOND);
        assertTrue(history.worst(now + 20 * SECOND, 8).isEmpty());
        assertEquals(60, history.graph().frames().length);
    }

    @Test
    void aClearForgetsTheFramesAndTheSpikes() {
        FrameHistory history = new FrameHistory();
        long now = steady(history, 100 * SECOND, 1);
        history.record(80 * MS, new long[]{MS}, now + 80 * MS);
        history.clear();
        assertEquals(0, history.graph().frames().length);
        assertTrue(history.worst(now + 80 * MS, 8).isEmpty());
        assertEquals(0, history.summary(now + 80 * MS).worstNanos());
        assertEquals(0, history.summary(now + 80 * MS).fps());
    }

    @Test
    void theGraphKeepsTheLastFramesOldestFirst() {
        FrameHistory history = new FrameHistory();
        long now = 100 * SECOND;
        for (int i = 1; i <= FrameHistory.FRAMES + 10; i++) {
            now += FRAME;
            history.record(i * 1000L, new long[]{i}, now);
        }
        FrameHistory.Graph graph = history.graph();
        assertEquals(FrameHistory.FRAMES, graph.frames().length);
        assertEquals(11 * 1000L, graph.frames()[0]);
        assertEquals((FrameHistory.FRAMES + 10) * 1000L, graph.frames()[FrameHistory.FRAMES - 1]);
        assertEquals(FrameHistory.FRAMES + 10, graph.top()[FrameHistory.FRAMES - 1]);
        assertFalse(graph.spikes()[0]);
    }
}
