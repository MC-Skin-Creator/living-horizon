package fr.clixmods.livinghorizon.gametest.scenario.eggs;

import fr.clixmods.livinghorizon.ambient.DragonPass;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.phys.Vec3;

/**
 * Easter egg 29, called, at noon: the first gate opens in front of the player, the dragon comes
 * out of it, crosses, goes into the second, and both are gone.
 */
public final class Egg29 {
    private Egg29() {
    }

    private static DragonPass egg() {
        return FarPlayerTracker.get().ambience().dragonPass();
    }

    public static void run(ClientGameTestContext context, TestSingleplayerContext world, Scenario scenario) {
        Scene.command(world, "time set noon");
        boolean on = context.computeOnClient(minecraft -> egg().summon(minecraft.level, minecraft.player, true));
        if (!on) throw new AssertionError("ee29 did not start");
        Vec3 gate = Aim.await(context, minecraft -> egg().position(), 5, "ee29 never came");
        context.runOnClient(minecraft -> Aim.lookAt(minecraft.player, gate.x, gate.y, gate.z));
        context.waitTicks(40);
        Scene.screenshot(context, scenario, "ee29-gate");
        for (int t = 0; t < 40 && !context.computeOnClient(minecraft -> egg().flying()); t++) context.waitTick();
        if (!context.computeOnClient(minecraft -> egg().flying())) throw new AssertionError("ee29 no dragon out of the gate");
        context.waitTicks(30);
        Scene.screenshot(context, scenario, "ee29-out");
        Vec3 first = context.computeOnClient(minecraft -> egg().position());
        context.waitTicks(150);
        Vec3 now = context.computeOnClient(minecraft -> egg().position());
        if (now == null || first == null) throw new AssertionError("ee29 gone too soon");
        Scene.log("eggs2 ee29 flew " + (int) now.distanceTo(first) + " blocks in 7.5 seconds");
        if (now.distanceTo(first) < 60) throw new AssertionError("ee29 does not fly");
        context.runOnClient(minecraft -> Aim.lookAt(minecraft.player, now.x, now.y, now.z));
        context.waitTicks(3);
        Scene.screenshot(context, scenario, "ee29-crossing");
        boolean through = false;
        for (int t = 0; t < 900 && !through; t++) {
            through = context.computeOnClient(minecraft -> egg().through());
            if (!through) context.waitTick();
            if (t == 60) {
                context.runOnClient(minecraft -> {
                    Vec3 next = egg().position();
                    if (next != null) Aim.lookAt(minecraft.player, next.x, next.y, next.z);
                });
            }
        }
        if (!through) throw new AssertionError("ee29 never went through the second gate");
        Scene.screenshot(context, scenario, "ee29-through");
        context.waitTicks(80);
        if (context.computeOnClient(minecraft -> egg().busy())) throw new AssertionError("ee29 still there after the gate closed");
    }
}
