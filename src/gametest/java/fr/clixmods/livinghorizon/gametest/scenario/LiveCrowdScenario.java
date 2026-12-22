package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.LiveTiles;
import fr.clixmods.livinghorizon.render.impostor.LiveTrace;
import fr.clixmods.livinghorizon.render.impostor.PolygonStats;
import fr.clixmods.livinghorizon.ui.ImpostorScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * A thousand mobs in view under a shader pack, all pictured (issue #551): each needs a tile of the live
 * texture ({@link LiveTiles}), which held about six hundred and left the others as models. It must grow
 * for them, no mob already pictured showing its model meanwhile, and shrink back once they are gone.
 * Without a pack nothing draws from the live tiles, and only the models are counted.
 */
public final class LiveCrowdScenario implements Scenario {
    private static final String[] KINDS = {"cow", "pig", "sheep", "chicken", "horse", "wolf"};
    /** The mobs there first, which the texture as it starts has room for, those who come then, and those left in the end. */
    private static final int FEW = 100, MANY = 900, LEFT = 5;
    private static final double NEAR = 10, FAR = 125;

    @Override
    public String name() {
        return "livecrowd";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> {
            minecraft.options.renderDistance().set(10);
            minecraft.options.entityDistanceScaling().set(1.0);
        });
        Scene.configure(context, config -> {
            config.picturesIn(Simplification.OCTAHEDRAL);
            config.debugAllPictured = true;
            config.impostorAnimation = false;
            config.hideOccludedMobs = false;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            // Narrow, so that far mobs are as large in this small window as in a full screen one.
            context.runOnClient(minecraft -> {
                minecraft.options.fov().set(30);
                Scene.hideGui(minecraft, true);
            });
            Scene.command(world, "tp @a 0 -48 0 0 5");
            summon(world, FEW);
            settle(context);
            int before = context.computeOnClient(minecraft -> LiveTiles.size());
            context.runOnClient(minecraft -> {
                LiveTrace.clear();
                LiveTrace.on = true;
            });
            context.waitTicks(5);
            summon(world, MANY);
            settle(context);
            boolean live = context.computeOnClient(minecraft -> ImpostorAtlas.octahedralLive() && !LiveTiles.failed());
            List<String> report = context.computeOnClient(minecraft -> LiveTrace.report());
            for (String line : report) Scene.log("livecrowd as they come: " + line);
            long blinks = context.computeOnClient(minecraft -> (long) LiveTrace.blinks().size());
            context.runOnClient(minecraft -> LiveTrace.resetCounts());
            context.waitTicks(10);
            for (String line : context.computeOnClient(minecraft -> LiveTrace.report())) Scene.log("livecrowd settled: " + line);
            int models = context.computeOnClient(minecraft -> PolygonStats.models());
            int pictures = context.computeOnClient(minecraft -> PolygonStats.impostors());
            int after = context.computeOnClient(minecraft -> LiveTiles.size());
            context.runOnClient(minecraft -> LiveTrace.on = false);
            Scene.log(String.format(Locale.ROOT, "livecrowd: %d mobs, %d models, %d pictures, live %b, texture %d then %d, blinks %d",
                    FEW + MANY, models, pictures, live, before, after, blinks));
            Scene.screenshot(context, this, "crowd");
            // The impostor screen says how large the texture is.
            context.runOnClient(minecraft -> minecraft.setScreen(new ImpostorScreen(null)));
            context.waitTicks(5);
            Scene.screenshot(context, this, "screen");
            context.runOnClient(minecraft -> minecraft.setScreen(null));
            if (models > 0) throw new AssertionError("livecrowd: " + models + " mobs of " + (FEW + MANY) + " left as models");
            if (!live) {
                Scene.log("livecrowd: no shader pack, the live tiles are not checked");
                return;
            }
            if (blinks > 0) throw new AssertionError("livecrowd: " + blinks + " blinks as the texture grew");
            // A few stay in view, wherever their tiles are: they must not hold the large texture.
            Scene.command(world, "kill @e[type=!player,sort=furthest,limit=" + (FEW + MANY - LEFT) + "]");
            // Fewer blocks to draw: the texture shrinks after a count of frames, slow without a graphics card.
            context.runOnClient(minecraft -> minecraft.options.renderDistance().set(2));
            for (int i = 0; i < 60 && context.computeOnClient(minecraft -> LiveTiles.size()) > before; i++) context.waitTicks(20);
            int last = context.computeOnClient(minecraft -> LiveTiles.size());
            Scene.log("livecrowd: texture " + last + " once they are gone, tiles in use "
                    + context.computeOnClient(minecraft -> LiveTiles.used()));
            if (last > before) throw new AssertionError("livecrowd: the live texture never shrank back from " + last);
        } finally {
            context.runOnClient(minecraft -> LiveTrace.on = false);
        }
    }

    /** Mobs spread over the ground in view, all at once: a command each through the test took a minute. */
    private static void summon(TestSingleplayerContext world, int count) {
        world.getServer().runOnServer(server -> {
            Random random = new Random(count);
            for (int i = 0; i < count; i++) {
                double z = Math.sqrt(NEAR * NEAR + random.nextDouble() * (FAR * FAR - NEAR * NEAR)), x = (random.nextDouble() - 0.5) * 0.85 * z;
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                        String.format(Locale.ROOT, "summon minecraft:%s %.2f -60 %.2f {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[%df,0f]}",
                                KINDS[i % KINDS.length], x, z, random.nextInt(360)));
            }
        });
    }

    /** Until every picture is made, and the figures drawn from it. */
    private static void settle(ClientGameTestContext context) {
        context.waitTicks(60);
        for (int i = 0; i < 60 && context.computeOnClient(minecraft -> ImpostorAtlas.waiting()) > 0; i++) context.waitTicks(10);
        context.waitTicks(20);
    }
}
