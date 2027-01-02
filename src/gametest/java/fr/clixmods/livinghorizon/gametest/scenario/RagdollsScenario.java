package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.debug.DebugMarks;
import fr.clixmods.livinghorizon.debug.DebugMarks.Mark;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * A mob killed with Ragdollified installed, its body already on the ground: the mob itself, dead for
 * a second more, is not drawn by anyone (issue #590). The game's "Entity Distance" is at 50 %: past
 * 22 blocks a wolf, past 33 a sheep, it is the mod that draws the mobs the server sends. In single
 * player, then on a server. Checks nothing without the mod:
 * {@code LH_NODE=26.3.x run.sh ragdolls --with ragdollified,zarith}.
 */
public final class RagdollsScenario implements Scenario {
    private static final String[] KINDS = {"sheep", "wolf"};
    private static final int[] DISTANCES = {10, 16, 24, 30, 40};
    /** Ticks a body is given to come: until then the dead mob is drawn as ever. */
    private static final int BODY = 6;
    /** The tick of the picture: bodies down, the dead mobs still sent. */
    private static final int SHOT = 12;
    /** Ticks watched: the dead mob's last second, and two of the server's words on the mobs. */
    private static final int WATCHED = 130;

    @Override
    public String name() {
        return "ragdolls";
    }

    @Override
    public void run(ClientGameTestContext context) {
        if (!FabricLoader.getInstance().isModLoaded("ragdollified")) {
            Scene.log("ragdolls: Ragdollified is not there, nothing checked");
            return;
        }
        context.runOnClient(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.entityDistanceScaling().set(0.5);
        });
        Scene.configure(context, config -> {
            config.onlyOverTerrain = false;
            config.hideOccludedMobs = false;
            config.debugHud = true;
        });
        List<String> standing = new ArrayList<>();
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            round(context, "single player", command -> Scene.command(world, command), standing);
        }
        try (TestDedicatedServerContext server = context.worldBuilder().setUseConsistentSettings(true).createServer()) {
            try (var connection = server.connect()) {
                server.runCommand("tp @a 0 -60 0 0 0");
                context.waitTicks(100);
                round(context, "server", server::runCommand, standing);
            }
        }
        if (!standing.isEmpty()) throw new AssertionError("dead mobs drawn beside their body: " + String.join("; ", standing));
    }

    /** A sheep and a wolf at each distance, side by side, all killed at once by the player. */
    private void round(ClientGameTestContext context, String where, Consumer<String> command, List<String> standing) {
        for (int i = 0; i < DISTANCES.length; i++) {
            for (int kind = 0; kind < KINDS.length; kind++) {
                command.accept("summon " + KINDS[kind] + " " + (i * 2 - 4 + kind) + " -60 " + DISTANCES[i]
                        + " {NoAI:1b,Silent:1b,Rotation:[90f,0f]}");
            }
        }
        context.waitTicks(120);
        int[] alive = drawn(context);
        Scene.log("ragdolls " + where + ": alive, " + said(alive));
        int mobs = KINDS.length * DISTANCES.length;
        if (alive[0] + alive[1] != mobs || alive[1] == 0) throw new AssertionError(where + ": alive, " + said(alive) + " of " + mobs);
        for (String kind : KINDS) {
            command.accept("execute as @e[type=" + kind + "] run damage @s 100 minecraft:player_attack by @p");
        }
        for (int tick = 0; tick < WATCHED; tick++) {
            context.waitTick();
            if (tick == SHOT) Scene.screenshot(context, this, where.replace(' ', '-'));
            int[] dead = drawn(context);
            if (dead[0] + dead[1] + dead[2] == 0) continue;
            Scene.log("ragdolls " + where + ": dead for " + tick + " ticks, " + said(dead));
            if (tick >= BODY) standing.add(where + ", tick " + tick + ": " + said(dead));
        }
    }

    private static String said(int[] drawn) {
        return drawn[0] + " drawn by the game, " + drawn[1] + " by the mod, " + drawn[2] + " copies";
    }

    /** How many were drawn in the last frame by the game, by the mod, and as copies. */
    private static int[] drawn(ClientGameTestContext context) {
        return context.computeOnClient(minecraft -> {
            int copies = 0;
            for (MobMemory.Remembered mob : FarPlayerTracker.get().mobs().shown()) if (mob.puppet() != null) copies++;
            return new int[]{DebugMarks.count(Mark.GAME), DebugMarks.count(Mark.LIVE), copies};
        });
    }
}
