package fr.clixmods.livinghorizon.gametest.scenario.eggs;

import fr.clixmods.livinghorizon.ambient.HighSaucer;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Easter egg 22, by chance: never by day; at night, without being called, it comes, above the
 * highest block the world can hold, very high, and far off, holding no other easter egg back; it
 * stays still a minute or two, and is off before the night is over.
 */
public final class Egg22 {
    private Egg22() {
    }

    private static HighSaucer saucer() {
        return FarPlayerTracker.get().ambience().highSaucer();
    }

    public static void run(ClientGameTestContext context, TestSingleplayerContext world, Scenario scenario) {
        // By day: nothing.
        Scene.command(world, "time set noon");
        context.runOnClient(minecraft -> saucer().soon());
        context.waitTicks(60);
        if (context.computeOnClient(minecraft -> saucer().position()) != null) throw new AssertionError("ee22 came by day");
        // At night: it comes by itself.
        Scene.command(world, "time set midnight");
        context.waitTicks(5);
        context.runOnClient(minecraft -> saucer().soon());
        Vec3 at = await(context);
        context.waitTicks(220);
        Vec3 still = context.computeOnClient(minecraft -> saucer().position());
        context.runOnClient(minecraft -> {
            LocalPlayer player = minecraft.player;
            int top = minecraft.level.getMinY() + minecraft.level.getHeight();
            double across = Math.hypot(still.x - player.getX(), still.z - player.getZ());
            Scene.log("eggs2 ee22 at " + still + ", " + (int) across + " blocks across, " + (int) (still.y - top) + " above the top");
            if (still.y < top + 150) throw new AssertionError("ee22 at " + (int) still.y + ", not above the world's top " + top);
            if (across < 60 || across > 400) throw new AssertionError("ee22 " + (int) across + " blocks across");
            if (saucer().busy()) throw new AssertionError("ee22 holds the other easter eggs back");
            if (!saucer().inSight()) throw new AssertionError("ee22 not in sight in an open sky");
            Aim.lookAt(player, still.x, still.y, still.z);
            // A little beside it, so that the crosshair does not hide it.
            player.setYRot(player.getYRot() + 4f);
            minecraft.options.fov().set(70);
        });
        context.waitTicks(5);
        Scene.screenshot(context, scenario, "ee22-sky");
        // As through a spyglass.
        context.runOnClient(minecraft -> minecraft.options.fov().set(30));
        context.waitTicks(5);
        Scene.screenshot(context, scenario, "ee22-zoom");
        // Still where it stopped, a minute on.
        context.waitTicks(1200);
        Vec3 later = context.computeOnClient(minecraft -> saucer().position());
        if (later == null || Math.hypot(later.x - still.x, later.z - still.z) > 1 || Math.abs(later.y - still.y) > 2) {
            throw new AssertionError("ee22 moved or left in the night: " + later);
        }
        // Off two minutes after it stopped, the night still on.
        context.waitTicks(1400);
        Vec3 off = context.computeOnClient(minecraft -> saucer().position());
        boolean leaving = context.computeOnClient(minecraft -> saucer().leaving());
        Scene.log("eggs2 ee22 two minutes on " + off + (leaving ? ", leaving" : ""));
        if (off != null && (!leaving || off.distanceTo(still) < 50)) throw new AssertionError("ee22 not off after two minutes");
        Scene.log("eggs2 ee22 off");
    }

    /** Where it comes, once it has: a few seconds at most. */
    private static Vec3 await(ClientGameTestContext context) {
        for (int i = 0; i < 100; i++) {
            Vec3 at = context.computeOnClient(minecraft -> saucer().position());
            if (at != null) return at;
            context.waitTick();
        }
        throw new AssertionError("ee22 did not come at night");
    }
}
