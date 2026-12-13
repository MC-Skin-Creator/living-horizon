package fr.clixmods.livinghorizon.compat.terrain;

import fr.clixmods.livinghorizon.compat.terrain.mod.DistantHorizonsFog;

import org.jspecify.annotations.Nullable;

/**
 * A far-terrain mod's fog on the world's entities ({@link FarFog}). Each method answers
 * {@link #PASS} where it is not this mod's to say, null where the entities keep the game's fog,
 * or the fog they get; whose fog it is, and why, goes to the {@link Note} it is handed.
 */
public interface FarTerrainFog {
    /** "Not mine": the next mod is asked. */
    DistantHorizonsFog.Ramps PASS = new DistantHorizonsFog.Ramps(0, 0, 0, 0, 0);
    DistantHorizonsFog.Smooth PASS_SMOOTH = new DistantHorizonsFog.Smooth(0, 0, false, 0);

    /**
     * Whether it takes the game's fog away and fogs its terrain itself, rather than capping the
     * game's: those are asked first.
     */
    boolean replaces();

    /** From 1.21.6, from the game's two ramps this frame. */
    default DistantHorizonsFog.@Nullable Ramps ramps(float environmentalStart, float environmentalEnd,
                                       float renderDistanceStart, float renderDistanceEnd, Note note) {
        return PASS;
    }

    /** Before 1.21.6, from where the game's fog starts this frame. */
    default DistantHorizonsFog.@Nullable Smooth smooth(float start, Note note) {
        return PASS_SMOOTH;
    }

    /** Where a fog says whose fog the entities get, for {@code /livinghorizon lod}. */
    interface Note {
        /** The entities get this mod's fog, said so. */
        void source(String whose);

        /** {@link #source(String)}, put in words only when {@code /livinghorizon lod} asks. */
        default void source(java.util.function.Supplier<String> whose) {
            source(whose.get());
        }

        /** The entities keep the game's fog, for this reason. Null, to return. */
        <T> @Nullable T game(String why);
    }
}
