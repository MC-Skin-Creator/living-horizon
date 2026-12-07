package fr.clixmods.livinghorizon.track;

import java.util.Collection;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** The main tree's choice of the nearest few ({@code PlayerLists.nearest}, shared), for the 1.7.10 classes outside this package. */
public final class Choose {
    private Choose() {
    }

    /** The {@code count} nearest of {@code things}, nearest first. */
    public static <T> List<T> nearest(Collection<T> things, int count, ToDoubleFunction<T> distance) {
        return PlayerLists.nearest(things, count, distance);
    }
}
