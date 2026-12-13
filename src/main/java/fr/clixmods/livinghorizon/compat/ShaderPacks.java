package fr.clixmods.livinghorizon.compat;

import org.jspecify.annotations.Nullable;

import java.util.function.Function;

/**
 * What the rest of the mod asks of shader packs, by what it wants to know, through the
 * {@link ShaderPipeline} in use. Only the client asks: a dedicated server never loads this.
 */
public final class ShaderPacks {
    private ShaderPacks() {
    }

    /** Whether the world is drawn with a shader pack now. */
    public static boolean packOn() {
        return ShaderPipelines.active().packOn();
    }

    /**
     * Whether the pack's shadow pass is drawing. From 26.2 Iris's draws its entities through the
     * same steps as the world's, after the world's are submitted.
     */
    public static boolean shadowPass() {
        return ShaderPipelines.active().shadowPass();
    }

    /** Whether the pack on samples normal maps: only then are the impostors' baked for it. */
    public static boolean readsNormalMaps() {
        return ShaderPipelines.active().readsNormalMaps();
    }

    /**
     * Hands the pipeline {@code normals} as the loader of {@code type}'s normal maps, once per
     * class: it is asked for the normal map of a texture of that class, null for none.
     */
    public static void handNormalMaps(Class<?> type, Function<Object, @Nullable Object> normals) {
        ShaderPipelines.active().handNormalMaps(type, normals);
    }

    /** {@code {near, far}} of the projection the pack draws Distant Horizons' terrain with; null without a pack. */
    static float @Nullable [] farTerrainPlanes() {
        return ShaderPipelines.active().farTerrainPlanes();
    }

    /**
     * The depth the pack draws Distant Horizons' terrain into, a view of the game's GPU device;
     * null without a pack, when the pack leaves it out, or with a pipeline that has none.
     */
    static @Nullable Object farTerrainDepthView() {
        return ShaderPipelines.active().farTerrainDepthView();
    }

    /** The fraction of the screen the pack draws the world to, from the bottom left corner: 1 without a pack. */
    static float renderScale() {
        return ShaderPipelines.active().renderScale();
    }
}
