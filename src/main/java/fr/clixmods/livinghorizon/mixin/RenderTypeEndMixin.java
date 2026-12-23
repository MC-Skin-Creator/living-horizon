package fr.clixmods.livinghorizon.mixin;

//? if <1.21.1 {
/*import com.mojang.blaze3d.vertex.BufferBuilder;
import fr.clixmods.livinghorizon.render.impostor.BakeReplay;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/^*
 * A render type draws what was built for it: kept while a figure's first view is drawn, its other
 * views replayed from it ({@link BakeReplay}). Before 1.21.1, where it is a built buffer, not a mesh.
 ^/
@Mixin(RenderType.class)
public abstract class RenderTypeEndMixin {
    @ModifyArg(method = "end", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/BufferUploader;drawWithShader(Lcom/mojang/blaze3d/vertex/BufferBuilder$RenderedBuffer;)V"))
    private BufferBuilder.RenderedBuffer livinghorizon$keep(BufferBuilder.RenderedBuffer built) {
        BakeReplay.drawn((RenderType) (Object) this, built);
        return built;
    }
}
*///?}
