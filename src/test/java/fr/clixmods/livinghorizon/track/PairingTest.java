package fr.clixmods.livinghorizon.track;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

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
    void prefersTheSameAgeAndCoatToAFewBlocksLess() {
        Pairing.Spot calf = new Pairing.Spot("minecraft:cow", 1, 64, 0, true, 0);
        Pairing.Spot warm = new Pairing.Spot("minecraft:cow", 1, 64, 0, false, 1);
        assertArrayEquals(new int[]{1}, Pairing.pair(List.of(cow(0)), List.of(calf, cow(6)), 16));
        assertArrayEquals(new int[]{1}, Pairing.pair(List.of(cow(0)), List.of(warm, cow(6)), 16));
        // Alone, it walks up all the same.
        assertArrayEquals(new int[]{0}, Pairing.pair(List.of(cow(0)), List.of(calf), 16));
    }
}
