package fr.clixmods.livinghorizon.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fr.clixmods.livinghorizon.render.GhostRenderer;
import fr.clixmods.livinghorizon.render.GroundItems;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps a mob the server sends again out of the frame while its copy walks up to it:
 * the copy stands for it until both are in the same place, so that it never jumps. And
 * another player small or far enough to be a picture, with their mount: the mod draws them. And,
 * with Always Simplify (a debug switch), every mob whose picture is baked. And an item on the ground
 * kept in view past the game's distance, while it stands behind terrain.
 */
@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    //? if >=26.3 {
    /*private void livinghorizon$hiddenWhileJoined(Entity entity, Frustum frustum, double camX, double camY, double camZ,
                                                 float partialTicks, CallbackInfoReturnable<Boolean> cir) {
    *///?} else {
    private void livinghorizon$hiddenWhileJoined(Entity entity, Frustum frustum, double camX, double camY, double camZ,
                                                 CallbackInfoReturnable<Boolean> cir) {
    //?}
        if (FarPlayerTracker.get().mobs().hides(entity) || GhostRenderer.pictureInstead(entity, camX, camY, camZ)
                || GhostRenderer.leftToMod(entity)) {
            cir.setReturnValue(false);
        }
    }

    /** Asked last: only of an item in the picture, which the game is about to draw. */
    @ModifyReturnValue(method = "shouldRender", at = @At("RETURN"))
    //? if >=26.3 {
    /*private boolean livinghorizon$itemBehindTerrain(boolean drawn, Entity entity, Frustum frustum, double camX, double camY,
                                                    double camZ, float partialTicks) {
    *///?} else {
    private boolean livinghorizon$itemBehindTerrain(boolean drawn, Entity entity, Frustum frustum, double camX, double camY,
                                                    double camZ) {
    //?}
        return drawn && !GroundItems.hidden(entity, camX, camY, camZ);
    }
}
