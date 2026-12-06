package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.platform.Platform;
import org.jspecify.annotations.Nullable;

/**
 * Distant Horizons: its depth texture converted from its projection to the game's and written
 * where nearer ({@link DhDepth}; with Vulkan, or over its Blaze3D renderer, {@code FarDepthGpu}),
 * the figures kept out of its fade, its fog on the entities ({@link DhFog}) and its world
 * ({@link DhSource}).
 */
final class DhTerrain implements FarTerrainMod {
    private final DhSource source = new DhSource();

    @Override
    public String name() {
        return "Distant Horizons";
    }

    @Override
    public String status() {
        return DhLink.status();
    }

    @Override
    public boolean usable() {
        return DhDepth.available();
    }

    /** Why Distant Horizons is of no use (too old, most often), not what an earlier frame said. */
    @Override
    public @Nullable String whyNot() {
        return Platform.isModLoaded("distanthorizons") ? DhDepth.reason() : null;
    }

    @Override
    public boolean merge(boolean late) throws ReflectiveOperationException {
        return FarDepth.mergeDh(late);
    }

    /**
     * Without a shader pack, unless it draws with OpenGL itself (as it does when Iris is
     * installed) and has no depth the game's device can read.
     */
    @Override
    public boolean gpuPath() {
        return !DhDepth.shaderPackOn() && !DhDepth.drawsWithOpenGl();
    }

    @Override
    public boolean fades() {
        return DhDepth.available() && !DhDepth.shaderPackOn();
    }

    @Override
    public LodSource source() {
        return source;
    }
}
