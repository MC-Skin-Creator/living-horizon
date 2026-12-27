package fr.clixmods.livinghorizon.debug;

// The F3 screen lists entries a mod can add from 1.21.9; before, the panel alone shows these lines.
//? if >=1.21.9 {
import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import net.minecraft.client.gui.components.debug.DebugEntryCategory;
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
import java.util.Arrays;
import java.util.List;

/**
 * The mod's lines in the game's own F3 debug options (F3 + F6): an entry for each
 * {@link DebugTopic}, which the player turns on one by one. Each is a group under its title: the
 * group's own from 26.4, a first line before.
 */
public final class DebugHudEntry implements DebugScreenEntry {
    /** One for each subject, in their order. */
    public static final List<DebugHudEntry> ALL = Arrays.stream(DebugTopic.values()).map(DebugHudEntry::new).toList();

    // From 26.4 an entry is named by its key in the client's registry of them, and its lines go
    // into a group of its own, which has a title.
    //? if >=26.4 {
    /*public final ResourceKey<DebugScreenEntry> id;
    private final DebugGroup group;
    *///?} else {
    public final Identifier id;
    //?}
    public final DebugTopic topic;

    private DebugHudEntry(DebugTopic topic) {
        this.topic = topic;
        Identifier name = Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, topic.entry());
        //? if >=26.4 {
        /*this.id = ResourceKey.create(ClientRegistries.DEBUG_SCREEN_ENTRY, name);
        this.group = DebugGroup.Builder.titled(Component.translatable(topic.titleKey())).build();
        *///?} else {
        this.id = name;
        //?}
    }

    public static DebugHudEntry of(DebugTopic topic) {
        return ALL.get(topic.ordinal());
    }

    @Override
    public DebugEntryCategory category() {
        return topic == DebugTopic.IMPOSTORS ? DebugEntryCategory.RENDERER : DebugEntryCategory.SCREEN_TEXT;
    }

    @Override
    public void display(DebugScreenDisplayer displayer, Level level, LevelChunk clientChunk, LevelChunk serverChunk) {
        FarConfig config = FarConfig.get();
        // On before the player asked for it: no lines about nothing.
        if (topic.shownFromTheStart() && !config.anyDistant() && !config.skyBirds) return;
        List<String> lines = DebugHud.lines(topic);
        //? if >=26.4 {
        /*displayer.addToGroup(group, lines);
        *///?} else {
        List<String> titled = new ArrayList<>(lines.size() + 1);
        titled.add("§f" + I18n.get(topic.titleKey()));
        titled.addAll(lines);
        displayer.addToGroup(id, titled);
        //?}
    }
}
//?}
