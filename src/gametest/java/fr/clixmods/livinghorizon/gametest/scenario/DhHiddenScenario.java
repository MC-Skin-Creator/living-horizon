package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.compat.FarDepth;
import fr.clixmods.livinghorizon.compat.OcclusionQueries;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.platform.Platform;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Skip Hidden Mobs behind a hill of Distant Horizons' own terrain, past the render distance, with a
 * few mobs and with hundreds (`--sodium --with distanthorizons`): every one of them is skipped, and
 * stays so from one frame to the next, however many wait for an answer of the GPU. Seen from
 * the other side, with nothing in the way, none of them is.
 */
public final class DhHiddenScenario implements Scenario {
    private static final int GROUND = -60, ROWS = 15, EACH = 60;

    @Override
    public String name() {
        return "dhhidden";
    }

    @Override
    public void run(ClientGameTestContext context) {
        if (!Platform.isModLoaded("distanthorizons")) {
            Scene.log("dhhidden skipped: Distant Horizons is not installed (run.sh dhhidden --sodium --with distanthorizons)");
            return;
        }
        Scene.configure(context, config -> {
            config.impostors = false;
            config.hideOccludedMobs = true;
            config.optOcclusionQueries = true;
            config.maxDistantMobs = FarConfig.UNLIMITED_MOBS;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            build(context, world);
            StringBuilder wrong = new StringBuilder();
            for (int most : new int[]{40, 400, ROWS * EACH}) check(context, most, wrong);
            open(context, world, wrong);
            if (!wrong.isEmpty()) throw new AssertionError("dhhidden: Skip Hidden Mobs is wrong about Distant Horizons' hill:" + wrong);
        } finally {
            context.runOnClient(minecraft -> minecraft.options.renderDistance().set(12));
            Scene.configure(context, config -> config.maxDistantMobs = new FarConfig().maxDistantMobs);
        }
    }

    private static void build(ClientGameTestContext context, TestSingleplayerContext world) {
        context.waitTicks(200);
        Scene.command(world, "fill -80 " + GROUND + " 104 0 " + (GROUND + 25) + " 108 stone");
        Scene.command(world, "fill 0 " + GROUND + " 104 80 " + (GROUND + 25) + " 108 stone");
        for (int i = 0; i < ROWS * EACH; i++) {
            Scene.command(world, "summon cow " + (i % EACH - EACH / 2) + " " + GROUND + " " + (114 + i / EACH * 2)
                    + " {NoAI:1b,Silent:1b,PersistenceRequired:1b}");
        }
        Scene.command(world, "fill 0 " + GROUND + " 0 0 " + (GROUND + 5) + " 0 glass");
        Scene.command(world, "tp @a 0.5 " + (GROUND + 6) + " 0.5 0 0");
        context.waitTicks(100);
        // Distant Horizons keeps the ground it first read there: it is handed the hill's chunks again.
        int read = world.getServer().computeOnServer(server -> readAgain(server.overworld()));
        Scene.log("dhhidden: " + read + " chunks of the hill handed to Distant Horizons");
        context.waitTicks(400);
        context.runOnClient(minecraft -> minecraft.options.renderDistance().set(4));
        // Distant Horizons builds the hill into its own terrain at its own pace.
        context.waitTicks(600);
    }

    private void check(ClientGameTestContext context, int most, StringBuilder wrong) {
        Scene.configure(context, config -> config.maxDistantMobs = most);
        context.waitTicks(100);
        // The fewest over some frames: an answer that goes stale now and then shows a mob for a frame.
        int fewest = Integer.MAX_VALUE, shown = 0;
        for (int i = 0; i < 40; i++) {
            context.waitTick();
            fewest = Math.min(fewest, context.computeOnClient(minecraft -> OcclusionQueries.culled()));
            shown = context.computeOnClient(minecraft -> FarPlayerTracker.get().mobs().shown().size());
        }
        int copies = shown;
        Scene.log("dhhidden: " + copies + " copies behind the hill, at least " + fewest + " skipped each frame; "
                + context.computeOnClient(minecraft -> OcclusionQueries.state() + "; far depth: " + FarDepth.state()
                + "; game's GPU device: " + FarDepth.gpuPath()));
        Scene.configure(context, config -> config.debugDepthView = 2);
        context.waitTicks(10);
        Scene.screenshot(context, this, "most-" + most);
        Scene.configure(context, config -> config.debugDepthView = 0);
        if (copies < most * 9 / 10) wrong.append(" only ").append(copies).append(" copies of ").append(most).append(';');
        else if (fewest < copies * 9 / 10) wrong.append(" only ").append(fewest).append(" of ").append(copies).append(" skipped;");
    }

    /** From the other side of the hill, the mobs in plain view before it: none may be taken for hidden. */
    private static void open(ClientGameTestContext context, TestSingleplayerContext world, StringBuilder wrong) {
        Scene.configure(context, config -> config.maxDistantMobs = 40);
        Scene.command(world, "gamemode spectator @a");
        Scene.command(world, "tp @a 0.5 " + (GROUND + 20) + " 250.5 180 8");
        context.waitTicks(100);
        int most = 0;
        for (int i = 0; i < 40; i++) {
            context.waitTick();
            most = Math.max(most, context.computeOnClient(minecraft -> OcclusionQueries.culled()));
        }
        int copies = context.computeOnClient(minecraft -> FarPlayerTracker.get().mobs().shown().size());
        Scene.log("dhhidden: in plain view, " + most + " of " + copies + " skipped at most; "
                + context.computeOnClient(minecraft -> OcclusionQueries.state() + "; far depth: " + FarDepth.state()));
        if (copies < 36) wrong.append(" only ").append(copies).append(" copies in plain view;");
        else if (most > 0) wrong.append(' ').append(most).append(" mobs in plain view skipped;");
    }

    /** The hill's chunks given to Distant Horizons through its API; how many it took. */
    private static int readAgain(ServerLevel level) {
        String api = "com.seibel.distanthorizons.api.", world = api + "interfaces.world.";
        try {
            Object proxy = Class.forName(api + "DhApi$Delayed").getField("worldProxy").get(null);
            Object terrain = Class.forName(api + "DhApi$Delayed").getField("terrainRepo").get(null);
            Method give = Class.forName(api + "interfaces.data.IDhApiTerrainDataRepo")
                    .getMethod("overwriteChunkDataAsync", Class.forName(world + "IDhApiLevelWrapper"), Object[].class);
            Method unwrap = Class.forName(api + "interfaces.IDhApiUnsafeWrapper").getMethod("getWrappedMcObject");
            Field success = Class.forName(api + "objects.DhApiResult").getField("success");
            Iterable<?> levels = (Iterable<?>) Class.forName(world + "IDhApiWorldProxy").getMethod("getAllLoadedLevelWrappers").invoke(proxy);
            int read = 0;
            for (Object wrapper : levels) {
                if (unwrap.invoke(wrapper) != level) continue;
                for (int x = -5; x <= 5; x++) {
                    for (int z = 5; z <= 9; z++) {
                        Object result = give.invoke(terrain, wrapper, new Object[]{level.getChunk(x, z), level});
                        if (success.getBoolean(result)) read++;
                    }
                }
            }
            return read;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("could not hand the hill to Distant Horizons", e);
        }
    }
}
