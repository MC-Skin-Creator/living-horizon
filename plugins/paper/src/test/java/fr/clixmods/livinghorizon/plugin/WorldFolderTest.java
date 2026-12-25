package fr.clixmods.livinghorizon.plugin;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The world's files stay in the world's own folder, where the mod's server keeps them, on every version. */
class WorldFolderTest {
    private static final Path WORLD = Path.of("server", "world").toAbsolutePath();

    @Test
    void takesTheMainWorldsFolderAsItIs() {
        assertEquals(WORLD, WorldFolder.of(WORLD, "minecraft", "overworld"));
        assertEquals(Path.of(".", "world"), WorldFolder.of(Path.of(".", "world"), "minecraft", "overworld"));
    }

    @Test
    void leavesTheDimensionsFolderOfPaper26() {
        Path given = WORLD.resolve("dimensions").resolve("minecraft").resolve("overworld");
        assertEquals(WORLD, WorldFolder.of(given, "minecraft", "overworld"));
    }

    @Test
    void readsAFolderGivenFromTheServersOwn() {
        Path given = Path.of("dimensions", "minecraft", "overworld");
        assertEquals(Path.of("").toAbsolutePath(), WorldFolder.of(given, "minecraft", "overworld"));
    }

    @Test
    void keepsAWorldNamedLikeADimension() {
        Path given = WORLD.resolveSibling("overworld");
        assertEquals(given, WorldFolder.of(given, "minecraft", "overworld"));
    }
}
