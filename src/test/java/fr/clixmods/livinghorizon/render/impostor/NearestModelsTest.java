package fr.clixmods.livinghorizon.render.impostor;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NearestModelsTest {
    private final NearestModels models = new NearestModels();

    private void offer(int from, int to) {
        // The farthest first: the order they are offered in says nothing.
        for (int i = to; i >= from; i--) models.offer(i, 100 + i * 10);
    }

    private long count(int of) {
        long count = 0;
        for (int i = 0; i < of; i++) if (models.has(i)) count++;
        return count;
    }

    @Test
    void theNearestAreModelsFromTheNextFrame() {
        assertFalse(models.offer("one", 50), "chosen before the others were seen");
        models.turn(4);
        assertTrue(models.offer("one", 50));

        offer(0, 19);
        models.turn(4);
        assertTrue(models.has("one"));
        assertTrue(models.has(0) && models.has(1) && models.has(2));
        assertFalse(models.has(3));
        assertEquals(3, count(20));
    }

    @Test
    void neverMoreThanTheMostEvenAtOneDistance() {
        for (int i = 0; i < 500; i++) models.offer(i, 300);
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
        models.offer("kept", 100);
        models.offer("other", 101);
        models.turn(1);
        assertTrue(models.has("kept"));
        // A step ahead of it, the other does not take its place; clearly nearer, it does.
        models.offer("kept", 100);
        models.offer("other", 98);
        models.turn(1);
        assertTrue(models.has("kept"));
        models.offer("kept", 100);
        models.offer("other", 90);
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
        models.offer("gone", 50);
        models.turn(4);
        models.turn(4);
        assertFalse(models.has("gone"));
    }
}
