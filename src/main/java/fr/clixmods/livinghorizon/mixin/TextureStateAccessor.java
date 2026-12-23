package fr.clixmods.livinghorizon.mixin;

//? if <1.21.11 {
/*import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/^*
 * A render type's first texture before 1.21.11, for the picture thread ({@code BakeThread.texture}).
 * Its method is protected and overridden by its subclasses: opened by the access widener, NeoForge's
 * recompiled game refused the subclasses' protected overrides of a public method.
 ^/
@Mixin(targets = "net.minecraft.client.renderer.RenderStateShard$EmptyTextureStateShard")
public interface TextureStateAccessor {
    @Invoker("cutoutTexture")
    java.util.Optional<?> livinghorizon$cutoutTexture();
}
*///?}
