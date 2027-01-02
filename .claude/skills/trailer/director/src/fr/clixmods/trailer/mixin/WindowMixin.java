package fr.clixmods.trailer.mixin;

import com.mojang.blaze3d.platform.Window;
import fr.clixmods.trailer.Director;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The game draws at the film's size, whatever its window's. */
@Mixin(Window.class)
abstract class WindowMixin {
    @Inject(method = "getWidth", at = @At("HEAD"), cancellable = true)
    private void lhdirector$width(CallbackInfoReturnable<Integer> callback) {
        if (Director.width() > 0) callback.setReturnValue(Director.width());
    }

    @Inject(method = "getHeight", at = @At("HEAD"), cancellable = true)
    private void lhdirector$height(CallbackInfoReturnable<Integer> callback) {
        if (Director.height() > 0) callback.setReturnValue(Director.height());
    }
}
