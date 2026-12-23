package fr.clixmods.livinghorizon.mixin;

//? if >=26.2 {
/*import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.clixmods.livinghorizon.render.impostor.BakeReplay;
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/^*
 * The vertex builder a feature renderer writes a render type's vertices into: kept as they go by
 * while a figure's first view is drawn, its other views replayed from it ({@link BakeReplay}). From
 * 26.2, where the render types no longer draw meshes of their own.
 ^/
@Mixin(RenderTypeFeatureRenderer.class)
public abstract class RenderTypeFeatureRendererMixin {
    @Inject(method = "getVertexBuilder", at = @At("RETURN"), cancellable = true)
    private void livinghorizon$keep(RenderType type, CallbackInfoReturnable<VertexConsumer> info) {
        if (BakeReplay.capturing()) info.setReturnValue(BakeReplay.recording(type, info.getReturnValue()));
    }
}
*///?}
