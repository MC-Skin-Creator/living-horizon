package fr.clixmods.livinghorizon.render.impostor;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LargestModelsTest {
    private final LargestModels models = new LargestModels();

    private void offer(int from, int to) {
        // All of one size, the farthest first: the order they are offered in says nothing.
        for (int i = to; i >= from; i--) models.offer(i, 2, 100 + i * 10);
    }

    private long count(int of) {
        long count = 0;
        for (int i = 0; i < of; i++) if (models.has(i)) count++;
        return count;
    }

    @Test
    void theNearestOfOneSizeAreModelsFromTheNextFrame() {
        assertFalse(models.offer("one", 2, 50), "chosen before the others were seen");
        models.turn(4);
        assertTrue(models.offer("one", 2, 50));

        offer(0, 19);
        models.turn(4);
        assertTrue(models.has("one"));
        assertTrue(models.has(0) && models.has(1) && models.has(2));
        assertFalse(models.has(3));
        assertEquals(3, count(20));
    }

    @Test
    void theLargestComeFirstHoweverFar() {
        // A giant at 3000 blocks looks smaller than cows at 200: a model before them all the same.
        for (int i = 0; i < 40; i++) models.offer(i, 1.4, 200 + i);
        models.offer("giant", 12, 3000);
        models.turn(32);
        assertTrue(models.has("giant"));
        // The nearest cows have the other places.
        assertEquals(31, count(40));
        assertTrue(models.has(30));
        assertFalse(models.has(31));
    }

    @Test
    void oneChosenGivesWayToALargerOneAtOnce() {
        models.offer("cow", 1.4, 50);
        models.turn(1);
        models.offer("cow", 1.4, 50);
        models.offer("horse", 1.6, 400);
        models.turn(1);
        assertTrue(models.has("horse"));
        assertFalse(models.has("cow"));
    }

    @Test
    void neverMoreThanTheMostEvenAtOneDistance() {
        for (int i = 0; i < 500; i++) models.offer(i, 2, 300);
        models.turn(64);
        assertEquals(64, count(500));
    }

    @Test
    void allOfThemWhenTheyFit() {
        offer(0, 9);
        models.turn(10);
        assertEquals(10, count(10));
    }

    @Test
    void offeredTwiceItTakesOnePlace() {
        // The game asks about a mob it draws, then the mod about the same.
        for (int twice = 0; twice < 2; twice++) offer(0, 9);
        models.turn(4);
        assertEquals(4, count(10));
    }

    @Test
    void twoSideBySideDoNotSwapEveryFrame() {
        models.offer("kept", 2, 100);
        models.offer("other", 2, 101);
        models.turn(1);
        assertTrue(models.has("kept"));
        // A step ahead of it, the other does not take its place; clearly nearer, it does.
        models.offer("kept", 2, 100);
        models.offer("other", 2, 98);
        models.turn(1);
        assertTrue(models.has("kept"));
        models.offer("kept", 2, 100);
        models.offer("other", 2, 90);
        models.turn(1);
        assertTrue(models.has("other"));
        assertFalse(models.has("kept"));
    }

    @Test
    void noneOnceTheSpyglassIsLowered() {
        offer(0, 9);
        models.turn(4);
        offer(0, 9);
        models.turn(0);
        assertEquals(0, count(10));
        // Models a frame ago: drawn as such while the first live tile of their picture is.
        assertTrue(models.had(0));
        models.turn(0);
        assertFalse(models.had(0));
    }

    @Test
    void oneNoLongerOfferedIsNoModel() {
        models.offer("gone", 2, 50);
        models.turn(4);
        models.turn(4);
        assertFalse(models.has("gone"));
    }
}
