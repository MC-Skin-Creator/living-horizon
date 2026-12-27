package fr.clixmods.livinghorizon.render;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.QualityPreset;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
    void onlyHowFarAndHowManyFollowTheTarget() {
        for (String name : new String[]{"maxDistantMobs", "mobMaxDistance", "entityMaxDistance", "playerMaxDistance", "maxOfflinePlayers",
                "birdDensity", "birdMaxDistance"}) assertTrue(AdjustedSettings.follows(name), name);
        for (String name : new String[]{"impostorDistance", "impostorPixels", "animationMaxDistance", "maxDistantEntities"}) {
            assertTrue(!AdjustedSettings.follows(name), name);
        }
    }
}
