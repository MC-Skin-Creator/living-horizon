package fr.clixmods.livinghorizon.track;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Which guessed mob walks to which real one, as real ones show up where they were guessed: one
 * each, the nearest first, one that looks the same before one that does not. Asks the game nothing.
 */
final class Pairing {
    /** Blocks a guess of another age, or in another coat, counts as farther: it changes as the real one takes over. */
    private static final double OTHER_AGE = 16, OTHER_COAT = 8;

    private Pairing() {
    }

    /** A mob to pair: its kind, where it stands, its age and its variant ({@link MobKinds#nbt}). */
    record Spot(String type, double x, double y, double z, boolean baby, int variant) {
        double distance(Spot other) {
            double dx = x - other.x, dy = y - other.y, dz = z - other.z;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
    }

    private record Pair(int real, int guess, double cost) {
    }

    /** For each real mob, the guess that walks to it, by its place in {@code guesses}; -1 with none of its kind {@code within} blocks. */
    static int[] pair(List<Spot> reals, List<Spot> guesses, double within) {
        List<Pair> pairs = new ArrayList<>();
        for (int real = 0; real < reals.size(); real++) {
            for (int guess = 0; guess < guesses.size(); guess++) {
                Spot a = reals.get(real), b = guesses.get(guess);
                double apart = a.distance(b);
                if (!a.type.equals(b.type) || apart > within) continue;
                pairs.add(new Pair(real, guess, apart + (a.baby != b.baby ? OTHER_AGE : 0) + (a.variant != b.variant ? OTHER_COAT : 0)));
            }
        }
        pairs.sort(Comparator.comparingDouble(Pair::cost));
        int[] paired = new int[reals.size()];
        Arrays.fill(paired, -1);
        boolean[] taken = new boolean[guesses.size()];
        for (Pair pair : pairs) {
            if (paired[pair.real] >= 0 || taken[pair.guess]) continue;
            paired[pair.real] = pair.guess;
            taken[pair.guess] = true;
        }
        return paired;
    }

    /**
     * The real mob a guess too many joins, by its place in {@code reals}: of those of its kind
     * {@code within} blocks, one the fewest guesses went to ({@code taken}) and then the nearest, so that
     * four guesses for two sheep go two by two; -1 with none.
     */
    static int join(Spot guess, List<Spot> reals, int[] taken, double within) {
        int best = -1;
        for (int real = 0; real < reals.size(); real++) {
            if (!reals.get(real).type.equals(guess.type) || guess.distance(reals.get(real)) > within) continue;
            if (best < 0 || taken[real] < taken[best]
                    || taken[real] == taken[best] && guess.distance(reals.get(real)) < guess.distance(reals.get(best))) best = real;
        }
        return best;
    }
}
