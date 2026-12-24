package fr.clixmods.livinghorizon.mixin;

// The F3 entries exist from 1.21.9.
//? if >=1.21.9 {
import fr.clixmods.livinghorizon.debug.DebugHudEntry;
import net.minecraft.client.gui.components.debug.DebugScreenEntryList;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.client.gui.components.debug.DebugScreenProfile;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/**
 * The F3 screen shows some of the mod's lines from the start, in the game's own profiles. Once the
 * player has chosen their own lines (F3 + F6), what they chose is kept.
 */
@Mixin(DebugScreenEntryList.class)
abstract class DebugScreenEntryListMixin {
    //? if >=26.4 {
    /*@Shadow
    private Map<net.minecraft.resources.ResourceKey<net.minecraft.client.gui.components.debug.DebugScreenEntry>, DebugScreenEntryStatus> allStatuses;
    *///?} else {
    @Shadow
    private Map<Identifier, DebugScreenEntryStatus> allStatuses;
    //?}

    @Shadow
    public abstract void rebuildCurrentList();

    @Unique
    private void livinghorizon$shownFromTheStart() {
        for (DebugHudEntry entry : DebugHudEntry.ALL) {
            if (entry.topic.shownFromTheStart()) allStatuses.putIfAbsent(entry.id, DebugScreenEntryStatus.IN_OVERLAY);
        }
    }

    @Inject(method = "loadProfile", at = @At("TAIL"))
    private void livinghorizon$profile(DebugScreenProfile profile, CallbackInfo ci) {
        livinghorizon$shownFromTheStart();
        rebuildCurrentList();
    }

    //? if >=26.1 {
    /*// Every return: without a file of F3's lines (a first game), load returns early, which TAIL
    // never reaches; and it built the list shown already, which is built again with the line.
    @Inject(method = "load", at = @At("RETURN"))
    private void livinghorizon$defaultProfile(CallbackInfo ci) {
        livinghorizon$shownFromTheStart();
        rebuildCurrentList();
    }
    *///?} else {
    @Inject(method = "loadDefaultProfile", at = @At("TAIL"))
    private void livinghorizon$defaultProfile(CallbackInfo ci) {
        livinghorizon$shownFromTheStart();
    }
    //?}
}
//?}
