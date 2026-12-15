package fr.clixmods.livinghorizon.gametest.scenario.eggs;

import fr.clixmods.livinghorizon.ambient.Watcher;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Easter egg 26, called, facing a lake made 100 to 220 blocks ahead: the figure sits in a boat
 * on it, its spyglass raised. Scoped at (faked through {@link Watcher#scoping(Boolean)}), it
 * stays; the spyglass lowered, it is gone.
 */
public final class Egg26 {
    private Egg26() {
    }

    private static Watcher egg() {
        return FarPlayerTracker.get().ambience().boatWatcher();
    }

    public static void run(ClientGameTestContext context, TestSingleplayerContext world, Scenario scenario) {
        try {
            parts(context, world, scenario);
        } finally {
            context.runOnClient(minecraft -> egg().scoping(null));
        }
    }

    private static void parts(ClientGameTestContext context, TestSingleplayerContext world, Scenario scenario) {
        Scene.command(world, "time set noon");
        // A lake ahead, one block deep, in rows the fill command takes.
        for (int z = 100; z <= 220; z += 40) {
            Scene.command(world, "execute at @p run fill ~-70 ~-1 ~" + z + " ~70 ~-1 ~" + Math.min(220, z + 39) + " minecraft:water");
        }
        context.waitTicks(40);
        context.runOnClient(minecraft -> {
            minecraft.player.setYRot(0f);
            minecraft.player.setXRot(0f);
            egg().scoping(true);
        });
        boolean on = context.computeOnClient(minecraft -> egg().summon(minecraft.level, minecraft.player, true));
        if (!on) throw new AssertionError("ee26 did not start");
        Vec3 at = Aim.await(context, minecraft -> egg().position(), 200, "ee26 found no water");
        List<? extends Entity> figures = context.computeOnClient(minecraft -> egg().figures());
        if (figures.size() != 2) throw new AssertionError("ee26 has " + figures.size() + " figures, not a boat and its rider");
        boolean seated = context.computeOnClient(minecraft -> figures.get(1).getVehicle() == figures.get(0));
        boolean raised = context.computeOnClient(minecraft -> ((LivingEntity) figures.get(1)).isUsingItem());
        double across = context.computeOnClient(minecraft -> Aim.across(minecraft.player, at));
        Scene.log("eggs2 ee26 at " + at + ", " + (int) across + " blocks, seated " + seated + ", spyglass raised " + raised);
        if (!seated) throw new AssertionError("ee26 does not sit in its boat");
        if (!raised) throw new AssertionError("ee26 does not hold its spyglass up");
        if (across < 95) throw new AssertionError("ee26 only " + (int) across + " blocks off");
        context.runOnClient(minecraft -> {
            Aim.lookAt(minecraft.player, at.x, at.y + 0.6, at.z);
            minecraft.options.fov().set(10);
        });
        context.waitTicks(10);
        Scene.screenshot(context, scenario, "ee26-scoped");
        context.waitTicks(60);
        if (!context.computeOnClient(minecraft -> egg().busy())) throw new AssertionError("ee26 gone while scoped at");
        context.runOnClient(minecraft -> {
            egg().scoping(false);
            minecraft.options.fov().set(70);
        });
        context.waitTicks(5);
        if (context.computeOnClient(minecraft -> egg().busy())) throw new AssertionError("ee26 stays once the spyglass is lowered");
    }
}
