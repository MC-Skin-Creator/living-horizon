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

    private static final Fog FOG = new Fog() {
        @Override
        public boolean replaces() {
            return true;
        }

        /** Before 1.21.6 only: Ecstatic is on NeoForge 1.21.1. */
        @Override
        public DhFog.@Nullable Smooth smooth(float start) {
            DhFog.Smooth ecstatic = EcstaticLink.fog(start);
            if (ecstatic == null) return PASS_SMOOTH;
            FarFog.source("Ecstatic's");
            return ecstatic;
        }
    };

    /** Its fog on the entities, from its ring and fog falloff settings ({@link EcstaticLink#fog}). */
    @Override
    public Fog fog() {
        return FOG;
    }
}
