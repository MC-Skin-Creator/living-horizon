package fr.clixmods.trailer.mixin;

import fr.clixmods.trailer.Director;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

/** The server ticks when the film's time says so; the client waits for it to be done. */
@Mixin(MinecraftServer.class)
abstract class ServerMixin {
    @Inject(method = "tickServer", at = @At("HEAD"))
    private void lhdirector$beforeTick(BooleanSupplier haveTime, CallbackInfo callback) {
        Director.serverTick((MinecraftServer) (Object) this);
    }

    @Inject(method = "waitUntilNextTick", at = @At("HEAD"))
    private void lhdirector$ticked(CallbackInfo callback) {
        Director.serverWaits((MinecraftServer) (Object) this);
    }
}
