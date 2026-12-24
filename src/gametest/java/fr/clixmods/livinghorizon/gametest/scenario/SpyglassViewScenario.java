package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
//? if >=1.21.11 {
import fr.clixmods.livinghorizon.debug.DebugMarks;
//?}
import fr.clixmods.livinghorizon.render.impostor.PolygonStats;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.DepthFar;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Through a spyglass only what it shows is drawn. The view was taken from the field of view in the
 * options, ten times as wide: every mob round it was drawn too, large enough with the zoom, thousands
 * more figures than without the spyglass. Then with a box and a label on each, which drew one for every
 * mob remembered, those behind the player included, until the game stopped.
 */
public final class SpyglassViewScenario implements Scenario {
    @Override
    public String name() {
        return "spyglassview";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.renderDistance().set(4));
        Scene.configure(context, config -> {
            config.seedMobs = true;
            config.onlyOverTerrain = false;
            config.hideOccludedMobs = false;
            config.mobMaxDistance = 1500;
            config.maxDistantMobs = FarConfig.UNLIMITED_MOBS;
        });
        try (TestSingleplayerContext world = context.worldBuilder()
                .setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("living horizon"))
                .create()) {
            context.waitTicks(100);
            Scene.command(world, "gamemode creative @p");
            Scene.command(world, "item replace entity @p weapon.mainhand with minecraft:spyglass");
            // Level with the horizon, where the mobs are.
            Scene.command(world, "tp @p ~ ~ ~ 90 0");
            context.waitTicks(400);
            int[] plain = look(context, "without the spyglass");
            // The use key held down, or the game lowers the spyglass at once.
            context.runOnClient(minecraft -> minecraft.options.keyUse.setDown(true));
            context.waitTicks(60);
            boolean scoping = context.computeOnClient(minecraft -> minecraft.player.isScoping());
            int[] scoped = look(context, "through the spyglass");
            Scene.screenshot(context, this, "scoped");

            Scene.configure(context, config -> config.debugBoxes = config.debugLabels = true);
            long started = System.nanoTime();
            context.waitTicks(20);
            Scene.log("spyglassview: 20 ticks with boxes and labels in " + (System.nanoTime() - started) / 1_000_000 + " ms");
            Scene.screenshotFrame(context, this, "boxes");
            //? if >=1.21.11 {
            Scene.log("spyglassview: " + context.computeOnClient(minecraft -> DebugMarks.boxed() + " boxes and "
                    + DebugMarks.labelled() + " labels"));
            //?}
            Scene.configure(context, config -> config.debugBoxes = config.debugLabels = false);

            // Lowered: the view widens again, and nothing in it may be missing on the way.
            context.runOnClient(minecraft -> minecraft.options.keyUse.setDown(false));
            // What is counted as drawn is the frame before: compared with what both views show.
            int missing = 0;
            int[] before = scoped;
            for (int tick = 0; tick < 10; tick++) {
                context.waitTick();
                int[] now = look(context, "lowered +" + (tick + 1));
                missing = Math.max(missing, Math.min(before[2], now[2]) - now[0]);
                before = now;
            }
            if (!scoping) throw new AssertionError("spyglassview: the player is not looking through the spyglass");
            if (scoped[1] == 0) throw new AssertionError("spyglassview: no mob in the spyglass, nothing to compare");
            if (scoped[0] < scoped[2] || missing > 0) {
                throw new AssertionError("spyglassview: mobs on screen not drawn, " + (scoped[2] - scoped[0])
                        + " through the spyglass, " + missing + " as it is lowered");
            }
            if (scoped[0] > scoped[1] * 3 / 2 + 50) {
                throw new AssertionError("spyglassview: " + scoped[0] + " mobs drawn for " + scoped[1]
                        + " in the spyglass (" + plain[0] + " without it)");
            }
        } finally {
            Scene.configure(context, config -> {
                FarConfig defaults = new FarConfig();
                config.debugBoxes = config.debugLabels = false;
                config.hideOccludedMobs = defaults.hideOccludedMobs;
                config.mobMaxDistance = defaults.mobMaxDistance;
                config.maxDistantMobs = defaults.maxDistantMobs;
            });
        }
    }

    /** The mobs drawn in the last frame, the copies whose middle was on the screen, and those of them that must be drawn. */
    private static int[] look(ClientGameTestContext context, String when) {
        return context.computeOnClient(minecraft -> {
            int drawn = PolygonStats.models() + PolygonStats.impostors(), onScreen = 0, sure = 0, copies = 0;
            Camera camera = minecraft.gameRenderer.getMainCamera();
            Vec3 eye = camera.position();
            double high = minecraft.getWindow().getHeight() * 0.5 / DepthFar.pixelsPerRadian(minecraft);
            double wide = high * minecraft.getWindow().getWidth() / minecraft.getWindow().getHeight();
            for (MobMemory.Remembered mob : FarPlayerTracker.get().mobs().shown()) {
                Entity puppet = mob.puppet();
                if (puppet == null) continue;
                copies++;
                if (!shows(camera, puppet, eye, high, wide)) continue;
                onScreen++;
                // Drawn for certain: well over the size of a speck, well within Mob Render Distance.
                double distance = puppet.position().distanceTo(eye);
                double size = Math.max(puppet.getBbHeight(), puppet.getBbWidth());
                if (distance < 1200 && size / distance * DepthFar.pixelsPerRadian(minecraft) > 1.2) sure++;
            }
            Scene.log("spyglassview " + when + ": " + drawn + " drawn, " + onScreen + " on screen (" + sure + " for certain), of " + copies + " copies");
            return new int[] {drawn, onScreen, sure};
        });
    }

    private static boolean shows(Camera camera, Entity puppet, Vec3 eye, double high, double wide) {
        float x = (float) (puppet.getX() - eye.x), y = (float) (puppet.getY() + puppet.getBbHeight() * 0.5 - eye.y),
                z = (float) (puppet.getZ() - eye.z);
        double ahead = camera.forwardVector().dot(x, y, z);
        return ahead > 0 && Math.abs(camera.upVector().dot(x, y, z)) < ahead * high
                && Math.abs(camera.leftVector().dot(x, y, z)) < ahead * wide;
    }
}
