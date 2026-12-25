package fr.clixmods.trailer.mixin;

import fr.clixmods.trailer.Clock;
import fr.clixmods.trailer.Director;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Iris times its frames with the computer's clock: the water, the clouds and the exposure would race. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.SystemTimeUniforms$Timer", remap = false)
abstract class IrisTimerMixin {
    @Shadow(remap = false)
    private float frameTimeCounter;

    @ModifyVariable(method = "beginFrame", at = @At("HEAD"), argsOnly = true, remap = false)
    private long lhdirector$filmTime(long started) {
        return Clock.computerNanos();
    }

    /** A take may name the hour its clouds and its water start from: filmed twice, they match. */
    @Inject(method = "beginFrame", at = @At("TAIL"), remap = false)
    private void lhdirector$takeTime(CallbackInfo info) {
        double time = Director.shaderTime();
        if (!Double.isNaN(time)) frameTimeCounter = (float) time;
    }
}
