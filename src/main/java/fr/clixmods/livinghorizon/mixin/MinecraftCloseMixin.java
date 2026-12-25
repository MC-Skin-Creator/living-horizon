package fr.clixmods.livinghorizon.mixin;

import fr.clixmods.livinghorizon.render.impostor.BakeThread;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** As the game closes, before it destroys its textures, its device and its window: the picture thread ends. */
@Mixin(Minecraft.class)
abstract class MinecraftCloseMixin {
    @Inject(method = "close", at = @At("HEAD"))
    private void livinghorizon$close(CallbackInfo ci) {
        BakeThread.stop();
    }
}
