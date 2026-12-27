//? if >=1.21.6 {
package fr.clixmods.livinghorizon.ui;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.waypoints.TrackedWaypoint;
import net.minecraft.world.waypoints.Waypoint;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The players who logged off on the locator bar: when they may be there, and which way they are pointed at. */
class OfflineLocatorTest {
    /** The server's word first; without one, only while the game shows the bar itself. */
    @Test
    void followsTheServer() {
        assertTrue(OfflineLocator.allowed(true, false));
        assertFalse(OfflineLocator.allowed(false, true));
        assertTrue(OfflineLocator.allowed(null, true));
        assertFalse(OfflineLocator.allowed(null, false));
    }

    /** The same way as the game's own waypoint for a chunk, whatever the camera faces. */
    @Test
    void pointsAsTheGameDoes() {
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                net.minecraft.world.level.ChunkPos chunk = new net.minecraft.world.level.ChunkPos(x * 9, z * 9);
                Vec3 middle = Vec3.atCenterOf(chunk.getMiddleBlockPosition(64));
                TrackedWaypoint game = TrackedWaypoint.setChunk(new UUID(0, 1), new Waypoint.Icon(), chunk);
                TrackedWaypoint mod = new OfflineWaypoint(new UUID(0, 1), middle);
                for (float yaw = -180; yaw < 180; yaw += 35) {
                    TrackedWaypoint.Camera camera = new Eye(yaw, new Vec3(3.5, 70, -8.25));
                    assertEquals(0, net.minecraft.util.Mth.degreesDifference((float) yawTo(game, camera),
                            (float) yawTo(mod, camera)), 0.01, "chunk " + x + " " + z + ", yaw " + yaw);
                }
            }
        }
    }

    /** Between two blocks, not in steps of one: they stroll near the player. */
    @Test
    void pointsWithinABlock() {
        TrackedWaypoint.Camera camera = new Eye(0, new Vec3(0, 64, 0));
        assertEquals(BlockPos.containing(0.2, 64, 5), BlockPos.containing(0.8, 64, 5));
        assertTrue(yawTo(new OfflineWaypoint(new UUID(0, 1), new Vec3(0.2, 64, 5)), camera)
                > yawTo(new OfflineWaypoint(new UUID(0, 1), new Vec3(0.8, 64, 5)), camera) + 5);
    }

    private record Eye(float yaw, Vec3 position) implements TrackedWaypoint.Camera {
    }

    private static double yawTo(TrackedWaypoint waypoint, TrackedWaypoint.Camera camera) {
        //? if >=1.21.9 {
        return waypoint.yawAngleToCamera(null, camera, entity -> 1f);
        //?} else
        /*return waypoint.yawAngleToCamera(null, camera);*/
    }
}
//?}
