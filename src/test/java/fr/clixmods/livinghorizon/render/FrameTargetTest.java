package fr.clixmods.livinghorizon.render;

import org.junit.jupiter.api.Test;

import java.util.function.IntToDoubleFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The target played against made-up games: each says how many milliseconds a frame takes at a step. */
class FrameTargetTest {
    private static final long MILLI = 1_000_000L, SECOND = 1000 * MILLI;

    private final FrameTarget target = new FrameTarget();
    private long now = 5 * SECOND;
    private int moves, highest, lowest;
    /** How long was spent under the target, in nanoseconds. */
    private long under;

    /** Plays for {@code seconds}; {@code limit} is the most frames a second the game draws. */
    private void play(double seconds, int wanted, int limit, IntToDoubleFunction millis) {
        long end = now + (long) (seconds * SECOND);
        moves = 0;
        under = 0;
        highest = 0;
        lowest = FrameTarget.STEPS;
        while (now < end) {
            long frame = Math.max((long) (millis.applyAsDouble(target.step()) * MILLI), SECOND / limit);
            now += frame;
            int before = target.step();
            target.frame(now, wanted, true);
            if (target.step() != before) moves++;
            highest = Math.max(highest, target.step());
            lowest = Math.min(lowest, target.step());
            if (frame > SECOND / wanted * 1.06) under += frame;
        }
    }

    /** A game of {@code rest} milliseconds a frame without the mod, whose share is {@code mod} at the player's settings. */
    private static IntToDoubleFunction game(double rest, double mod) {
        return step -> rest + mod * Math.pow(0.05, (double) step / FrameTarget.STEPS);
    }

    @Test
    void aFastGameKeepsThePlayersSettings() {
        play(120, 60, 1000, game(5, 3));
        assertEquals(0, highest);
        assertEquals(FrameTarget.State.FULL, target.state());
    }

    @Test
    void aGameHeldAtItsLimitIsNotASlowOne() {
        // VSync at 60 with a target of 60: 59.9 every second, never more.
        play(120, 60, 60, step -> 16.7);
        assertEquals(0, highest);
    }

    @Test
    void aSlowGameComesDownUntilTheTargetIsHeld() {
        IntToDoubleFunction game = game(8, 20);
        play(20, 60, 1000, game);
        assertTrue(1000 / game.applyAsDouble(target.step()) >= 57, "step " + target.step());
        assertTrue(target.step() < FrameTarget.STEPS);
        assertEquals(FrameTarget.State.LOWERED, target.state());
        assertTrue(under < 14 * SECOND, "under the target for " + under / SECOND + " s");
    }

    @Test
    void onceHeldItStaysAboutThereAndTriesLessAndLess() {
        IntToDoubleFunction game = game(8, 20);
        play(60, 60, 60, game);
        int step = target.step();
        play(900, 60, 60, game);
        assertTrue(highest - lowest <= 2, lowest + " to " + highest);
        assertTrue(Math.abs(target.step() - step) <= 1);
        assertTrue(moves <= 30, moves + " changes in a quarter of an hour");
        assertTrue(under < 45 * SECOND, "under the target for " + under / SECOND + " s");
    }

    @Test
    void theSettingsComeBackOnceTheGameIsLighter() {
        play(60, 60, 60, game(8, 30));
        assertTrue(target.step() > 3);
        // The crowd is left behind; the game's limit hides how much room there is.
        play(180, 60, 60, game(8, 2));
        assertEquals(0, target.step());
        assertEquals(FrameTarget.State.FULL, target.state());
    }

    @Test
    void whatTheModDoesNotCostIsNotTakenFromIt() {
        // A heavy shader pack: 30 frames a second whatever the mod draws.
        play(60, 60, 1000, game(33, 0.5));
        assertEquals(0, target.step());
        assertEquals(FrameTarget.State.ELSEWHERE, target.state());
        play(600, 60, 1000, game(33, 0.5));
        assertTrue(moves <= 24, moves + " changes in ten minutes");
        // The pack turned off.
        play(20, 60, 1000, game(8, 0.5));
        assertEquals(FrameTarget.State.FULL, target.state());
    }

