package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.ImpostorKey;
import fr.clixmods.livinghorizon.render.impostor.PolygonStats;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Octahedral impostors ({@code impostorOctahedral}) next to the models and the classic pictures:
 * the rows of {@link ImpostorsScenario}, seen level, then from 40 blocks up, where the classic
 * pictures show the figures from the side and the octahedral ones from above. The three shots
 * of each view should show the same figures, turned the same way, the same size and colour.
 */
public final class OctahedralScenario implements Scenario {
    private static final String[] MOBS = {"cow", "sheep", "pig", "villager", "chicken", "horse", "wolf", "iron_golem"};

    @Override
    public String name() {
        return "octahedral";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.entityDistanceScaling().set(0.5));
        Scene.configure(context, config -> {
            config.impostors = false;
            config.impostorOctahedral = false;
            config.impostorDistance = 32;
            config.impostorPixels = 0;
            config.hideOccludedMobs = false;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.row(world, MOBS, 3, 50, 2.6);
            Scene.row(world, MOBS, 3, 95, 4.5);
            context.waitTicks(60);
            context.runOnClient(minecraft -> minecraft.options.fov().set(30));

            Scene.screenshot(context, this, "level-models");
            bake(context, false);
            Scene.screenshot(context, this, "level-classic");
            bake(context, true);
            Scene.screenshot(context, this, "level-octahedral");
            Scene.screenshotAtlas(context, this);

            // Back to classic, then octahedral again: both kinds are kept, nothing is baked anew.
            int before = context.computeOnClient(minecraft -> ImpostorAtlas.bakes());
            bake(context, false);
            bake(context, true);
            int after = context.computeOnClient(minecraft -> ImpostorAtlas.bakes());
            Scene.log("octahedral toggled twice: " + (after - before) + " bakes");
            if (after != before) throw new AssertionError("Switching Octahedral Mode baked " + (after - before) + " pictures again");

            // On a block of glass 40 blocks up: the rows are seen from 25 to 40 degrees above.
            Scene.command(world, "execute as @p at @s run setblock ~ ~39 ~ glass");
            Scene.command(world, "execute as @p at @s run tp @s ~ ~40 ~ 0 30");
            context.waitTicks(40);
            Scene.screenshot(context, this, "above-octahedral");
            bake(context, false);
            Scene.screenshot(context, this, "above-classic");
            Scene.configure(context, config -> config.impostors = false);
            Scene.screenshot(context, this, "above-models");
        }
    }

    /** Pictures on, octahedral or not, baked anew for every mob in view. */
    private void bake(ClientGameTestContext context, boolean octahedral) {
        Scene.configure(context, config -> {
            config.impostors = true;
            config.impostorOctahedral = octahedral;
        });
        // The switch is read a few times a second, and every sheet is thrown away when it changes.
        context.waitTicks(10);
        context.runOnClient(minecraft -> {
            for (Entity entity : minecraft.level.entitiesForRendering()) {
                if (entity instanceof LivingEntity) ImpostorAtlas.request(ImpostorKey.of(entity), entity);
            }
        });
        context.waitTicks(120);
        boolean failed = context.computeOnClient(minecraft -> {
            Scene.log("octahedral=" + ImpostorAtlas.octahedral() + " baked=" + ImpostorAtlas.sheets()
                    + " waiting=" + ImpostorAtlas.waiting() + " failed=" + ImpostorAtlas.failed()
                    + " drawn=" + PolygonStats.impostors() + " models=" + PolygonStats.models());
            return ImpostorAtlas.failed() || ImpostorAtlas.octahedral() != octahedral;
        });
        if (failed) throw new AssertionError("The pictures were not baked " + (octahedral ? "octahedral" : "classic") + ", see the log");
    }
}
