package fr.clixmods.livinghorizon.gametest.scenario.eggs;

import fr.clixmods.livinghorizon.ambient.FarMeteor;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.phys.Vec3;

/**
 * Easter egg 31, called, at night: a light shows in the sky in front of the player and grows;
 * read back as if the game was left and opened again, it goes on from where it was; it drifts
 * across the sky faster and faster, with no jump, down to its burst; then it is gone.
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
        context.waitTicks(180);
        // As if the game was left and opened again: on from where it was.
        double before = context.computeOnClient(minecraft -> egg().progress());
        context.runOnClient(minecraft -> egg().reopen());
        context.waitTicks(2);
        if (!context.computeOnClient(minecraft -> egg().approaching())) throw new AssertionError("ee31 lost once read back");
        double after = context.computeOnClient(minecraft -> egg().progress());
        Scene.log("eggs2 ee31 read back at " + Math.round(after * 100) + " %, " + Math.round(before * 100) + " % before");
        if (after < before || after > before + 0.02) throw new AssertionError("ee31 read back at " + after + ", not " + before);
        // Across the sky with no jump: each tick's step a little longer than the one before at most.
        Vec3 eye = context.computeOnClient(minecraft -> minecraft.player.getEyePosition());
        Vec3 last = context.computeOnClient(minecraft -> egg().position());
        double step = -1, largest = 0;
        boolean burst = false, near = false;
        for (int t = 0; t < 600 && !burst; t++) {
            context.waitTick();
            burst = context.computeOnClient(minecraft -> egg().burst());
            Vec3 now = context.computeOnClient(minecraft -> egg().position());
            if (now == null || burst) break;
            double angle = Math.toDegrees(Math.acos(Math.min(1, last.subtract(eye).normalize().dot(now.subtract(eye).normalize()))));
            if (step >= 0 && angle > step * 1.6 + 0.05) {
                throw new AssertionError("ee31 jumped " + angle + " degrees in a tick, after " + step);
            }
            step = angle;
            largest = Math.max(largest, angle);
            last = now;
            if (!near && !context.computeOnClient(minecraft -> egg().approaching())) {
                near = true;
                Vec3 at = now;
                context.runOnClient(minecraft -> Aim.lookAt(minecraft.player, at.x, at.y, at.z));
                Scene.screenshot(context, scenario, "ee31-falling");
                // The screenshot took ticks of its own: start the steps over from where it is now.
                step = -1;
                Vec3 resumed = context.computeOnClient(minecraft -> egg().position());
                if (resumed != null) last = resumed;
            }
        }
        Scene.log("eggs2 ee31 crossed the sky, " + Math.round(largest * 10) / 10.0 + " degrees a tick at most");
        if (!burst) throw new AssertionError("ee31 never burst");
        Vec3 end = context.computeOnClient(minecraft -> egg().position());
        double above = context.computeOnClient(minecraft -> end.y - minecraft.player.getEyeY());
        double across = context.computeOnClient(minecraft -> Aim.across(minecraft.player, end));
        Scene.log("eggs2 ee31 burst " + (int) across + " blocks across, " + (int) above + " above the eye");
        context.runOnClient(minecraft -> Aim.lookAt(minecraft.player, end.x, end.y, end.z));
        Scene.screenshot(context, scenario, "ee31-burst");
        context.waitTicks(80);
        if (context.computeOnClient(minecraft -> egg().busy())) throw new AssertionError("ee31 still there four seconds after it burst");
    }
}
