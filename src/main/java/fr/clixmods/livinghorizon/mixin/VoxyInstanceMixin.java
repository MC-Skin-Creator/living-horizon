package fr.clixmods.livinghorizon.mixin;

import fr.clixmods.livinghorizon.compat.terrain.world.FarWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets go of what the mod holds of Voxy's world before Voxy closes it ({@link FarWorld#closing()}):
 * {@code VoxyInstance} from 0.2, {@code VoxelCore} in 0.1. Voxy is optional: without it, this mixin
 * applies to nothing.
 */
@Pseudo
@Mixin(targets = {"me.cortex.voxy.commonImpl.VoxyInstance", "me.cortex.voxy.client.core.VoxelCore"}, remap = false)
abstract class VoxyInstanceMixin {
    @Inject(method = "shutdown", at = @At("HEAD"), require = 0)
    private void livinghorizon$letGo(CallbackInfo ci) {
        FarWorld.closing();
    }
}
