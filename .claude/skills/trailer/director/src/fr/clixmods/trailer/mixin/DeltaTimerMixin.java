package fr.clixmods.trailer.mixin;

import fr.clixmods.trailer.Clock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The game counts whole milliseconds, 16 or 17 for a frame at 60: every move would tremble. Counted in nanoseconds here. */
@Mixin(targets = "net.minecraft.client.DeltaTracker$Timer")
abstract class DeltaTimerMixin {
    @Shadow
    private float deltaTicks;
    @Shadow
    private float deltaTickResidual;
    @Shadow
    private float realtimeDeltaTicks;
    @Shadow
    private long lastMs;
    @Shadow
    private long lastUiMs;
    @Unique
    private long lhdirector$last = Long.MIN_VALUE;
    @Unique
    private double lhdirector$residual;

    @Inject(method = "advanceGameTime", at = @At("HEAD"), cancellable = true)
    private void lhdirector$exact(long currentMs, CallbackInfoReturnable<Integer> callback) {
        long now = Clock.nanos();
        if (!Clock.rolling()) {
            lhdirector$last = Long.MIN_VALUE;
            return;
        }
        if (lhdirector$last == Long.MIN_VALUE) {
            lhdirector$last = now;
            lhdirector$residual = deltaTickResidual;
        }
        double ticks = (now - lhdirector$last) / 50_000_000.0;
        lhdirector$last = now;
        lastMs = currentMs;
        deltaTicks = (float) ticks;
        lhdirector$residual += ticks;
        // A third of a tick three times is a tick, whatever the last bit says.
        int whole = (int) Math.floor(lhdirector$residual + 1e-6);
        lhdirector$residual = Math.max(0, lhdirector$residual - whole);
        deltaTickResidual = (float) lhdirector$residual;
        callback.setReturnValue(whole);
    }

    @Inject(method = "advanceRealTime", at = @At("HEAD"), cancellable = true)
    private void lhdirector$exactRealTime(long currentMs, CallbackInfo callback) {
        if (!Clock.rolling()) return;
        realtimeDeltaTicks = deltaTicks;
        lastUiMs = currentMs;
        callback.cancel();
    }
}
