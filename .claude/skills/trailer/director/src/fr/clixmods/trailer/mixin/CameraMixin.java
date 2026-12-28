package fr.clixmods.trailer.mixin;

import fr.clixmods.trailer.Director;
import fr.clixmods.trailer.Pose;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The camera stands where the shot says, whatever the player does. */
@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow
    @Final
    private Quaternionf rotation;
    @Shadow
    @Final
    private Vector3f forwards;
    @Shadow
    @Final
    private Vector3f up;
    @Shadow
    @Final
    private Vector3f left;

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Camera;alignWithEntity(F)V", shift = At.Shift.AFTER))
    private void lhdirector$place(DeltaTracker deltaTracker, CallbackInfo callback) {
        Pose pose = Director.pose();
        if (pose == null) return;
        setRotation((float) pose.yaw(), (float) pose.pitch());
        setPosition(pose.x(), pose.y(), pose.z());
        if (pose.roll() == 0) return;
        rotation.rotateZ((float) Math.toRadians(pose.roll()));
        forwards.set(0, 0, -1).rotate(rotation);
        up.set(0, 1, 0).rotate(rotation);
        left.set(-1, 0, 0).rotate(rotation);
    }

    @ModifyConstant(method = "update", constant = @Constant(floatValue = Camera.PROJECTION_Z_NEAR))
    private float lhdirector$near(float near) {
        return Director.near(near);
    }

    @Inject(method = "calculateFov", at = @At("HEAD"), cancellable = true)
    private void lhdirector$zoom(float partialTicks, CallbackInfoReturnable<Float> callback) {
        Pose pose = Director.pose();
        if (pose != null) callback.setReturnValue((float) pose.fov());
    }
}
