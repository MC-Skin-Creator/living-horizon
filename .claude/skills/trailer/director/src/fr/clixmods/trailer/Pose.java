package fr.clixmods.trailer;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Where the camera is, the way it looks (degrees, as the game counts them), its tilt and its field of view. */
public record Pose(double x, double y, double z, double yaw, double pitch, double roll, double fov) {
    public static Pose of(double x, double y, double z, double yaw, double pitch, double fov) {
        return new Pose(x, y, z, yaw, pitch, 0, fov);
    }

    /** From a place, looking at another. */
    public static Pose at(Vec3 from, Vec3 target, double fov) {
        return at(from, target, 0, fov);
    }

    public static Pose at(Vec3 from, Vec3 target, double roll, double fov) {
        double dx = target.x - from.x, dy = target.y - from.y, dz = target.z - from.z;
        double yaw = Math.toDegrees(Mth.atan2(dz, dx)) - 90.0;
        double pitch = -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        return new Pose(from.x, from.y, from.z, yaw, pitch, roll, fov);
    }

    public Vec3 position() {
        return new Vec3(x, y, z);
    }
}
