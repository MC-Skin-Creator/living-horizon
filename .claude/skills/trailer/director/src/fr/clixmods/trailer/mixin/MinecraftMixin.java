package fr.clixmods.trailer.mixin;

import fr.clixmods.trailer.Director;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Before each frame the take sets the time and the camera; once drawn, the frame is read. */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Inject(method = "runTick", at = @At("HEAD"))
    private void lhdirector$beforeFrame(boolean advanceGameTime, CallbackInfo callback) {
        Director.beforeFrame();
    }

    @Inject(method = "renderFrame", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;render()V", shift = At.Shift.AFTER))
    private void lhdirector$afterRender(boolean advanceGameTime, CallbackInfo callback) {
        Director.afterRender();
    }

    /** Nobody looks at the game's window: it must not pause for it. */
    @Inject(method = "pauseIfInactive", at = @At("HEAD"), cancellable = true)
    private void lhdirector$neverPause(CallbackInfo callback) {
        callback.cancel();
    }
}
