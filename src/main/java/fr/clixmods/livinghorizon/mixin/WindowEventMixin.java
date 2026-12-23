package fr.clixmods.livinghorizon.mixin;

//? if >=26.3 {
/*import com.mojang.blaze3d.platform.Window;
import fr.clixmods.livinghorizon.render.impostor.BakeThread;
import org.lwjgl.sdl.SDLEvents;
import org.lwjgl.sdl.SDL_Event;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/^*
 * The game hands every SDL window's events to its own window, whichever window they come from. The
 * picture thread's hidden 1×1 window ({@link BakeThread}) sent its size, and the game shrank to 1×1
 * (Voxy then crashed on a framebuffer that size). Its events are left out.
 ^/
@Mixin(Window.class)
public abstract class WindowEventMixin {
    @Inject(method = "handleEvent", at = @At("HEAD"), cancellable = true)
    private void livinghorizon$notOurs(SDL_Event event, CallbackInfo info) {
        if (BakeThread.ownsWindow(SDLEvents.SDL_GetWindowFromEvent(event))) info.cancel();
    }
}
*///?}
