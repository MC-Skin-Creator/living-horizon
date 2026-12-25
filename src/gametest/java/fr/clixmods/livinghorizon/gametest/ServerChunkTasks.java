package fr.clixmods.livinghorizon.gametest;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * The chunk work of a single player world's server, done at the end of each of its ticks.
 *
 * <p>The game gives that work the time left until its next tick, or one tick's worth after a slow one
 * ({@code MinecraftServer.waitUntilNextTick}). Fabric's client game tests hold the server's thread just
 * before it, until the client has drawn its frame, and that time is counted from the end of the tick:
 * under a shader pack on llvmpipe a frame takes longer than a tick, the time is gone once the server gets
 * there, and its chunks' work never runs. The player's chunk tickets are added by that work, a few at a
 * time ({@code DistanceManager}'s ticket throttler): the chunks round the player were never loaded, a mob
 * summoned there never ticked nor was sent, and the scenario looking for it saw an empty field. Done here
 * instead, as the game would right after the tick, for one tick's time at most. Not on a dedicated server a
 * scenario starts, which none of this was seen on: liveflicker, run once with its work done there too, ended
 * on "Network synchronizer in invalid state", and passed without.
 *
 * <p>A paused server has no such end of tick, and may be paused as its world opens: the chunks of the
 * spawn then waited for good ("Timeout loading world", now and then on 1.21.11). The client's tick hands
 * it the same work, as a task, which a paused server still runs.
 */
final class ServerChunkTasks {
    /** Nanoseconds of chunk work a tick at most: the tick's worth the game gives it. */
    private static final long BUDGET = 50_000_000L;

    private static boolean registered;

    /** Whether the server went through a tick since the client last looked. */
    private static volatile boolean ticked;

    private ServerChunkTasks() {
    }

    static void register() {
        if (registered) return;
        registered = true;
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.isDedicatedServer()) return;
            ticked = true;
            work(server);
        });
        ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
            MinecraftServer server = minecraft.getSingleplayerServer();
            if (server != null && !ticked) server.execute(() -> work(server));
            ticked = false;
        });
    }

    private static void work(MinecraftServer server) {
        long end = System.nanoTime() + BUDGET;
        for (ServerLevel level : server.getAllLevels()) {
            while (System.nanoTime() < end && level.getChunkSource().pollTask()) {
                // Each call runs one task, or the ticket and distance updates waiting.
            }
        }
    }
}
