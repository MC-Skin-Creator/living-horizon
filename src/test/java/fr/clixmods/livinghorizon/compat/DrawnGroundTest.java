package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.compat.DrawnGround.Answer;
import fr.clixmods.livinghorizon.render.CullBox;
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

    /** A copy writes its decision once while it holds; what it skips is still what the table says. */
    @Test
    void aCopysDecisionIsKeptWithoutWritingItAgain() {
        DrawnGround.Decisions decisions = new DrawnGround.Decisions();
        CullBox.Kept cow = new CullBox.Kept();
        assertTrue(decisions.decide("cow", cow, Answer.TERRAIN, 0));
        for (int frame = 1; frame <= 5; frame++) assertTrue(decisions.decide("cow", cow, Answer.TERRAIN, frame));
        assertTrue(decisions.decide("cow", cow, Answer.UNKNOWN, 6));
        // The real mob under the same id, drawn by the game's side, finds no terrain: shared.
        assertFalse(decisions.decide("cow", Answer.VOID, 7));
        assertFalse(decisions.decide("cow", cow, Answer.UNKNOWN, 8));
        assertTrue(decisions.decide("cow", cow, Answer.TERRAIN, 9));
        // The real mob again, then the copy unanswered: the copy's terrain, written again after the change.
        assertTrue(decisions.decide("cow", Answer.UNKNOWN, 10));
        assertTrue(decisions.decide("cow", cow, Answer.UNKNOWN, 11));
    }

    @Test
    void aCopysDecisionOutlivesOneTurnAndNotAnotherWorld() {
        DrawnGround.Decisions decisions = new DrawnGround.Decisions();
        CullBox.Kept cow = new CullBox.Kept(), sheep = new CullBox.Kept();
        assertTrue(decisions.decide("cow", cow, Answer.TERRAIN, 0));
        decisions.decide("sheep", sheep, Answer.TERRAIN, DrawnGround.Decisions.FORGET_NANOS + SECOND);
        // Its decision is in the older map now, then written into the new one.
        assertTrue(decisions.decide("cow", cow, Answer.TERRAIN, DrawnGround.Decisions.FORGET_NANOS + 2 * SECOND));
        decisions.decide("sheep", sheep, Answer.TERRAIN, 2 * DrawnGround.Decisions.FORGET_NANOS + 3 * SECOND);
        assertTrue(decisions.decide("cow", cow, Answer.UNKNOWN, 2 * DrawnGround.Decisions.FORGET_NANOS + 4 * SECOND));
        decisions.clear();
        assertFalse(decisions.decide("cow", cow, Answer.UNKNOWN, 0));
    }

    /** Copies and live mobs deciding at random give what writing every decision gave. */
    @Test
    void writingOnlyChangesMatchesWritingEveryDecision() {
        java.util.Random random = new java.util.Random(448);
        DrawnGround.Decisions decisions = new DrawnGround.Decisions(), everyTime = new DrawnGround.Decisions();
        CullBox.Kept[] kept = new CullBox.Kept[6];
        for (int i = 0; i < kept.length; i++) kept[i] = new CullBox.Kept();
        Answer[] answers = Answer.values();
        for (int step = 0; step < 200_000; step++) {
            int mob = random.nextInt(kept.length);
            Answer answer = answers[random.nextInt(answers.length)];
            long now = step * (DrawnGround.Decisions.FORGET_NANOS / 5000);
            if (random.nextInt(50_000) == 0) {
                decisions.clear();
                everyTime.clear();
            }
            boolean live = random.nextInt(8) == 0;
            boolean expected = everyTime.decide("mob" + mob, answer, now);
            assertEquals(expected, decisions.decide("mob" + mob, live ? null : kept[mob], answer, now), "step " + step);
        }
    }
}
