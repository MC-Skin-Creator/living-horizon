package fr.clixmods.livinghorizon.mixin;

//? if >=1.21.6 && <26.1 {
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The game's own fog, told from one another mod makes for itself ({@link FogRendererMixin}). */
@Mixin(GameRenderer.class)
public interface GameRendererFogAccessor {
    @Accessor("fogRenderer")
    FogRenderer livinghorizon$fogRenderer();
}
//?}
