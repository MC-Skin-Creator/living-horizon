package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.compat.terrain.world.FarWorld;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.platform.Platform;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Voxy closing its world while the player stays in theirs (`--sodium --with voxy`): {@code /voxy reload},
 * as its *Enable Voxy* switch does. Voxy waits, on the game's thread and with no time limit, for every
 * section of its world to be let go, and the mod's readers keep some between two reads: the game froze
 * for good. A game that freezes is ended after a while, saying so.
 */
public final class VoxyReloadScenario implements Scenario {
    private static final int GROUND = -61;
    private static final long FROZEN_MILLIS = 60_000;
    private static final int ANSWERED_WITHIN = 1200;

    @Override
    public String name() {
        return "voxyreload";
    }

    @Override
    public void run(ClientGameTestContext context) {
        if (!Platform.isModLoaded("voxy")) {
            Scene.log("voxyreload skipped: Voxy is not installed (run.sh voxyreload --sodium --with voxy)");
            return;
        }
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.verdict(this, () -> reload(context, world));
        }
    }

    private static void reload(ClientGameTestContext context, TestSingleplayerContext world) {
        // Voxy takes the chunks left behind in.
        Scene.command(world, "tp @a 0.5 ~ -400 0 1");
        context.waitTicks(200);
        read(context, "before", 0);
        for (int round = 1; round <= 3; round++) {
            Thread watch = watch();
            context.runOnClient(minecraft -> minecraft.player.connection.sendCommand("voxy reload"));
            context.waitTicks(20);
            watch.interrupt();
            // Another column of the same chunk: one read before is remembered, and not asked of Voxy again.
            read(context, "after reload " + round, round);
        }
    }

    /** The far world's ground, from Voxy, read until it answers: a world just opened has nothing for a moment. */
    private static void read(ClientGameTestContext context, String when, int x) {
        Optional<FarWorld.Surface> found = Optional.empty();
        int waited = 0;
        while (found.isEmpty() && waited < ANSWERED_WITHIN) {
            CompletableFuture<FarWorld.Surface[]> answer = FarWorld.fresh(new int[]{x}, new int[]{0});
            while (!answer.isDone() && waited++ < ANSWERED_WITHIN) context.waitTick();
            found = Optional.ofNullable(answer.getNow(new FarWorld.Surface[1])[0]);
            context.waitTick();
            waited++;
        }
        Scene.log("voxyreload ground " + when + ": " + found + " in " + waited + " ticks, "
                + context.computeOnClient(minecraft -> FarWorld.status()));
        if (found.isEmpty() || found.get().y() != GROUND) throw new AssertionError("voxyreload: ground " + when + " is " + found);
    }

    /** Ends a game that no longer answers: a frozen one would hold the tests for good. */
    private static Thread watch() {
        Thread watch = new Thread(() -> {
            try {
                Thread.sleep(FROZEN_MILLIS);
            } catch (InterruptedException e) {
                return;
            }
            StringBuilder where = new StringBuilder();
            Thread.getAllStackTraces().forEach((thread, stack) -> {
                if (!thread.getName().equals("Render thread")) return;
                for (int i = 0; i < Math.min(8, stack.length); i++) where.append(" < ").append(stack[i]);
            });
            Scene.log("scenario voxyreload failed: the game froze as Voxy closed its world" + where);
            Runtime.getRuntime().halt(1);
        }, "voxyreload watch");
        watch.setDaemon(true);
        watch.start();
        return watch;
    }
}
