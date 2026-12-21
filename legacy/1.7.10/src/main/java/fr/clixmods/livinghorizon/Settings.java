package fr.clixmods.livinghorizon;

import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

import java.io.File;

/**
 * The settings a player changes in game, kept in {@code config/livinghorizon.cfg} by Forge's
 * own configuration and shown in the mod's settings screen ({@code client.ConfigScreen}). Named
 * after the main tree's {@code FarConfig} fields, with their defaults; none of them reaches "no limit".
 */
public final class Settings {
    public static final String MOBS = "mobs";
    public static final String PLAYERS = "players";
    public static final String SIMPLIFICATION = "simplification";
    public static final String BIRDS = "birds";
    /** The most distant mobs a player may ask for: past it the game slows down, never a limit removed. */
    public static final int MAX_MOBS = 4096;

    public static boolean distantMobs = true;
    public static int maxDistantMobs = 512;
    public static int mobMaxDistance = 512;

    public static boolean enabled = true;
    public static boolean offlinePlayers = true;
    public static int playerMaxDistance = 2048;

    public static boolean impostors = true;
    public static boolean impostorPlayers = true;
    public static int impostorDistance = 40;
    public static int impostorPixels = 10;

    public static boolean skyBirds = true;
    public static int birdDensity = 100;
    public static int birdMaxDistance = 800;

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
        maxDistantMobs = clamp(property(config.get(MOBS, "maxDistantMobs", 512, null, 0, MAX_MOBS)).getInt(),
                0, MAX_MOBS);
        mobMaxDistance = clamp(property(config.get(MOBS, "mobMaxDistance", 512, null, 64, 4096)).getInt(), 64, 4096);
        enabled = property(config.get(PLAYERS, "enabled", true)).getBoolean();
        offlinePlayers = property(config.get(PLAYERS, "offlinePlayers", true)).getBoolean();
        playerMaxDistance = clamp(property(config.get(PLAYERS, "playerMaxDistance", 2048, null, 64, 4096)).getInt(),
                64, 4096);
        impostors = property(config.get(SIMPLIFICATION, "impostors", true)).getBoolean();
        impostorPlayers = property(config.get(SIMPLIFICATION, "impostorPlayers", true)).getBoolean();
        impostorDistance = clamp(property(config.get(SIMPLIFICATION, "impostorDistance", 40, null, 0, 512)).getInt(),
                0, 512);
        impostorPixels = clamp(property(config.get(SIMPLIFICATION, "impostorPixels", 10, null, 0, 64)).getInt(), 0, 64);
        skyBirds = property(config.get(BIRDS, "skyBirds", true)).getBoolean();
        birdDensity = clamp(property(config.get(BIRDS, "birdDensity", 100, null, 0, 400)).getInt(), 0, 400);
        birdMaxDistance = clamp(property(config.get(BIRDS, "birdMaxDistance", 800, null, 64, 2048)).getInt(), 64, 2048);
        config.setCategoryLanguageKey(BIRDS, "livinghorizon.options.birds");
        config.setCategoryLanguageKey(SIMPLIFICATION, "livinghorizon.options.simplification");
        config.setCategoryLanguageKey(MOBS, "livinghorizon.options.mobs.creatures");
        config.setCategoryLanguageKey(PLAYERS, "livinghorizon.options.players");
        if (config.hasChanged()) config.save();
    }

    /** Writes the values the screen changed into the file. */
    public static void save() {
        config.get(MOBS, "distantMobs", true).set(distantMobs);
        config.get(MOBS, "maxDistantMobs", 512).set(maxDistantMobs);
        config.get(MOBS, "mobMaxDistance", 512).set(mobMaxDistance);
        config.get(PLAYERS, "enabled", true).set(enabled);
        config.get(PLAYERS, "offlinePlayers", true).set(offlinePlayers);
        config.get(PLAYERS, "playerMaxDistance", 2048).set(playerMaxDistance);
        config.get(SIMPLIFICATION, "impostors", true).set(impostors);
        config.get(SIMPLIFICATION, "impostorPlayers", true).set(impostorPlayers);
        config.get(SIMPLIFICATION, "impostorDistance", 40).set(impostorDistance);
        config.get(SIMPLIFICATION, "impostorPixels", 10).set(impostorPixels);
        config.get(BIRDS, "skyBirds", true).set(skyBirds);
        config.get(BIRDS, "birdDensity", 100).set(birdDensity);
        config.get(BIRDS, "birdMaxDistance", 800).set(birdMaxDistance);
        if (config.hasChanged()) config.save();
    }

    private static Property property(Property property) {
        return property.setLanguageKey("livinghorizon.options." + property.getName());
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(value, max));
    }
}
