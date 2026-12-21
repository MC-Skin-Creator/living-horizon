package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.compat.terrain.FarTerrainMod;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorldSource;

import org.jspecify.annotations.Nullable;

/**
 * Far View (Forge and NeoForge, 1.20.1 to 1.21.4): it draws its height grid into the game's own
 * depth, before the entities, so there is nothing to merge; its mobs and its Seamless depth are
 * handled where they are drawn ({@link FarViewLink}), its world read by {@link FarViewWorld}.
 */
public final class FarViewTerrain implements FarTerrainMod {
    private final FarViewWorld source = new FarViewWorld();

    @Override
    public String name() {
        return "Far View";
    }

    @Override
    public String status() {
        return FarViewLink.status();
    }

    @Override
    public @Nullable String whyNot() {
        return FarViewLink.installed() ? "Far View draws into the game's depth itself: nothing to merge" : null;
    }

    @Override
    public FarWorldSource source() {
        return source;
    }
}
