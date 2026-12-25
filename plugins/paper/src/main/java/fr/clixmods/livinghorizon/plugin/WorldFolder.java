package fr.clixmods.livinghorizon.plugin;

import java.nio.file.Path;

/** Where the server keeps its world, whichever folder the platform gives for the main dimension. */
final class WorldFolder {
    private WorldFolder() {
    }

    /**
     * The world's own folder, where the mod's server keeps its files ({@code LevelResource.ROOT}).
     * Up to 1.21.11 a server gives it for the main dimension; Paper 26.3 gives the dimension's folder
     * inside it, {@code world/dimensions/minecraft/overworld}. {@code namespace} and {@code key} name that dimension.
     */
    static Path of(Path folder, String namespace, String key) {
        Path inside = Path.of("dimensions", namespace, key);
        if (!folder.endsWith(inside)) return folder;
        Path root = folder.toAbsolutePath();
        for (int i = 0; i < inside.getNameCount(); i++) root = root.getParent();
        return root;
    }
}
