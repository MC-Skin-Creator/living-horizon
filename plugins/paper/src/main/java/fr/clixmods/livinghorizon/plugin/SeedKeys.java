package fr.clixmods.livinghorizon.plugin;

import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * What a server says of a dimension whose generator is the game's own, for a client to build it
 * again from the seed, as the mod's {@code SeedDraws.vanillaKeys} says it: the noise settings and
 * the biome preset. A plugin cannot ask the generator itself, so it goes by the world's
 * environment and, for the main overworld, the server's {@code level-type}.
 */
final class SeedKeys {
    private SeedKeys() {
    }

    /**
     * The keys of a world of this environment ({@code World.Environment}'s name), or null when a
     * client cannot build it again: the nether (as on the mod's server), a flat or unknown kind of
     * overworld, an overworld other than the main one, whose kind the server does not say.
     */
    static String @Nullable [] of(String environment, boolean main, @Nullable String levelType) {
        if (environment.equals("THE_END")) return new String[]{"minecraft:end", "minecraft:the_end"};
        if (!environment.equals("NORMAL") || !main || levelType == null) return null;
        String type = levelType.toLowerCase(Locale.ROOT).trim();
        if (type.startsWith("minecraft:")) type = type.substring("minecraft:".length());
        String settings = switch (type) {
            case "normal", "default" -> "minecraft:overworld";
            case "large_biomes", "largebiomes" -> "minecraft:large_biomes";
            case "amplified" -> "minecraft:amplified";
            default -> null;
        };
        return settings == null ? null : new String[]{settings, "minecraft:overworld"};
    }
}
