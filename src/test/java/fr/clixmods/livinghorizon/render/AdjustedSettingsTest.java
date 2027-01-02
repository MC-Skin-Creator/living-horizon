package fr.clixmods.livinghorizon.render;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.QualityPreset;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdjustedSettingsTest {
    private static FarConfig on(QualityPreset preset) {
        FarConfig config = new FarConfig();
        preset.apply(config);
        return config;
    }

    private static int[] numbers(AdjustedSettings s) {
        return new int[]{s.mobs(), s.mobDistance(), s.entityDistance(), s.playerDistance(), s.offlinePlayers(), s.birdDensity(), s.birdDistance()};
    }

    @Test
    void itStartsFromThePlayersSettingsAndEndsAtTheLeastOrTheMost() {
        FarConfig least = on(QualityPreset.POTATO);
        for (QualityPreset preset : QualityPreset.values()) {
            FarConfig own = on(preset);
            assertEquals(new AdjustedSettings(own.maxDistantMobs, own.mobMaxDistance, own.entityMaxDistance, own.playerMaxDistance,
                    own.maxOfflinePlayers, own.birdDensity, own.birdMaxDistance), AdjustedSettings.of(own, 0));
            assertEquals(new AdjustedSettings(least.maxDistantMobs, least.mobMaxDistance, 256, 512, 16, least.birdDensity,
                    least.birdMaxDistance), AdjustedSettings.of(own, FrameTarget.STEPS));
            assertEquals(new AdjustedSettings(4000, 4000, 4000, 4000, 1000, 500, 3000), AdjustedSettings.of(own, -FrameTarget.RISES));
        }
    }

    @Test
    void everyStepDownIsNoMoreThanTheOneBefore() {
        FarConfig own = on(QualityPreset.HIGH);
        int[] before = numbers(AdjustedSettings.of(own, -FrameTarget.RISES));
        for (int step = 1 - FrameTarget.RISES; step <= FrameTarget.STEPS; step++) {
            int[] now = numbers(AdjustedSettings.of(own, step));
            assertTrue(now[0] < before[0] && now[1] < before[1], "step " + step);
            for (int i = 0; i < now.length; i++) assertTrue(now[i] <= before[i], "step " + step + ", number " + i);
            before = now;
        }
    }

    @Test
    void whatIsAlreadyPastAnEndStaysAsItIs() {
        FarConfig own = new FarConfig();
        own.maxDistantMobs = 10;
        own.mobMaxDistance = 100;
        assertEquals(10, AdjustedSettings.of(own, FrameTarget.STEPS).mobs());
        assertEquals(100, AdjustedSettings.of(own, FrameTarget.STEPS).mobDistance());
        // Typed past the slider's last number.
        own.maxDistantMobs = 9000;
        own.playerMaxDistance = 20000;
        assertEquals(9000, AdjustedSettings.of(own, -FrameTarget.RISES).mobs());
        assertEquals(20000, AdjustedSettings.of(own, -FrameTarget.RISES).playerDistance());
        assertTrue(AdjustedSettings.of(own, 1).playerDistance() < FarConfig.MAX_DISTANCE);
    }

    @Test
    void whatThePlayerWantsNoneOfStaysSo() {
        FarConfig own = new FarConfig();
        own.maxDistantMobs = own.maxOfflinePlayers = own.birdDensity = 0;
        for (int step : new int[]{-FrameTarget.RISES, -1, 1, FrameTarget.STEPS}) {
            AdjustedSettings now = AdjustedSettings.of(own, step);
            assertEquals(0, now.mobs());
            assertEquals(0, now.offlinePlayers());
            assertEquals(0, now.birdDensity());
        }
    }

    @Test
    void noLimitStaysOneAndComesDownFromTheEndOfTheSlider() {
        FarConfig own = new FarConfig();
        own.maxDistantMobs = FarConfig.UNLIMITED_MOBS;
        own.mobMaxDistance = 0;
        for (int step : new int[]{0, -1, -FrameTarget.RISES}) {
            assertEquals(FarConfig.UNLIMITED_MOBS, AdjustedSettings.of(own, step).mobs());
            assertEquals(0, AdjustedSettings.of(own, step).mobDistance());
        }
        AdjustedSettings first = AdjustedSettings.of(own, 1);
        assertTrue(first.mobs() < FarConfig.MAX_MOBS && first.mobs() > FarConfig.MAX_MOBS / 2, "mobs " + first.mobs());
        assertTrue(first.mobDistance() < FarConfig.MAX_DISTANCE && first.mobDistance() > FarConfig.MAX_DISTANCE / 2);
    }

    @Test
    void theLimitsByDefaultAreTheLowestPresetsAndTheSlidersEnds() {
        FarConfig c = new FarConfig(), potato = on(QualityPreset.POTATO);
        assertEquals(potato.maxDistantMobs, c.targetLeastMobs);
        assertEquals(potato.mobMaxDistance, c.targetLeastMobDistance);
        assertTrue(AdjustedSettings.Ends.of(c).rises());
    }

    @Test
    void theLimitsAreKeptAtEveryStep() {
        FarConfig own = on(QualityPreset.HIGH);
        own.targetLeastMobs = 300;
        own.targetMostMobs = 1000;
        own.targetLeastMobDistance = 500;
        own.targetMostMobDistance = 700;
        own.targetLeastEntityDistance = 40;
        own.targetMostEntityDistance = 50;
        own.targetLeastPlayerDistance = own.targetMostPlayerDistance = 90;
        for (int step = -FrameTarget.RISES; step <= FrameTarget.STEPS; step++) {
            AdjustedSettings now = AdjustedSettings.of(own, step);
            assertTrue(now.mobs() >= 300 && now.mobs() <= 1000, "mobs " + now.mobs());
            assertTrue(now.mobDistance() >= 500 && now.mobDistance() <= 700, "mobs at " + now.mobDistance());
            assertTrue(now.entityDistance() >= 40 && now.entityDistance() <= 50, "entities at " + now.entityDistance());
            assertEquals(90, now.playerDistance());
        }
        assertEquals(300, AdjustedSettings.of(own, FrameTarget.STEPS).mobs());
        assertEquals(1000, AdjustedSettings.of(own, -FrameTarget.RISES).mobs());
        // No limit of the player's own is held too.
        own.maxDistantMobs = FarConfig.UNLIMITED_MOBS;
        own.mobMaxDistance = 0;
        assertEquals(1000, AdjustedSettings.of(own, 0).mobs());
        assertEquals(700, AdjustedSettings.of(own, 0).mobDistance());
    }

    @Test
    void whatIsLeftOutKeepsThePlayersOwn() {
        FarConfig own = on(QualityPreset.HIGH);
        // Away from both ends, for every one to have where to go.
        own.entityMaxDistance = own.playerMaxDistance = 1000;
        own.maxOfflinePlayers = 100;
        int[] mine = numbers(AdjustedSettings.own(own));
        int[][] groups = {{0, 1}, {2}, {3, 4}, {5, 6}};
        for (int group = 0; group < groups.length; group++) {
            own.targetMobs = group != 0;
            own.targetEntities = group != 1;
            own.targetPlayers = group != 2;
            own.targetBirds = group != 3;
            // A limit of what is left out holds nothing.
            own.targetMostMobs = group == 0 ? 100 : FarConfig.MAX_MOBS;
            for (int step : new int[]{-FrameTarget.RISES, -3, 3, FrameTarget.STEPS}) {
                int[] now = numbers(AdjustedSettings.of(own, step));
                for (int i = 0; i < now.length; i++) {
                    boolean out = false;
                    for (int left : groups[group]) out |= left == i;
                    assertEquals(out, now[i] == mine[i], "group " + group + ", number " + i + " at step " + step);
                }
            }
        }
        own.targetMobs = own.targetEntities = own.targetPlayers = own.targetBirds = false;
        assertFalse(AdjustedSettings.Ends.of(own).moves());
    }

    @Test
    void changingWhatIsLeftOutDoesNotStartItAgain() {
        FarConfig own = new FarConfig();
        own.targetMobs = false;
        AdjustedSettings.Ends before = AdjustedSettings.Ends.of(own);
        own.maxDistantMobs += 100;
        assertEquals(before, AdjustedSettings.Ends.of(own));
        own.entityMaxDistance += 100;
        assertNotEquals(before, AdjustedSettings.Ends.of(own));
    }

    @Test
    void onlyLowerNeverGoesPastThePlayersOwn() {
        FarConfig own = on(QualityPreset.HIGH);
        own.targetOnlyLower = true;
        assertEquals(AdjustedSettings.own(own), AdjustedSettings.of(own, -FrameTarget.RISES));
        assertFalse(AdjustedSettings.Ends.of(own).rises());
        assertTrue(AdjustedSettings.Ends.of(own).moves());
        assertTrue(AdjustedSettings.of(own, 3).mobs() < own.maxDistantMobs);
    }

    @Test
    void noLimitIsReachedAtTheVeryEndOnly() {
        FarConfig own = on(QualityPreset.HIGH);
        own.targetMostMobs = FarConfig.UNLIMITED_MOBS;
        own.targetMostMobDistance = 0;
        AdjustedSettings last = AdjustedSettings.of(own, -FrameTarget.RISES), before = AdjustedSettings.of(own, 1 - FrameTarget.RISES);
        assertEquals(FarConfig.UNLIMITED_MOBS, last.mobs());
        assertEquals(0, last.mobDistance());
        assertTrue(before.mobs() < FarConfig.MAX_MOBS && before.mobDistance() > 0 && before.mobDistance() < FarConfig.MAX_DISTANCE);
        // None wanted stays so.
        own.maxDistantMobs = 0;
        assertEquals(0, AdjustedSettings.of(own, -FrameTarget.RISES).mobs());
    }

    @Test
    void onlyHowFarAndHowManyFollowTheTarget() {
        for (String name : new String[]{"maxDistantMobs", "mobMaxDistance", "entityMaxDistance", "playerMaxDistance", "maxOfflinePlayers",
                "birdDensity", "birdMaxDistance"}) assertTrue(AdjustedSettings.follows(name), name);
        for (String name : new String[]{"impostorDistance", "impostorPixels", "animationMaxDistance", "maxDistantEntities"}) {
            assertTrue(!AdjustedSettings.follows(name), name);
        }
    }
}
