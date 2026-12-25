package fr.clixmods.trailer.mixin;

import fr.clixmods.trailer.Director;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No interface, nor the outline of the block looked at. */
@Mixin(Hud.class)
abstract class HudMixin {
    @Shadow
    private boolean isHidden;

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void lhdirector$hide(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo callback) {
        isHidden = Director.hudHidden();
    }
}
