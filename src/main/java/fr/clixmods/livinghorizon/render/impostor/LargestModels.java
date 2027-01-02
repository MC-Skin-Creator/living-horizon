package fr.clixmods.livinghorizon.render.impostor;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Which of the figures past the thresholds are their models all the same through a spyglass: the
 * largest ones, the nearest first among those of one size, so many at most
 * ({@code FarConfig.scopedModels}, {@code FarConfig.maxScopedModels}). Asks the game nothing.
 *
 * <p>By size first: by distance alone, a giant stayed a picture behind a herd of cows, all nearer and
 * all models.
 *
 * <p>Every figure that could be one is offered each frame ({@link #offer}), and the first of them are the
 * next frame's ({@link #turn}): which come first is only known once all were seen. One chosen counts as
 * {@link ImpostorThreshold#RETURN} of its distance, so that two of a size walking side by side at the
 * edge of the choice do not take the place from each other every frame.
 */
public final class LargestModels {
    /** A figure offered: its size in blocks, and how far it counts. */
    private record Offer(Object id, double size, double distance) {
    }

    /** The last to be chosen first: the smallest, the farthest of a size. */
    private static final Comparator<Offer> LAST_FIRST = Comparator.comparingDouble(Offer::size)
            .thenComparing(Comparator.comparingDouble(Offer::distance).reversed());

    /** The figures offered since the last turn, by their id. */
    private final Map<Object, Offer> offered = new HashMap<>();
    /** The models of this frame, and those of the frame before. */
    private Set<Object> chosen = new HashSet<>(), before = new HashSet<>();
    private final PriorityQueue<Offer> first = new PriorityQueue<>(LAST_FIRST);

    /**
     * Offers a figure for the next frame; whether it is a model in this one. Offered again in the same
     * frame (by the game, then by the mod), it takes one place.
     *
     * @param size its height or width in blocks, the larger
     */
    public boolean offer(Object id, double size, double distance) {
        boolean model = chosen.contains(id);
        offered.put(id, new Offer(id, size, model ? distance * ImpostorThreshold.RETURN : distance));
        return model;
    }

    /** Whether the figure is a model in this frame. */
    public boolean has(Object id) {
        return chosen.contains(id);
    }

    /** Whether the figure was a model in the frame before this one. */
    public boolean had(Object id) {
        return before.contains(id);
    }

    /** A new frame: its models are the {@code most} largest of the figures offered; none with 0. */
    public void turn(int most) {
        Set<Object> last = before;
        before = chosen;
        chosen = last;
        chosen.clear();
        if (most > 0 && offered.size() <= most) {
            chosen.addAll(offered.keySet());
        } else if (most > 0) {
            choose(most);
        }
        offered.clear();
    }

    /** Keeps the first ones seen so far, each better one taking the place of the last of them. */
    private void choose(int most) {
        for (Offer offer : offered.values()) {
            if (first.size() < most) {
                first.add(offer);
            } else if (LAST_FIRST.compare(offer, first.peek()) > 0) {
                first.poll();
                first.add(offer);
            }
        }
        for (Offer offer : first) chosen.add(offer.id());
        first.clear();
    }
}
