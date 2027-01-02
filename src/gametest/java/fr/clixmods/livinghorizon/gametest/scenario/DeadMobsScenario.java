package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * A mob gone in front of the player leaves no copy behind (issue #524). The server's last word on
 * the mobs, a few seconds old, still has it where it stood before: read again, it brought a
 * standing copy back for a moment. Several rounds, since that depends on when the mob goes between
 * two of the server's words. In each, six mobs go at once: dead with its animation, or taken away
 * at once, as a mod that turns the dead into ragdolls does; close by, at 16 blocks
 * (issue #590), or farther than the 32 blocks a mob gone is known at on any server.
 */
public final class DeadMobsScenario implements Scenario {
    private static final int ROUNDS = 5;
    /** Ticks between two of the server's words on the mobs, and the second a client takes to read one. */
    private static final int WATCHED = 130;
    private static final Map<String, String> CASES = Map.of(
            "minecraft:pig", "killed close by", "minecraft:cow", "taken away close by",
            "minecraft:wolf", "killed at 16 blocks", "minecraft:cat", "taken away at 16 blocks",
            "minecraft:sheep", "killed at 45 blocks", "minecraft:goat", "taken away at 45 blocks");

    @Override
    public String name() {
        return "deadmobs";
    }

    @Override
    public void run(ClientGameTestContext context) {
        Scene.configure(context, config -> {
            config.onlyOverTerrain = false;
            config.hideOccludedMobs = false;
        });
        List<String> ghosts = new ArrayList<>();
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            for (int round = 0; round < ROUNDS; round++) round(context, world, round, ghosts);
        }
        if (!ghosts.isEmpty()) throw new AssertionError("copies of mobs gone: " + String.join("; ", ghosts));
    }

    private void round(ClientGameTestContext context, TestSingleplayerContext world, int round, List<String> ghosts) {
        Scene.summon(world, "pig", -3, 8, 90);
        Scene.summon(world, "cow", 0, 8, 90);
        Scene.summon(world, "wolf", 5, 16, 90);
        Scene.summon(world, "cat", -6, 16, 90);
        Scene.summon(world, "sheep", -6, 45, 90);
        Scene.summon(world, "goat", 0, 45, 90);
        // Long enough for the server to share them, at another moment between two words each round.
        context.waitTicks(110 + round * 20);
        // They moved since: where the server last said they were is no longer where they go.
        Scene.command(world, "execute as @e[type=!player] at @s run tp @s ~2 ~ ~");
        context.waitTicks(5);
        int live = context.computeOnClient(minecraft -> FarPlayerTracker.get().mobs().live().size());
        if (live < CASES.size()) throw new AssertionError("only " + live + " of the mobs were sent");
        Scene.command(world, "kill @e[type=pig]");
        Scene.command(world, "kill @e[type=wolf]");
        Scene.command(world, "kill @e[type=sheep]");
        world.getServer().runOnServer(server -> {
            List<Entity> taken = new ArrayList<>();
            for (Entity entity : server.overworld().getAllEntities()) {
                EntityType<?> type = entity.getType();
                if (type == EntityType.COW || type == EntityType.CAT || type == EntityType.GOAT) taken.add(entity);
            }
            taken.forEach(Entity::discard);
        });
        Map<String, Integer> seen = new TreeMap<>();
        for (int tick = 0; tick < WATCHED; tick++) {
            context.waitTick();
            for (String type : copies(context)) {
                if (seen.merge(type, 1, Integer::sum) == 1 && ghosts.isEmpty() && seen.size() == 1) {
                    Scene.screenshot(context, this, "ghost");
                }
            }
        }
        Scene.log("deadmobs round " + round + ": ticks a copy was drawn " + seen);
        seen.forEach((type, ticks) -> ghosts.add(CASES.get(type) + ", round " + round + ", " + ticks + " ticks"));
    }

    /** The kinds a copy is drawn of. */
    private static List<String> copies(ClientGameTestContext context) {
        return context.computeOnClient(minecraft -> {
            List<String> types = new ArrayList<>();
            for (MobMemory.Remembered mob : FarPlayerTracker.get().mobs().shown()) {
                if (CASES.containsKey(mob.type()) && mob.puppet() != null) types.add(mob.type());
            }
            return types;
        });
    }
}
