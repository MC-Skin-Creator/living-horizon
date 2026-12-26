package fr.clixmods.livinghorizon.track;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Which guessed mob walks to which real one. */
class PairingTest {
    private static Pairing.Spot cow(double x) {
        return new Pairing.Spot("minecraft:cow", x, 64, 0, false, 0);
    }

    @Test
    void sendsOneGuessToEachRealMob() {
        assertArrayEquals(new int[]{1, 0}, Pairing.pair(List.of(cow(0), cow(10)), List.of(cow(9), cow(2)), 16));
    }

    @Test
    void givesASharedNearestGuessToTheCloserRealMob() {
        // The guess at 4 is the nearest to both: the real one at 3 has it, the other takes the next.
        assertArrayEquals(new int[]{1, 0}, Pairing.pair(List.of(cow(0), cow(3)), List.of(cow(4), cow(-9)), 16));
    }

    @Test
    void leavesTheGuessesTooManyWithoutOne() {
        assertArrayEquals(new int[]{1}, Pairing.pair(List.of(cow(0)), List.of(cow(5), cow(1), cow(-3)), 16));
        assertArrayEquals(new int[]{0, -1}, Pairing.pair(List.of(cow(0), cow(1)), List.of(cow(0)), 16));
    }

    @Test
    void pairsNeitherAnotherKindNorAMobTooFar() {
        Pairing.Spot pig = new Pairing.Spot("minecraft:pig", 0, 64, 0, false, 0);
        assertArrayEquals(new int[]{-1}, Pairing.pair(List.of(cow(0)), List.of(pig, cow(17)), 16));
        assertArrayEquals(new int[]{-1}, Pairing.pair(List.of(cow(0)), List.of(), 16));
    }

    @Test
    void sharesTheGuessesTooManyOutAmongTheRealMobs() {
        List<Pairing.Spot> reals = List.of(cow(0), cow(6));
        int[] taken = new int[2];
        for (double x : new double[]{1, 2, 0, 3}) taken[Pairing.join(cow(x), reals, taken, 10)]++;
        // All four stand nearer the first.
        assertArrayEquals(new int[]{2, 2}, taken);
        // As many each: the nearest.
        assertEquals(1, Pairing.join(cow(5), reals, new int[]{1, 1}, 10));
    }

    @Test
    void joinsNoMobTooFarNorOfAnotherKind() {
        Pairing.Spot pig = new Pairing.Spot("minecraft:pig", 0, 64, 0, false, 0);
        assertEquals(-1, Pairing.join(cow(0), List.of(pig, cow(11)), new int[2], 10));
        // The free one is too far: the one taken already.
        assertEquals(0, Pairing.join(cow(0), List.of(cow(4), cow(11)), new int[]{3, 0}, 10));
    }

    @Test
    void prefersTheSameAgeAndCoatToAFewBlocksLess() {
        Pairing.Spot calf = new Pairing.Spot("minecraft:cow", 1, 64, 0, true, 0);
        Pairing.Spot warm = new Pairing.Spot("minecraft:cow", 1, 64, 0, false, 1);
        assertArrayEquals(new int[]{1}, Pairing.pair(List.of(cow(0)), List.of(calf, cow(6)), 16));
        assertArrayEquals(new int[]{1}, Pairing.pair(List.of(cow(0)), List.of(warm, cow(6)), 16));
        // Alone, it walks up all the same.
        assertArrayEquals(new int[]{0}, Pairing.pair(List.of(cow(0)), List.of(calf), 16));
    }
}
