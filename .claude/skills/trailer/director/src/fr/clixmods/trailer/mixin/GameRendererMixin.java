package fr.clixmods.trailer.mixin;

import fr.clixmods.trailer.Director;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The picture is read once the world is drawn, before the interface: a toast or "Saving" never shows in it. */
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/fog/FogRenderer;endFrame()V"))
    private void lhdirector$worldDrawn(CallbackInfo callback) {
        Director.worldDrawn();
    }
}
