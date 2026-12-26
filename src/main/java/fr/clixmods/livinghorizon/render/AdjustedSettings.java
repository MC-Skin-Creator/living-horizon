package fr.clixmods.livinghorizon.render;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.QualityPreset;

/**
 * The settings that weigh the most on the frame rate, brought down for a target ({@link FrameTarget}): from
 * the player's own numbers, never changed nor gone past, to those of the lowest preset. What shows least goes
 * first: simplified images come nearer in the first half of the way, the rest all along it. Each step takes
 * the same share off, so that the first ones off thousands of mobs count as much as the last. Nothing here
 * makes the images again: their mode, their detail and their memory stay as they are.
 *
 * @param mobs            as {@link FarConfig#maxDistantMobs}
 * @param entities        as {@link FarConfig#maxDistantEntities}
 * @param mobDistance     as {@link FarConfig#mobMaxDistance}
 * @param pictureDistance as {@link FarConfig#impostorDistance}
 * @param birdDensity     as {@link FarConfig#birdDensity}
 * @param birdDistance    as {@link FarConfig#birdMaxDistance}
 * @param movingDistance  as {@link FarConfig#animationMaxDistance}, which no preset sets
 */
public record AdjustedSettings(int mobs, int entities, int mobDistance, int pictureDistance, int birdDensity,
                               int birdDistance, int movingDistance) {
    private static final int LEAST_ENTITIES = 32, LEAST_MOVING = 128;
    private static final FarConfig LEAST = new FarConfig();

    static {
        QualityPreset.POTATO.apply(LEAST);
    }

    /** {@code own} as they are {@code step} steps down, of {@link FrameTarget#STEPS}. */
    static AdjustedSettings of(FarConfig own, int step) {
        double share = Math.max(0, Math.min(1, (double) step / FrameTarget.STEPS));
        // No limit comes down from the last number of its slider.
        int mobs = step > 0 ? Math.min(own.maxDistantMobs, FarConfig.MAX_MOBS) : own.maxDistantMobs;
        int entities = step > 0 ? Math.min(own.maxDistantEntities, FarConfig.MAX_MOBS) : own.maxDistantEntities;
        int distance = step > 0 && own.mobMaxDistance <= 0 ? FarConfig.MAX_DISTANCE : own.mobMaxDistance;
        int moving = step > 0 && own.animationMaxDistance <= 0 ? FarConfig.MAX_DISTANCE : own.animationMaxDistance;
        return new AdjustedSettings(between(mobs, LEAST.maxDistantMobs, share), between(entities, LEAST_ENTITIES, share),
                between(distance, LEAST.mobMaxDistance, share),
                between(own.impostorDistance, LEAST.impostorDistance, Math.min(1, share * 2)),
                between(own.birdDensity, LEAST.birdDensity, share), between(own.birdMaxDistance, LEAST.birdMaxDistance, share),
                between(moving, LEAST_MOVING, share));
    }

    /** From {@code own} at 0 to {@code least} at 1; {@code own} where it is already under. */
    private static int between(int own, int least, double share) {
        return own <= least ? own : (int) Math.round(own * Math.pow((double) least / own, share));
    }
}
