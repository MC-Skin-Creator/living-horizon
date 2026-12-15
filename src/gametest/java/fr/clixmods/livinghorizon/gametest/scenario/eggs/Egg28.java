package fr.clixmods.livinghorizon.gametest.scenario.eggs;

import fr.clixmods.livinghorizon.ambient.Kraken;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.phys.Vec3;

/**
 * Easter egg 28, called, facing a wide lake made 150 to 230 blocks ahead: its arms rise out of
 * the water there, stand a while, and sink back.
 */
public final class Egg28 {
    private Egg28() {
    }

    private static Kraken egg() {
        return FarPlayerTracker.get().ambience().kraken();
    }

    public static void run(ClientGameTestContext context, TestSingleplayerContext world, Scenario scenario) {
        Scene.command(world, "time set noon");
        for (int z = 150; z <= 230; z += 40) {
            Scene.command(world, "execute at @p run fill ~-120 ~-1 ~" + z + " ~120 ~-1 ~" + Math.min(230, z + 39) + " minecraft:water");
        }
        context.waitTicks(40);
        context.runOnClient(minecraft -> {
            minecraft.player.setYRot(0f);
            minecraft.player.setXRot(0f);
        });
        boolean on = context.computeOnClient(minecraft -> egg().summon(minecraft.level, minecraft.player, true));
        if (!on) throw new AssertionError("ee28 did not start");
        Vec3 at = Aim.await(context, minecraft -> egg().position(), 200, "ee28 found no open water");
        double scale = context.computeOnClient(minecraft -> egg().scale());
        double across = context.computeOnClient(minecraft -> Aim.across(minecraft.player, at));
        Scene.log("eggs2 ee28 at " + at + ", " + (int) across + " blocks, " + (int) Math.round(scale) + " times a squid");
        context.runOnClient(minecraft -> Aim.lookAt(minecraft.player, at.x, at.y + scale * 0.4, at.z));
        // Risen.
        context.waitTicks(200);
        double above = context.computeOnClient(minecraft -> egg().above());
        Scene.log("eggs2 ee28 arms " + (int) above + " blocks above the water");
        if (above < 10) throw new AssertionError("ee28 arms only " + (int) above + " blocks out of the water");
        Scene.screenshot(context, scenario, "ee28-risen");
        context.runOnClient(minecraft -> minecraft.options.fov().set(30));
        context.waitTicks(60);
        Scene.screenshot(context, scenario, "ee28-zoom");
        context.runOnClient(minecraft -> minecraft.options.fov().set(70));
        // Near it: gone.
        Scene.command(world, "tp @a " + at.x + " ~ " + (at.z - 50));
        context.waitTicks(20);
        if (context.computeOnClient(minecraft -> egg().busy())) throw new AssertionError("ee28 stays with the player near");
    }
}
