package fr.clixmods.livinghorizon.gametest.scenario.eggs;

import fr.clixmods.livinghorizon.gametest.Scene;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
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

    /**
     * A lake one block deep in the flat world, {@code from} to {@code to} blocks ahead (south) of
     * {@code (x, 0)} and {@code half} to each side. Filled from its middle, where the server
     * holds its chunks: from {@code (x, 0)} the fill of its far rows fails without a word.
     * The player is back at {@code (x, 0)} after.
     */
    static void lake(ClientGameTestContext context, TestSingleplayerContext world, int x, int from, int to, int half) {
        Scene.command(world, "tp @a " + x + " -60 " + (from + to) / 2 + " 0 0");
        context.waitTicks(100);
        for (int z = from; z <= to; z += 30) {
            Scene.command(world, "fill " + (x - half) + " -61 " + z + " " + (x + half) + " -61 " + Math.min(to, z + 29) + " minecraft:water");
        }
        Scene.command(world, "tp @a " + x + " -60 0 0 0");
        context.waitTicks(100);
    }
}
