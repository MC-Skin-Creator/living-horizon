package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.gametest.OtherPlayer;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayer;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Another player who dies in front of this one leaves no standing copy while they look at the death
 * screen, close by or 45 blocks away: the server still lists them, where they died, until they
 * respawn, and goes on without their figure, which the game takes away after a second. Once back,
 * they are shared again.
 */
public final class DeadPlayersScenario implements Scenario {
    @Override
    public String name() {
        return "deadplayers";
    }

    @Override
    public void run(ClientGameTestContext context) {
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            StringBuilder wrong = new StringBuilder();
            for (int blocks : new int[]{8, 45}) die(context, world, blocks, wrong);
            if (!wrong.isEmpty()) throw new AssertionError("deadplayers:" + wrong);
        }
    }

    private void die(ClientGameTestContext context, TestSingleplayerContext world, int blocks, StringBuilder wrong) {
        String name = "Fallen" + blocks;
        OtherPlayer other = OtherPlayer.join(world, name, 0.5, -60, blocks + 0.5);
        Scene.command(world, "gamemode survival " + name);
        OtherPlayer.wait(context, world, 40, other);
        if (!context.computeOnClient(minecraft -> far(other) != null && far(other).source() == FarPlayer.Source.LIVE)) {
            throw new AssertionError("deadplayers: the other player is not sent, " + blocks + " blocks away");
        }
        other.die(world);
        int copy = 0;
        for (int i = 0; i < 100; i++) {
            OtherPlayer.wait(context, world, 1, other);
            boolean shown = context.computeOnClient(minecraft -> far(other) != null && far(other).showsPuppet(FarConfig.get()));
            if (shown && copy++ == 0) Scene.screenshot(context, this, "copy-" + blocks);
        }
        boolean gone = context.computeOnClient(minecraft -> minecraft.level.getPlayerByUUID(other.id) == null);
        Scene.log("deadplayers " + blocks + " blocks away: figure gone " + gone + ", ticks a copy was shown " + copy);
        if (!gone) wrong.append(" the dead player is still sent;");
        if (copy > 0) wrong.append(" a copy for ").append(copy).append(" ticks, ").append(blocks).append(" blocks away;");

        other.respawn(world);
        OtherPlayer.wait(context, world, 20, other);
        boolean shared = context.computeOnClient(minecraft -> FarPlayerTracker.get().shared().read(name) != null);
        Scene.log("deadplayers respawned, shared again " + shared);
        if (!shared) wrong.append(" not shared again once respawned;");
        other.leave(world);
        context.waitTicks(20);
    }

    private static FarPlayer far(OtherPlayer other) {
        return FarPlayerTracker.get().player(other.id);
    }
}
