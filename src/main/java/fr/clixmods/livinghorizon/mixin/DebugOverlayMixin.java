package fr.clixmods.livinghorizon.mixin;

// Lines stay on without F3 from 1.21.9.
//? if >=1.21.9 {
import com.llamalad7.mixinextras.sugar.Local;
import fr.clixmods.livinghorizon.debug.DebugHud;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.DebugScreenOverlay;
//? if >=26.4 {
/*import net.minecraft.client.gui.components.debug.DebugColumn;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * How far down the F3 screen's lines go: those the player keeps on without F3 (F3 + F6) are drawn
 * where the mod's debug panel is, which starts under them. Only read, never changed.
 */
@Mixin(DebugScreenOverlay.class)
abstract class DebugOverlayMixin {
    //? if >=26.1 {
    /*@Inject(method = "extractRenderState", at = @At("HEAD"))
    *///?} else {
    @Inject(method = "render", at = @At("HEAD"))
    //?}
    private void livinghorizon$noLines(CallbackInfo ci) {
        DebugHud.debugLines(0);
    }

    // From 26.4 the lines are groups in two columns, which know how tall they are.
    //? if >=26.4 {
    /*@Shadow
    @Final
    private DebugColumn leftColumn;
    @Shadow
    @Final
    private DebugColumn rightColumn;

    @Inject(method = "extractRenderState", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/gui/components/debugchart/ProfilerPieChart;setBottomOffset(I)V"))
    private void livinghorizon$columns(CallbackInfo ci, @Local(argsOnly = true) GuiGraphics graphics) {
        livinghorizon$bottom(graphics, Math.max(leftColumn.getHeightSoFar(), rightColumn.getHeightSoFar()));
    }
    *///?} else {
    //? if >=26.1 {
    /*@Inject(method = "extractLines", at = @At("HEAD"))
    *///?} else {
    @Inject(method = "renderLines", at = @At("HEAD"))
    //?}
    private void livinghorizon$lines(CallbackInfo ci, @Local(argsOnly = true) GuiGraphics graphics,
                                     @Local(argsOnly = true) List<String> lines) {
        if (!lines.isEmpty()) livinghorizon$bottom(graphics, 2 + 9 * lines.size());
    }
    //?}

    /** The lines have a scale of their own from 26.1. */
    @org.spongepowered.asm.mixin.Unique
    private static void livinghorizon$bottom(GuiGraphics graphics, int height) {
        DebugHud.debugLines((int) Math.ceil(height * graphics.pose().m11()));
    }
}
//?}
