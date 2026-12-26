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

    @Test
    void itStartsFromThePlayersSettingsAndEndsAtTheLowestPreset() {
        FarConfig least = on(QualityPreset.POTATO);
        for (QualityPreset preset : QualityPreset.values()) {
            FarConfig own = on(preset);
            AdjustedSettings full = AdjustedSettings.of(own, 0), all = AdjustedSettings.of(own, FrameTarget.STEPS);
            assertEquals(new AdjustedSettings(own.maxDistantMobs, own.maxDistantEntities, own.mobMaxDistance,
                    own.impostorDistance, own.birdDensity, own.birdMaxDistance, own.animationMaxDistance), full);
            assertEquals(least.maxDistantMobs, all.mobs());
            assertEquals(least.mobMaxDistance, all.mobDistance());
            assertEquals(least.impostorDistance, all.pictureDistance());
            assertEquals(least.birdDensity, all.birdDensity());
            assertEquals(least.birdMaxDistance, all.birdDistance());
            assertEquals(128, all.movingDistance());
        }
    }

    @Test
    void everyStepIsNoMoreThanTheOneBefore() {
        FarConfig own = on(QualityPreset.ULTRA);
        AdjustedSettings before = AdjustedSettings.of(own, 0);
        for (int step = 1; step <= FrameTarget.STEPS; step++) {
            AdjustedSettings now = AdjustedSettings.of(own, step);
            assertTrue(now.mobs() < before.mobs() && now.mobDistance() < before.mobDistance()
                    && now.pictureDistance() <= before.pictureDistance() && now.birdDensity() < before.birdDensity(), "step " + step);
            before = now;
        }
    }

    @Test
    void whatIsAlreadyUnderTheLeastStaysAsItIs() {
        FarConfig own = new FarConfig();
        own.maxDistantMobs = 10;
        own.maxDistantEntities = 0;
        own.mobMaxDistance = 100;
        // By the size on screen alone: still so.
        own.impostorDistance = 0;
        own.birdDensity = 0;
        own.animationMaxDistance = 60;
        assertEquals(new AdjustedSettings(10, 0, 100, 0, 0, 200, 60), AdjustedSettings.of(own, FrameTarget.STEPS));
    }

    @Test
    void noLimitComesDownFromTheEndOfTheSlider() {
        FarConfig own = new FarConfig();
        own.maxDistantMobs = FarConfig.UNLIMITED_MOBS;
        own.mobMaxDistance = 0;
        own.animationMaxDistance = 0;
        assertEquals(FarConfig.UNLIMITED_MOBS, AdjustedSettings.of(own, 0).mobs());
        assertEquals(0, AdjustedSettings.of(own, 0).mobDistance());
        assertEquals(0, AdjustedSettings.of(own, 0).movingDistance());
        AdjustedSettings first = AdjustedSettings.of(own, 1);
        assertTrue(first.mobs() < FarConfig.MAX_MOBS && first.mobs() > FarConfig.MAX_MOBS / 2, "mobs " + first.mobs());
        assertTrue(first.mobDistance() < FarConfig.MAX_DISTANCE && first.mobDistance() > FarConfig.MAX_DISTANCE / 2);
        assertTrue(first.movingDistance() < FarConfig.MAX_DISTANCE && first.movingDistance() > FarConfig.MAX_DISTANCE / 2);
    }
}
