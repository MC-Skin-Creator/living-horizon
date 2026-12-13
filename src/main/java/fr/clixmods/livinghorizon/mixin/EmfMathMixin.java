package fr.clixmods.livinghorizon.mixin;

import fr.clixmods.livinghorizon.compat.mob.CreatureCompats;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Entity Model Features' {@code is_riding}, which its packs read from the entity: true for a
 * figure the mod draws seated (a player who logged off sitting on the ground or on its mount),
 * whose entity rides nothing and says so. Only EMF's own answer changes; the entity never claims a
 * vehicle, since other mods walk a passenger's vehicles and found none (a crash in
 * {@code getRootVehicle}). Entity Model Features is optional: without it, this mixin applies to
 * nothing.
 */
@Pseudo
@Mixin(targets = "traben.entity_model_features.models.animation.math.EMFMath", remap = false)
abstract class EmfMathMixin {
    @Inject(method = "isRiding", at = @At("HEAD"), cancellable = true, require = 0)
    private static void livinghorizon$drawnSeated(CallbackInfoReturnable<Boolean> cir) {
        if (CreatureCompats.animatesSeated()) cir.setReturnValue(true);
    }
}
