package fr.clixmods.livinghorizon.render;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicIntegerArray;

/**
 * A list of {@code count} items cut into parts of {@code size}, shared out between threads that
 * each take the parts no one has taken ({@link #take}), and a thread that waits for them
 * ({@link #finish}): it does what no one took, waits a moment for what a thread is still on, then
 * tells which parts are done ({@link #settled}). A part a thread is still on after that moment is
 * left to it and never read: its items are the waiting thread's to do another way. Asks the game
 * nothing.
 */
final class Parts {
    /** One part's job: the items from {@code first} to {@code end}, excluded. */
    @FunctionalInterface
    interface Job {
        void run(int first, int end);
    }

    private static final int FREE = 0, TAKEN = 1, DONE = 2;

    final int count, size, parts;
    private final AtomicIntegerArray state;
    private final AtomicInteger cursor = new AtomicInteger();
    /** Items done by {@link #take}, counted before each part is said done. */
    private final AtomicInteger taken = new AtomicInteger();
    /** Which parts were done when {@link #finish} returned: only those may be read. */
    private final boolean[] settled;

    Parts(int count, int size) {
        this.count = count;
        this.size = size;
        this.parts = (count + size - 1) / size;
        this.state = new AtomicIntegerArray(parts);
        this.settled = new boolean[parts];
    }

    /** On a thread: every part no one has taken yet. How many items it did. */
    int take(Job job) {
        return run(job, true);
    }

    /** Every part no one has taken yet, its items counted in {@link #taken()} when {@code counted}. */
    private int run(Job job, boolean counted) {
        int done = 0;
        for (int part = cursor.getAndIncrement(); part < parts; part = cursor.getAndIncrement()) {
            if (!state.compareAndSet(part, FREE, TAKEN)) continue;
            int first = part * size, end = Math.min(count, first + size);
            job.run(first, end);
            // Counted before the part is said done: whoever sees it done sees it counted.
            if (counted) taken.addAndGet(end - first);
            state.set(part, DONE);
            done += end - first;
        }
        return done;
    }

    /** The items the threads did ({@link #take}), every settled part's included once {@link #finish} returned. */
    int taken() {
        return taken.get();
    }

    /**
     * On the thread that needs the parts: what no one took, then up to {@code waitNanos} for the parts
     * a thread is still on. Which parts were done by then says {@link #settled}; how many items it did
     * itself is returned. A thread still on a part writes on after this returns: nothing of that part
     * may be read.
     */
    int finish(Job job, long waitNanos) {
        int done = run(job, false);
        long until = System.nanoTime() + waitNanos;
        for (int part = 0; part < parts; part++) {
            while (state.get(part) != DONE && System.nanoTime() < until) Thread.onSpinWait();
            settled[part] = state.get(part) == DONE;
        }
        return done;
    }

    /** No thread takes another part from now on: a plan dropped unused. */
    void cancel() {
        cursor.set(parts);
    }

    /** Whether part {@code part} was done when {@link #finish} returned. */
    boolean settled(int part) {
        return settled[part];
    }

    /** The part item {@code item} is in. */
    int partOf(int item) {
        return item / size;
    }
}
