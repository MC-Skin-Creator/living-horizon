package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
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
 * Octahedral impostors ({@code Simplification.OCTAHEDRAL}) next to the models and the classic pictures:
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
            config.impostors = Simplification.OFF;
            config.picturesIn(Simplification.CLASSIC);
            config.impostorDistance = 32;
            config.impostorPixels = 0;
            config.hideOccludedMobs = false;
            // The progress bar, shown only on demand, for the "progress" screenshots.
            config.debugBakeProgress = true;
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
            // Drawn by the mod's own shader on every version, without a shader pack.
            boolean shader = context.computeOnClient(minecraft -> ImpostorAtlas.octahedralShader());
            Scene.log("octahedral shader: " + shader);
            if (!shader) throw new AssertionError("The octahedral pictures are not drawn by the mod's shader");

            // Back to classic, then octahedral again: both kinds are kept, nothing is baked anew.
            // A figure whose look changed meanwhile (a horse grazing) gets a sheet of its own: only the
            // sheets already baked are counted.
            java.util.Set<ImpostorKey> baked = context.computeOnClient(minecraft -> {
                java.util.Set<ImpostorKey> keys = new java.util.HashSet<>();
                ImpostorAtlas.baked().forEach(row -> keys.add(row.key()));
                return keys;
            });
            int before = context.computeOnClient(minecraft -> ImpostorAtlas.bakes());
            bake(context, false);
            bake(context, true);
            int after = context.computeOnClient(minecraft -> ImpostorAtlas.bakes());
            long kept = context.computeOnClient(minecraft ->
                    ImpostorAtlas.baked().stream().filter(row -> baked.contains(row.key())).count());
            Scene.log("octahedral toggled twice: " + kept + " of " + baked.size() + " sheets kept, " + (after - before) + " bakes");
            if (kept != baked.size()) throw new AssertionError("Switching Octahedral Mode lost " + (baked.size() - kept) + " sheets");

            // On a block of glass 40 blocks up: the rows are seen from 25 to 40 degrees above.
            Scene.command(world, "execute as @p at @s run setblock ~ ~39 ~ glass");
            Scene.command(world, "execute as @p at @s run tp @s ~ ~40 ~ 0 30");
            context.waitTicks(40);
            Scene.screenshot(context, this, "above-octahedral");
            bake(context, false);
            Scene.screenshot(context, this, "above-classic");
            Scene.configure(context, config -> config.impostors = Simplification.OFF);
            Scene.screenshot(context, this, "above-models");

            // The game drawing the rows itself (Entity Distance at its most): past Simplification
            // Distance they are pictures all the same.
            // Boats and a minecart too: entities the mod knows as vehicles.
            Scene.command(world, "execute at @p run summon oak_boat ~-3 ~-40 ~70");
            Scene.command(world, "execute at @p run summon birch_boat ~0 ~-40 ~70");
            Scene.command(world, "execute at @p run summon minecart ~3 ~-40 ~70");
            context.runOnClient(minecraft -> minecraft.options.entityDistanceScaling().set(5.0));
            Scene.configure(context, config -> {
                config.impostors = Simplification.OCTAHEDRAL;
                config.picturesIn(Simplification.OCTAHEDRAL);
                config.impostorDistance = 32;
            });
            context.waitTicks(150);
            int pictured = context.computeOnClient(minecraft -> {
                int count = 0, vehicles = 0;
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    if (entity == minecraft.player || !fr.clixmods.livinghorizon.render.GhostRenderer.forcedPicture(entity)) continue;
                    if (entity instanceof LivingEntity) count++;
                    else vehicles++;
                }
                Scene.log("octahedral game's own mobs pictured: " + count + ", vehicles: " + vehicles
                        + ", drawn=" + PolygonStats.impostors() + " models=" + PolygonStats.models());
                if (vehicles < 3) throw new AssertionError("Only " + vehicles + " of the game's own boats and minecart are pictures");
                return count;
            });
            Scene.screenshot(context, this, "game-mobs");
            if (pictured < 40) throw new AssertionError("Only " + pictured + " of the game's own mobs past the distance are pictures");
            context.runOnClient(minecraft -> minecraft.options.entityDistanceScaling().set(1.0));
        }
    }

    /** Pictures on, octahedral or not, baked anew for every mob in view. */
    private void bake(ClientGameTestContext context, boolean octahedral) {
        long[] before = context.computeOnClient(minecraft -> ImpostorAtlas.costs());
        try {
            bakeOnly(context, octahedral);
        } finally {
            long[] after = context.computeOnClient(minecraft -> ImpostorAtlas.costs());
            long sheets = Math.max(1, after[3] - before[3]);
            Scene.log(String.format(java.util.Locale.ROOT, "octahedral bake cost (%s): %d sheets, per sheet draw %.1f ms,"
                    + " read back %.1f ms, pictures %.1f ms", octahedral ? "octahedral" : "classic", after[3] - before[3],
                    (after[0] - before[0]) / 1e6 / sheets, (after[1] - before[1]) / 1e6 / sheets, (after[2] - before[2]) / 1e6 / sheets));
        }
    }

    private void bakeOnly(ClientGameTestContext context, boolean octahedral) {
        Scene.configure(context, config -> {
            config.impostors = Simplification.OCTAHEDRAL;
            config.picturesIn(octahedral ? Simplification.OCTAHEDRAL : Simplification.CLASSIC);
        });
        // The switch is read a few times a second, and every sheet is thrown away when it changes.
        context.waitTicks(10);
        context.runOnClient(minecraft -> {
            for (Entity entity : minecraft.level.entitiesForRendering()) {
                if (entity instanceof LivingEntity) ImpostorAtlas.request(ImpostorKey.of(entity), entity);
            }
        });
        // The progress bar at the top, while they are made.
        context.waitTicks(6);
        Scene.screenshot(context, this, "progress-" + (octahedral ? "octahedral" : "classic"));
        context.waitTicks(114);
        boolean failed = context.computeOnClient(minecraft -> {
            Scene.log("octahedral=" + ImpostorAtlas.octahedral() + " baked=" + ImpostorAtlas.sheets()
                    + " waiting=" + ImpostorAtlas.waiting() + " failed=" + ImpostorAtlas.failed()
                    + " drawn=" + PolygonStats.impostors() + " models=" + PolygonStats.models());
            return ImpostorAtlas.failed() || ImpostorAtlas.octahedral() != octahedral;
        });
        if (failed) throw new AssertionError("The pictures were not baked " + (octahedral ? "octahedral" : "classic") + ", see the log");
    }
}
