package fr.clixmods.livinghorizon.render;

import fr.clixmods.livinghorizon.FarConfig;
import org.junit.jupiter.api.Test;

import java.util.Random;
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
        play(seconds, wanted, limit, millis, null);
    }

    /** {@code mod} is the milliseconds the mod is known to take of a frame at a step, null when it is not measured. */
    private void play(double seconds, int wanted, int limit, IntToDoubleFunction millis, IntToDoubleFunction mod) {
        long end = now + (long) (seconds * SECOND);
        moves = 0;
        under = 0;
        highest = -FrameTarget.RISES;
        lowest = FrameTarget.STEPS;
        while (now < end) {
            long frame = Math.max((long) (millis.applyAsDouble(target.step()) * MILLI), SECOND / limit);
            now += frame;
            int before = target.step();
            target.frame(now, wanted, true, mod == null ? -1 : (long) (mod.applyAsDouble(before) * MILLI));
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

    /** Short of the target: as fast as the least settings, give or take what is given back. */
    private void keepsTheFrames(IntToDoubleFunction game) {
        double now = game.applyAsDouble(target.step()), least = game.applyAsDouble(FrameTarget.STEPS);
        assertTrue(least / now >= 0.975, "step " + target.step() + ": " + now + " ms, " + least + " at the least");
    }

    @Test
    void aFastGameGoesPastThePlayersSettingsStepByStep() {
        // 1 ms at the player's settings, 20 at the most: 60 is held up to there about.
        IntToDoubleFunction game = game(5, 1);
        play(6, 60, 1000, game);
        assertTrue(target.step() >= -2, "step " + target.step() + " after 6 s");
        play(120, 60, 1000, game);
        assertEquals(FrameTarget.State.RAISED, target.state());
        assertTrue(1000 / game.applyAsDouble(target.step()) >= 57, "step " + target.step());
        assertTrue(1000 / game.applyAsDouble(target.step() - 2) < 60, "step " + target.step());
        assertTrue(highest <= 0);
        play(600, 60, 1000, game);
        assertTrue(highest - lowest <= 2, lowest + " to " + highest);
        assertTrue(under < 30 * SECOND, "under the target for " + under / SECOND + " s");
    }

    @Test
    void aGameMuchFasterAllAtOnceIsNotKeptWaitingByEarlierFailures() {
        play(300, 60, 1000, game(8, 14));
        int before = target.step();
        assertTrue(before > 0);
        play(20, 60, 1000, step -> 5);
        assertTrue(target.step() <= before - 6, "step " + target.step() + " from " + before);
    }

    @Test
    void whatCostsNothingGoesUpToTheMost() {
        play(90, 60, 1000, step -> 5);
        assertEquals(-FrameTarget.RISES, target.step());
    }

    @Test
    void pastThePlayersSettingsItComesDownAsSoonAsTheGameIsSlower() {
        play(120, 60, 1000, game(5, 0.5));
        assertTrue(target.step() < -4);
        play(12, 60, 1000, game(5, 8));
        assertTrue(1000 / game(5, 8).applyAsDouble(target.step()) >= 57, "step " + target.step());
    }

    @Test
    void whenSomethingElseTakesTheFramesItStopsAtThePlayersSettings() {
        play(120, 60, 1000, game(5, 0.5));
        assertTrue(target.step() < -4);
        play(120, 60, 1000, game(40, 0.05));
        assertEquals(0, target.step());
        assertEquals(FrameTarget.State.ELSEWHERE, target.state());
    }

    @Test
    void itStartsAgainFromSettingsThatChanged() {
        play(120, 60, 1000, game(5, 0.5));
        target.restart(true);
        assertEquals(0, target.step());
        assertEquals(FrameTarget.State.FULL, target.state());
    }

    @Test
    void withNothingToRaiseAFastGameStaysAtThePlayersSettings() {
        target.restart(false);
        play(120, 60, 1000, game(5, 0.5));
        assertEquals(0, highest);
        assertEquals(0, lowest);
        assertEquals(FrameTarget.State.FULL, target.state());
        // A slow one still comes down, and back to them, no farther.
        play(60, 60, 1000, game(8, 20));
        assertTrue(target.step() > 0);
        play(180, 60, 1000, game(5, 0.5));
        assertEquals(0, target.step());
        assertEquals(0, lowest);
    }

    @Test
    void aPlayerWithTwentyFiveMobsKeepsAtMostTwentyFive() {
        FarConfig most = new FarConfig(), lower = new FarConfig(), higher = new FarConfig();
        most.maxDistantMobs = lower.maxDistantMobs = 25;
        most.targetLeastMobs = most.targetMostMobs = 25;
        lower.targetOnlyLower = true;
        // Their own number left high, the most alone says 25; fewer allowed when the game is slow.
        higher.targetMostMobs = 25;
        higher.targetLeastMobs = 10;
        for (FarConfig config : new FarConfig[]{most, lower, higher}) {
            FrameTargetTest game = new FrameTargetTest();
            game.target.restart(AdjustedSettings.Ends.of(config).rises());
            // Each look at the step there is then, after the one that changed it.
            int[] seen = {0, Integer.MAX_VALUE};
            IntToDoubleFunction fast = step -> note(config, step, seen, 4), slow = step -> note(config, step, seen, 8 + 30 * Math.pow(0.05, step / 12.0));
            game.play(200, 60, 1000, fast);
            assertEquals(config.targetOnlyLower ? 0 : -FrameTarget.RISES, game.target.step(), "a fast game");
            assertEquals(25, seen[0]);
            assertEquals(25, seen[1]);
            game.play(200, 60, 1000, slow);
            assertTrue(game.target.step() > 0, "a slow game");
            assertEquals(25, seen[0]);
            assertTrue(config == higher ? seen[1] >= 10 && seen[1] < 25 : seen[1] == 25, "down to " + seen[1]);
        }
        // Without them, as before: a fast game shows more.
        FarConfig before = new FarConfig();
        before.maxDistantMobs = 25;
        assertEquals(FarConfig.MAX_MOBS, AdjustedSettings.of(before, -FrameTarget.RISES).mobs());
    }

    private static double note(FarConfig config, int step, int[] seen, double millis) {
        int mobs = AdjustedSettings.of(config, step).mobs();
        seen[0] = Math.max(seen[0], mobs);
        seen[1] = Math.min(seen[1], mobs);
        return millis;
    }

    @Test
    void aGameHeldAtItsLimitIsNotASlowOne() {
        // VSync at 60 with a target of 60: 59.9 every second, never more.
        play(120, 60, 60, step -> 16.7);
        assertTrue(highest <= 0, "step " + highest);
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
        assertTrue(target.step() < 0, "step " + target.step());
        assertEquals(FrameTarget.State.RAISED, target.state());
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
        assertEquals(FrameTarget.State.RAISED, target.state());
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
        IntToDoubleFunction game = game(20, 15);
        play(120, 60, 1000, game);
        keepsTheFrames(game);
        assertEquals(FrameTarget.State.LOWERED, target.state());
    }

    @Test
    void whatHelpsALittleIsKeptToo() {
        // 94 frames a second for a target of 120, 100 at the least: still no reason to go back to the player's settings.
        IntToDoubleFunction game = game(10, 0.65);
        play(120, 120, 1000, game);
        assertTrue(target.step() > 0);
        keepsTheFrames(game);
        assertEquals(FrameTarget.State.LOWERED, target.state());
    }

    @Test
    void aHeavierViewOnTheWayDownIsNotTakenForTheModsFault() {
        // The mod's share is a third, but the player walks into a heavier place as the settings come down.
        long start = now;
        play(200, 120, 1000, step -> game(now - start < 5 * SECOND ? 8 : 11, 4).applyAsDouble(step));
        keepsTheFrames(game(11, 4));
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
    void whatTheModIsKnownToTakeIsTakenOffAtOnce() {
        // Half of the frame is the mod's, and measured: 47 frames a second for 90.
        IntToDoubleFunction game = game(7, 14);
        play(9, 90, 1000, game, step -> game.applyAsDouble(step) - 7);
        assertTrue(1000 / game.applyAsDouble(target.step()) >= 85, "step " + target.step());
        assertEquals(1, moves);
        // Not further than it takes, or not for long.
        play(120, 90, 90, game, step -> game.applyAsDouble(step) - 7);
        assertTrue(1000 / game.applyAsDouble(Math.max(0, target.step() - 2)) < 90, "step " + target.step());
    }

    @Test
    void timeTheGameDoesNotWaitForIsNotTakenOffForLong() {
        // The graphics card alone is late: the mod's 2 ms on the processor cost no frame.
        play(120, 120, 1000, step -> 12, game(0, 2));
        assertEquals(0, target.step());
        assertEquals(FrameTarget.State.ELSEWHERE, target.state());
        assertEquals(2, target.costMillis(), 0.01);
    }

    @Test
    void whatGainsNothingIsGivenBackUpToWhereItCosts() {
        // Only what the first five steps take off is felt: the rest of the way down empties the horizon for nothing.
        play(90, 120, 1000, step -> 10 + Math.max(0, 5 - step));
        assertEquals(5, target.step());
        assertEquals(FrameTarget.State.LOWERED, target.state());
        // And stays: a look at the least now and then.
        play(600, 120, 1000, step -> 10 + Math.max(0, 5 - step));
        assertEquals(5, target.step());
        assertTrue(moves <= 40, moves + " changes in ten minutes");
        assertTrue(lowest >= 4, "up to step " + lowest);
    }

    @Test
    void framesWaveringOnTheirOwnAreNotTakenForAGain() {
        // 14 to 16 frames a second whatever the mod draws, for a few seconds each time: measured in the game test.
        int wrong = 0;
        for (int seed = 0; seed < 100; seed++) {
            FrameTargetTest game = new FrameTargetTest();
            Random random = new Random(seed);
            double[] wave = {66, 0};
            game.play(150, 60, 1000, step -> {
                if (wave[1]-- <= 0) {
                    wave[0] = 62 + random.nextDouble() * 9;
                    wave[1] = 5 + random.nextInt(25);
                }
                return wave[0] + random.nextGaussian() * 3;
            }, game(0, 0.7));
            wrong += game.target.step() > 2 ? 1 : 0;
        }
        assertTrue(wrong <= 15, wrong + " times in 100 left down for nothing");
    }

    @Test
    void aGainIsSeenThoughFramesWaver() {
        // 85 frames a second for 120, 110 at the least, each frame 15 % off.
        for (int seed = 0; seed < 20; seed++) {
            FrameTargetTest game = new FrameTargetTest();
            Random random = new Random(seed);
            IntToDoubleFunction even = game(8.9, 2.9);
            game.play(90, 120, 1000, step -> even.applyAsDouble(step) * (1 + random.nextGaussian() * 0.15));
            assertTrue(even.applyAsDouble(game.target.step()) < 9.6, "seed " + seed + ": step " + game.target.step());
        }
    }

    @Test
    void theModCostingMoreIsLookedAtAtOnce() {
        // A pack takes it all; then a village comes, at the same frame rate at first, and slows the game down.
        play(120, 60, 1000, game(33, 0.5), game(0, 0.5));
        assertEquals(FrameTarget.State.ELSEWHERE, target.state());
        play(25, 60, 1000, game(28, 8), game(0, 8));
        assertEquals(FrameTarget.State.LOWERED, target.state());
        play(40, 60, 1000, game(28, 8), game(0, 8));
        keepsTheFrames(game(28, 8));
    }

    @Test
    void aFreezeNowAndThenChangesNothing() {
        int[] frame = {0};
        // Terrain loading, the garbage collector: one frame in 25 takes 120 ms.
        play(120, 60, 1000, step -> frame[0]++ % 25 == 0 ? 120 : 14);
        assertTrue(highest <= 0, "step " + highest);
    }

    @Test
    void aPauseIsNotCounted() {
        play(10, 60, 1000, game(8, 2));
        for (int i = 0; i < 40; i++) {
            now += SECOND / 4;
            target.frame(now, 60, false, -1);
        }
        // The world comes back slowly, for a moment.
        play(4, 60, 1000, step -> 60);
        play(30, 60, 1000, game(8, 2));
        assertTrue(highest <= 0, "step " + highest);
    }

    @Test
    void withoutATargetNothingIsLowered() {
        play(30, 60, 1000, game(8, 40));
        assertTrue(target.step() > 0);
        target.frame(now + MILLI, 0, true, -1);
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
