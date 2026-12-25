package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.compat.terrain.FarTerrainMod;
import fr.clixmods.livinghorizon.compat.terrain.world.DrawnGround;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorld;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorldSource;
import fr.clixmods.livinghorizon.platform.Platform;

import org.jspecify.annotations.Nullable;

/**
 * SeedGen Vulkanite (SGVK; Fabric 26.4, with Sodium): it draws the land past the render distance
 * from the world's seed, into the game's own depth before the entities, so there is nothing to
 * merge. Its world has no API, and its classes are not reached at all: only its mod id is known.
 * Where it draws is seen on the screen instead ({@link DrawnGround}).
 */
public final class SeedGenVulkaniteTerrain implements FarTerrainMod {
    private static final String NAME = "SeedGen Vulkanite";
    private static final String NOT_READ = "it has no API, its world is not read";

    private final FarWorldSource source = new Unread();

    private static final class Installed {
        static final boolean FOUND = Platform.isModLoaded("sgvulkanite");
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public String status() {
        return Installed.FOUND ? "installed; " + NOT_READ : "not installed";
    }

    @Override
    public @Nullable String whyNot() {
        return Installed.FOUND ? NAME + " draws into the game's depth itself: nothing to merge" : null;
    }

    @Override
    public FarWorldSource source() {
        return source;
    }

    /** Installed and drawing, never available: {@link FarWorld} asks it nothing. */
    private static final class Unread implements FarWorldSource {
        @Override
        public String name() {
            return NAME;
        }

        @Override
        public boolean loaded() {
            return Installed.FOUND;
        }

        @Override
        public boolean available() {
            return false;
        }

        @Override
        public boolean unreadable() {
            return true;
        }

        @Override
        public String failure() {
            return NOT_READ;
        }

        @Override
        public void clear() {
        }

        @Override
        public @Nullable Object open() {
            return null;
        }

        @Override
        public FarWorld.@Nullable Surface column(Object world, int x, int z) {
            return null;
        }

        @Override
        public double firstHit(Object world, double ax, double ay, double az, double dx, double dy, double dz,
                               double from, double to) {
            return Double.NaN;
        }

        @Override
        public void fail(Throwable e) {
        }
    }
}
