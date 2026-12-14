package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import fr.clixmods.livinghorizon.track.SeedDraws;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A dedicated server played at night (issue #502: "ghosts/clones of mobs, regardless of distance",
 * on a server, since 0.18): monsters spawn round the player and despawn, the player walks about.
 * On a server the client learns how far mobs are sent. A copy of a mob seen that stays drawn close
 * to the player for seconds, while its mob is not sent, is a ghost: the real one is gone or elsewhere.
 */
public final class ServerGhostsScenario implements Scenario {
    /** Blocks across from the player within which a copy is looked at. */
    private static final double CLOSE = 64;
    /** Looks a copy must be seen in, a second apart, to be a ghost. */
    private static final int KEPT = 6;

    @Override
    public String name() {
        return "serverghosts";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.renderDistance().set(8));
        Scene.configure(context, config -> {
            config.onlyOverTerrain = false;
            config.hideOccludedMobs = false;
        });
        Map<UUID, Integer> streak = new HashMap<>();
        List<String> ghosts = new ArrayList<>();
        try (TestDedicatedServerContext server = context.worldBuilder()
                .setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("living horizon"))
                .createServer()) {
            server.runOnServer(minecraft -> minecraft.getPlayerList().setViewDistance(8));
            try (var connection = server.connect()) {
                server.runCommand("gamemode creative @a");
                server.runCommand("time set midnight");
                server.runCommand("weather clear");
                context.waitTicks(200);
                // Walks about: out and back along x, a few blocks a second, as a player on foot.
                int x = 0;
                for (int second = 0; second < 150; second++) {
                    x += second < 75 ? 6 : -6;
                    server.runCommand("execute as @a at @s run tp @s " + x + " ~ 0");
                    server.runCommand("execute as @a at @s run spreadplayers " + x + " 0 0 1 false @s");
                    context.waitTicks(20);
                    look(context, second, streak, ghosts);
                }
                context.takeScreenshot("serverghosts-end");
            }
        }
        Scene.log("serverghosts ghosts: " + ghosts.size());
        if (!ghosts.isEmpty()) throw new AssertionError(ghosts.size() + " ghost copies: " + String.join("; ", ghosts));
    }

    private static void look(ClientGameTestContext context, int second, Map<UUID, Integer> streak, List<String> ghosts) {
        context.runOnClient(minecraft -> {
            MobMemory memory = FarPlayerTracker.get().mobs();
            Set<UUID> sent = new HashSet<>();
            for (Entity entity : memory.live()) sent.add(entity.getUUID());
            Set<UUID> here = new HashSet<>();
            int close = 0;
            for (MobMemory.Remembered mob : memory.shown()) {
                Entity puppet = mob.puppet();
                if (puppet == null || memory.handingOver(mob) || SeedDraws.foreseen(mob.id()) || sent.contains(mob.id())) continue;
                double across = Math.hypot(puppet.getX() - minecraft.player.getX(), puppet.getZ() - minecraft.player.getZ());
                if (across > CLOSE) continue;
                close++;
                here.add(mob.id());
                int seen = streak.merge(mob.id(), 1, Integer::sum);
                if (seen == KEPT) {
                    String line = String.format("t=%ds %s %s at %.0f blocks, %s, reach %s", second,
                            EntityType.getKey(puppet.getType()), mob.fromPack() ? "shared by the server" : "seen",
                            across, mob.id(), memory.reach());
                    ghosts.add(line);
                    Scene.log("serverghosts ghost " + line);
                }
            }
            streak.keySet().retainAll(here);
            if (second % 10 == 0) {
                Scene.log(String.format("serverghosts t=%ds player x=%.0f: sent %d, copies drawn %d, copies within %.0f blocks %d, reach %s",
                        second, minecraft.player.getX(), sent.size(), memory.shown().size(), CLOSE, close, memory.reach()));
            }
        });
    }
}
