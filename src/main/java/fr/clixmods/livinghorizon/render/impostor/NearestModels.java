package fr.clixmods.livinghorizon.render.impostor;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Which of the figures past the thresholds are their models all the same through a spyglass: the
 * nearest ones, so many at most ({@code FarConfig.scopedModels}, {@code FarConfig.maxScopedModels}).
 * Asks the game nothing.
 *
 * <p>Every figure that could be one is offered each frame ({@link #offer}), and the nearest of them are
 * the next frame's ({@link #turn}): which are the nearest is only known once all were seen. One chosen
 * counts as {@link ImpostorThreshold#RETURN} of its distance, so that two walking side by side at the
 * edge of the choice do not take the place from each other every frame.
 */
public final class NearestModels {
    /** The figures offered since the last turn, by their id, each at how far it counts. */
    private final Map<Object, Double> offered = new HashMap<>();
    /** The models of this frame, and those of the frame before. */
    private Set<Object> chosen = new HashSet<>(), before = new HashSet<>();
    private double[] distances = new double[64];

    /**
     * Offers a figure for the next frame; whether it is a model in this one. Offered again in the same
     * frame (by the game, then by the mod), it takes one place.
     */
    public boolean offer(Object id, double distance) {
        boolean model = chosen.contains(id);
        offered.put(id, model ? distance * ImpostorThreshold.RETURN : distance);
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

    /** A new frame: its models are the {@code most} nearest of the figures offered; none with 0. */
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

    private void choose(int most) {
        int count = 0;
        if (distances.length < offered.size()) distances = new double[offered.size() * 2];
        for (double distance : offered.values()) distances[count++] = distance;
        Arrays.sort(distances, 0, count);
        double farthest = distances[most - 1];
        // Those as far as the last place are more than its share when several stand at the same distance.
        for (Map.Entry<Object, Double> figure : offered.entrySet()) {
            if (figure.getValue() < farthest) chosen.add(figure.getKey());
        }
        for (Map.Entry<Object, Double> figure : offered.entrySet()) {
            if (chosen.size() >= most) return;
            if (figure.getValue() == farthest) chosen.add(figure.getKey());
        }
    }
}
