package fr.clixmods.livinghorizon.compat.shader;

import net.minecraft.world.entity.EntityType;
import org.jspecify.annotations.Nullable;

import java.util.function.Function;

/**
 * One mod that draws the world with shader packs, as Living Horizon knows it: Iris (Oculus on
 * Forge, {@link IrisShaderPipeline}), or none ({@link ShaderPipelines#NONE}). It answers the facts the
 * rest of the mod needs of it; what one pack does differently from another is a
 * {@link ShaderPackProfile}'s, and the rest of the mod asks both through {@link ShaderPacks}, never a
 * pipeline itself.
 *
 * <p>An adapter reaches its mod by reflection only, with what it found kept once linked: every
 * method here may be asked many times a frame, so none takes a lock or looks anything up by name
 * after the first call. Only the client loads an adapter; a dedicated server never does.
 */
interface ShaderPipeline {
    /** No kind of entity told by {@link #beginEntity}: nothing to put back. */
    int NO_ENTITY = Integer.MIN_VALUE;

    /** Its mod, as {@code /livinghorizon lod} names it. */
    String name();

    /** Linked or not, and its fallbacks, for {@code /livinghorizon lod}. */
    String status();

    /** Whether its mod is there, in a version this mod knows. */
    boolean installed();

    /** Whether it draws the world with a shader pack now. */
    boolean packOn();

    /** Whether it is drawing its pack's shadow pass now. */
    default boolean shadowPass() {
        return false;
    }

    /**
     * {@code {near, far}} of the projection it draws a far-terrain mod's terrain with while a pack
     * is on (Distant Horizons' under Iris); null without a pack, or when not known.
     */
    default float @Nullable [] farTerrainPlanes() {
        return null;
    }

    /**
     * The depth it draws a far-terrain mod's terrain into while a pack is on (Distant Horizons'
     * under Iris 1.12 and later), a view of the game's GPU device; null without one.
     */
    default @Nullable Object farTerrainDepthView() {
        return null;
    }

    /** Whether the pack on samples normal maps: false without a pack, or when it cannot be read. */
    default boolean readsNormalMaps() {
        return false;
    }

    /**
     * Where the light the pack casts its shadows from is (its sun by day, its moon by night), a
     * direction in the world, as the pack's own lighting reads it; null without a pack, or when it
     * cannot be read.
     */
    default float @Nullable [] shadowLight() {
        return null;
    }

    /** Hands it the normal maps of {@code type}'s textures, once per class: null for none. */
    default void handNormalMaps(Class<?> type, Function<Object, @Nullable Object> normals) {
    }

    /**
     * From now on what is drawn stands for a {@code type}, as the pack's entity numbers see it;
     * what to hand {@link #endEntity}, {@link #NO_ENTITY} when nothing was changed.
     */
    default int beginEntity(EntityType<?> type) {
        return NO_ENTITY;
    }

    /** Puts back what {@link #beginEntity} found. */
    default void endEntity(int before) {
    }

    /**
     * The pack it draws with, asked only while {@link #packOn}: an object that stands for the pack
     * as it is set, a new one once an option changes, so that its profile is chosen once per pack.
     * Null where it cannot tell.
     */
    default @Nullable Object pack() {
        return null;
    }

    /** The options of {@code pack}, for its {@link ShaderPackProfile}; null where they cannot be read. */
    default @Nullable ShaderPackOptions options(Object pack) {
        return null;
    }
}
