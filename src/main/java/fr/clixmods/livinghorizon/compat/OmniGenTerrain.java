package fr.clixmods.livinghorizon.compat;

import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/**
 * OmniGen (NeoForge 1.21.1): it draws its voxel terrain into the game's own depth, before the
 * entities, with the game's projection pushed out to its distance ({@link OmniGenLink}), so there
 * is nothing to merge. Its fog on the entities, and its world ({@link OmniGenSource}).
 *
 * <p>First of the list: when it draws, OmniGen has the far terrain to itself (Distant Horizons
 * is put to sleep, Voxy left out); when the player chose one of those instead, it draws nothing,
 * says nothing and the next mod is asked.
 */
final class OmniGenTerrain implements FarTerrainMod {
    private final OmniGenSource source = new OmniGenSource();

    @Override
    public String name() {
        return "OmniGen";
    }

    @Override
    public String status() {
        return OmniGenLink.status();
    }

    @Override
    public @Nullable String whyNot() {
        return OmniGenLink.draws(Minecraft.getInstance()) ? "OmniGen draws into the game's depth itself: nothing to merge" : null;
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

        /** Before 1.21.6 only: OmniGen is on NeoForge 1.21.1. */
        @Override
        public DhFog.@Nullable Smooth smooth(float start, Note note) {
            DhFog.Smooth omnigen = OmniGenLink.fog(start);
            if (omnigen == null) return PASS_SMOOTH;
            note.source("OmniGen's");
            return omnigen;
        }
    };

    /** Its fog on the entities, the ramp its terrain is fogged with ({@link OmniGenLink#fog}). */
    @Override
    public TerrainFog fog() {
        return FOG;
    }
}
