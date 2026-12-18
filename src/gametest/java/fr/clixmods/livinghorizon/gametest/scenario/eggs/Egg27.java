package fr.clixmods.livinghorizon.gametest.scenario.eggs;

import fr.clixmods.livinghorizon.ambient.Meteor;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.phys.Vec3;

/**
 * Easter egg 27, called, at night: the burning rock comes down high in front of the player,
 * bursts above the land, far and high or near and low, and its sparks fade out within seconds.
 */
public final class Egg27 {
    private Egg27() {
    }

    private static Meteor egg() {
        return FarPlayerTracker.get().ambience().meteor();
    }

    public static void run(ClientGameTestContext context, TestSingleplayerContext world, Scenario scenario) {
        Scene.command(world, "time set midnight");
        context.waitTicks(5);
        context.runOnClient(minecraft -> {
            minecraft.player.setYRot(0f);
            minecraft.player.setXRot(-30f);
        });
        boolean on = context.computeOnClient(minecraft -> egg().summon(minecraft.level, minecraft.player, true));
        if (!on) throw new AssertionError("ee27 did not start");
        Vec3 start = Aim.await(context, minecraft -> egg().position(), 5, "ee27 never came");
        context.runOnClient(minecraft -> Aim.lookAt(minecraft.player, start.x, start.y - 60, start.z));
        context.waitTicks(15);
        Scene.screenshot(context, scenario, "ee27-falling");
        boolean burst = false;
        for (int t = 0; t < 120 && !burst; t++) {
            burst = context.computeOnClient(minecraft -> egg().burst());
            if (!burst) context.waitTick();
        }
        if (!burst) throw new AssertionError("ee27 never burst");
        Vec3 end = context.computeOnClient(minecraft -> egg().position());
        double above = context.computeOnClient(minecraft -> end.y - minecraft.player.getEyeY());
        Scene.log("eggs2 ee27 from " + start + " burst at " + end + ", " + (int) above + " blocks above the eye");
        if (above < 40) throw new AssertionError("ee27 burst only " + (int) above + " blocks above the eye");
        context.waitTicks(4);
        Scene.screenshot(context, scenario, "ee27-burst");
        context.waitTicks(80);
        if (context.computeOnClient(minecraft -> egg().busy())) throw new AssertionError("ee27 still there four seconds after it burst");
    }
}
