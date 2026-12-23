package fr.clixmods.livinghorizon.mixin;

//? if >=1.21.5 && <1.21.11 {
/*import com.mojang.blaze3d.vertex.MeshData;
import fr.clixmods.livinghorizon.render.impostor.BakeReplay;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/^*
 * A render type draws a mesh: kept while a figure's first view is drawn, its other views replayed
 * from it ({@link BakeReplay}). From 1.21.5 to 1.21.10, where the composite render type draws.
 ^/
@Mixin(targets = "net.minecraft.client.renderer.RenderType$CompositeRenderType")
public abstract class CompositeRenderTypeDrawMixin {
    @Inject(method = "draw", at = @At("HEAD"))
    private void livinghorizon$keep(MeshData mesh, CallbackInfo info) {
        BakeReplay.drawn((RenderType) (Object) this, mesh);
    }
}
*///?}
