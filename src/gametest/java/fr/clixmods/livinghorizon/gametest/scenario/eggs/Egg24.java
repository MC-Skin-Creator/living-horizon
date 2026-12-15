package fr.clixmods.livinghorizon.gametest.scenario.eggs;

import fr.clixmods.livinghorizon.ambient.GiantPhantom;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.phys.Vec3;

/**
 * Easter egg 24, called, at noon: the giant comes far off and high, crosses the sky in a nearly
 * straight line for a long while, and is gone as the player comes near.
 */
public final class Egg24 {
    private Egg24() {
    }

    private static GiantPhantom egg() {
        return FarPlayerTracker.get().ambience().giantPhantom();
    }

    public static void run(ClientGameTestContext context, TestSingleplayerContext world, Scenario scenario) {
        Scene.command(world, "time set noon");
        boolean on = context.computeOnClient(minecraft -> egg().summon(minecraft.level, minecraft.player, true));
        if (!on) throw new AssertionError("ee24 did not start");
        Vec3 at = Aim.await(context, minecraft -> egg().position(), 20, "ee24 never came");
        double scale = context.computeOnClient(minecraft -> egg().scale());
        double across = context.computeOnClient(minecraft -> Aim.across(minecraft.player, at));
        double above = context.computeOnClient(minecraft -> at.y - minecraft.player.getEyeY());
        Scene.log("eggs2 ee24 at " + at + ", " + (int) across + " blocks across, " + (int) above + " above, "
                + (int) Math.round(scale) + " times a phantom");
        if (across < 120) throw new AssertionError("ee24 only " + (int) across + " blocks across");
        if (above < 60) throw new AssertionError("ee24 only " + (int) above + " blocks above the eye");
        context.runOnClient(minecraft -> Aim.lookAt(minecraft.player, at.x, at.y, at.z));
        context.waitTicks(3);
        Scene.screenshot(context, scenario, "ee24-sky");
        // It crosses: farther from where it came every five seconds, on a nearly straight line, and still there after twenty.
        int crossing = context.computeOnClient(minecraft -> egg().crossing());
        Scene.log("eggs2 ee24 crosses in " + crossing / 20 + " seconds");
        if (crossing < 600) throw new AssertionError("ee24 crosses in only " + crossing / 20 + " seconds");
        Vec3 later = at;
        double gone = 0;
        for (int shot = 0; shot < 4; shot++) {
            context.waitTicks(100);
            Vec3 now = context.computeOnClient(minecraft -> egg().position());
            if (now == null) throw new AssertionError("ee24 gone after " + (shot + 1) * 5 + " seconds");
            double from = Math.hypot(now.x - at.x, now.z - at.z);
            Scene.log("eggs2 ee24 " + (int) from + " blocks from where it came");
            if (from < gone + 15) throw new AssertionError("ee24 does not fly on: " + (int) from + " blocks from where it came");
            gone = from;
            later = now;
        }
        double straight = gone / (4 * 100 * 0.45);
        Scene.log("eggs2 ee24 straight: " + Math.round(straight * 100) + " %");
        if (straight < 0.9) throw new AssertionError("ee24 does not fly straight: " + Math.round(straight * 100) + " %");
        Vec3 last = later;
        context.runOnClient(minecraft -> {
            Aim.lookAt(minecraft.player, last.x, last.y, last.z);
            minecraft.options.fov().set(30);
        });
        context.waitTicks(3);
        Scene.screenshot(context, scenario, "ee24-zoom");
        context.runOnClient(minecraft -> minecraft.options.fov().set(70));
        // Under it: gone.
        Scene.command(world, "tp @a " + last.x + " ~ " + last.z);
        context.waitTicks(20);
        if (context.computeOnClient(minecraft -> egg().busy())) throw new AssertionError("ee24 stays with the player under it");
    }
}
