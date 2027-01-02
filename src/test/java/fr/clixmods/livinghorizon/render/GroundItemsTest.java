package fr.clixmods.livinghorizon.render;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which items on the ground are drawn past the game's distance: the nearest, and steadily so. */
class GroundItemsTest {
    private static final int[] IDS = {11, 12, 13, 14};

    private static IntOpenHashSet choose(double[] distances, int count, int most, int... former) {
        IntOpenHashSet chosen = new IntOpenHashSet(new int[]{99});
        GroundItems.choose(IDS, distances, count, most, new IntOpenHashSet(former), chosen);
        return chosen;
    }

    @Test
    void allOfThemWhileThereAreFew() {
        assertEquals(new IntOpenHashSet(IDS), choose(new double[]{900, 400, 1600, 2500}, 4, 4));
        // What the lists hold past the count is another tick's, and a former choice is not carried over.
        assertEquals(new IntOpenHashSet(new int[]{11, 12}), choose(new double[]{900, 400, 1, 1}, 2, 4, 13, 14));
        assertTrue(choose(new double[4], 0, 4, 11).isEmpty());
    }

    @Test
    void theNearestWhenThereAreTooMany() {
        assertEquals(new IntOpenHashSet(new int[]{12, 14}), choose(new double[]{900, 400, 1600, 500}, 4, 2));
    }

    @Test
    void twoAboutAsFarDoNotTakeEachOthersPlace() {
        // 30 blocks against 29: the one drawn stays, and goes once the other is clearly nearer.
        assertTrue(choose(new double[]{900, 841, 1600, 2500}, 4, 1, 11).contains(11));
        IntOpenHashSet nearer = choose(new double[]{900, 625, 1600, 2500}, 4, 1, 11);
        assertTrue(nearer.contains(12));
        assertFalse(nearer.contains(11));
    }
}
