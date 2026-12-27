package fr.clixmods.livinghorizon.compat.shader;

import fr.clixmods.livinghorizon.compat.terrain.depth.FigureDepth;

/**
 * What one shader pack does that another does not, as far as Living Horizon cares: chosen from
 * the pack in use ({@link ShaderPackProfiles#choose}), by the options it declares. A pack the mod does
 * not know gets {@link ShaderPackProfiles#DEFAULT}, which says what the mod has always assumed of a pack.
 * Its answers are only read while a pack is on; the rest of the mod asks them through
 * {@link ShaderPacks}, never a profile itself.
 *
 * <p>A profile reads no game class and keeps nothing: it can be checked without the game.
 */
interface ShaderPackProfile {
    /** The pack, as {@code /livinghorizon lod} names it. */
    String name();

    /** Whether the pack in use is this one, from the options it declares. */
    boolean matches(ShaderPackOptions options);

    /**
     * The fraction of the screen the pack draws the world to, from the bottom left corner, read
     * from its options: 1 for all of it.
     */
    default float renderScale(ShaderPackOptions options) {
        return 1f;
    }

    /**
     * Whether the pack draws the far-terrain mods' terrain itself, kept out of the game's depth
     * (Photon tells Voxy so with {@code excludeLodsFromVanillaDepth}) and composited with the
     * world: the mods' own fades and depth do not apply then.
     */
    default boolean drawsFarTerrain() {
        return true;
    }

    /** Whether the pack fogs the entities itself, the game's fog on them left to it. */
    default boolean fogsEntities() {
        return true;
    }

    /**
     * Whether the pack shades past the render distance from the far-terrain mod's own depth
     * (Photon's shadows over Voxy's terrain): our far figures are written there too
     * ({@link FigureDepth}, <em>optVoxyShadows</em>).
     */
    default boolean shadowsFromFarDepth() {
        return true;
    }
}
