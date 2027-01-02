package fr.clixmods.livinghorizon.render;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.QualityPreset;
import org.jspecify.annotations.Nullable;

/**
 * How far and how many, as {@link FrameTarget} has them right now: from the player's own numbers, never
 * written over, down to the least or up to the most they allow the target ({@link FarConfig#targetLeastMobs} and
 * the others). Each step takes or adds the same share, so that the first ones off thousands of mobs count as much
 * as the last. Nothing else follows the target: neither from where mobs are simplified, nor what their images are.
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
    /** No limit, for {@link #number}: as {@link FarConfig#UNLIMITED_MOBS} and {@link FarConfig#UNLIMITED_OFFLINE}. */
    private static final int UNLIMITED = Integer.MAX_VALUE;
    /** The least of what has no limits of its own in the settings; the birds' are the lowest preset's. */
    private static final int LEAST_OFFLINE = 16, LEAST_BIRD_DENSITY, LEAST_BIRD_DISTANCE;

    static {
        FarConfig potato = new FarConfig();
        QualityPreset.POTATO.apply(potato);
        LEAST_BIRD_DENSITY = potato.birdDensity;
        LEAST_BIRD_DISTANCE = potato.birdMaxDistance;
    }

    /**
     * Where the target can go from the player's settings, what it leaves alone counted as 0.
     *
     * @param least all the way down
     * @param start where it starts from
     * @param most  all the way up
     */
    record Ends(AdjustedSettings least, AdjustedSettings start, AdjustedSettings most) {
        static Ends of(FarConfig own) {
            return new Ends(AdjustedSettings.of(own, FrameTarget.STEPS).adjustedOnly(own), AdjustedSettings.of(own, 0).adjustedOnly(own),
                    AdjustedSettings.of(own, -FrameTarget.RISES).adjustedOnly(own));
        }

        boolean rises() {
            return !most.equals(start);
        }

        boolean moves() {
            return rises() || !least.equals(start);
        }
    }

    /** The player's own. */
    static AdjustedSettings own(FarConfig c) {
        return new AdjustedSettings(c.maxDistantMobs, c.mobMaxDistance, c.entityMaxDistance, c.playerMaxDistance, c.maxOfflinePlayers,
                c.birdDensity, c.birdMaxDistance);
    }

    /** {@code c}'s, {@code step} steps down of {@link FrameTarget#STEPS}, or up of {@link FrameTarget#RISES} when negative. */
    static AdjustedSettings of(FarConfig c, int step) {
        int to = c.targetOnlyLower ? Math.max(0, step) : step;
        return new AdjustedSettings(
                c.targetMobs ? number(c.maxDistantMobs, c.targetLeastMobs, c.targetMostMobs, FarConfig.MAX_MOBS, to) : c.maxDistantMobs,
                c.targetMobs ? distance(c.mobMaxDistance, c.targetLeastMobDistance, c.targetMostMobDistance, to) : c.mobMaxDistance,
                c.targetEntities ? distance(c.entityMaxDistance, c.targetLeastEntityDistance, c.targetMostEntityDistance, to) : c.entityMaxDistance,
                c.targetPlayers ? distance(c.playerMaxDistance, c.targetLeastPlayerDistance, c.targetMostPlayerDistance, to) : c.playerMaxDistance,
                c.targetPlayers ? number(c.maxOfflinePlayers, LEAST_OFFLINE, FarConfig.MAX_OFFLINE, FarConfig.MAX_OFFLINE, to) : c.maxOfflinePlayers,
                c.targetBirds ? number(c.birdDensity, LEAST_BIRD_DENSITY, FarConfig.MAX_BIRD_DENSITY, FarConfig.MAX_BIRD_DENSITY, to) : c.birdDensity,
                c.targetBirds ? number(c.birdMaxDistance, LEAST_BIRD_DISTANCE, FarConfig.MAX_BIRD_DISTANCE, FarConfig.MAX_BIRD_DISTANCE, to)
                        : c.birdMaxDistance);
    }

    private AdjustedSettings adjustedOnly(FarConfig c) {
        return new AdjustedSettings(c.targetMobs ? mobs : 0, c.targetMobs ? mobDistance : 0, c.targetEntities ? entityDistance : 0,
                c.targetPlayers ? playerDistance : 0, c.targetPlayers ? offlinePlayers : 0, c.targetBirds ? birdDensity : 0,
                c.targetBirds ? birdDistance : 0);
    }

    /** Whether the target can adjust the setting of this name. */
    public static boolean follows(String setting) {
        return switch (setting) {
            case "maxDistantMobs", "mobMaxDistance", "entityMaxDistance", "playerMaxDistance", "maxOfflinePlayers", "birdDensity",
                 "birdMaxDistance" -> true;
            default -> false;
        };
    }

    /** Whether it does with the target on: the player may leave some out ({@link FarConfig#targetMobs} and the others). */
    public static boolean follows(FarConfig config, String setting) {
        return switch (setting) {
            case "maxDistantMobs", "mobMaxDistance" -> config.targetMobs;
            case "entityMaxDistance" -> config.targetEntities;
            case "playerMaxDistance", "maxOfflinePlayers" -> config.targetPlayers;
            case "birdDensity", "birdMaxDistance" -> config.targetBirds;
            default -> false;
        };
    }

    /** The one of the {@link FarConfig} field of this name, as that field holds it; null for one the target never adjusts. */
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

    /** {@link #number}, for a distance the settings keep 0 in for no limit. */
    private static int distance(int own, int least, int most, int step) {
        int now = number(own <= 0 ? UNLIMITED : own, least, most <= 0 ? UNLIMITED : most, FarConfig.MAX_DISTANCE, step);
        return now == UNLIMITED ? 0 : now;
    }

    /**
     * From {@code own} to one end or the other; as it is where it is already past that end, or 0 (none wanted).
     *
     * @param last the last number of the setting's slider. A {@code most} under it is never passed, the player's own
     *             number included; from there on it only says how far up to go, and a higher number of theirs is kept
     */
    private static int number(int own, int least, int most, int last, int step) {
        int start = most < last ? Math.min(own, most) : own;
        // No limit, or a number typed past the slider's last one, comes down from that last one.
        if (step > 0) return between(Math.min(start, last), least, (double) step / FrameTarget.STEPS, start <= least);
        // Up to no limit: along the slider, then none at the very end.
        if (most == UNLIMITED && step == -FrameTarget.RISES && start > 0) return UNLIMITED;
        int end = most == UNLIMITED ? last : most;
        return between(start, end, (double) -step / FrameTarget.RISES, start <= 0 || start >= end);
    }

    private static int between(int own, int end, double share, boolean still) {
        return still || share <= 0 ? own : (int) Math.round(own * Math.pow((double) end / own, Math.min(1, share)));
    }
}