    @Test
    void whatWasTakenBeforeIsGivenBackWhenItCostsNothing() {
        // Lowered for a crowd, then a shader pack is turned on and the crowd left behind.
        play(60, 60, 1000, game(8, 30));
        assertTrue(target.step() > 0);
        play(120, 60, 1000, game(40, 0.5));
        assertEquals(FrameTarget.State.ELSEWHERE, target.state());
        assertEquals(0, target.step());
    }

    @Test
    void whatStillCostsIsNotGivenBack() {
        // The first four steps gain a lot, the others nothing: 25 frames a second at best.
        play(60, 60, 1000, game(8, 30));
        int before = target.step();
        play(200, 60, 1000, step -> step >= 4 ? 40 : 66 - step * 6);
        assertTrue(target.step() >= 4 && target.step() <= before, "step " + target.step() + ", " + before + " before");
    }

    @Test
    void whatHelpsWithoutReachingTheTargetIsKept() {
        play(120, 60, 1000, game(20, 15));
        assertEquals(FrameTarget.STEPS, target.step());
        assertEquals(FrameTarget.State.LOWERED, target.state());
    }

    @Test
    void whatHelpsALittleIsKeptToo() {
        // 94 frames a second for a target of 120, 100 at the least: still no reason to go back to the player's settings.
        play(120, 120, 1000, game(10, 0.65));
        assertTrue(target.step() >= FrameTarget.STEPS - 2, "step " + target.step());
        assertEquals(FrameTarget.State.LOWERED, target.state());
    }

    @Test
    void aHeavierViewOnTheWayDownIsNotTakenForTheModsFault() {
        // The mod's share is a third, but the player walks into a heavier place as the settings come down.
        long start = now;
        play(200, 120, 1000, step -> game(now - start < 5 * SECOND ? 8 : 11, 4).applyAsDouble(step));
        assertTrue(target.step() >= FrameTarget.STEPS - 2, "step " + target.step());
        assertEquals(FrameTarget.State.LOWERED, target.state());
    }

    @Test
    void aTargetNearlyHeldIsReachedSoon() {
        // 104 frames a second for 120, held from the eighth step only.
        IntToDoubleFunction game = game(8.6, 1);
        play(18, 120, 1000, game);
        assertTrue(Math.round(1000 / game.applyAsDouble(target.step())) >= 114, "step " + target.step());
    }

    @Test
    void framesUnevenButNotFrozenAreCounted() {
        int[] frame = {0};
        // One in fifteen takes four times as long: 100 frames a second on the game's counter, not 120.
        play(20, 120, 1000, step -> (frame[0]++ % 15 == 0 ? 32 : 8) * Math.pow(0.8, (double) step / FrameTarget.STEPS));
        assertTrue(target.step() > 0);
    }

    @Test
    void aFreezeNowAndThenChangesNothing() {
        int[] frame = {0};
        // Terrain loading, the garbage collector: one frame in 25 takes 120 ms.
        play(120, 60, 1000, step -> frame[0]++ % 25 == 0 ? 120 : 14);
        assertEquals(0, highest);
    }

    @Test
    void aPauseIsNotCounted() {
        play(10, 60, 1000, game(8, 2));
        for (int i = 0; i < 40; i++) {
            now += SECOND / 4;
            target.frame(now, 60, false);
        }
        // The world comes back slowly, for a moment.
        play(4, 60, 1000, step -> 60);
        play(30, 60, 1000, game(8, 2));
        assertEquals(0, highest);
    }

    @Test
    void withoutATargetNothingIsLowered() {
        play(30, 60, 1000, game(8, 40));
        assertTrue(target.step() > 0);
        target.frame(now + MILLI, 0, true);
        assertEquals(0, target.step());
        assertEquals(FrameTarget.State.OFF, target.state());
    }

    @Test
    void anotherTargetIsFollowedAtOnce() {
        IntToDoubleFunction game = game(4, 20);
        play(60, 60, 1000, game);
        int sixty = target.step();
        play(60, 120, 1000, game);
        assertTrue(target.step() > sixty, target.step() + " for 120, " + sixty + " for 60");
        play(300, 40, 1000, game);
        assertTrue(target.step() < sixty);
    }
}
