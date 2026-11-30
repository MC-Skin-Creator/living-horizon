package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import fr.clixmods.livinghorizon.track.SeedDraws;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.InteractionHand;

/**
 * Thousands of guessed mobs around, most of them waiting for their copy: the
 * player turns round and looks through the spyglass, while the game's background executor is
 * kept busy, as world generation keeps it. The copies it points at are built first, within a
 * second or so, however many wait elsewhere, and never wait for that executor.
 */
public final class SpyglassBuildScenario implements Scenario {
    @Override
    public String name() {
        return "spyglassbuild";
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
            // High up, looking east: the copies to the west wait behind those in view.
            Scene.command(world, "tp @p ~ 180 ~ -90 20");
            context.runOnClient(minecraft -> {
                minecraft.player.getAbilities().flying = true;
                minecraft.player.onUpdateAbilities();
            });
            // The game's background executor busy for half a minute, as generating chunks keeps it.
            int threads = Runtime.getRuntime().availableProcessors();
            for (int i = 0; i < threads * 600; i++) {
                net.minecraft.util.Util.backgroundExecutor().execute(() -> {
                    try {
                        Thread.sleep(50);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                });
            }
            context.waitTicks(100);
            log(context, "before");
            // Turned round, to the west, and through the spyglass.
            Scene.command(world, "tp @p ~ ~ ~ 90 20");
            context.waitTicks(2);
            // The use key held down, or the game lowers the spyglass at once.
            context.runOnClient(minecraft -> {
                minecraft.options.keyUse.setDown(true);
                minecraft.gameMode.useItem(minecraft.player, InteractionHand.MAIN_HAND);
            });
            int[] waitingAt = new int[8];
            for (int step = 0; step < waitingAt.length; step++) {
                context.waitTicks(10);
                waitingAt[step] = log(context, "scoped +" + (step + 1) * 10 + " ticks");
            }
            Scene.screenshot(context, this, "scoped");
            int[] scoped = new int[1];
            context.runOnClient(minecraft -> {
                scoped[0] = minecraft.player.isScoping() ? 1 : 0;
                minecraft.options.keyUse.setDown(false);
            });
            if (scoped[0] == 0) throw new AssertionError("the player is not looking through the spyglass");
            // Built as fast as they come, the executor busy or not: before the fix, 1400 waited and none was built.
            if (waitingAt[3] > 200) throw new AssertionError("copies still waiting 40 ticks after: " + waitingAt[3]);
        }
    }

    /** Logs the copies waiting, those the spyglass points at, and the build of the last tick; returns those waiting. */
    private static int log(ClientGameTestContext context, String when) {
        return context.computeOnClient(minecraft -> {
            MobMemory memory = FarPlayerTracker.get().mobs();
            int scopedBuilt = 0, scopedWaiting = 0, waiting = 0, guessed = 0;
            for (MobMemory.Remembered mob : memory.shown()) {
                if (SeedDraws.foreseen(mob.id())) guessed++;
                boolean built = mob.puppet() != null;
                if (!built) waiting++;
                if (memory.foresight().inScope(mob.x(), mob.y() + 1, mob.z())) {
                    if (built) scopedBuilt++;
                    else scopedWaiting++;
                }
            }
            MobMemory.Stats stats = memory.stats();
            Scene.log("spyglassbuild " + when + ": scoping " + minecraft.player.isScoping() + ", shown " + memory.shown().size()
                    + " (" + guessed + " guessed), waiting " + waiting + ", in the spyglass " + scopedBuilt + " built and "
                    + scopedWaiting + " waiting, built last tick " + stats.builtLastTick() + " of " + stats.candidatesLastTick());
            return waiting;
        });
    }
}
