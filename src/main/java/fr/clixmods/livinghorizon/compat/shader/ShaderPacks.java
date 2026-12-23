package fr.clixmods.livinghorizon.compat.shader;

import fr.clixmods.livinghorizon.compat.Links;

import net.minecraft.world.entity.EntityType;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * What the rest of the mod asks of shader packs, by what it wants to know, never by testing
 * whether a pack is on and working out the rest itself: the facts come from the
 * {@link ShaderPipeline} in use ({@link ShaderPipelines#active()}), what one pack does that
 * another does not from its {@link ShaderPackProfile}, chosen once per pack. Only the client asks: a
 * dedicated server never loads this.
 *
 * <p>Asked many times a frame (some for every picture drawn): nothing here takes a lock, and the
 * pack's options are read again only when the pipeline hands over another pack (Iris builds a
 * new one whenever an option changes).
 */
public final class ShaderPacks {
    private ShaderPacks() {
    }

    /** The pack the profile was chosen for, the profile, and the pack's render scale. */
    private record Chosen(Object pack, ShaderPackProfile profile, float scale) {
    }

    /** Written whole on the render thread, read from any: no lock. */
    private static volatile @Nullable Chosen chosen;

    // --- What the pipeline knows ----------------------------------------------------------------

    /**
     * Whether the world is drawn with a shader pack now, for a report that says so. Anything that
     * acts on it asks a question below that says why.
     */
    public static boolean packOn() {
        return packOn(ShaderPipelines.active());
    }

    /**
     * Whether the pack's shadow pass is drawing: from 26.2 Iris's draws its entities through the
     * same steps as the world's, after the world's are submitted, and must be left out of what is
     * meant for the world's.
     */
    public static boolean shadowPass() {
        return shadowPass(ShaderPipelines.active());
    }

    /**
     * Whether the world is drawn with the pack's programs: the mod's own shaders cannot run then,
     * the game's debug quads get no program of the pack, and another mod's terrain is drawn
     * through the pack's passes, not its own (Lodistance's, Far View's <em>Seamless</em>).
     */
    public static boolean packPrograms() {
        return packPrograms(ShaderPipelines.active());
    }

    /** Whether the pack on samples normal maps: only then are the impostors' baked for it. */
    public static boolean readsNormalMaps() {
        return ShaderPipelines.active().readsNormalMaps();
    }

    /**
     * The direction of the light the pack on lights the world from (its sun or moon, as its shadows
     * fall): x, y, z, of length 1. Null without a pack, or when its pipeline cannot tell.
     */
    public static float @Nullable [] shadowLight() {
        return ShaderPipelines.active().shadowLight();
    }

    /**
     * Hands the pipeline {@code normals} as the loader of {@code type}'s normal maps, once per
     * class: it is asked for the normal map of a texture of that class, null for none.
     */
    public static void handNormalMaps(Class<?> type, Function<Object, @Nullable Object> normals) {
        ShaderPipelines.active().handNormalMaps(type, normals);
    }

    /** No kind of entity told by {@link #beginEntity}: nothing to put back. */
    public static final int NO_ENTITY = ShaderPipeline.NO_ENTITY;

    /**
     * From now on what is drawn stands for a {@code type}: a pack lights some kinds up by the
     * number its pipeline notes for the entity drawn (a blaze, an allay), which a picture would
     * not get. What to hand {@link #endEntity}, {@link #NO_ENTITY} without a pack.
     */
    public static int beginEntity(EntityType<?> type) {
        return ShaderPipelines.active().beginEntity(type);
    }

    /** Puts back what {@link #beginEntity} found. */
    public static void endEntity(int before) {
        if (before != NO_ENTITY) ShaderPipelines.active().endEntity(before);
    }

    /** {@code {near, far}} of the projection the pack draws Distant Horizons' terrain with; null without a pack. */
    public static float @Nullable [] farTerrainPlanes() {
        return ShaderPipelines.active().farTerrainPlanes();
    }

    /**
     * The depth the pack draws Distant Horizons' terrain into, a view of the game's GPU device;
     * null without a pack, when the pack leaves it out, or with a pipeline that has none.
     */
    public static @Nullable Object farTerrainDepthView() {
        return ShaderPipelines.active().farTerrainDepthView();
    }

    // --- What the pack does -----------------------------------------------------------------------

    /**
     * Whether a pack draws the far-terrain mods' terrain itself, composited with the world: their
     * own fade over the game's picture and the depth they hand the game's device do not apply.
     */
    public static boolean drawsFarTerrain() {
        return drawsFarTerrain(ShaderPipelines.active());
    }

    /** Whether a pack fogs the entities itself: the mod leaves the game's fog on them alone. */
    public static boolean fogsEntities() {
        return fogsEntities(ShaderPipelines.active());
    }

    /**
     * Whether the pack shades past the render distance from the far-terrain mod's own depth, where
     * our far figures are then written too; true where it is not known, as it always was.
     */
    public static boolean shadowsFromFarDepth() {
        return shadowsFromFarDepth(ShaderPipelines.active());
    }

    /**
     * The fraction of the screen the pack draws the world to, from the bottom left corner: 1 without a
     * pack. The impostors' live tiles are drawn that much smaller.
     */
    public static float renderScale() {
        return renderScale(ShaderPipelines.active());
    }

    /** Each pipeline's line, then the pack's, for {@code /livinghorizon lod}. */
    public static List<Links.Report> reports() {
        List<Links.Report> reports = ShaderPipelines.reports();
        reports.add(new Links.Report("Shader pack", profileReport(ShaderPipelines.active())));
        return reports;
    }

    // --- Without the game, for the tests -------------------------------------------------------

    static boolean packOn(ShaderPipeline pipeline) {
        return pipeline.packOn();
    }

    static boolean shadowPass(ShaderPipeline pipeline) {
        return pipeline.shadowPass();
    }

    static boolean packPrograms(ShaderPipeline pipeline) {
        return pipeline.packOn();
    }

    public static boolean drawsFarTerrain(ShaderPipeline pipeline) {
        return pipeline.packOn() && profile(pipeline).drawsFarTerrain();
    }

    public static boolean fogsEntities(ShaderPipeline pipeline) {
        return pipeline.packOn() && profile(pipeline).fogsEntities();
    }

    public static boolean shadowsFromFarDepth(ShaderPipeline pipeline) {
        return profile(pipeline).shadowsFromFarDepth();
    }

    static float renderScale(ShaderPipeline pipeline) {
        if (!pipeline.packOn()) return 1f;
        Chosen chosen = chosen(pipeline);
        return chosen == null ? 1f : chosen.scale();
    }

    /** The profile of the pack on; {@link ShaderPackProfiles#DEFAULT} without one, or when it cannot be read. */
    static ShaderPackProfile profile(ShaderPipeline pipeline) {
        Chosen chosen = pipeline.packOn() ? chosen(pipeline) : null;
        return chosen == null ? ShaderPackProfiles.DEFAULT : chosen.profile();
    }

    /** {@code "none"}, or the profile of the pack on and what it reads of it. */
    static String profileReport(ShaderPipeline pipeline) {
        if (!pipeline.packOn()) return "none";
        Chosen chosen = chosen(pipeline);
        if (chosen == null) return "default (its options not read)";
        return chosen.scale() < 1f
                ? String.format(Locale.ROOT, "%s, render scale %s", chosen.profile().name(), chosen.scale())
                : chosen.profile().name();
    }

    /** The profile of the pack on, chosen again only when the pipeline hands over another pack; null when it hands none. */
    private static @Nullable Chosen chosen(ShaderPipeline pipeline) {
        Object pack = pipeline.pack();
        if (pack == null) return null;
        Chosen last = chosen;
        if (last != null && last.pack() == pack) return last;
        ShaderPackProfile profile = ShaderPackProfiles.DEFAULT;
        float scale = 1f;
        ShaderPackOptions options = pipeline.options(pack);
        if (options != null) {
            try {
                profile = ShaderPackProfiles.choose(options);
                scale = profile.renderScale(options);
            } catch (RuntimeException e) {
                // A pack whose options do not read as expected draws to all of the screen.
                scale = 1f;
            }
        }
        Chosen made = new Chosen(pack, profile, scale);
        chosen = made;
        return made;
    }
}
