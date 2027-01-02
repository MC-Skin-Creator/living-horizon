package fr.clixmods.trailer.mixin;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The land is generated far away by voxygen while the server generates it round the player, and both
 * read the same structures: their caches were made for one thread, and the game crashed on them.
 */
@Mixin(StructureTemplate.Palette.class)
abstract class PaletteMixin {
    @Shadow
    @Final
    @Mutable
    private Map<Block, List<StructureTemplate.StructureBlockInfo>> cache;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void lhdirector$severalThreads(CallbackInfo info) {
        cache = new ConcurrentHashMap<>();
    }
}
