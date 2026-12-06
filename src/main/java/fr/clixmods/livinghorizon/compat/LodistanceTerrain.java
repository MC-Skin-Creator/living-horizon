package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.platform.Platform;
import org.jspecify.annotations.Nullable;

/**
 * Lodistance (Fabric 26.3): its terrain at the depth the game would give it, around the entities
 * ({@link LodistanceLink}), its fog on them and its world ({@link LodistanceSource}).
 */
final class LodistanceTerrain implements FarTerrainMod {
    private final LodistanceSource source = new LodistanceSource();

    @Override
    public String name() {
        return "Lodistance";
    }

    @Override
    public String status() {
        return LodistanceLink.status();
    }

    @Override
    public boolean usable() {
        return LodistanceLink.linked();
    }

    @Override
    public @Nullable String whyNot() {
        return Platform.isModLoaded("lodistance") ? "Lodistance is not the version this mod knows" : null;
    }

    @Override
    public boolean merge(boolean late) throws ReflectiveOperationException {
        return FarDepth.mergeLodistance(late);
    }

    @Override
    public LodSource source() {
        return source;
    }
}
