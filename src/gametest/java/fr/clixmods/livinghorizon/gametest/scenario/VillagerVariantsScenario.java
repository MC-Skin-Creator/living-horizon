package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.impostor.BakeThread;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.ImpostorKey;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Villagers of every biome and of professions with and without hats, as models and as the
 * picture thread's simplified images, side by side in one row facing the player: each picture
 * should wear what its model wears (hat, headwrap, the profession's clothes).
 */
public final class VillagerVariantsScenario implements Scenario {
    private static final String[] TYPES = {"plains", "desert", "jungle", "savanna", "snow", "swamp", "taiga"};
    private static final String[] PROFESSIONS = {"none", "farmer", "fisherman", "librarian"};

    @Override
    public String name() {
        return "villagervariants";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.entityDistanceScaling().set(0.5));
        Scene.configure(context, config -> {
            config.impostors = Simplification.OFF;
            config.impostorDistance = 32;
            config.impostorPixels = 0;
            config.hideOccludedMobs = false;
            config.debugBakeThread = true;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            int count = TYPES.length * PROFESSIONS.length, i = 0;
            for (String profession : PROFESSIONS) {
                for (String type : TYPES) {
                    double x = (i++ - (count - 1) / 2.0) * 1.2;
                    Scene.command(world, "execute at @p run summon villager ~" + x + " ~ ~55 {NoAI:1b,Rotation:[180f,0f],"
                            + "VillagerData:{profession:\"minecraft:" + profession + "\",type:\"minecraft:" + type + "\",level:2}}");
                }
            }
            context.waitTicks(60);
            Scene.configure(context, config -> config.impostors = Simplification.OCTAHEDRAL);
            context.runOnClient(minecraft -> {
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    if (entity instanceof LivingEntity) ImpostorAtlas.request(ImpostorKey.of(entity), entity);
                }
            });
            context.waitTicks(100);
            context.runOnClient(minecraft -> Scene.log("villagervariants baked=" + ImpostorAtlas.sheets()
                    + " waiting=" + ImpostorAtlas.waiting() + " taken by the thread=" + BakeThread.taken()));

            context.runOnClient(minecraft -> minecraft.options.fov().set(30));
            Scene.configure(context, config -> config.impostors = Simplification.OFF);
            Scene.screenshot(context, this, "models");
            Scene.configure(context, config -> config.impostors = Simplification.OCTAHEDRAL);
            Scene.screenshot(context, this, "octahedral");
            Scene.screenshotAtlas(context, this);

            // The same pictures baked on the game's thread, to tell the thread's own differences apart.
            Scene.configure(context, config -> config.debugBakeThread = false);
            context.runOnClient(minecraft -> ImpostorAtlas.regenerate());
            context.waitTicks(20);
            context.runOnClient(minecraft -> {
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    if (entity instanceof LivingEntity) ImpostorAtlas.request(ImpostorKey.of(entity), entity);
                }
            });
            context.waitTicks(200);
            context.runOnClient(minecraft -> Scene.log("villagervariants game thread baked=" + ImpostorAtlas.sheets()
                    + " waiting=" + ImpostorAtlas.waiting()));
            Scene.screenshot(context, this, "octahedral-game-thread");
        }
    }
}
