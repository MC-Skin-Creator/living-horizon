package fr.clixmods.livinghorizon.gametest.scenario.eggs;

import fr.clixmods.livinghorizon.ambient.PhantomFlock;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Easter egg 25, called, at night: the flock crosses the sky in front of the player, together,
 * and flies on.
 */
public final class Egg25 {
    private Egg25() {
    }

    private static PhantomFlock egg() {
        return FarPlayerTracker.get().ambience().phantomFlock();
    }

    public static void run(ClientGameTestContext context, TestSingleplayerContext world, Scenario scenario) {
        Scene.command(world, "time set midnight");
        context.waitTicks(5);
        boolean on = context.computeOnClient(minecraft -> egg().summon(minecraft.level, minecraft.player, true));
        if (!on) throw new AssertionError("ee25 did not start");
        Vec3 at = Aim.await(context, minecraft -> egg().position(), 20, "ee25 never came");
        int count = context.computeOnClient(minecraft -> egg().figures().size());
        Scene.log("eggs2 ee25 " + count + " phantoms at " + at);
        if (count < 8) throw new AssertionError("ee25 only " + count + " phantoms");
        // Halfway across, where the player looks.
        context.waitTicks(200);
        for (int shot = 0; shot < 3; shot++) {
            Vec3 now = context.computeOnClient(minecraft -> egg().position());
            if (now == null) throw new AssertionError("ee25 gone after " + (10 + shot * 5) + " seconds");
            double spread = context.computeOnClient(minecraft -> spread(egg().figures(), now));
            Scene.log("eggs2 ee25 at " + now + ", the flock " + (int) spread + " blocks across");
            if (spread > 60) throw new AssertionError("ee25 does not fly together: " + (int) spread + " blocks");
            context.runOnClient(minecraft -> Aim.lookAt(minecraft.player, now.x, now.y, now.z));
            context.waitTicks(3);
            Scene.screenshot(context, scenario, "ee25-flock" + shot);
            context.waitTicks(100);
        }
        Vec3 later = context.computeOnClient(minecraft -> egg().position());
        if (later != null && later.distanceTo(at) < 100) throw new AssertionError("ee25 does not fly on");
    }

    /** Blocks from the one ahead to the farthest of the flock. */
    private static double spread(List<? extends Entity> flock, Vec3 ahead) {
        double most = 0;
        for (Entity one : flock) most = Math.max(most, one.position().distanceTo(ahead));
        return most;
    }
}
