package fr.clixmods.livinghorizon.compat.terrain.world;

import fr.clixmods.livinghorizon.compat.terrain.world.DrawnGround.Answer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A mob over the void is hidden only on a "no terrain" answer: never a blink while one is awaited. */
class DrawnGroundTest {
    private static final long SECOND = 1_000_000_000L;

    @Test
    void aDrawnMobStaysDrawnWhileItsChunkIsAsked() {
        DrawnGround.Decisions decisions = new DrawnGround.Decisions();
        assertTrue(decisions.decide("cow", Answer.TERRAIN, 0));
        // Walked out of the game's chunks: the far world has not answered yet.
        for (int frame = 1; frame <= 10; frame++) assertTrue(decisions.decide("cow", Answer.UNKNOWN, frame));
        assertFalse(decisions.decide("cow", Answer.VOID, 11));
    }

    @Test
    void aHiddenMobStaysHiddenWhileItsChunkIsAsked() {
        DrawnGround.Decisions decisions = new DrawnGround.Decisions();
        assertFalse(decisions.decide("cow", Answer.UNKNOWN, 0));
        assertFalse(decisions.decide("cow", Answer.VOID, 1));
        assertFalse(decisions.decide("cow", Answer.UNKNOWN, 2));
        assertTrue(decisions.decide("cow", Answer.TERRAIN, 3));
    }

    @Test
    void theLastAnswerOutlivesOneTurnOfTheMemory() {
        DrawnGround.Decisions decisions = new DrawnGround.Decisions();
        assertTrue(decisions.decide("cow", Answer.TERRAIN, 0));
        decisions.decide("sheep", Answer.TERRAIN, DrawnGround.Decisions.FORGET_NANOS + SECOND);
        assertTrue(decisions.decide("cow", Answer.UNKNOWN, DrawnGround.Decisions.FORGET_NANOS + 2 * SECOND));
    }

    @Test
    void anotherWorldStartsHidden() {
        DrawnGround.Decisions decisions = new DrawnGround.Decisions();
        assertTrue(decisions.decide("cow", Answer.TERRAIN, 0));
        decisions.clear();
        assertFalse(decisions.decide("cow", Answer.UNKNOWN, 1));
    }

    /** SeedGen Vulkanite: every mob on its terrain was hidden, as if over the void. */
    @Test
    void anUnreadTerrainIsKnownAsFarAsItWasSeen() {
        assertEquals(Answer.UNKNOWN, DrawnGround.unread(200, 0, true));
        // One mob's feet seen on it at 300 blocks: a bee in the air nearer, or a little farther, has terrain too.
        assertEquals(Answer.TERRAIN, DrawnGround.unread(200, 300, true));
        assertEquals(Answer.TERRAIN, DrawnGround.unread(330, 300, true));
        assertEquals(Answer.UNKNOWN, DrawnGround.unread(1000, 300, true));
    }

    @Test
    void anUnreadTerrainIsTrustedWhereTheGpuDoesNotLook() {
        assertEquals(Answer.TERRAIN, DrawnGround.unread(1000, 0, false));
    }
}
