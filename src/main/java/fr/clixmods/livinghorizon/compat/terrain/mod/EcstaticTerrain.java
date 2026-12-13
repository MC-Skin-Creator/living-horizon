package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.compat.terrain.FarTerrainMod;
import fr.clixmods.livinghorizon.compat.terrain.TerrainFog;
import fr.clixmods.livinghorizon.compat.terrain.world.LodSource;

import org.jspecify.annotations.Nullable;

/**
 * Ecstatic (NeoForge 1.21.1): it draws its terrain after the entities, tested against the game's
 * depth with a far plane of its own, which the game's projection takes ({@link EcstaticLink});
 * nothing to merge. Its fog on the entities, and its world ({@link EcstaticSource}).
 */
public final class EcstaticTerrain implements FarTerrainMod {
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
    public @Nullable String whyNot() {
        return null;
    }

    @Override
    public LodSource source() {
        return source;
    }

    private static final TerrainFog FOG = new TerrainFog() {
        @Override
        public boolean replaces() {
            return true;
        }

        /** Before 1.21.6 only: Ecstatic is on NeoForge 1.21.1. */
        @Override
        public DhFog.@Nullable Smooth smooth(float start, Note note) {
            DhFog.Smooth ecstatic = EcstaticLink.fog(start);
            if (ecstatic == null) return PASS_SMOOTH;
            note.source("Ecstatic's");
            return ecstatic;
        }
    };

    /** Its fog on the entities, from its ring and fog falloff settings ({@link EcstaticLink#fog}). */
    @Override
    public TerrainFog fog() {
        return FOG;
    }
}
