package fr.clixmods.livinghorizon.compat;

import org.jspecify.annotations.Nullable;

/**
 * One mod that draws terrain past the render distance, and everything Living Horizon does with
 * it: its far terrain's depth merged
 * under the entities, its fog on them, its line in {@code /livinghorizon lod} and the reader of
 * its world. {@link FarTerrainMods} holds them in order; {@link FarDepth} runs the first one
 * {@link #usable()} each frame.
 *
 * <p>An adapter reaches its mod through its {@code *Link} classes, by reflection only: the mod
 * loads with any of them or none. Only the client loads an adapter.
 */
interface FarTerrainMod {
    /** Its mod, as {@code /livinghorizon lod} names it. */
    String name();

    /** Linked or not, its fallbacks and its hooks' counts, for {@code /livinghorizon lod}. */
    String status();

    /**
     * Whether it has a depth to merge under the entities: {@link #merge} would try. Asked once a
     * frame ({@link FarDepth#noteView}), never per figure.
     */
    boolean usable();

    /**
     * Whether it merges a depth at all. One that does not (its terrain is in the game's depth
     * already, or drawn after the entities) is never {@link #usable()}.
     */
    default boolean merges() {
        return true;
    }

    /**
     * Why its depth is of no use this frame, where it has something to say (installed but too
     * old, most often); null otherwise, and the next mod of the list is asked.
     */
    @Nullable String whyNot();

    /**
     * The GL state its {@link #merge} touches, as {@link FarDepth.GlState#needs}: the bracket
     * around the merge and the occlusion test saves that much, and a step asking for more throws.
     */
    default int glSave() {
        return FarDepth.GlState.needs(1, FarDepth.GlState.SCISSOR_BOX);
    }

    /**
     * Writes its far terrain's depth into the game's, for the solid step or for the translucent
     * one ({@code late}), through {@link FarDepth}'s steps ({@code useTarget}, {@code begin},
     * {@code written}). False where it did not, the reason given to {@link FarDepth#skip}.
     */
    default boolean merge(boolean late) throws ReflectiveOperationException {
        return false;
    }

    /**
     * Whether its depth goes through the game's own GPU device this frame rather than straight
     * OpenGL ({@code FarDepthGpu}): see {@link FarDepth#gpuPath()}.
     */
    default boolean gpuPath() {
        return false;
    }

    /**
     * Whether it fades its terrain over the game's picture this frame: the figures past the
     * render distance are kept out of the fade.
     */
    default boolean fades() {
        return false;
    }

    /**
     * How much of the depth texture, {@code w} by {@code h}, the world is drawn to this frame,
     * from its bottom left corner, into {@code size}: a shader pack's render scale, which a mod
     * may know better than Iris (when the pack tells the mod itself).
     */
    default void picture(int w, int h, int[] size) throws ReflectiveOperationException {
        packScaled(w, h, size);
    }

    /** {@code w} by {@code h} under the shader pack's render scale, as Iris gives it. */
    static void packScaled(int w, int h, int[] size) {
        float fraction = IrisLink.packScale();
        size[0] = Math.round(w * fraction);
        size[1] = Math.round(h * fraction);
    }

    /**
     * Whether a shader pack reads its own depth past the game's, where our far figures must go
     * too ({@link #writeFigures}), for the pack's shadows there.
     */
    default boolean wantsFigures() throws ReflectiveOperationException {
        return false;
    }

    /** Writes our far figures into its own depth, after the entities: see {@link #wantsFigures()}. */
    default void writeFigures() throws ReflectiveOperationException {
    }

    /** The game's depth texture was made again (the window resized): what was noted of it is stale. */
    default void depthChanged() {
    }

    /**
     * A hook into a far-terrain mod's renderer says it is about to draw its terrain into whatever
     * is bound ({@link FarDepth#noteTarget()}): the adapter whose mod it is notes what it needs.
     */
    default void beforeTerrain() {
    }

    /** A hook into a far-terrain mod's renderer says it is about to fade ({@link FarDepth#beforeFade()}). */
    default void fadeHooked() {
    }

    /** Whether its depth was ever worked with this session, for {@link FarDepth#state()}. */
    default boolean started() {
        return false;
    }

    /** Compiles and deletes the OpenGL programs only it uses, throwing at the first that fails: for the game tests. */
    default void compile() {
    }

    /** Its fog on the world's entities, or null where it never changes theirs. */
    default @Nullable Fog fog() {
        return null;
    }

    /** The reader of its world, for {@link LodWorld}. */
    LodSource source();

    /**
     * A mod's fog on the world's entities ({@link FarFog}). Each method answers {@link #PASS}
     * where it is not this mod's to say, null where the entities keep the game's fog (the reason
     * given to {@link FarFog#game}), or the fog they get.
     */
    interface Fog {
        /** "Not mine": the next mod is asked. */
        DhFog.Ramps PASS = new DhFog.Ramps(0, 0, 0, 0, 0);
        DhFog.Smooth PASS_SMOOTH = new DhFog.Smooth(0, 0, false, 0);

        /**
         * Whether it takes the game's fog away and fogs its terrain itself, rather than capping
         * the game's: those are asked first.
         */
        boolean replaces();

        /** From 1.21.6, from the game's two ramps this frame. */
        default DhFog.@Nullable Ramps ramps(float environmentalStart, float environmentalEnd,
                                           float renderDistanceStart, float renderDistanceEnd) {
            return PASS;
        }

        /** Before 1.21.6, from where the game's fog starts this frame. */
        default DhFog.@Nullable Smooth smooth(float start) {
            return PASS_SMOOTH;
        }
    }
}
