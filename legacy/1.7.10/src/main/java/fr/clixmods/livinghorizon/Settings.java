package fr.clixmods.livinghorizon;

import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

import java.io.File;

/**
 * The settings a player changes in game, kept in {@code config/livinghorizon.cfg} by Forge's
 * own configuration and shown in its settings screen ({@code client.ConfigScreen}). Named after
 * the main tree's {@code FarConfig} fields, with their defaults; none of them reaches "no limit".
 */
public final class Settings {
    public static final String MOBS = "mobs";
    /** The most distant mobs a player may ask for: past it the game slows down, never a limit removed. */
    public static final int MAX_MOBS = 4096;

    public static boolean distantMobs = true;
    public static int maxDistantMobs = 512;
    public static int mobMaxDistance = 512;

    private static Configuration config;

    private Settings() {
    }

    public static void load(File file) {
        config = new Configuration(file);
        read();
    }

    public static Configuration config() {
        return config;
    }

    /** Reads the file's values (or writes the defaults into it), then saves it if anything changed. */
    public static void read() {
        distantMobs = property(config.get(MOBS, "distantMobs", true)).getBoolean();
        maxDistantMobs = clamp(slider(config.get(MOBS, "maxDistantMobs", 512, null, 0, MAX_MOBS)).getInt(),
                0, MAX_MOBS);
        mobMaxDistance = clamp(slider(config.get(MOBS, "mobMaxDistance", 512, null, 64, 4096)).getInt(), 64, 4096);
        config.setCategoryLanguageKey(MOBS, "livinghorizon.options.mobs.creatures");
        if (config.hasChanged()) config.save();
    }

    private static Property property(Property property) {
        return property.setLanguageKey("livinghorizon.options." + property.getName());
    }

    /** A whole number set with a slider. The class is Forge's client one, named so that a server never loads it. */
    private static Property slider(Property property) {
        property(property).setConfigEntryClass(sliderClass());
        return property;
    }

    @SuppressWarnings("unchecked")
    private static Class<? extends cpw.mods.fml.client.config.GuiConfigEntries.IConfigEntry> sliderClass() {
        if (!cpw.mods.fml.common.FMLCommonHandler.instance().getSide().isClient()) return null;
        try {
            return (Class<? extends cpw.mods.fml.client.config.GuiConfigEntries.IConfigEntry>)
                    Class.forName("cpw.mods.fml.client.config.GuiConfigEntries$NumberSliderEntry");
        } catch (ClassNotFoundException e) {
            return null;
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(value, max));
    }
}
