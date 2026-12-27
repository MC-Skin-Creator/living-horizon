package fr.clixmods.livinghorizon.track;

import org.junit.jupiter.api.Test;

import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongPredicate;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The search for chunks not asked for yet ({@code Foresight.Frontier}): the same chunks, in the
 * same order, as going round every ring twice gave, without looking up again what it knows.
 */
class FrontierTest {
    private static final int REACH = 40, MOST = 64;

    /** What {@code Foresight.around} did before: every ring gone round for those in view, then again for the others. */
    private static long[] everyRing(Foresight.Worked worked, int cx, int cz, int reach, int most, Foresight.Filter first) {
        long[] seen = Foresight.rings(cx, cz, reach, most, (a, b) -> !worked.contains(SeedDraws.chunk(a, b)) && first.keep(a, b));
        if (seen.length >= most) return seen;
        long[] then = Foresight.rings(cx, cz, reach, most - seen.length,
                (a, b) -> !worked.contains(SeedDraws.chunk(a, b)) && !first.keep(a, b));
        long[] both = java.util.Arrays.copyOf(seen, seen.length + then.length);
        System.arraycopy(then, 0, both, seen.length, then.length);
        return both;
    }

    @Test
    void asksForTheSameChunksAsGoingRoundEveryRing() {
        Random random = new Random(7);
        Foresight.Worked worked = new Foresight.Worked();
        Foresight.Frontier frontier = new Foresight.Frontier();
        int cx = 3, cz = -5;
        for (int round = 0; round < 400; round++) {
            // The player walks on now and then, sometimes far, and looks elsewhere.
            if (round % 7 == 3) cx += random.nextInt(3) - 1;
            if (round % 11 == 5) cz += random.nextInt(5) - 2;
            if (round == 250) cx += 3 * REACH;
            int side = random.nextInt(4);
            Foresight.Filter first = (a, b) -> switch (side) {
                case 0 -> a >= 0;
                case 1 -> b < 2;
                case 2 -> (a + b & 1) == 0;
                default -> true;
            };
            long[] expected = everyRing(worked, cx, cz, REACH, MOST, first);
            assertArrayEquals(expected, frontier.next(worked, cx, cz, REACH, MOST, first), "round " + round);
            // Asked for, as Foresight.ask does; now and then a request fails and its chunks are asked again.
            for (long chunk : expected) worked.mark(chunk);
            if (round % 23 == 22) for (long chunk : expected) worked.unmark(chunk);
        }
    }

    @Test
    void anotherReachStartsOver() {
        Foresight.Worked worked = new Foresight.Worked();
        Foresight.Frontier frontier = new Foresight.Frontier();
        Foresight.Filter all = (a, b) -> true;
        for (long chunk : frontier.next(worked, 0, 0, 4, Integer.MAX_VALUE, all)) worked.mark(chunk);
        assertEquals(0, frontier.next(worked, 0, 0, 4, Integer.MAX_VALUE, all).length);
        assertArrayEquals(everyRing(worked, 0, 0, 9, MOST, all), frontier.next(worked, 0, 0, 9, MOST, all));
    }

    @Test
    void looksNothingUpOnceEveryChunkIsAskedFor() {
        Foresight.Worked worked = new Foresight.Worked();
        Foresight.Frontier frontier = new Foresight.Frontier();
        AtomicInteger lookups = new AtomicInteger();
        LongPredicate asked = chunk -> {
            lookups.incrementAndGet();
            return worked.contains(chunk);
        };
        Foresight.Filter all = (a, b) -> true;
        long[] chunks;
        while ((chunks = frontier.next(asked, worked, 0, 0, 0, REACH, MOST, all)).length > 0) {
            for (long chunk : chunks) worked.mark(chunk);
        }
        int within = lookups.get();
        // The player stays where they are: asked four times a second, nothing is looked up.
        lookups.set(0);
        for (int i = 0; i < 100; i++) assertEquals(0, frontier.next(asked, worked, 0, 0, 0, REACH, MOST, all).length);
        assertEquals(0, lookups.get());
        // A chunk further on: only the far side is new, and far fewer chunks than the disc holds are looked up.
        long[] ahead = frontier.next(asked, worked, 0, 1, 0, REACH, Integer.MAX_VALUE, all);
        assertTrue(ahead.length > 0 && ahead.length <= 2 * REACH + 1, ahead.length + " chunks ahead");
        int disc = (int) (Math.PI * REACH * REACH);
        assertTrue(lookups.get() < disc / 2, lookups.get() + " lookups for a disc of " + disc + " chunks");
        assertTrue(within > disc, "the first search looks every chunk up");
    }

    @Test
    void aChunkUnmarkedIsFoundAgain() {
        Foresight.Worked worked = new Foresight.Worked();
        Foresight.Frontier frontier = new Foresight.Frontier();
        Foresight.Filter all = (a, b) -> true;
        for (long chunk : frontier.next(worked, 0, 0, REACH, Integer.MAX_VALUE, all)) worked.mark(chunk);
        assertEquals(0, frontier.next(worked, 0, 0, REACH, MOST, all).length);
        long near = SeedDraws.chunk(2, -1);
        worked.unmark(near);
        assertArrayEquals(new long[]{near}, frontier.next(worked, 0, 0, REACH, MOST, all));
    }
}
