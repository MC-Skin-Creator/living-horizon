package fr.clixmods.livinghorizon.debug;

// The F3 screen lists entries a mod can add from 1.21.9; before, the panel alone shows these lines.
//? if >=1.21.9 {
import fr.clixmods.livinghorizon.LivingHorizonClient;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.Identifier;
//? if >=26.4 {
/*import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.components.debug.DebugGroup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
*///?}
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.List;

/**
 * The mod's lines in the game's own F3 debug options (F3 + F6), in three entries that the player
 * turns on one by one: the mobs on screen, the far terrain and the optimisations, and the cost
 * of each section. Each is a group under its title: the group's own from 26.4, a first line before.
 */
public final class DebugHudEntry implements DebugScreenEntry {
    public static final DebugHudEntry MOBS = new DebugHudEntry(DebugPages.F3.MOBS);
    public static final DebugHudEntry TERRAIN = new DebugHudEntry(DebugPages.F3.TERRAIN);
    public static final DebugHudEntry COSTS = new DebugHudEntry(DebugPages.F3.COSTS);
    public static final List<DebugHudEntry> ALL = List.of(MOBS, TERRAIN, COSTS);

    // From 26.4 an entry is named by its key in the client's registry of them, and its lines go
    // into a group of its own, which has a title.
    //? if >=26.4 {
    /*public final ResourceKey<DebugScreenEntry> id;
    private final DebugGroup group;
    *///?} else {
    public final Identifier id;
    //?}
    public final DebugPages.F3 part;

    private DebugHudEntry(DebugPages.F3 part) {
        this.part = part;
        Identifier name = Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "living_horizon_" + part.id);
        //? if >=26.4 {
        /*this.id = ResourceKey.create(ClientRegistries.DEBUG_SCREEN_ENTRY, name);
        this.group = DebugGroup.Builder.titled(Component.translatable(part.titleKey())).build();
        *///?} else {
        this.id = name;
        //?}
    }

    @Override
    public void display(DebugScreenDisplayer displayer, Level level, LevelChunk clientChunk, LevelChunk serverChunk) {
        List<String> lines = DebugHud.f3Lines(part);
        //? if >=26.4 {
        /*displayer.addToGroup(group, lines);
        *///?} else {
        List<String> titled = new ArrayList<>(lines.size() + 1);
        titled.add("§f" + I18n.get(part.titleKey()));
        titled.addAll(lines);
        displayer.addToGroup(id, titled);
        //?}
    }
}
//?}
