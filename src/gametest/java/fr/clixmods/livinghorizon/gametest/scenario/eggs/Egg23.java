package fr.clixmods.livinghorizon.gametest.scenario.eggs;

import fr.clixmods.livinghorizon.ambient.Titan;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Easter egg 23, called, at noon, facing a ridge built 70 blocks ahead in the flat world: the
 * giant comes behind it, far off, its head over the ridge and its lower half hidden; it walks on.
 */
public final class Egg23 {
    /** Blocks ahead of the player the ridge stands, and how high. */
    private static final int RIDGE = 70, HIGH = 22;

    private Egg23() {
    }

    private static Titan titan() {
        return FarPlayerTracker.get().ambience().titan();
    }

    public static void run(ClientGameTestContext context, TestSingleplayerContext world, Scenario scenario) {
        Scene.command(world, "time set noon");
        // A ridge across the view, a few blocks thick.
        for (int layer = 0; layer < HIGH; layer += 8) {
            int top = Math.min(HIGH, layer + 8) - 1;
            Scene.command(world, "execute at @p run fill ~-60 ~" + (layer - 1) + " ~" + RIDGE + " ~60 ~" + top + " ~" + (RIDGE + 3)
                    + " minecraft:stone");
        }
        context.waitTicks(40);
        boolean on = context.computeOnClient(minecraft -> {
            minecraft.player.setYRot(0f);
            minecraft.player.setXRot(-8f);
            return titan().summon(minecraft.level, minecraft.player, true);
        });
        if (!on) throw new AssertionError("ee23 did not start");
        Vec3 at = await(context);
        double scale = context.computeOnClient(minecraft -> titan().scale());
        context.runOnClient(minecraft -> {
            LocalPlayer player = minecraft.player;
            double across = Math.hypot(at.x - player.getX(), at.z - player.getZ());
            Scene.log("eggs2 ee23 at " + at + ", " + (int) across + " blocks across, " + (int) Math.round(scale) + " times a creeper");
            if (across < RIDGE + 20) throw new AssertionError("ee23 at " + (int) across + " blocks, not behind the ridge");
            lookAt(player, at.x, at.y + 1.7 * scale * 0.7, at.z);
        });
        context.waitTicks(5);
        Scene.screenshot(context, scenario, "ee23-ridge");
        context.runOnClient(minecraft -> minecraft.options.fov().set(30));
        context.waitTicks(5);
        Scene.screenshot(context, scenario, "ee23-zoom");
        // It walks on.
        context.waitTicks(100);
        Vec3 later = context.computeOnClient(minecraft -> titan().position());
        if (later == null) throw new AssertionError("ee23 gone within five seconds");
        double walked = Math.hypot(later.x - at.x, later.z - at.z);
        Scene.log("eggs2 ee23 walked " + (int) walked + " blocks in five seconds");
        double farthest = walked;
        Scene.screenshot(context, scenario, "ee23-walking");
        context.runOnClient(minecraft -> minecraft.options.fov().set(70));
        // Followed a while: back the way it came before its legs show past the end of the ridge, or down behind it.
        for (int shot = 0; shot < 6; shot++) {
            context.waitTicks(100);
            Vec3 now = context.computeOnClient(minecraft -> titan().position());
            Scene.log("eggs2 ee23 later at " + now);
            if (now == null) break;
            farthest = Math.max(farthest, Math.hypot(now.x - at.x, now.z - at.z));
            double across = context.computeOnClient(minecraft -> Math.hypot(now.x - minecraft.player.getX(), now.z - minecraft.player.getZ()));
            if (across < 100) throw new AssertionError("ee23 came " + (int) across + " blocks near");
            context.runOnClient(minecraft -> lookAt(minecraft.player, now.x, now.y + 1.7 * scale * 0.5, now.z));
            context.waitTicks(2);
            Scene.screenshot(context, scenario, "ee23-later" + shot);
        }
        if (farthest < 30) throw new AssertionError("ee23 does not walk: " + (int) farthest + " blocks at most");
    }

    /** Where it comes, once it has: a few seconds at most. */
    private static Vec3 await(ClientGameTestContext context) {
        for (int i = 0; i < 200; i++) {
            Vec3 at = context.computeOnClient(minecraft -> titan().position());
            if (at != null) return at;
            context.waitTick();
        }
        throw new AssertionError("ee23 found no place behind the ridge");
    }

    private static void lookAt(LocalPlayer player, double x, double y, double z) {
        double dx = x - player.getX(), dy = y - player.getEyeY(), dz = z - player.getZ();
        player.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
        player.setXRot((float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
    }
}
