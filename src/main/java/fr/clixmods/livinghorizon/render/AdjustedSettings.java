package fr.clixmods.livinghorizon.render;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.QualityPreset;
import org.jspecify.annotations.Nullable;

/**
 * How far and how many, as {@link FrameTarget} has them right now: from the player's own numbers, never
 * written over, down to {@link #LEAST} or up to the last number of each slider. Each step takes or adds the
 * same share, so that the first ones off thousands of mobs count as much as the last. Nothing else follows
 * the target: neither from where mobs are simplified, nor what their images are.
 *
 * @param mobs           as {@link FarConfig#maxDistantMobs}
 * @param mobDistance    as {@link FarConfig#mobMaxDistance}
 * @param entityDistance as {@link FarConfig#entityMaxDistance}
 * @param playerDistance as {@link FarConfig#playerMaxDistance}
 * @param offlinePlayers as {@link FarConfig#maxOfflinePlayers}
 * @param birdDensity    as {@link FarConfig#birdDensity}
 * @param birdDistance   as {@link FarConfig#birdMaxDistance}
 */
public record AdjustedSettings(int mobs, int mobDistance, int entityDistance, int playerDistance, int offlinePlayers,
                               int birdDensity, int birdDistance) {
    /** The mobs' and the birds' are the lowest preset's, which sets none of the others. */
    static final AdjustedSettings LEAST, MOST = new AdjustedSettings(FarConfig.MAX_MOBS, FarConfig.MAX_DISTANCE,
            FarConfig.MAX_DISTANCE, FarConfig.MAX_DISTANCE, FarConfig.MAX_OFFLINE, FarConfig.MAX_BIRD_DENSITY, FarConfig.MAX_BIRD_DISTANCE);

    static {
        FarConfig potato = new FarConfig();
        QualityPreset.POTATO.apply(potato);
        LEAST = new AdjustedSettings(potato.maxDistantMobs, potato.mobMaxDistance, 256, 512, 16, potato.birdDensity, potato.birdMaxDistance);
    }

    /** {@code own}, {@code step} steps down of {@link FrameTarget#STEPS}, or up of {@link FrameTarget#RISES} when negative. */
    static AdjustedSettings of(FarConfig own, int step) {
        return new AdjustedSettings(
                number(own.maxDistantMobs, LEAST.mobs, MOST.mobs, step),
                distance(own.mobMaxDistance, LEAST.mobDistance, MOST.mobDistance, step),
                distance(own.entityMaxDistance, LEAST.entityDistance, MOST.entityDistance, step),
                distance(own.playerMaxDistance, LEAST.playerDistance, MOST.playerDistance, step),
                number(own.maxOfflinePlayers, LEAST.offlinePlayers, MOST.offlinePlayers, step),
                number(own.birdDensity, LEAST.birdDensity, MOST.birdDensity, step),
                number(own.birdMaxDistance, LEAST.birdDistance, MOST.birdDistance, step));
    }

    /** Whether the target adjusts the setting of this name. */
    public static boolean follows(String setting) {
        return LEAST.named(setting) != null;
    }

    /** The one of the {@link FarConfig} field of this name, as that field holds it; null for one the target leaves alone. */
    public @Nullable Integer named(String setting) {
        return switch (setting) {
            case "maxDistantMobs" -> mobs;
            case "mobMaxDistance" -> mobDistance;
            case "entityMaxDistance" -> entityDistance;
            case "playerMaxDistance" -> playerDistance;
            case "maxOfflinePlayers" -> offlinePlayers;
            case "birdDensity" -> birdDensity;
            case "birdMaxDistance" -> birdDistance;
            default -> null;
        };
    }

    /** The same, for a distance the settings keep 0 in for no limit. */
    private static int distance(int own, int least, int most, int step) {
        if (own > 0) return number(own, least, most, step);
        return step > 0 ? number(most, least, most, step) : own;
    }

    /** From {@code own} to one end or the other; as it is where it is already past that end, or 0 (none wanted). */
    private static int number(int own, int least, int most, int step) {
        // No limit, or a number typed past the slider's last one, comes down from that last one.
        if (step > 0) return between(Math.min(own, most), least, (double) step / FrameTarget.STEPS, own <= least);
        return between(own, most, (double) -step / FrameTarget.RISES, own <= 0 || own >= most);
    }

    private static int between(int own, int end, double share, boolean still) {
        return still || share <= 0 ? own : (int) Math.round(own * Math.pow((double) end / own, Math.min(1, share)));
    }
}
