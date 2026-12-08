package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.PolygonStats;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.util.Locale;

/**
 * Normal Map turned off with the mobs' pages full: five kinds of mobs share the pages their
 * octahedral sheets were baked in, and the pages may then hold no more than those take. The sheets
 * without a normal map go on pages of another layout, which only the old pages, emptied, make room
 * for: once those are unused, every kind's sheets on them give way, and the mobs are pictures
 * again. Screenshots {@code octafull-before} and {@code octafull-after}.
 */
public final class OctaFullScenario implements Scenario {
    private static final String[] MOBS = {"cow", "pig", "sheep", "villager", "chicken"};
    /** Ticks the mobs may stay models after the switch: the old sheets in use, then refused once. */
    private static final int WAIT = 1400;

    @Override
    public String name() {
        return "octafull";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> {
            minecraft.options.fov().set(70);
            hideGui(minecraft, true);
        });
        Scene.configure(context, config -> {
            defaults(config);
            config.impostorOctaNormals = true;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            double ground = context.computeOnClient(minecraft -> minecraft.player.getY());
            for (int i = 0; i < MOBS.length; i++) {
                Scene.command(world, String.format(Locale.ROOT, "summon %s %.1f %.2f 24 {NoAI:1b,Rotation:[160f,0f]}",
                        MOBS[i], (i - MOBS.length / 2) * 2.5, ground));
            }
            Scene.command(world, String.format(Locale.ROOT, "tp @p 0.5 %.2f 4.5 0 10", ground));
            int baked = waitForPictures(context, 600);
            long taken = context.computeOnClient(minecraft -> ImpostorAtlas.memory(false));
            // A tile row without a normal map: the pages may then hold no more than they hold now.
            long row = context.computeOnClient(minecraft -> ImpostorAtlas.sheetBytes()) / 2;
            int rows = (int) (taken / row);
            context.runOnClient(minecraft -> ImpostorAtlas.limitMobRows(rows));
            Scene.log(String.format(Locale.ROOT, "octafull before: %d pictured of %d, %d sheets, %d pages, %.1f MB taken, limit %d rows",
                    baked, MOBS.length, context.computeOnClient(minecraft -> ImpostorAtlas.sheets()),
                    context.computeOnClient(minecraft -> ImpostorAtlas.pages()), taken / 1048576.0, rows));
            Scene.screenshot(context, this, "before");
            if (baked < MOBS.length) throw new AssertionError("Only " + baked + " of " + MOBS.length + " mobs pictured before the switch");

            Scene.configure(context, config -> {
                defaults(config);
                config.impostorOctaNormals = false;
            });
            int after = 0;
            int ticks = 0;
            for (; ticks < WAIT; ticks += 20) {
                context.waitTicks(20);
                after = context.computeOnClient(minecraft -> PolygonStats.impostors());
                if (after == MOBS.length && context.computeOnClient(minecraft -> ImpostorAtlas.waiting()) == 0) break;
            }
            int seconds = ticks / 20;
            Scene.log(String.format(Locale.ROOT, "octafull after: %d pictured of %d after %d s, %d models, %d sheets, %d pages, %.1f MB taken",
                    after, MOBS.length, seconds, context.computeOnClient(minecraft -> PolygonStats.models()),
                    context.computeOnClient(minecraft -> ImpostorAtlas.sheets()),
                    context.computeOnClient(minecraft -> ImpostorAtlas.pages()),
                    context.computeOnClient(minecraft -> ImpostorAtlas.memory(false)) / 1048576.0));
            Scene.screenshot(context, this, "after");
            if (after < MOBS.length) {
                throw new AssertionError("Normal Map turned off with the pages full: " + after + " of " + MOBS.length
                        + " mobs pictured after " + seconds + " s, the others stay models");
            }
        } finally {
            context.runOnClient(minecraft -> {
                ImpostorAtlas.limitMobRows(0);
                hideGui(minecraft, false);
            });
            Scene.configure(context, OctaFullScenario::defaults);
        }
    }

    /** Waits until every mob is drawn as a picture and nothing waits, at most {@code ticks}: how many are. */
    private static int waitForPictures(ClientGameTestContext context, int ticks) {
        int pictured = 0;
        for (int waited = 0; waited < ticks; waited += 20) {
            context.waitTicks(20);
            pictured = context.computeOnClient(minecraft -> PolygonStats.impostors());
            if (pictured == MOBS.length && context.computeOnClient(minecraft -> ImpostorAtlas.waiting()) == 0) break;
        }
        return pictured;
    }

    private static void hideGui(net.minecraft.client.Minecraft minecraft, boolean hide) {
        //? if >=26.2 {
        /*if (minecraft.gui.hud.isHidden() != hide) minecraft.gui.hud.toggle();
        *///?} else
        minecraft.options.hideGui = hide;
    }

    private static void defaults(FarConfig config) {
        config.impostors = Simplification.OCTAHEDRAL;
        config.picturesIn(Simplification.OCTAHEDRAL);
        config.impostorOctaGrid = 8;
        config.impostorOctaBlend = true;
        config.impostorOctaParallax = true;
        config.impostorOctaNormals = true;
        config.impostorOctaBands = false;
        config.debugAllPictured = true;
        config.impostorDistance = 0;
        config.impostorPixels = 0;
        config.hideOccludedMobs = false;
    }
}
