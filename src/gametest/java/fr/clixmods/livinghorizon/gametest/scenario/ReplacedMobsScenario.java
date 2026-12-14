package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.debug.DebugMarks;
import fr.clixmods.livinghorizon.debug.DebugMarks.Mark;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.Puppets;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

/**
 * A mod that replaces the game's pigs with pigs of its own (issue #502): on Forge and NeoForge it
 * cancels the pig's arrival in the client's world, after this mod was told of it, and the pig
 * never leaves since it never came. Such a pig must never be drawn: not far away where the real
 * one stands, not after <i>Forget All</i>.
 */
public final class ReplacedMobsScenario implements Scenario {
    @Override
    public String name() {
        return "replacedmobs";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.renderDistance().set(12));
        Scene.configure(context, config -> {
            config.hideOccludedMobs = false;
            config.onlyOverTerrain = false;
            config.debugHud = true;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            // The mob memory opens on the first ticks with a player, and empties what it was told before.
            context.waitTicks(40);
            Entity[] cancelled = new Entity[1];
            // Told it arrives, as the loader's join event does, then never added to the world.
            context.runOnClient(minecraft -> {
                Entity pig = Puppets.create(EntityType.PIG, minecraft.level);
                pig.setPos(0, minecraft.player.getY(), 150);
                FarPlayerTracker.get().mobs().onLoad(pig);
                cancelled[0] = pig;
            });
            context.waitTicks(40);
            check(context, cancelled[0], "arrival cancelled");
            context.runOnClient(minecraft -> FarPlayerTracker.get().mobs().forgetAll());
            context.waitTicks(40);
            context.takeScreenshot("replacedmobs-after-forget");
            check(context, cancelled[0], "after Forget All");
        }
    }

    private static void check(ClientGameTestContext context, Entity pig, String step) {
        context.runOnClient(minecraft -> {
            boolean kept = FarPlayerTracker.get().mobs().live().contains(pig);
            int drawn = DebugMarks.count(Mark.LIVE);
            Scene.log("replacedmobs " + step + ": kept as sent " + kept + ", real mobs drawn by the mod " + drawn);
            if (kept || drawn > 0) {
                throw new AssertionError("a pig that never joined the world is " + (kept ? "kept as sent" : "")
                        + (drawn > 0 ? ", drawn far away" : "") + " (" + step + ")");
            }
        });
    }
}
