package fr.clixmods.livinghorizon.gametest.scenario.eggs;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.function.Function;

/** What the easter eggs' parts share: waiting for one to come, and turning the player to it. */
final class Aim {
    private Aim() {
    }

    /** Where {@code where} says it is, once it says so: within {@code ticks}, or the part fails. */
    static Vec3 await(ClientGameTestContext context, Function<Minecraft, @Nullable Vec3> where, int ticks, String failure) {
        for (int i = 0; i < ticks; i++) {
            Vec3 at = context.computeOnClient(where::apply);
            if (at != null) return at;
            context.waitTick();
        }
        throw new AssertionError(failure);
    }

    /** The player's eye turned to {@code (x, y, z)}. */
    static void lookAt(LocalPlayer player, double x, double y, double z) {
        double dx = x - player.getX(), dy = y - player.getEyeY(), dz = z - player.getZ();
        player.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
        player.setXRot((float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
    }

    /** Blocks across from the player to {@code at}. */
    static double across(LocalPlayer player, Vec3 at) {
        return Math.hypot(at.x - player.getX(), at.z - player.getZ());
    }
}
