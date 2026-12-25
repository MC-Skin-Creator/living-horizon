package fr.clixmods.trailer.mixin;

import com.mojang.blaze3d.platform.FramerateLimitTracker;
import fr.clixmods.trailer.Director;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No limit while filming; a low one while waiting, so as to leave the computer to its user. */
@Mixin(FramerateLimitTracker.class)
abstract class FramerateLimitMixin {
    @Inject(method = "getFramerateLimit", at = @At("HEAD"), cancellable = true)
    private void lhdirector$limit(CallbackInfoReturnable<Integer> callback) {
        callback.setReturnValue(Director.framerateLimit());
    }
}
