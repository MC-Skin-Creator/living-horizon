package fr.clixmods.livinghorizon.mixin;

// A renderer says how it culls from 1.21.2; before, the entity does (CullBox).
//? if >=1.21.2 {
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Whether a renderer culls its entity, and by which box ({@code CullBox}): a modded giant's model
 * reaches far past its hitbox. Both methods are protected and overridden by the game's own
 * renderers: opened by the access widener, NeoForge's and Forge's recompiled game refused those
 * protected overrides of a public method.
 */
@Mixin(EntityRenderer.class)
public interface EntityRendererCullingInvoker {
    @Invoker("affectedByCulling")
    boolean livinghorizon$affectedByCulling(Entity entity);

    // The frame's part of a tick from 26.3.
    //? if >=26.3 {
    /*@Invoker("getBoundingBoxForCulling")
    AABB livinghorizon$cullingBox(Entity entity, float partialTick);
    *///?} else {
    @Invoker("getBoundingBoxForCulling")
    AABB livinghorizon$cullingBox(Entity entity);
    //?}
}
//?}
