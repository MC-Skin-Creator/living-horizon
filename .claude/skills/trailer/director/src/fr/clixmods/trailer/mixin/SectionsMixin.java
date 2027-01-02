package fr.clixmods.trailer.mixin;

import fr.clixmods.trailer.Director;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A piece of the game's own terrain comes in or goes, as the camera enters another chunk: for a frame Voxy
 * draws it no more and Sodium not yet, and one sees the caves through the hole.
 */
@Mixin(value = RenderSectionManager.class, remap = false)
abstract class SectionsMixin {
    @Inject(method = "updateSectionInfo", at = @At("RETURN"))
    private void lhdirector$changed(CallbackInfoReturnable<Integer> info) {
        if (info.getReturnValueI() != 0) Director.unsettled();
    }
}
