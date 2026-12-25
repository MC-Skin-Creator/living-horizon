package fr.clixmods.livinghorizon.render.impostor;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The end of the picture thread as the game closes, with something else than a graphics card drawing. */
@Timeout(20)
class BakeThreadStopTest {
    /** Draws a figure once told to, noting what the thread did. */
    private static final class Fake implements BakeThread.Painter {
        final CountDownLatch drawing = new CountDownLatch(1), goOn = new CountDownLatch(1);
        volatile Thread thread, releasedOn;
        volatile int drawn;
        volatile boolean fails;

        @Override
        public void setUp() {
            thread = Thread.currentThread();
        }

        @Override
        public void draw(BakeThread.Job job) throws InterruptedException {
            drawing.countDown();
            goOn.await();
            if (fails) throw new IllegalStateException("as a driver that gave up");
            drawn++;
            BakeThread.finish(job, new int[1][], null);
        }

        @Override
        public void release() {
            releasedOn = Thread.currentThread();
        }
    }

    private final Fake painter = new Fake();
    /** Textures let go, and figures handed back with their pictures or without. */
    private final AtomicInteger released = new AtomicInteger(), pictured = new AtomicInteger(), forgotten = new AtomicInteger();

    private void queue(int figures) {
        BakeBackend.ReadBack readBack = new BakeBackend.ReadBack() {
            @Override
            public boolean wanted() {
                return true;
            }

            @Override
            public void done(int[][] pictures, float[][] depths, Throwable error) {
                (pictures == null ? forgotten : pictured).incrementAndGet();
            }
        };
        for (int i = 0; i < figures; i++) {
            BakeThread.JOBS.add(new BakeThread.Job(List.of(), List.of(new BakeThread.Held(this, 1L, released::incrementAndGet)),
                    new Matrix4f[0], 0, 0, 0, 0, 0, false, new Vector3f(), new Vector3f(), readBack));
        }
    }

    @AfterEach
    void letTheThreadEnd() throws InterruptedException {
        painter.goOn.countDown();
        painter.thread.join();
        BakeThread.JOBS.clear();
        BakeThread.DONE.clear();
    }

    @Test
    void theFigureBeingDrawnEndsAndTheOthersAreGivenUp() throws InterruptedException {
        queue(100);
        BakeThread.launch("picture thread", painter);
        painter.drawing.await();
        Thread driver = new Thread(() -> {
            // Once the game waits for it.
            while (!BakeThread.JOBS.contains(BakeThread.END)) Thread.onSpinWait();
            painter.goOn.countDown();
        });
        driver.start();
        BakeThread.stop();
        assertFalse(painter.thread.isAlive(), "the game goes on only once the thread ended");
        assertSame(painter.thread, painter.releasedOn, "its context is let go on the thread itself");
        assertEquals(1, painter.drawn);
        assertEquals(1, pictured.get());
        assertEquals(99, forgotten.get());
        assertEquals(100, released.get(), "every texture held is given back before the game closes them");
    }

    @Test
    void anIdleThreadEnds() {
        BakeThread.launch("picture thread", painter);
        BakeThread.stop();
        assertFalse(painter.thread.isAlive());
        assertSame(painter.thread, painter.releasedOn);
    }

    @Test
    void theGameNeverWaitsForGoodForAStuckFigure() throws InterruptedException {
        queue(1);
        BakeThread.launch("picture thread", painter);
        painter.drawing.await();
        BakeThread.stop(50);
        assertTrue(painter.thread.isAlive());
        assertEquals(0, released.get(), "the textures it draws with stay");
    }

    @Test
    void aThreadThatFailedStopsToo() throws InterruptedException {
        painter.fails = true;
        queue(3);
        BakeThread.launch("picture thread", painter);
        painter.goOn.countDown();
        painter.drawing.await();
        painter.thread.join();
        // Twice: some versions close again when closing failed.
        BakeThread.stop();
        BakeThread.stop();
        assertSame(painter.thread, painter.releasedOn);
        assertEquals(3, forgotten.get());
        assertEquals(3, released.get());
    }
}
