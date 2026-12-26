//? if >=1.21.6 {
package fr.clixmods.livinghorizon.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fr.clixmods.livinghorizon.ui.OfflineLocator;
import net.minecraft.client.waypoints.ClientWaypointManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.waypoints.TrackedWaypoint;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.function.Consumer;

/**
 * The players who logged off among the waypoints the locator bar draws. They are only handed
 * over as it asks, never put into the game's own list, which the server's messages change.
 */
@Mixin(ClientWaypointManager.class)
abstract class ClientWaypointManagerMixin {
    @Shadow
    @Final
    private Map<?, TrackedWaypoint> waypoints;

    /** The bar is shown while there is anyone to point at. */
    @ModifyReturnValue(method = "hasWaypoints", at = @At("RETURN"), require = 0)
    private boolean livinghorizon$anyOffline(boolean shown) {
        return shown || OfflineLocator.any(false);
    }

    /** Before the game's: a player online is drawn over one who logged off. */
    @Inject(method = "forEachWaypoint", at = @At("HEAD"), require = 0)
    private void livinghorizon$offline(Entity from, Consumer<TrackedWaypoint> consumer, CallbackInfo ci) {
        OfflineLocator.each(from, !waypoints.isEmpty(), consumer);
    }
}
//?}
