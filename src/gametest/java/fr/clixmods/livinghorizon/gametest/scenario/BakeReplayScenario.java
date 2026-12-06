package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.ImpostorKey;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

/**
 * Pictures baked with every view drawn by the game, then with the views replayed from the first
 * ({@code BakeReplay}): the same rows of mobs, octahedral and classic, each way. The atlas
 * screenshots of the two ways should show the same pictures; the log gives what each cost.
 */
public final class BakeReplayScenario implements Scenario {
    private static final String[] MOBS = {"cow", "sheep", "pig", "villager", "chicken", "horse", "wolf", "iron_golem"};

    @Override
    public String name() {
        return "bakereplay";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.entityDistanceScaling().set(0.5));
        Scene.configure(context, config -> {
            config.impostors = Simplification.OFF;
            config.impostorDistance = 32;
            config.impostorPixels = 0;
            config.hideOccludedMobs = false;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.row(world, MOBS, 3, 50, 2.6);
            Scene.row(world, MOBS, 3, 95, 4.5);
            context.waitTicks(60);
            context.runOnClient(minecraft -> minecraft.options.fov().set(30));
            for (boolean octahedral : new boolean[]{true, false}) {
                for (boolean replay : new boolean[]{false, true}) {
                    bake(context, octahedral, replay);
                }
            }
            // Without normal maps, no depth is read back for each view: what that read costs.
            Scene.configure(context, config -> config.impostorOctaNormals = false);
            bake(context, true, true);
            Scene.configure(context, config -> config.impostorOctaNormals = true);
            context.runOnClient(minecraft -> ImpostorAtlas.replay(true));
        }
    }

    private void bake(ClientGameTestContext context, boolean octahedral, boolean replay) {
        boolean normals = context.computeOnClient(minecraft -> fr.clixmods.livinghorizon.FarConfig.get().impostorOctaNormals);
        String name = (octahedral ? "octahedral" : "classic") + "-" + (replay ? "replayed" : "drawn")
                + (octahedral && !normals ? "-flat" : "");
        context.runOnClient(minecraft -> {
            ImpostorAtlas.replay(replay);
            ImpostorAtlas.regenerate();
        });
        Scene.configure(context, config -> {
            config.impostors = Simplification.OCTAHEDRAL;
            config.picturesIn(octahedral ? Simplification.OCTAHEDRAL : Simplification.CLASSIC);
        });
        context.waitTicks(10);
        long[] before = context.computeOnClient(minecraft -> ImpostorAtlas.costs());
        context.runOnClient(minecraft -> {
            for (Entity entity : minecraft.level.entitiesForRendering()) {
                if (entity instanceof LivingEntity && entity != minecraft.player) {
                    ImpostorAtlas.request(ImpostorKey.of(entity), entity);
                }
            }
        });
        context.waitTicks(200);
        long[] after = context.computeOnClient(minecraft -> ImpostorAtlas.costs());
        long sheets = Math.max(1, after[3] - before[3]);
        Scene.log(String.format(Locale.ROOT, "bakereplay %s: %d sheets, waiting %d, per sheet draw %.1f ms,"
                        + " read back %.1f ms, pictures %.1f ms", name, after[3] - before[3],
                context.computeOnClient(minecraft -> ImpostorAtlas.waiting()),
                (after[0] - before[0]) / 1e6 / sheets, (after[1] - before[1]) / 1e6 / sheets, (after[2] - before[2]) / 1e6 / sheets));
        Scene.screenshot(context, this, name);
        java.nio.file.Path atlas = Scene.screenshotAtlas(context, this);
        try {
            Files.move(atlas, atlas.resolveSibling("bakereplay-atlas-" + name + ".png"), StandardCopyOption.REPLACE_EXISTING);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        boolean failed = context.computeOnClient(minecraft -> ImpostorAtlas.failed());
        if (failed) throw new AssertionError("The pictures were not baked (" + name + "), see the log");
    }
}
