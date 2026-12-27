package fr.clixmods.livinghorizon.gametest.mixin;

import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Gives a single player world's server back the time for its tasks, its chunks' work first.
 *
 * <p>The game does that work until its next tick, or for one tick's time after a slow one
 * ({@code waitUntilNextTick}), and that time counts from the end of the tick. Fabric's client game tests
 * hold the server's thread just before it, until the client has drawn its frame: on llvmpipe a frame takes
 * longer than a tick, the time is gone once the server gets there, and none of it is done. The chunks round
 * the player were never loaded under a shader pack, a mob summoned there never ticked nor was sent. And a
 * server is paused until its player is in from 1.21.9: with no tick going by, not even its overdue tasks
 * ran, and the world never opened ("Timeout loading world"). Counted here from after the hold instead, as
 * the game would, and no longer than there is something to do. Not on a dedicated server a scenario starts,
 * which none of this was seen on.
 */
@Mixin(MinecraftServer.class)
abstract class ServerTaskTimeMixin {
    /** Nanoseconds of work a tick at most: the tick's worth the game gives it. */
    private static final long BUDGET = 50_000_000L;

    @Shadow
    private boolean mayHaveDelayedTasks;

    @Shadow
    private long delayedTasksMaxNextTickTimeNanos;

    @Shadow
    protected abstract boolean haveTime();

    @Shadow
    protected abstract boolean pollTask();

    @Inject(method = "waitUntilNextTick", at = @At("HEAD"))
    private void livinghorizon$afterTheHold(CallbackInfo info) {
        MinecraftServer server = (MinecraftServer) (Object) this;
        // Set after each tick, paused or not: not yet while the server prepares its levels, held by nothing.
        if (server.isDedicatedServer() || !mayHaveDelayedTasks) return;
        long until = delayedTasksMaxNextTickTimeNanos;
        delayedTasksMaxNextTickTimeNanos = Math.max(until, Util.getNanos() + BUDGET);
        while (haveTime() && pollTask()) {
            // Each call runs one task: the server's own, or one of its levels' chunks.
        }
        delayedTasksMaxNextTickTimeNanos = until;
    }
}
