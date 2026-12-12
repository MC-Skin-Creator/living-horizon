package fr.clixmods.livinghorizon.track;

import java.util.UUID;

/**
 * When the server sends each player everything ({@link PositionPublisher}): once every
 * {@code every} publications, each player at a publication of their own, drawn from their id,
 * so that a server full of players never builds every full update in the same tick.
 *
 * <p>Loaded on a dedicated server: nothing here may reach a class of the client's.
 */
final class PublishPhase {
    private PublishPhase() {
    }

    /** Whether publication {@code runs} is the one of {@code player}'s full update. */
    static boolean due(int runs, UUID player, int every) {
        return Math.floorMod(runs + player.hashCode(), every) == 0;
    }
}
