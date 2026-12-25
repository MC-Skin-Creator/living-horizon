package fr.clixmods.livinghorizon.track;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToDoubleFunction;

/**
 * Sorts thousands of mobs nearest first, each distance worked out once: a positive double sorts
 * as its bits do, so each one becomes a number, its distance in the high bits and its place in
 * the list in the low ones, and numbers are sorted many times faster than objects through a
 * comparator. Asks the game nothing.
 */
public final class ByDistance {
    /** The low bits that hold the place: a list longer than this is sorted through a comparator. */
    private static final int PLACE = 0xFFFFF;

    private ByDistance() {
    }

    /**
     * Sorts {@code list} by {@code distance}, smallest first; a negative distance counts as 0. Two
     * distances closer than a few billionths of either keep the order they had.
     */
    @SuppressWarnings("unchecked")
    static <T> void sort(List<T> list, ToDoubleFunction<? super T> distance) {
        int n = list.size();
        if (n < 2) return;
        if (n > PLACE) {
            list.sort(Comparator.comparingDouble(distance));
            return;
        }
        long[] order = new long[n];
        for (int i = 0; i < n; i++) {
            double d = Math.max(0.0, distance.applyAsDouble(list.get(i)));
            order[i] = (Double.doubleToRawLongBits(d) & ~(long) PLACE) | i;
        }
        Arrays.sort(order);
        Object[] sorted = new Object[n];
        for (int i = 0; i < n; i++) sorted[i] = list.get((int) (order[i] & PLACE));
        for (int i = 0; i < n; i++) list.set(i, (T) sorted[i]);
    }

    /**
     * The {@code most} nearest of {@code count} things, as their places in {@code distance}, in no
     * order: only which are nearest is worked out (a selection), which takes a fraction of sorting
     * them all when a few thousand of tens of thousands are kept. Two at the same distance on the
     * edge: either.
     */
    public static int[] nearest(double[] distance, int count, int most) {
        int[] order = new int[count];
        for (int i = 0; i < count; i++) order[i] = i;
        if (most >= count) return order;
        if (most <= 0) return new int[0];
        // Hoare's selection: the part that holds the edge is split again until the edge falls between two parts.
        int from = 0, to = count - 1;
        while (from < to) {
            double pivot = distance[order[from + (to - from >>> 1)]];
            int low = from, high = to;
            while (low <= high) {
                while (distance[order[low]] < pivot) low++;
                while (distance[order[high]] > pivot) high--;
                if (low <= high) {
                    int swapped = order[low];
                    order[low++] = order[high];
                    order[high--] = swapped;
                }
            }
            if (most - 1 <= high) to = high;
            else if (most - 1 >= low) from = low;
            else break;
        }
        return Arrays.copyOf(order, most);
    }
}
