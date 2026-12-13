package fr.clixmods.livinghorizon.plugin;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** The keys the mod's server gives a dimension of the game's own generator, from what a plugin can know. */
class SeedKeysTest {
    @Test
    void namesTheMainOverworldByItsLevelType() {
        assertArrayEquals(new String[]{"minecraft:overworld", "minecraft:overworld"}, SeedKeys.of("NORMAL", true, "minecraft:normal"));
        assertArrayEquals(new String[]{"minecraft:overworld", "minecraft:overworld"}, SeedKeys.of("NORMAL", true, "DEFAULT"));
        assertArrayEquals(new String[]{"minecraft:large_biomes", "minecraft:overworld"}, SeedKeys.of("NORMAL", true, "large_biomes"));
        assertArrayEquals(new String[]{"minecraft:amplified", "minecraft:overworld"}, SeedKeys.of("NORMAL", true, "minecraft:amplified"));
    }

    @Test
    void leavesOutWhatAClientCannotBuild() {
        assertNull(SeedKeys.of("NORMAL", true, "minecraft:flat"));
        assertNull(SeedKeys.of("NORMAL", false, "minecraft:normal"));
        assertNull(SeedKeys.of("NORMAL", true, null));
        assertNull(SeedKeys.of("NETHER", false, "minecraft:normal"));
        assertNull(SeedKeys.of("CUSTOM", false, "minecraft:normal"));
    }

    @Test
    void namesTheEnd() {
        assertArrayEquals(new String[]{"minecraft:end", "minecraft:the_end"}, SeedKeys.of("THE_END", false, null));
    }
}
