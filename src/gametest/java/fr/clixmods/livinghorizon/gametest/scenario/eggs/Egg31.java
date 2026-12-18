package fr.clixmods.livinghorizon.gametest.scenario.eggs;

import fr.clixmods.livinghorizon.ambient.FarMeteor;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.phys.Vec3;

/**
 * Easter egg 31, called, at night: a light stands in the sky in front of the player, still while
 * it grows; half a minute later it comes down, bursts over the land, and is gone.
 */
public final class Egg31 {
    private Egg31() {
    }

    private static FarMeteor egg() {
        return FarPlayerTracker.get().ambience().farMeteor();
    }

    public static void run(ClientGameTestContext context, TestSingleplayerContext world, Scenario scenario) {
        Scene.command(world, "time set midnight");
        context.waitTicks(5);
        boolean on = context.computeOnClient(minecraft -> egg().summon(minecraft.level, minecraft.player, true));
        if (!on) throw new AssertionError("ee31 did not start");
        Vec3 first = Aim.await(context, minecraft -> egg().position(), 5, "ee31 never came");
        context.runOnClient(minecraft -> Aim.lookAt(minecraft.player, first.x, first.y, first.z));
        context.waitTicks(20);
        Scene.screenshot(context, scenario, "ee31-far");
        // Still in the sky while it nears: the same way from the eye, a degree or two at most.
        context.waitTicks(400);
        if (!context.computeOnClient(minecraft -> egg().approaching())) throw new AssertionError("ee31 fell too soon");
        double drift = context.computeOnClient(minecraft -> {
            Vec3 eye = minecraft.player.getEyePosition(), now = egg().position();
            return Math.toDegrees(Math.acos(Math.min(1, first.subtract(eye).normalize().dot(now.subtract(eye).normalize()))));
        });
        Scene.log("eggs2 ee31 moved " + Math.round(drift * 10) / 10.0 + " degrees in the sky while it neared");
        if (drift > 3) throw new AssertionError("ee31 moved " + drift + " degrees while it neared");
        Scene.screenshot(context, scenario, "ee31-near");
        boolean burst = false;
        for (int t = 0; t < 400 && !burst; t++) {
            burst = context.computeOnClient(minecraft -> egg().burst());
            if (!burst) {
                context.runOnClient(minecraft -> {
                    Vec3 now = egg().position();
                    if (now != null && !egg().approaching()) Aim.lookAt(minecraft.player, now.x, now.y, now.z);
                });
                context.waitTick();
            }
        }
        if (!burst) throw new AssertionError("ee31 never burst");
        Vec3 end = context.computeOnClient(minecraft -> egg().position());
        double above = context.computeOnClient(minecraft -> end.y - minecraft.player.getEyeY());
        double across = context.computeOnClient(minecraft -> Aim.across(minecraft.player, end));
        Scene.log("eggs2 ee31 burst " + (int) across + " blocks across, " + (int) above + " above the eye");
        Scene.screenshot(context, scenario, "ee31-burst");
        context.waitTicks(80);
        if (context.computeOnClient(minecraft -> egg().busy())) throw new AssertionError("ee31 still there four seconds after it burst");
    }
}
