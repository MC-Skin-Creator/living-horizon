//? if >=1.21.6 {
package fr.clixmods.livinghorizon.ui;

import com.mojang.datafixers.util.Either;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
//? if >=1.21.9
import net.minecraft.world.waypoints.PartialTickSupplier;
import net.minecraft.world.waypoints.TrackedWaypoint;
import net.minecraft.world.waypoints.Waypoint;
import net.minecraft.world.waypoints.WaypointStyleAsset;
import net.minecraft.world.waypoints.WaypointStyleAssets;

import java.util.UUID;

/**
 * A player who logged off, as a waypoint of the locator bar. The game's own points at a block,
 * and at the entity only while the level holds it, which it never does here: this one points at
 * where they are drawn, so that it does not go in steps as they stroll near the player.
 */
final class OfflineWaypoint extends TrackedWaypoint {
    /** Their icon: {@code assets/livinghorizon/waypoint_style/offline.json}. No colour set: the one the game draws from their id. */
    private static final Waypoint.Icon ICON = new Waypoint.Icon();

    static {
        ResourceKey<WaypointStyleAsset> style = ResourceKey.create(WaypointStyleAssets.ROOT_ID,
                Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "offline"));
        ICON.style = style;
    }

    private final Vec3 at;
    /** The game's waypoint for the block they are in, which says when to point up or down. */
    private final TrackedWaypoint block;

    OfflineWaypoint(UUID player, Vec3 at) {
        super(Either.left(player), ICON, Type.VEC3I);
        this.at = at;
        this.block = TrackedWaypoint.setPosition(player, ICON, BlockPos.containing(at));
    }

    /** Never sent by a server: a new one is made each frame. */
    @Override
    public void update(TrackedWaypoint other) {
    }

    @Override
    public void writeContents(ByteBuf buf) {
        block.writeContents(buf);
    }

    //? if >=1.21.9 {
    @Override
    public double yawAngleToCamera(Level level, Camera camera, PartialTickSupplier partialTick) {
        return yawFrom(camera);
    }

    @Override
    public PitchDirection pitchDirectionToCamera(Level level, Projector projector, PartialTickSupplier partialTick) {
        return block.pitchDirectionToCamera(level, projector, partialTick);
    }
    //?} else {
    /*@Override
    public double yawAngleToCamera(Level level, Camera camera) {
        return yawFrom(camera);
    }

    @Override
    public PitchDirection pitchDirectionToCamera(Level level, Projector projector) {
        return block.pitchDirectionToCamera(level, projector);
    }
    *///?}

    /** Degrees from where the camera looks, to the right of it. */
    private double yawFrom(Camera camera) {
        Vec3 way = at.subtract(camera.position());
        // A yaw of 0 looks to +z, 90 to -x.
        return Mth.degreesDifference(camera.yaw(), (float) Math.toDegrees(Mth.atan2(-way.x, way.z)));
    }

    @Override
    public double distanceSquared(Entity from) {
        return from.distanceToSqr(at);
    }
}
//?}
