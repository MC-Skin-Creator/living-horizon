package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.compat.terrain.depth.FarDepth;
import fr.clixmods.livinghorizon.compat.terrain.depth.OcclusionQueries;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.platform.Platform;
import fr.clixmods.livinghorizon.render.GhostRenderer;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Skip Hidden Mobs behind a hill of Distant Horizons' own terrain, past the render distance, with a
 * few mobs and with hundreds (`--sodium --with distanthorizons`): every one of them is skipped, and
 * stays so from one frame to the next, however many wait for an answer of the GPU. Seen from
 * the other side, with nothing in the way, none of them is. The same holds while the camera turns
 * away and back fast, and while the player moves along the hill. Mobs in plain view that the server
 * stops sending do not blink as their copies take over.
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
            config.impostors = Simplification.OFF;
            config.hideOccludedMobs = true;
            config.optOcclusionQueries = true;
            config.maxDistantMobs = FarConfig.UNLIMITED_MOBS;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            build(context, world);
            StringBuilder wrong = new StringBuilder();
            for (int most : new int[]{40, 400, ROWS * EACH}) check(context, most, wrong);
            Scene.configure(context, config -> config.maxDistantMobs = 400);
            context.waitTicks(60);
            drawnWhile(context, "turning fast", wrong, i -> turn(context, 0, i));
            context.waitTicks(20);
            Scene.command(world, "gamemode spectator @a");
            context.waitTicks(20);
            drawnWhile(context, "moving along the hill", wrong, i -> strafe(context, i));
            open(context, world, wrong);
            hiddenWhileTurning(context, wrong);
            // No longer sent as soon as they come, then once they have stood there for a while.
            takingOver(context, world, true, wrong);
            takingOver(context, world, false, wrong);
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

    /** Every mob is behind the hill, whatever the camera does: none may be drawn. */
    private static void drawnWhile(ClientGameTestContext context, String what, StringBuilder wrong, java.util.function.IntConsumer move) {
        long[] before = counted(context);
        for (int i = 0; i < 120; i++) {
            move.accept(i);
            context.waitTick();
        }
        long[] after = counted(context);
        long looked = after[0] - before[0], drawn = looked - (after[1] - before[1]);
        Scene.log("dhhidden: " + what + ", " + drawn + " mobs drawn of " + looked + " looked at behind the hill, over "
                + (after[2] - before[2]) + " frames");
        if (looked == 0) wrong.append(" no mob looked at while ").append(what).append(';');
        else if (drawn > 0) wrong.append(' ').append(drawn).append(" hidden mobs drawn while ").append(what).append(';');
    }

    /** In plain view, turned away from and back to: the mobs seen before are there at once. */
    private static void hiddenWhileTurning(ClientGameTestContext context, StringBuilder wrong) {
        long[] before = counted(context);
        for (int i = 0; i < 120; i++) {
            turn(context, 180, i);
            context.waitTick();
        }
        long[] after = counted(context);
        Scene.log("dhhidden: turning fast in plain view, " + (after[1] - before[1]) + " mobs skipped of " + (after[0] - before[0]) + " looked at");
        if (after[1] > before[1]) wrong.append(' ').append(after[1] - before[1]).append(" mobs in plain view skipped while turning;");
    }

    /** Cows the game draws, then no longer sent, the render distance cut: their copies show from the first frame. */
    private static void takingOver(ClientGameTestContext context, TestSingleplayerContext world, boolean soon, StringBuilder wrong) {
        Scene.configure(context, config -> config.maxDistantMobs = 400);
        context.runOnClient(minecraft -> minecraft.options.renderDistance().set(10));
        Scene.command(world, "tp @a 0.5 " + (GROUND + 30) + " 190.5 180 25");
        // A slow machine's server is minutes behind by now: it sends them once it caught up.
        if (soon) context.waitFor(minecraft -> sent(minecraft) >= ROWS * EACH / 2, 6000);
        else context.waitTicks(100);
        int real = context.computeOnClient(minecraft -> sent(minecraft));
        long[] before = counted(context);
        context.runOnClient(minecraft -> minecraft.options.renderDistance().set(2));
        context.waitTicks(40);
        long[] after = counted(context);
        int dropped = real - context.computeOnClient(minecraft -> sent(minecraft));
        Scene.log("dhhidden: " + dropped + " of " + real + " cows in plain view no longer sent, " + (after[1] - before[1])
                + " mobs skipped (" + (after[3] - before[3]) + " blinked) of " + (after[0] - before[0]) + " looked at as their copies took over");
        if (dropped < 50 || after[0] == before[0]) wrong.append(" only ").append(dropped).append(" cows stopped being sent;");
        else if (after[3] > before[3]) wrong.append(' ').append(after[3] - before[3]).append(" copies blinked as they took over from mobs in plain view;");
    }

    private static int sent(net.minecraft.client.Minecraft minecraft) {
        int cows = 0;
        for (var entity : minecraft.level.entitiesForRendering()) {
            if (entity.getType() == EntityType.COW) cows++;
        }
        return cows;
    }

    /** Mobs looked at, mobs hidden, frames drawn and mobs that blinked, so far. */
    private static long[] counted(ClientGameTestContext context) {
        return context.computeOnClient(minecraft -> new long[]{OcclusionQueries.everLookedAt, OcclusionQueries.everHidden, OcclusionQueries.frame(),
                GhostRenderer.blinked});
    }

    /** Away in three ticks, long enough for every answer to go stale, back in three, and a short stop. */
    private static void turn(ClientGameTestContext context, float front, int tick) {
        int at = tick % 24;
        float turned = at < 3 ? 40 * (at + 1) : at < 15 ? 120 : at < 18 ? 40 * (17 - at) : 0;
        context.runOnClient(minecraft -> minecraft.player.setYRot(front + turned));
    }

    /** To and fro along the hill, a block a tick, the mobs behind it all the way. */
    private static void strafe(ClientGameTestContext context, int tick) {
        int at = (tick + 20) % 80;
        double x = at < 40 ? at - 20 : 60 - at;
        context.runOnClient(minecraft -> minecraft.player.setPos(x + 0.5, GROUND + 6, 0.5));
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
