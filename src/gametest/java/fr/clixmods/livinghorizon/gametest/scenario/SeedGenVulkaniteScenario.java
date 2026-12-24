package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.compat.terrain.depth.OcclusionQueries;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorld;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.gametest.SodiumUi;
import fr.clixmods.livinghorizon.platform.Platform;
import fr.clixmods.livinghorizon.render.Occlusion;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biomes;

/**
 * Distant mobs on SeedGen Vulkanite's terrain (Fabric 26.4, with {@code --sodium}, its jar in
 * {@code -Plh.mods}), at the mod's default settings: its world cannot be read, only what it draws.
 * Three rows of cows on a plain, one underground, one on the grass, one in the air. Seen from
 * past the render distance, the first is hidden and the others are drawn: before it was known,
 * <i>Only Over Terrain</i> hid them all. Without SeedGen Vulkanite it says so.
 */
public final class SeedGenVulkaniteScenario implements Scenario {
    private static final int COUNT = 12;
    /** Each row's distance from the middle of the scene, along z: what a copy is told apart by. */
    private static final int BURIED = 50, GROUND = 40, AIR = 60;
    private static final int AWAY = 270;

    @Override
    public String name() {
        return "seedgen";
    }

    /** How many of a row's cows show, of those the GPU answered about. */
    private static int[] row(double z) {
        int visible = 0, answered = 0;
        for (MobMemory.Remembered mob : FarPlayerTracker.get().mobs().shown()) {
            if (!mob.type().equals("minecraft:cow") || Math.abs(mob.z() - z) > 0.6) continue;
            Boolean shows = OcclusionQueries.visible(mob.id());
            if (shows == null) continue;
            answered++;
            if (shows) visible++;
        }
        return new int[]{visible, answered};
    }

    @Override
    public void run(ClientGameTestContext context) {
        if (!Platform.isModLoaded("sgvulkanite")) {
            Scene.log("seedgen skipped: SeedGen Vulkanite is not installed (its jar in -Plh.mods)");
            return;
        }
        // Full: a lower resolution, picked by itself without a graphics card, does not run there.
        context.runOnClient(minecraft -> SodiumUi.choose("sgvulkanite", "LOD on-screen resolution", "FULL"));
        context.runOnClient(minecraft -> {
            minecraft.options.entityDistanceScaling().set(0.5);
            minecraft.options.renderDistance().set(6);
        });
        Scene.configure(context, config -> {
            config.impostors = Simplification.OFF;
            config.seedMobs = false;
        });
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("living horizon")).create()) {
            Scene.command(world, "gamerule advance_time false");
            Scene.command(world, "gamerule spawn_mobs false");
            Scene.command(world, "time set noon");
            Scene.command(world, "weather clear");
            Scene.command(world, "gamemode spectator @a");
            BlockPos plain = world.getServer().computeOnServer(server -> server.overworld()
                    .findClosestBiome3d(biome -> biome.is(Biomes.PLAINS), BlockPos.ZERO, 4000, 32, 64).getFirst());
            int x = plain.getX(), z = plain.getZ();
            Scene.command(world, "tp @a " + x + " 200 " + z + " 0 20");
            context.waitTicks(100);
            for (int i = 0; i < COUNT; i++) {
                summon(world, x + i * 6 - 33, z + BURIED, "~-12");
                summon(world, x + i * 6 - 33, z + GROUND, "~");
                summon(world, x + i * 6 - 33, z + AIR, "~25");
            }
            context.waitTicks(60);
            Scene.command(world, "tp @a " + x + " 140 " + (z - AWAY) + " 0 12");
            context.waitTicks(120);
            int[][] rows = new int[3][];
            for (int tick = 0; tick <= 140; tick += 20) {
                context.runOnClient(minecraft -> {
                    rows[0] = row(z + BURIED + 0.5);
                    rows[1] = row(z + GROUND + 0.5);
                    rows[2] = row(z + AIR + 0.5);
                });
                Scene.log("seedgen +" + tick + ": buried " + rows[0][0] + "/" + rows[0][1] + ", on the ground "
                        + rows[1][0] + "/" + rows[1][1] + ", in the air " + rows[2][0] + "/" + rows[2][1]
                        + " drawn of those asked; ground looked at " + Occlusion.groundAsked + ", seen " + Occlusion.groundSeen
                        + "; " + context.computeOnClient(minecraft -> FarWorld.status() + " " + OcclusionQueries.state()));
                context.waitTicks(20);
            }
            Scene.screenshot(context, this, "rows");
            if (rows[0][0] > 0) throw new AssertionError(rows[0][0] + " buried cows show through SeedGen Vulkanite's terrain");
            if (rows[1][0] < COUNT / 2) throw new AssertionError("only " + rows[1][0] + " cows drawn on SeedGen Vulkanite's ground");
            if (rows[2][0] < COUNT) throw new AssertionError("only " + rows[2][0] + " cows drawn over SeedGen Vulkanite's ground");
        }
    }

    private static void summon(TestSingleplayerContext world, int x, int z, String y) {
        Scene.command(world, "execute positioned " + x + " 0 " + z + " positioned over motion_blocking_no_leaves run summon cow ~ "
                + y + " ~ {NoAI:1b,NoGravity:1b,Invulnerable:1b,PersistenceRequired:1b,Rotation:[90f,0f]}");
    }
}
