package fr.clixmods.livinghorizon.render;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicIntegerArray;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How the copy threads share a frame's copies out with the render thread ({@link Parts}). */
class PartsTest {
    @Test
    void cutsTheListIntoPartsTheLastOneShorter() {
        Parts parts = new Parts(300, 128);
        assertEquals(3, parts.parts);
        AtomicIntegerArray seen = new AtomicIntegerArray(300);
        assertEquals(300, parts.take((first, end) -> {
            for (int i = first; i < end; i++) seen.incrementAndGet(i);
        }));
        for (int i = 0; i < 300; i++) assertEquals(1, seen.get(i), "item " + i);
        assertEquals(0, new Parts(0, 128).parts);
        assertEquals(2, parts.partOf(256));
        assertEquals(1, parts.partOf(255));
    }

    @Test
    void everyItemIsDoneOnceWhenNoThreadStalls() throws InterruptedException {
        for (int round = 0; round < 50; round++) {
            int count = 1000 + round * 37;
            Parts parts = new Parts(count, 16);
            AtomicIntegerArray seen = new AtomicIntegerArray(count);
            Parts.Job job = (first, end) -> {
                for (int i = first; i < end; i++) seen.incrementAndGet(i);
            };
            Thread[] threads = new Thread[3];
            int[] took = new int[threads.length];
            for (int t = 0; t < threads.length; t++) {
                int index = t;
                threads[t] = new Thread(() -> took[index] = parts.take(job));
                threads[t].start();
            }
            // Long enough for any part a thread holds: none is left unsettled.
            int byWaiter = parts.finish(job, 5_000_000_000L);
            for (Thread thread : threads) thread.join();
            int total = byWaiter;
            for (int t : took) total += t;
            assertEquals(count, total);
            // What the threads did is counted apart from the waiter's own: the debug panel's share.
            assertEquals(count - byWaiter, parts.taken());
            for (int part = 0; part < parts.parts; part++) assertTrue(parts.settled(part), "part " + part);
            for (int i = 0; i < count; i++) assertEquals(1, seen.get(i), "item " + i);
        }
    }

    @Test
    void aPartAStalledThreadHoldsIsLeftUnsettled() throws InterruptedException {
        Parts parts = new Parts(256, 128);
        AtomicIntegerArray seen = new AtomicIntegerArray(256);
        CountDownLatch holding = new CountDownLatch(1), release = new CountDownLatch(1);
        // The thread takes the first part, then stalls in it (descheduled, a long pause).
        Thread stalled = new Thread(() -> parts.take((first, end) -> {
            holding.countDown();
            try {
                release.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            for (int i = first; i < end; i++) seen.incrementAndGet(i);
        }));
        stalled.start();
        assertTrue(holding.await(10, TimeUnit.SECONDS));
        long started = System.nanoTime();
        int byWaiter = parts.finish((first, end) -> {
            for (int i = first; i < end; i++) seen.incrementAndGet(i);
        }, 1_000_000L);
        long waited = System.nanoTime() - started;
        // It did the second part, waited a moment for the first, and gave it up rather than wait on.
        assertEquals(128, byWaiter);
        assertTrue(waited < TimeUnit.SECONDS.toNanos(5), "waited " + waited + " ns");
        assertFalse(parts.settled(0));
        assertTrue(parts.settled(1));
        for (int i = 0; i < 128; i++) assertEquals(0, seen.get(i), "item " + i);
        for (int i = 128; i < 256; i++) assertEquals(1, seen.get(i), "item " + i);
        release.countDown();
        stalled.join();
        // The stalled thread finished its part after: it stays unsettled, never read, never done twice.
        assertFalse(parts.settled(0));
        for (int i = 0; i < 128; i++) assertEquals(1, seen.get(i), "item " + i);
    }

    @Test
    void aCancelledPlanIsTakenNoFurther() {
        Parts parts = new Parts(1000, 100);
        parts.cancel();
        assertEquals(0, parts.take((first, end) -> {
            throw new AssertionError("a cancelled list is not taken");
        }));
    }

    @Test
    void aThreadThatComesLateFindsNothingLeft() {
        Parts parts = new Parts(500, 100);
        parts.finish((first, end) -> { }, 0);
        assertEquals(0, parts.take((first, end) -> {
            throw new AssertionError("nothing is left to take");
        }));
    }
}
