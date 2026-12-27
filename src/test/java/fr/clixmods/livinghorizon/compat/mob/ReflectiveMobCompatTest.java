package fr.clixmods.livinghorizon.compat.mob;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What every creature adapter does with its mod, in one place: looks it up once, from any thread;
 * an unknown version or a call that throws turns it off; a version with nothing to do stays off;
 * it covers the class its lookup names, or every class.
 */
class ReflectiveMobCompatTest {
    /** Links as told, counting its lookups. */
    static final class Fake extends ReflectiveMobCompat {
        final AtomicInteger links = new AtomicInteger();
        final String outcome;
        final Class<?> covering;

        Fake(String outcome, Class<?> covering) {
            super("Fake", "");
            this.outcome = outcome;
            this.covering = covering;
        }

        @Override
        protected boolean link() throws ReflectiveOperationException {
            links.incrementAndGet();
            if (covering != null) cover(covering);
            return switch (outcome) {
                case "works" -> true;
                case "nothing" -> false;
                case "unknown" -> throw new ClassNotFoundException("moved");
                default -> throw new IllegalStateException("broke");
            };
        }

        boolean isReady() {
            return ready();
        }

        boolean isWorking() {
            return working();
        }

        void breaks() {
            fail(new IllegalStateException("a call failed"));
        }
    }

    @Test
    void linkedOnceAndCoversItsClass() {
        Fake fake = new Fake("works", Number.class);
        assertFalse(fake.isWorking());
        assertTrue(fake.covers(Integer.class));
        assertFalse(fake.covers(String.class));
        assertTrue(fake.isReady());
        assertTrue(fake.isWorking());
        assertEquals(1, fake.links.get());
    }

    @Test
    void coversEveryClassWhenItNamesNone() {
        Fake fake = new Fake("works", null);
        assertTrue(fake.covers(String.class));
        assertTrue(fake.covers(Integer.class));
    }

    @Test
    void aVersionWithNothingToDoStaysOff() {
        Fake fake = new Fake("nothing", null);
        assertFalse(fake.isReady());
        assertFalse(fake.covers(String.class));
        assertFalse(fake.isReady());
        assertEquals(1, fake.links.get());
    }

    @Test
    void anUnknownVersionIsOff() {
        for (String outcome : List.of("unknown", "broken")) {
            Fake fake = new Fake(outcome, Number.class);
            assertFalse(fake.isReady(), outcome);
            assertFalse(fake.covers(Integer.class), outcome);
            assertFalse(fake.isWorking(), outcome);
            assertEquals(1, fake.links.get(), outcome);
        }
    }

    @Test
    void aFailedCallTurnsItOff() {
        Fake fake = new Fake("works", null);
        assertTrue(fake.isReady());
        fake.breaks();
        assertFalse(fake.isWorking());
        assertFalse(fake.isReady());
        assertFalse(fake.covers(String.class));
        assertEquals(1, fake.links.get());
    }

    @Test
    void linkedOnceFromManyThreads() throws InterruptedException {
        Fake fake = new Fake("works", null);
        CountDownLatch start = new CountDownLatch(1);
        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            Thread thread = new Thread(() -> {
                try {
                    start.await();
                } catch (InterruptedException e) {
                    return;
                }
                for (int j = 0; j < 1000; j++) fake.isReady();
            });
            thread.start();
            threads.add(thread);
        }
        start.countDown();
        for (Thread thread : threads) thread.join();
        assertEquals(1, fake.links.get());
    }
}
