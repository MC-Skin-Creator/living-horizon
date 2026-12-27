//? if >=1.21.6 {
package fr.clixmods.livinghorizon.ui;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.RestingPlayers;
import fr.clixmods.livinghorizon.track.RestingPuppet;
import fr.clixmods.livinghorizon.track.SharedPositions;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.waypoints.TrackedWaypoint;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The players who logged off, on the game's locator bar: a ring each, where a player online is
 * a dot, in the colour the game gives them. The nearest of those drawn, within their render
 * distance. The game draws them as it does its own waypoints ({@code mixin/ClientWaypointManagerMixin}),
 * from a style of the mod's ({@code waypoint_style/offline.json}) that a resource pack may change.
 */
public final class OfflineLocator {
    /** The most players pointed at: the nearest. A server where hundreds logged off would fill the bar. */
    static final int MOST = 16;

    private OfflineLocator() {
    }

    /** Whether there is anyone to point at; {@code gameShows}: the game has waypoints of its own now. */
    public static boolean any(boolean gameShows) {
        Entity camera = Minecraft.getInstance().getCameraEntity();
        return camera != null && !marks(camera, gameShows).isEmpty();
    }

    /** Hands over a waypoint for each, the farthest first, as the game does: the nearest is drawn on top. */
    public static void each(Entity camera, boolean gameShows, Consumer<TrackedWaypoint> consumer) {
        marks(camera, gameShows).reversed().forEach(consumer);
    }

    /**
     * Whether they may be on the bar. The server with the mod says so, its {@code locatorBar}
     * game rule included; when it does not say, only while the game shows the bar itself, which
     * a server that turned it off never does.
     */
    static boolean allowed(@Nullable Boolean server, boolean gameShows) {
        return server != null ? server : gameShows;
    }

    /** The waypoints, the nearest first. */
    private static List<OfflineWaypoint> marks(Entity camera, boolean gameShows) {
        FarConfig config = FarConfig.get();
        FarPlayerTracker tracker = FarPlayerTracker.get();
        if (!config.offlinePlayers || !config.offlineLocatorBar
                || !allowed(tracker.shared().offlineLocated(), gameShows)) return List.of();
        RestingPlayers resting = tracker.resting();
        String dimension = SharedPositions.dimensionId(camera.level().dimension());
        float partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
        double limit = config.playerMaxDistance <= 0 ? Double.MAX_VALUE
                : (double) config.playerMaxDistance * config.playerMaxDistance;
        List<OfflineWaypoint> marks = new ArrayList<>();
        // The nearest first: those drawn.
        for (RestingPlayers.Spot spot : resting.shown()) {
            if (marks.size() >= MOST) break;
            if (!spot.dimension().equals(dimension)) continue;
            Vec3 at = eyes(spot, resting.made(spot), partialTick);
            if (camera.distanceToSqr(at) <= limit) marks.add(new OfflineWaypoint(spot.uuid(), at));
        }
        return marks;
    }

    /** Where their eyes are: as they are drawn, or over where they rest while they were never in view. */
    private static Vec3 eyes(RestingPlayers.Spot spot, @Nullable RestingPuppet puppet, float partialTick) {
        if (puppet != null) return puppet.getEyePosition(partialTick);
        RestingPlayers.Rest rest = spot.rest();
        return rest != null ? new Vec3(rest.x(), rest.y() + Player.DEFAULT_EYE_HEIGHT, rest.z())
                : new Vec3(spot.x(), spot.y() + Player.DEFAULT_EYE_HEIGHT, spot.z());
    }
}
//?}
