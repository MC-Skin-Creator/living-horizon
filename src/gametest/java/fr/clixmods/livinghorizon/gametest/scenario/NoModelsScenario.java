package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.GhostRenderer;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.PolygonStats;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

import java.util.Locale;

/**
 * Mobs past *Simplification Distance* are never drawn as their 3D model, whatever keeps their picture:
 * no room for it in the pages, still being made, or (with {@code --shaders}) its first live tile not
 * drawn yet. They are not drawn at all until it is there. Nor through a spyglass, which brings them close
 * on screen: the settings count, not the zoom. Looked at every tick, from before they come.
 */
public final class NoModelsScenario implements Scenario {
    /** None that burns in daylight: a zombie and a skeleton died before the last pictures were counted. */
    private static final String[] MOBS = {"cow", "pig", "sheep", "chicken", "horse", "wolf", "villager", "husk",
            "witch", "creeper", "spider", "goat"};

    private int models, byTheGame;

    @Override
    public String name() {
        return "nomodels";
    }

    @Override
    public void run(ClientGameTestContext context) {
        models = 0;
        byTheGame = 0;
        Scene.configure(context, config -> {
            config.picturesIn(Simplification.OCTAHEDRAL);
            config.impostorDistance = 16;
            config.impostorAnimation = false;
            config.hideOccludedMobs = false;
        });
        // Pages of a few rows: most looks find no room.
        context.runOnClient(minecraft -> ImpostorAtlas.limitMobRows(8));
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            for (int i = 0; i < MOBS.length; i++) {
                Scene.command(world, String.format(Locale.ROOT, "summon %s %.1f -60 28 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[160f,0f]}",
                        MOBS[i], (i - MOBS.length / 2) * 2.5));
                watch(context, 1);
            }
            // Longer than a picture was ever waited for before its mob came back as a model.
            watch(context, 200);
            int waiting = models;
            int without = context.computeOnClient(minecraft -> PolygonStats.impostors());
            Scene.screenshot(context, this, "noroom");
            context.runOnClient(minecraft -> ImpostorAtlas.limitMobRows(0));
            int pictures = 0;
            for (int ticks = 0; ticks < 1200 && pictures < MOBS.length; ticks += 10) {
                watch(context, 10);
                pictures = context.computeOnClient(minecraft -> PolygonStats.impostors());
            }
            Scene.screenshot(context, this, "pictured");
            Scene.command(world, "item replace entity @p weapon.mainhand with minecraft:spyglass");
            watch(context, 10);
            // The use key held down, or the game lowers the spyglass at once.
            context.runOnClient(minecraft -> minecraft.options.keyUse.setDown(true));
            watch(context, 40);
            boolean scoping = context.computeOnClient(minecraft -> minecraft.player.isScoping());
            int scoped = context.computeOnClient(minecraft -> PolygonStats.impostors());
            Scene.screenshot(context, this, "spyglass");
            context.runOnClient(minecraft -> minecraft.options.keyUse.setDown(false));
            Scene.log("nomodels: " + scoped + " pictures through the spyglass, " + without + " pictures without room, " + pictures + " of " + MOBS.length + " with, models at most "
                    + models + " (" + waiting + " without room), left to the game " + byTheGame);
            if (!scoping) throw new AssertionError("nomodels: the player is not looking through the spyglass");
            if (scoped == 0) throw new AssertionError("nomodels: no picture through the spyglass");
            if (without >= MOBS.length) throw new AssertionError("nomodels: every look found room, nothing was checked");
            if (models > 0 || byTheGame > 0) {
                throw new AssertionError("nomodels: up to " + models + " models, " + byTheGame + " mobs left to the game, for mobs that are to be pictures");
            }
            if (pictures < MOBS.length) throw new AssertionError("nomodels: only " + pictures + " of " + MOBS.length + " mobs came back as pictures");
        } finally {
            context.runOnClient(minecraft -> ImpostorAtlas.limitMobRows(0));
        }
    }

    /** The most models seen over {@code ticks} ticks, drawn by the mod or by the game. */
    private void watch(ClientGameTestContext context, int ticks) {
        for (int i = 0; i < ticks; i++) {
            context.waitTicks(1);
            models = Math.max(models, context.computeOnClient(minecraft -> PolygonStats.models()));
            byTheGame = Math.max(byTheGame, context.computeOnClient(NoModelsScenario::leftToTheGame));
        }
    }

    private static int leftToTheGame(Minecraft minecraft) {
        int left = 0;
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (entity instanceof Mob && !GhostRenderer.forcedPicture(entity)) left++;
        }
        return left;
    }
}
