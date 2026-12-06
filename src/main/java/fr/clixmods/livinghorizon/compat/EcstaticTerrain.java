package fr.clixmods.livinghorizon.compat;

import org.jspecify.annotations.Nullable;

/**
 * Ecstatic (NeoForge 1.21.1): it draws its terrain after the entities, tested against the game's
 * depth with a far plane of its own, which the game's projection takes ({@link EcstaticLink});
 * nothing to merge. Its fog on the entities, and its world ({@link EcstaticSource}).
 */
final class EcstaticTerrain implements FarTerrainMod {
    private final EcstaticSource source = new EcstaticSource();

    @Override
    public String name() {
        return "Ecstatic";
    }

    @Override
    public String status() {
        return EcstaticLink.status();
    }

    @Override
    public boolean merges() {
        return false;
    }

    @Override
    public boolean usable() {
        return false;
    }

    @Override
    public @Nullable String whyNot() {
        return null;
    }

    @Override
    public LodSource source() {
        return source;
    }
}
