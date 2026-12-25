package fr.clixmods.livinghorizon.track;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Mobs sorted nearest first, as a comparator would, thousands at a time. */
class ByDistanceTest {
    @Test
    void sortsNearestFirst() {
        Random random = new Random(7);
        List<double[]> mobs = new ArrayList<>();
        for (int i = 0; i < 20_000; i++) mobs.add(new double[]{random.nextDouble() * 4000, i});
        List<double[]> expected = new ArrayList<>(mobs);
        expected.sort((a, b) -> Double.compare(a[0], b[0]));
        ByDistance.sort(mobs, mob -> mob[0]);
        assertEquals(expected.size(), mobs.size());
        for (int i = 0; i < mobs.size(); i++) assertEquals(expected.get(i)[0], mobs.get(i)[0], 1e-6);
    }

    @Test
    void tiesKeepTheirOrder() {
        List<double[]> mobs = new ArrayList<>();
        for (int i = 0; i < 100; i++) mobs.add(new double[]{i % 2 == 0 ? 5 : 3, i});
        ByDistance.sort(mobs, mob -> mob[0]);
        for (int i = 1; i < mobs.size(); i++) {
            double[] before = mobs.get(i - 1), after = mobs.get(i);
            assertTrue(before[0] < after[0] || before[0] == after[0] && before[1] < after[1]);
        }
    }

    @Test
    void theSpyglassFirst() {
        // Where the spyglass looks: its distance as it is; elsewhere a billion blocks more, as choosing does.
        List<double[]> mobs = new ArrayList<>(Arrays.asList(new double[]{10, 0}, new double[]{3000, 1}, new double[]{20, 0},
                new double[]{2000, 1}));
        ByDistance.sort(mobs, mob -> mob[1] == 1 ? mob[0] : mob[0] + 1e9);
        assertEquals(Arrays.asList(2000.0, 3000.0, 10.0, 20.0), mobs.stream().map(mob -> mob[0]).collect(Collectors.toList()));
    }

    @Test
    void negativeCountsAsNothing() {
        List<double[]> mobs = new ArrayList<>(Arrays.asList(new double[]{4}, new double[]{-2}, new double[]{0}));
        ByDistance.sort(mobs, mob -> mob[0]);
        assertEquals(4.0, mobs.get(2)[0]);
    }

    @Test
    void keepsTheNearestWithoutSortingThemAll() {
        Random random = new Random(11);
        for (int round = 0; round < 200; round++) {
            int count = 1 + random.nextInt(3000), most = random.nextInt(count + 20);
            double[] distance = new double[count + 5];
            // Many at the same distance now and then, as mobs of one chunk are.
            for (int i = 0; i < count; i++) distance[i] = round % 3 == 0 ? random.nextInt(40) : random.nextDouble() * 4000;
            int[] kept = ByDistance.nearest(distance, count, most);
            assertEquals(Math.min(most, count), kept.length);
            double[] sorted = java.util.Arrays.copyOf(distance, count);
            java.util.Arrays.sort(sorted);
            boolean[] taken = new boolean[count];
            double farthest = 0;
            for (int place : kept) {
                assertTrue(!taken[place], "kept twice");
                taken[place] = true;
                farthest = Math.max(farthest, distance[place]);
            }
            // None left out is nearer than one kept.
            if (kept.length > 0) assertEquals(sorted[kept.length - 1], farthest);
        }
    }

    @Test
    void keepsNoneOrAll() {
        double[] distance = {3, 1, 2};
        assertEquals(0, ByDistance.nearest(distance, 3, 0).length);
        assertEquals(3, ByDistance.nearest(distance, 3, 3).length);
        assertEquals(0, ByDistance.nearest(distance, 0, 5).length);
        assertEquals(1, ByDistance.nearest(distance, 3, 1)[0]);
    }
}
