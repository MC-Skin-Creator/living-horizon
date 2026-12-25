package fr.clixmods.livinghorizon.gametest.scenario.eggs;

import fr.clixmods.livinghorizon.ambient.Sleigh;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.phys.Vec3;

/**
 * Easter egg 32, on its own, whatever today's date: not by day, once in a night, again the next
 * one; then called, it crosses the sky high in front of the player, with no jump, and is gone.
 */
public final class Egg32 {
    private Egg32() {
    }

    private static Sleigh egg() {
        return FarPlayerTracker.get().ambience().sleigh();
    }

    public static void run(ClientGameTestContext context, TestSingleplayerContext world, Scenario scenario) {
        Scene.command(world, "time set noon");
        context.waitTicks(5);
        if (comes(context)) throw new AssertionError("ee32 by day");
        Scene.command(world, "time set 14000");
        context.waitTicks(5);
        if (!comes(context)) throw new AssertionError("ee32 not at night");
        // Off and on again, the same night.
        Scene.configure(context, config -> config.easterEggs = false);
        context.waitTicks(2);
        if (context.computeOnClient(minecraft -> egg().busy())) throw new AssertionError("ee32 still there, the easter eggs off");
        Scene.configure(context, config -> config.easterEggs = true);
        if (comes(context)) throw new AssertionError("ee32 twice in a night");
        Scene.command(world, "time add 24000");
        context.waitTicks(5);
        if (!comes(context)) throw new AssertionError("ee32 not the next night");
        Scene.log("eggs2 ee32 once each night");

        boolean on = context.computeOnClient(minecraft -> egg().summon(minecraft.level, minecraft.player, true));
        if (!on) throw new AssertionError("ee32 did not start");
        Vec3 last = context.computeOnClient(minecraft -> egg().position());
        double nearest = Double.MAX_VALUE, above = 0;
        int ticks = 0;
        for (; ticks < 1400; ticks++) {
            context.waitTick();
            Vec3 now = context.computeOnClient(minecraft -> egg().position());
            if (now == null) break;
            Vec3 eye = context.computeOnClient(minecraft -> minecraft.player.getEyePosition());
            double step = now.distanceTo(last), distance = now.distanceTo(eye);
            if (step > 2) throw new AssertionError("ee32 jumped " + step + " blocks in a tick");
            if (distance < nearest) {
                nearest = distance;
                above = now.y - eye.y;
            }
            last = now;
            if (ticks == 150 || ticks == 400 || ticks == 560) {
                context.runOnClient(minecraft -> Aim.lookAt(minecraft.player, now.x, now.y, now.z));
                Scene.screenshot(context, scenario, "ee32-" + ticks);
                // The screenshot took ticks of its own.
                last = context.computeOnClient(minecraft -> egg().position());
            }
        }
        Scene.log("eggs2 ee32 crossed in " + ticks + " ticks, " + (int) nearest + " blocks away at its nearest, " + (int) above + " above the eye");
        if (context.computeOnClient(minecraft -> egg().busy())) throw new AssertionError("ee32 never gone");
        if (above < 90 || nearest > 220) throw new AssertionError("ee32 not high in the sky, or too far");
    }

    /** Whether it comes by chance within three seconds. */
    private static boolean comes(ClientGameTestContext context) {
        context.runOnClient(minecraft -> egg().soon());
        for (int t = 0; t < 60; t++) {
            if (context.computeOnClient(minecraft -> egg().busy())) return true;
            context.waitTick();
        }
        return false;
    }
}
