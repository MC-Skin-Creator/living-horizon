package fr.clixmods.livinghorizon.mixin;

//? if (>=1.21.1 && <1.21.5) || (>=1.21.11 && <26.2) {
import com.mojang.blaze3d.vertex.MeshData;
import fr.clixmods.livinghorizon.render.impostor.BakeReplay;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A render type draws a mesh: kept while a figure's first view is drawn, its other views replayed
 * from it ({@link BakeReplay}). Where a render type draws its own meshes: 1.21.1 to 1.21.4 and
 * 1.21.11 to 26.1 (between, {@code CompositeRenderTypeDrawMixin}).
 */
@Mixin(RenderType.class)
public abstract class RenderTypeDrawMixin {
    @Inject(method = "draw", at = @At("HEAD"))
    private void livinghorizon$keep(MeshData mesh, CallbackInfo info) {
        BakeReplay.drawn((RenderType) (Object) this, mesh);
    }
}
//?}
