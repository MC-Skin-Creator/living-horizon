package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Copies standing still far away must stay put whatever the player does (issue #482). Sheep
 * are left 140 blocks behind, out of the chunks the server moves, and stroll about as copies;
 * then they stand still (past *Animation Distance*). The player walks up to them through the
 * spyglass, to 90 blocks (the server sends sheep from 80), and back, then walks across in
 * front of them with view bobbing on. Their copies were called back to their spot by how near
 * the player was, and slid with every step.
 */
public final class CopyDriftScenario implements Scenario {
    /** Blocks a still copy may move while the player walks: none, but for rounding. */
    private static final double STILL = 0.05;

    @Override
    public String name() {
        return "copydrift";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> {
            minecraft.options.entityDistanceScaling().set(0.5);
            minecraft.options.simulationDistance().set(5);
            minecraft.options.renderDistance().set(16);
        });
        Scene.configure(context, config -> {
            config.impostors = Simplification.OFF;
            config.hideOccludedMobs = false;
            config.animationMinPixels = 0;
            config.animationMaxDistance = 0;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            for (int i = 0; i < 5; i++) {
                Scene.command(world, "execute at @p run summon sheep ~" + (i - 2) * 6
                        + " ~ ~40 {NoAI:1b,PersistenceRequired:1b,Color:11b}");
            }
            Scene.command(world, "item replace entity @p weapon.mainhand with minecraft:spyglass");
            context.waitTicks(100);
            // Past the 80 blocks sheep are sent at, and outside the five chunks the server moves:
            // their copies stroll away from where they were last seen.
            Scene.command(world, "tp @a 0 ~ -100 0 0");
            context.waitTicks(400);
            // Then still: past Animation Distance, each stands where its stroll had it.
            Scene.configure(context, config -> config.animationMaxDistance = 32);
            context.waitTicks(40);
            Map<UUID, double[]> start = places(context);
            Scene.log("copydrift " + start.size() + " copies, stroll offsets " + offsets(context));
            if (start.isEmpty()) throw new AssertionError("No copy of the sheep to look at");

            // Up to 90 blocks through the spyglass, a block a step, and back.
            context.runOnClient(minecraft -> {
                minecraft.options.keyUse.setDown(true);
                minecraft.gameMode.useItem(minecraft.player, InteractionHand.MAIN_HAND);
            });
            context.waitTicks(5);
            Scene.screenshot(context, this, "far");
            double approach = 0;
            for (int z = -100; z <= -50; z++) {
                Scene.command(world, "tp @a 0 ~ " + z + " 0 0");
                context.waitTicks(2);
                approach = Math.max(approach, moved(context, start));
            }
            Scene.screenshot(context, this, "near");
            for (int z = -50; z >= -100; z--) {
                Scene.command(world, "tp @a 0 ~ " + z + " 0 0");
                context.waitTicks(2);
                approach = Math.max(approach, moved(context, start));
            }
            context.runOnClient(minecraft -> minecraft.options.keyUse.setDown(false));
            Scene.log(String.format(java.util.Locale.ROOT, "copydrift walking up and back: moved %.3f blocks at most", approach));

            // Walking across in front of them with view bobbing on, 110 blocks away.
            context.runOnClient(minecraft -> minecraft.options.bobView().set(true));
            Scene.command(world, "tp @a -20 ~ -70 0 0");
            context.waitTicks(20);
            Map<UUID, double[]> before = places(context);
            context.runOnClient(minecraft -> minecraft.options.keyLeft.setDown(true));
            double across = 0;
            for (int tick = 0; tick < 100; tick++) {
                context.waitTick();
                across = Math.max(across, moved(context, before));
            }
            context.runOnClient(minecraft -> minecraft.options.keyLeft.setDown(false));
            Scene.log(String.format(java.util.Locale.ROOT, "copydrift walking across: moved %.3f blocks at most", across));

            if (approach > STILL) {
                throw new AssertionError(String.format(java.util.Locale.ROOT,
                        "Still copies moved %.2f blocks as the player walked up to them and back", approach));
            }
            if (across > STILL) {
                throw new AssertionError(String.format(java.util.Locale.ROOT,
                        "Still copies moved %.2f blocks as the player walked across in front of them", across));
            }
        }
    }

    /** Where each copy of a sheep stands now. */
    private static Map<UUID, double[]> places(ClientGameTestContext context) {
        return context.computeOnClient(minecraft -> {
            Map<UUID, double[]> places = new HashMap<>();
            for (MobMemory.Remembered mob : FarPlayerTracker.get().mobs().shown()) {
                Entity puppet = mob.puppet();
                if (puppet != null && "minecraft:sheep".equals(mob.type())) {
                    places.put(mob.id(), new double[]{puppet.getX(), puppet.getZ()});
                }
            }
            return places;
        });
    }

    /** How far each copy stands from where its real sheep was last seen, in blocks. */
    private static String offsets(ClientGameTestContext context) {
        return context.computeOnClient(minecraft -> {
            StringBuilder line = new StringBuilder();
            for (MobMemory.Remembered mob : FarPlayerTracker.get().mobs().shown()) {
                Entity puppet = mob.puppet();
                if (puppet == null || !"minecraft:sheep".equals(mob.type())) continue;
                line.append(String.format(java.util.Locale.ROOT, "%.1f ",
                        Math.hypot(puppet.getX() - mob.x(), puppet.getZ() - mob.z())));
            }
            return line.toString().trim();
        });
    }

    /** The farthest any copy now stands from where it stood in {@code from}; one gone counts as nothing. */
    private static double moved(ClientGameTestContext context, Map<UUID, double[]> from) {
        Map<UUID, double[]> now = places(context);
        double most = 0;
        for (Map.Entry<UUID, double[]> entry : from.entrySet()) {
            double[] was = entry.getValue(), is = now.get(entry.getKey());
            if (is != null) most = Math.max(most, Math.hypot(is[0] - was[0], is[1] - was[1]));
        }
        return most;
    }
}
