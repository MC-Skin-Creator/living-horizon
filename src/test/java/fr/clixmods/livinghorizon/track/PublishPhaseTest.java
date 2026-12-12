package fr.clixmods.livinghorizon.track;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PublishPhaseTest {
    private static final int EVERY = 25;

    @Test
    void eachPlayerIsDueOnceInEveryRound() {
        Random random = new Random(174);
        for (int i = 0; i < 200; i++) {
            UUID player = new UUID(random.nextLong(), random.nextLong());
            for (int start = 0; start < 3 * EVERY; start += 7) {
                int due = 0;
                for (int runs = start; runs < start + EVERY; runs++) if (PublishPhase.due(runs, player, EVERY)) due++;
                assertEquals(1, due, player + " from " + start);
            }
        }
    }

    @Test
    void fiftyPlayersAreNotAllDueAtOnce() {
        Random random = new Random(175);
        List<UUID> players = new ArrayList<>();
        for (int i = 0; i < 50; i++) players.add(new UUID(random.nextLong(), random.nextLong()));
        int most = 0;
        int busy = 0;
        for (int runs = 0; runs < EVERY; runs++) {
            int due = 0;
            for (UUID player : players) if (PublishPhase.due(runs, player, EVERY)) due++;
            most = Math.max(most, due);
            if (due > 0) busy++;
        }
        // Everyone in one publication was the cost spike: now a few at most in each.
        assertTrue(most <= 8, "at most " + most + " players in one publication");
        assertTrue(busy >= EVERY / 2, "only " + busy + " publications send a full update");
    }

    @Test
    void negativeHashesAndRunsStayInRange() {
        UUID player = new UUID(0x8000000000000000L, 0x8000000000000001L);
        int due = 0;
        for (int runs = Integer.MAX_VALUE - EVERY + 1; runs != Integer.MIN_VALUE; runs++) {
            if (PublishPhase.due(runs, player, EVERY)) due++;
        }
        assertTrue(due <= 1);
    }
}
