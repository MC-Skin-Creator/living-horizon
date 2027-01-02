package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.GhostRenderer;
import fr.clixmods.livinghorizon.render.impostor.PolygonStats;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * *3D Models in Spyglass*: the largest mobs in the spyglass are their models past
 * *Simplification Distance*, *Max Spyglass Models* at most, a giant behind the others before them, and none beside what it shows, which the game would draw
 * as well. None with the setting off, nor without the spyglass. Then the same for the copies the mod
 * draws, a world of guessed mobs far past what the game draws.
 */
public final class ScopedModelsScenario implements Scenario {
    /** In the spyglass, one behind the other; beside it, in the view without it. */
    private static final int IN_VIEW = 10, BESIDE = 6, MOST = 4;
    /** Where a giant stands, behind all of them. */
    private static final int GIANT = 60;

    @Override
    public String name() {
        return "scopedmodels";
    }

    @Override
    public void run(ClientGameTestContext context) {
        try {
            theGamesOwn(context);
            copies(context);
        } finally {
            context.runOnClient(minecraft -> minecraft.options.keyUse.setDown(false));
            Scene.configure(context, config -> {
                FarConfig defaults = new FarConfig();
                config.scopedModels = defaults.scopedModels;
                config.maxScopedModels = defaults.maxScopedModels;
                config.impostorDistance = defaults.impostorDistance;
                config.hideOccludedMobs = defaults.hideOccludedMobs;
                config.onlyOverTerrain = defaults.onlyOverTerrain;
                config.mobMaxDistance = defaults.mobMaxDistance;
                config.maxDistantMobs = defaults.maxDistantMobs;
            });
        }
    }

    private void theGamesOwn(ClientGameTestContext context) {
        Scene.configure(context, config -> {
            config.picturesIn(Simplification.OCTAHEDRAL);
            config.impostorDistance = 16;
            config.hideOccludedMobs = false;
            config.scopedModels = false;
            config.maxScopedModels = MOST;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            for (int i = 0; i < IN_VIEW; i++) {
                summon(world, i % 2 == 0 ? "husk" : "villager", (i % 5 - 2) * 1.1, 28 + i * 2);
            }
            for (int i = 0; i < BESIDE; i++) summon(world, "creeper", (i % 2 == 0 ? 1 : -1) * (12 + i), 24);
            summon(world, "giant", 0, GIANT);
            context.waitTicks(200);
            check("without the spyglass", models(context), 0);
            raise(context, world);
            check("with the setting off", models(context), 0);
            Scene.screenshot(context, this, "off");

            Scene.configure(context, config -> config.scopedModels = true);
            context.waitTicks(5);
            List<Double> largest = models(context);
            Scene.screenshot(context, this, "largest");
            check("through the spyglass", largest, MOST);
            // The giant, the farthest, and the nearest of the others, all as tall.
            if (largest.stream().noneMatch(z -> z > GIANT - 1)) throw new AssertionError("scopedmodels: the giant is not a model: " + largest);
            for (double z : largest) {
                if (z < 27 || z > 28 + MOST * 2 && z < GIANT - 1) throw new AssertionError("scopedmodels: a model at " + z + ", not one of the largest in the spyglass: " + largest);
            }
            Scene.configure(context, config -> config.maxScopedModels = FarConfig.MAX_SCOPED_MODELS);
            context.waitTicks(5);
            // All those it shows, and still none of those beside it.
            check("with room for all", models(context), IN_VIEW + 1);
            Scene.screenshot(context, this, "all");

            context.runOnClient(minecraft -> minecraft.options.keyUse.setDown(false));
            context.waitTicks(20);
            check("once lowered", models(context), 0);
        }
    }

    /** The mobs the mod draws itself, thousands of blocks of them: never more models than the most. */
    private void copies(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.renderDistance().set(4));
        Scene.configure(context, config -> {
            config.seedMobs = true;
            config.onlyOverTerrain = false;
            config.hideOccludedMobs = false;
            config.mobMaxDistance = 1500;
            config.maxDistantMobs = FarConfig.UNLIMITED_MOBS;
            config.impostorDistance = 8;
            config.scopedModels = false;
            config.maxScopedModels = MOST;
        });
        try (TestSingleplayerContext world = context.worldBuilder()
                .setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("living horizon"))
                .create()) {
            context.waitTicks(100);
            Scene.command(world, "gamemode creative @p");
            Scene.command(world, "tp @p ~ ~ ~ 90 0");
            context.waitTicks(400);
            raise(context, world);
            context.waitTicks(40);
            int off = most(context), pictures = context.computeOnClient(minecraft -> PolygonStats.impostors());
            Scene.configure(context, config -> config.scopedModels = true);
            context.waitTicks(10);
            int on = most(context);
            Scene.screenshot(context, this, "copies");
            Scene.log("scopedmodels: copies, " + pictures + " pictures and " + off + " models with the setting off, " + on + " models with it on");
            if (pictures <= MOST) throw new AssertionError("scopedmodels: only " + pictures + " copies in the spyglass, nothing to choose from");
            if (off != 0) throw new AssertionError("scopedmodels: " + off + " copies drawn as models with the setting off");
            if (on == 0 || on > MOST) throw new AssertionError("scopedmodels: " + on + " copies drawn as models, " + MOST + " at most expected");
        }
    }

    /** The most models drawn in a frame over a second. */
    private static int most(ClientGameTestContext context) {
        int most = 0;
        for (int tick = 0; tick < 20; tick++) {
            context.waitTick();
            most = Math.max(most, context.computeOnClient(minecraft -> PolygonStats.models()));
        }
        return most;
    }

    private static void summon(TestSingleplayerContext world, String type, double x, double z) {
        Scene.command(world, String.format(Locale.ROOT, "summon %s %.1f -60 %.1f {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[160f,0f]}",
                type, x, z));
    }

    private static void raise(ClientGameTestContext context, TestSingleplayerContext world) {
        Scene.command(world, "item replace entity @p weapon.mainhand with minecraft:spyglass");
        context.waitTicks(10);
        // The use key held down, or the game lowers the spyglass at once.
        context.runOnClient(minecraft -> minecraft.options.keyUse.setDown(true));
        context.waitTicks(40);
        if (!context.computeOnClient(minecraft -> minecraft.player.isScoping())) {
            throw new AssertionError("scopedmodels: the player is not looking through the spyglass");
        }
    }

    /** How far along each mob stands that the game draws itself, as its model. */
    private static List<Double> models(ClientGameTestContext context) {
        return context.computeOnClient(minecraft -> {
            List<Double> models = new ArrayList<>();
            for (Entity entity : minecraft.level.entitiesForRendering()) {
                if (entity instanceof Mob && !GhostRenderer.forcedPicture(entity)) models.add(entity.getZ());
            }
            return models;
        });
    }

    private static void check(String when, List<Double> models, int expected) {
        Scene.log("scopedmodels: " + models.size() + " models " + when + ", at " + models);
        if (models.size() != expected) {
            throw new AssertionError("scopedmodels: " + models.size() + " models " + when + ", " + expected + " expected");
        }
    }
}
