package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.impostor.MobLayer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * The experimental picture layer ({@code debugMobLayer}): rows of mobs pictured far away, a wall
 * hiding part of the nearer row, seen with the game drawing the pictures, then with the layer
 * pasted. The two screenshots should show the same mobs, the wall in front of them in both.
 */
public final class MobLayerScenario implements Scenario {
    private static final String[] MOBS = {"cow", "sheep", "pig", "villager", "chicken", "horse", "wolf", "iron_golem"};

    @Override
    public String name() {
        return "moblayer";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.entityDistanceScaling().set(0.5));
        Scene.configure(context, config -> {
            config.impostors = true;
            config.impostorDistance = 32;
            config.impostorPixels = 0;
            config.hideOccludedMobs = false;
            config.debugMobLayer = false;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.row(world, MOBS, 3, 50, 2.6);
            Scene.row(world, MOBS, 3, 95, 4.5);
            // A wall hiding the right half of the nearer row.
            Scene.command(world, "fill 0 -60 44 30 -55 44 minecraft:stone");
            context.waitTicks(200);
            Scene.screenshot(context, this, "game");
            Scene.configure(context, config -> config.debugMobLayer = true);
            context.waitTicks(20);
            boolean active = context.computeOnClient(minecraft -> MobLayer.active());
            boolean ready = context.computeOnClient(minecraft -> MobLayer.ready() != null);
            Scene.log("moblayer active=" + active + " ready=" + ready);
            Scene.screenshot(context, this, "layer");
            Scene.configure(context, config -> config.debugMobLayer = false);
            if (!active || !ready) throw new AssertionError("moblayer: the layer was not drawn (active=" + active + ", ready=" + ready + ")");
        }
    }
}
