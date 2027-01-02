package fr.clixmods.livinghorizon.compat.terrain.depth;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.compat.gl.GlCache;
import fr.clixmods.livinghorizon.compat.gl.GlCalls;
import fr.clixmods.livinghorizon.compat.gl.GlPrograms;
import fr.clixmods.livinghorizon.compat.gl.GlState;
import fr.clixmods.livinghorizon.compat.shader.ShaderPacks;
import fr.clixmods.livinghorizon.compat.terrain.FarTerrainMod;
import fr.clixmods.livinghorizon.compat.terrain.FarTerrainMods;
import fr.clixmods.livinghorizon.compat.terrain.FarTerrainFade;
import fr.clixmods.livinghorizon.render.DepthFar;
//? if >=1.21.5
import com.mojang.blaze3d.opengl.GlTexture;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL33C;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * The far terrain's depth in the depth buffer while the entities are drawn, and only then: so
 * that a distant mob behind a hill of the far terrain is hidden by the hill, pixel by pixel, like any mob behind any block. Around the one call that draws the entities:
 *
 * <ol>
 *   <li>before: the depth is saved, then the first usable far-terrain mod of
 *       {@link FarTerrainMods} writes its terrain into it ({@link DepthMerge#merge}), and that
 *       state is saved too;</li>
 *   <li>the entities are drawn, tested against the far terrain like against any block;</li>
 *   <li>after: wherever the depth is still what the mod wrote, the saved one comes back;
 *       wherever an entity was drawn, its depth stays.</li>
 * </ol>
 *
 * <p>From 26.1 the translucent parts of the entities have a step of their own, bracketed the
 * same way: see {@link #beforeTranslucent}. A mod that fades its terrain over the picture
 * ({@link FarTerrainFade}) has one too: see {@link #beforeFade}.
 *
 * <p>This class holds the frame's sequence only: the brackets, the part of the picture worked
 * on, the copies, the GL state saved and the timings. It names no mod: what is done with each
 * is in its adapter. The other mods' own textures are read, never written, but for our own
 * figures' pixels: see {@link FigureDepth}. Every GL state touched is put back, and any
 * failure turns this off for the session.
 */
public final class FarDepth {
    private static boolean ready, broken;

    /**
     * What this frame has done so far, step by step: everything here is forgotten as the level
     * starts to render ({@link #noteView}), and each step checks that the one before it ran
     * (see {@link #outOfOrder}). Only what lives longer - the textures, what the last frame
     * did, for the debug panel - is kept outside it.
     *
     * <p>The steps, in order: {@link #noteView} (the matrices); {@link #noteTarget} (a far-terrain
     * mod draws its terrain); {@link #arm} (the world's entities are submitted); {@link #before} and
     * {@link #after} around the solid step that draws them; from 26.1 {@link #beforeTranslucent}
     * and {@link #afterTranslucent} around their translucent step; {@link #beforeFade} and
     * {@link #afterFade} around each fade of a far-terrain mod; {@link #drawDebugView} with the
     * HUD. {@link #noteWorldProjection} comes before all of them, from the game renderer.
     */
    private static final class Frame {
        /** Armed between the entities being submitted and drawn, in the world's main pass. */
        boolean armed;
        /** {@link #before()} ran since the entities were armed. */
        boolean began;
        /** Whether {@link #before()} wrote the far terrain's depth, so that {@link #after()} must undo it. */
        boolean merged;
        /** The mod whose depth {@link #before()} merged: the translucent step merges the same one. */
        @Nullable FarTerrainMod mergedBy;
        /** The depth was copied without the far terrain's: for the debug view, or for a far-terrain mod's fade. */
        boolean captured;
        /** Whether {@link #after()} writes our far figures into a mod's own depth: {@code figuresTo}'s. */
        boolean intoMod;
        @Nullable FigureDepth figuresTo;
        /** What {@code FarDepthGpu} is to do: see {@link #gpuMerge()}. */
        boolean gpuMerge, gpuFade;
        /** The entities of this frame are known: {@code written} before them, {@code drawn} after. */
        boolean fadeMask;
        /** Between {@link #beforeFade()} and {@link #afterFade()}: the depth to give back is in {@code faded}. */
        boolean fading;
        /** The translucent step: see {@link #beforeTranslucent}. */
        @Nullable Object lateOwner;
        boolean lateMerge, lateCopy, lateMerged, lateBegan;
        /** The depth view's "after the entities" is the copy after the translucent step this frame. */
        boolean lateShown;
        /**
         * Whether {@code lateWritten} and {@code lateDrawn} hold this frame's translucent step, before
         * and after it, for a far-terrain mod's fade: it runs after that step and would paint its
         * terrain over the translucent figures (players, slimes) the solid step's copies miss.
         */
        boolean lateFade;

        void reset() {
            armed = began = merged = captured = intoMod = gpuMerge = gpuFade = fadeMask = fading = false;
            mergedBy = null;
            figuresTo = null;
            lateOwner = null;
            lateMerge = lateCopy = lateMerged = lateBegan = lateShown = lateFade = false;
        }
    }

    private static final Frame FRAME = new Frame();
    /** The first step found out of order this session, for {@code /livinghorizon lod}; null while none was. */
    private static @Nullable String outOfOrder;

    /**
     * A step that came where it should not: the hook before it is missing (renamed by the game
     * or by a far-terrain mod or Iris) or another mod changed the order. Said once, in the
     * log and in {@code /livinghorizon lod}: the far terrain's depth is likely wrong from then on.
     */
    private static void outOfOrder(String what) {
        if (outOfOrder != null) return;
        outOfOrder = what;
        LivingHorizonClient.LOGGER.warn("The far terrain's depth steps came out of order ({}): distant mobs may show through it", what);
    }

    /** The first step found out of order, for the game tests; null while none was. */
    public static @Nullable String outOfOrder() {
        return outOfOrder;
    }

    private static int target, depthTexture;
    /** The restore's program. */
    private static int program;
    private static int state;
    /** Why the last frame did nothing, for {@code /livinghorizon lod}. */
    private static String reason = "no frame yet";

    private FarDepth() {
    }

    /** Our own framebuffer around the game's depth, when the mod's own could not be noted. */
    private static int ownTarget, ownTargetDepth;
    /**
     * How much of the depth texture the world is drawn to, from its bottom left corner: all of
     * it, or less under a shader pack's render scale, where the pack draws the
     * world - entities included - in the corner and stretches it to the screen afterwards.
     */
    private static int pictureWidth, pictureHeight;

    /**
     * A far-terrain mod is about to draw its terrain into whatever is bound (a hook into its
     * renderer): each merge notes what it needs ({@link DepthMerge#beforeTerrain}).
     */
    public static void noteTarget() {
        FarTerrainMods.beforeTerrain(broken ? null : mod);
    }

    /**
     * Whether a far-terrain mod fades its terrain over the game's picture this frame: then
     * anything drawn past the render distance must say so, even where no terrain stands
     * between it and the eye, or the fade paints its terrain over it.
     */
    public static boolean fadesOverFigures() {
        return FarConfig.get().optDhFade && FarTerrainMods.anyFades();
    }

    /** The world's entities are submitted: the next drawing of features is theirs. */
    public static void arm() {
        FRAME.armed = true;
        FRAME.fadeMask = false;
        FRAME.lateFade = false;
        FRAME.gpuMerge = false;
        FRAME.gpuFade = false;
    }

    // --- Without OpenGL ---------------------------------------------------------------------

    /** This frame's view-projection, relative to the camera, as the world is drawn: {@link OcclusionQueries} reads it too. */
    private static final Matrix4f VIEW_PROJECTION = new Matrix4f();
    /** {@code FarDepthGpu} exists (26.3) and has run. */
    private static boolean gpuAvailable;

    public static void gpuAvailable() {
        if (gpuAvailable) return;
        gpuAvailable = true;
        gpuPath = workOutGpuPath() ? 1 : 0;
    }

    /** {@link #gpuPath()} as worked out at the start of this frame: 1 yes, 0 no, -1 before the first frame. */
    private static int gpuPath = -1;

    /**
     * Whether the far terrain's depth goes through the game's own GPU device this frame rather
     * than straight OpenGL: always with Vulkan; with OpenGL too when the mod merged says so
     * ({@link GpuDepth#preferred()}). Worked out once a frame ({@link #noteView}): the
     * adapters ask their mods through reflection, and every distant mob asks it.
     */
    public static boolean gpuPath() {
        int known = gpuPath;
        return known >= 0 ? known == 1 : workOutGpuPath();
    }

    private static boolean workOutGpuPath() {
        mod = FarTerrainMods.first();
        if (!DepthFar.openGl()) return true;
        if (!gpuAvailable) return false;
        if (!broken) ready = true;
        FarTerrainMod first = mod;
        DepthMerge depth = first == null ? null : first.depth();
        GpuDepth gpu = depth == null ? null : depth.gpu();
        return gpu != null && gpu.preferred();
    }

    /**
     * The first usable far-terrain mod of {@link FarTerrainMods}, worked out with {@link #gpuPath}
     * once a frame ({@link #noteView}): a few cached answers, no reflection, nothing allocated.
     */
    private static @Nullable FarTerrainMod mod;

    /** The mod whose depth is merged this frame: {@link #mod}, none after a failure. */
    private static @Nullable FarTerrainMod merging() {
        if (broken) return null;
        ready = true;
        return mod;
    }

    /**
     * What {@code FarDepthGpu} is to do this frame when the game draws with Vulkan, where
     * nothing here may talk to OpenGL: merge the far terrain's depth before the entities, keep
     * the figures out of its fade. It draws through the game's own GPU device instead.
     */
    public static boolean gpuMerge() {
        // Only inside the world's bracket: the flag stays set for the rest of the frame, and an
        // impostor bake draws its figures through the same step, into a target of its own.
        return FRAME.gpuMerge && FRAME.armed;
    }

    /** Whether the merge is on this frame, once {@link #gpuMerge()} let it start: the translucent step's too. */
    public static boolean gpuMerges() {
        return FRAME.gpuMerge;
    }

    /** Whether a far-terrain mod's fade is to leave the figures alone this frame. */
    public static boolean gpuFade() {
        return FRAME.gpuFade;
    }

    /** {@link #gpuFade()}, for the world's entities about to be drawn: see {@link #gpuMerge()}. */
    public static boolean gpuFigures() {
        return FRAME.gpuFade && FRAME.armed;
    }

    public static Matrix4fc viewProjection() {
        return VIEW_PROJECTION;
    }

    /** What the GPU path did, for {@code /livinghorizon lod} and the debug panel. */
    public static void gpuResult(boolean done, String why, int w, int h) {
        mergedLastFrame = done;
        if (done) {
            state = 1;
            DepthCopies.showSize(w, h);
        } else {
            state = 0;
            reason = why;
        }
    }

    /** Just before the entities are drawn. */
    public static void before() {
        long started = Profile.begin(Profile.Section.DEPTH_BEFORE);
        try {
            beforeEntities();
        } finally {
            Profile.end(Profile.Section.DEPTH_BEFORE, started);
        }
    }

    private static void beforeEntities() {
        // From 26.2 a pack's shadow pass draws its entities through the same steps as the world's,
        // after the world's are submitted: left alone, it took the bracket meant for the world's
        // entities, and the world's were drawn without it.
        if (!FRAME.armed || ShaderPacks.shadowPass()) return;
        FRAME.began = true;
        FRAME.merged = false;
        FRAME.captured = false;
        FRAME.intoMod = false;
        FRAME.lateShown = false;
        FarConfig config = FarConfig.get();
        boolean wanted = DepthRegion.startFrame(config);
        try {
            if (gpuPath()) {
                boolean far = wanted && config.anyFar();
                FRAME.gpuMerge = far && config.depthOcclusion && FarTerrainMods.gpuReady() != null;
                // Under a shader pack nothing fades over the picture: the pack lays the terrain in.
                FRAME.gpuFade = far && config.optDhFade && FarTerrainMods.anyFades();
                var main = Minecraft.getInstance().getMainRenderTarget();
                boolean seen = gpuRegion(main.width, main.height);
                // Every figure just off the screen: nothing to hide, and the game refuses an empty scissor.
                if (!seen) FRAME.gpuMerge = FRAME.gpuFade = false;
                if (!FRAME.gpuMerge) {
                    reason = wanted && seen ? "the far terrain's depth is not usable" : "nothing far to hide this frame";
                    mergedLastFrame = false;
                }
                return;
            }
            boolean merging = wanted && config.anyFar() && config.depthOcclusion;
            boolean queries = wanted && config.anyDistant() && config.hideOccludedMobs && config.optOcclusionQueries
                    && OcclusionQueries.wantsDepth();
            // The merge and the test both draw: the GL state is saved once around the two, as much
            // as the mod merged says its merge touches. Less than a step asks for throws, and turns
            // the merge off. With nothing to merge, the test saves the little it changes itself.
            FarTerrainMod chosen = merging && queries ? merging() : null;
            GlState gl = chosen == null ? null : GlState.save(depthOf(chosen).glSave());
            try {
                if (!wanted) {
                    reason = "nothing far to hide this frame";
                } else if (merging) {
                    FarTerrainMod by = merging();
                    if (by != null) {
                        FRAME.merged = merge(by, false);
                        if (FRAME.merged) FRAME.mergedBy = by;
                    }
                    // Why a mod is of no use (too old, most often), not what an earlier frame said.
                    else reason = FarTerrainMods.whyNone();
                }
                // A mod's fade over the picture needs to know where the entities are.
                boolean fade = wanted && config.anyFar() && config.optDhFade && FarTerrainMods.anyFades();
                // A pack that keeps the far terrain's depth apart reads the mod's own depth past the
                // game's: our far figures go there too.
                FarTerrainMod by = wanted && config.anyFar() && config.optVoxyShadows && DepthRegion.figureCount() > 0 ? merging() : null;
                FigureDepth into = by == null ? null : depthOf(by).figures();
                boolean figuresInto = into != null && into.wanted();
                boolean onCopy = queries && (testOnCopy || FarTerrainMods.anyInstalled());
                // The depth view shows the game's depth even when there was nothing to merge.
                if (!FRAME.merged && (config.debugDepthView != 0 || fade || onCopy || figuresInto)) FRAME.captured = capture();
                FRAME.intoMod = figuresInto && (FRAME.merged || FRAME.captured);
                FRAME.figuresTo = FRAME.intoMod ? into : null;
                FRAME.fadeMask = fade && (FRAME.merged || FRAME.captured) && target == ownTarget;
                // The depth as it is now - far terrain in it, entities not yet - is what hides distant mobs.
                // Tested on its copy: the game's own texture, which a far-terrain mod may read later in
                // the frame, is never attached anywhere else in the middle of the frame. Without such a
                // mod nothing needs the copy, and the game's own depth is tested against.
                if (queries && (FRAME.merged || FRAME.captured)) OcclusionQueries.run(DepthCopies.written, DepthCopies.width, DepthCopies.height);
                else if (queries && !onCopy) testOnGameDepth();
            } finally {
                if (gl != null) gl.restore();
            }
        } catch (Throwable e) {
            fail(e);
        }
        mergedLastFrame = FRAME.merged;
    }

    /** The projection the world is drawn with this frame, view bobbing in it, from 26.1. */
    private static final Matrix4f WORLD_PROJECTION = new Matrix4f();
    private static boolean worldProjection;

    /**
     * From 26.1 the level renderer is handed the camera's projection, and only the GPU the one
     * the world is drawn with: view bobbing, the hurt tilt and nausea multiplied in. Noted just
     * before, for {@link #noteView}.
     */
    public static void noteWorldProjection(Matrix4f projection) {
        WORLD_PROJECTION.set(projection);
        worldProjection = true;
    }

    /** The level starts to render: a new frame, and its matrices, for {@link OcclusionQueries} too. */
    public static void noteView(Matrix4f modelView, Matrix4f projection) {
        // What the last frame left open: a step after it never ran.
        if (FRAME.merged || FRAME.captured) outOfOrder("the entities' depth was not given back after them");
        else if (FRAME.lateMerged || FRAME.lateBegan) outOfOrder("the translucent step's depth was not given back after it");
        else if (FRAME.fading) outOfOrder("a far-terrain mod's fade did not end");
        FRAME.reset();
        DepthFar.noteFrame();
        gpuPath = workOutGpuPath() ? 1 : 0;
        // Its field of view and depth layout come from the camera's own: the bobbing would sway them.
        DepthFar.noteProjection(projection);
        // Whatever is tested against the world's depth is projected the way the world was drawn.
        Matrix4f asDrawn = worldProjection ? WORLD_PROJECTION : projection;
        VIEW_PROJECTION.set(asDrawn).mul(modelView);
        OcclusionQueries.viewNoted();
    }

    /**
     * Whether {@link #after()} is about to give the depth back, or to read what the entities
     * drew. From 1.21.9 to 26.1 the call it follows only fills the world's buffers, and the
     * game draws what is left in them afterwards: drawn after the depth is given back, that
     * part of the entities showed through the far terrain (a villager's clothes without the
     * villager). The caller draws it first.
     */
    public static boolean givesBack() {
        return FRAME.armed && (FRAME.merged || FRAME.captured) && !ShaderPacks.shadowPass();
    }

    /** Just after the entities are drawn, where they have no translucent step of their own. */
    public static void after() {
        after(null);
    }

    /**
     * Just after the solid parts of the entities are drawn, by {@code owner}: its translucent
     * step follows, see {@link #beforeTranslucent}. Null where the call drew them all.
     */
    public static void after(@Nullable Object owner) {
        long started = Profile.begin(Profile.Section.DEPTH_AFTER);
        try {
            afterEntities(owner);
        } finally {
            Profile.end(Profile.Section.DEPTH_AFTER, started);
        }
    }

    private static void afterEntities(@Nullable Object owner) {
        if (!FRAME.armed || ShaderPacks.shadowPass()) return;
        if (!FRAME.began) outOfOrder("the entities were drawn without the step before them");
        FRAME.armed = false;
        FRAME.lateMerge = FRAME.lateCopy = FRAME.lateMerged = FRAME.lateFade = false;
        try {
            // Both draw: the GL state is saved once around the two.
            GlState gl = FRAME.merged && FRAME.intoMod
                    ? GlState.save(3, (target == ownTarget ? 0 : GlState.COLOUR) | GlState.SCISSOR_BOX) : null;
            try {
                if (FRAME.merged) restore(false);
                // Captured only: the copy after the entities is read by the debug view, a mod's fade
                // and our figures into a mod's own depth, and made for nothing otherwise.
                else if (FRAME.captured && (FRAME.intoMod || FRAME.fadeMask || FarConfig.get().debugDepthView != 0)) {
                    DepthCopies.copy(depthTexture, DepthCopies.drawn);
                }
                if (FRAME.intoMod && FRAME.figuresTo != null) FRAME.figuresTo.write(KIT);
            } finally {
                if (gl != null) gl.restore();
            }
            FRAME.lateOwner = owner;
            FRAME.lateMerge = owner != null && FRAME.merged;
            // A mod's fade must know the translucent figures too (a player, a slime).
            FRAME.lateCopy = owner != null && !FRAME.merged && FRAME.captured
                    && (FarConfig.get().debugDepthView == 3 || FRAME.fadeMask);
        } catch (Throwable e) {
            fail(e);
        }
        FRAME.merged = false;
        FRAME.captured = false;
        FRAME.intoMod = false;
    }

    // --- The translucent step -----------------------------------------------------------------


    private static boolean late(Object owner) {
        return owner == FRAME.lateOwner && (FRAME.lateMerge || FRAME.lateCopy) && !ShaderPacks.shadowPass();
    }

    /**
     * Just before the translucent parts of the entities are drawn, by {@code owner}. From 26.1
     * the translucent parts of the entities (a slime's outer layer) are drawn in a step of their
     * own, after the solid one. Iris copies the game's depth for the pack just before it, so the
     * far terrain's depth is out of it then: it goes back in at the start of that step, after
     * the copy, and out again at its end, the same way as for the solid step. Only for the one
     * whose solid step it follows: Iris draws the hand with another, in between.
     */
    public static void beforeTranslucent(Object owner) {
        long started = Profile.begin(Profile.Section.DEPTH_BEFORE_TRANSLUCENT);
        try {
            beforeLate(owner);
        } finally {
            Profile.end(Profile.Section.DEPTH_BEFORE_TRANSLUCENT, started);
        }
    }

    private static void beforeLate(Object owner) {
        if (!late(owner)) return;
        FRAME.lateBegan = true;
        try {
            if (FRAME.lateMerge) FRAME.lateMerged = FRAME.mergedBy != null && merge(FRAME.mergedBy, true);
            else {
                DepthCopies.prepareLate();
                DepthCopies.copy(depthTexture, DepthCopies.lateWritten);
            }
        } catch (Throwable e) {
            fail(e);
            FRAME.lateMerge = FRAME.lateCopy = FRAME.lateMerged = FRAME.lateBegan = false;
        }
    }

    /** Whether {@link #afterTranslucent} is about to give the depth back, or to copy it: see {@link #givesBack()}. */
    public static boolean givesBackTranslucent(Object owner) {
        return late(owner) && (FRAME.lateMerged || FRAME.lateCopy);
    }

    /** Just after the translucent parts of the entities are drawn, by {@code owner}. */
    public static void afterTranslucent(Object owner) {
        long started = Profile.begin(Profile.Section.DEPTH_AFTER_TRANSLUCENT);
        try {
            afterLate(owner);
        } finally {
            Profile.end(Profile.Section.DEPTH_AFTER_TRANSLUCENT, started);
        }
    }

    private static void afterLate(Object owner) {
        if (!late(owner)) return;
        if (!FRAME.lateBegan) outOfOrder("the translucent step was drawn without the step before it");
        try {
            if (FRAME.lateMerged) restore(true);
            else if (FRAME.lateCopy) DepthCopies.copy(depthTexture, DepthCopies.lateDrawn);
            FRAME.lateShown = FRAME.lateMerged || FRAME.lateCopy;
            FRAME.lateFade = FRAME.fadeMask && FRAME.lateShown;
        } catch (Throwable e) {
            fail(e);
        }
        FRAME.lateMerge = FRAME.lateCopy = FRAME.lateMerged = FRAME.lateBegan = false;
        FRAME.lateOwner = null;
    }


    /** The world is drawn: see {@link DepthView#worldDrawn()}. */
    public static void worldDrawn() {
        DepthView.worldDrawn();
    }

    private static boolean mergedLastFrame;

    /** Whether the far terrain's depth was merged in the last frame, for the debug panel. */
    public static boolean mergedLastFrame() {
        return mergedLastFrame;
    }

    /** For the game tests only: the hidden-mob boxes are tested on a copy even without a far-terrain mod. */
    public static boolean testOnCopy;

    /**
     * Without a far-terrain mod, the hidden-mob boxes are tested against the game's own depth, which
     * they never write: a copy would be made for them alone.
     */
    private static void testOnGameDepth() throws ReflectiveOperationException {
        int depth = mainTexture(true);
        if (depth == 0) return;
        int w = GlCache.width(depth), h = GlCache.height(depth);
        if (w <= 0 || h <= 0) return;
        notePicture(w, h);
        OcclusionQueries.run(depth, w, h);
    }

    /**
     * The game's depth as it is, when there was nothing to merge (a far-terrain mod writing into
     * it already, or not usable): one copy, {@code written}, for the occlusion boxes, a mod's fade
     * and our figures into a mod's own depth. The copy before anything, {@code saved}, only the debug view
     * reads here: a full-screen copy is not made for nobody. Keep it that way: with the one-draw
     * occlusion ({@code OcclusionQueries}) this is part of the frame-rate gain the author measured
     * (70 to 100 FPS); a full-screen depth copy per frame for nothing is never to come back.
     */
    private static boolean capture() throws ReflectiveOperationException {
        target = ownTarget();
        if (target == 0) return false;
        depthTexture = ownTargetDepth;
        int w = GlCache.width(depthTexture), h = GlCache.height(depthTexture), f = GlCache.format(depthTexture);
        if (w <= 0 || h <= 0) return false;
        prepare(w, h, f);
        notePicture(w, h);
        DepthRegion.region(VIEW_PROJECTION, DepthCopies.width, DepthCopies.height, pictureWidth, pictureHeight);
        if (FarConfig.get().debugDepthView != 0) DepthCopies.copy(depthTexture, DepthCopies.saved);
        DepthCopies.copy(depthTexture, DepthCopies.written);
        return true;
    }

    // --- Debug view: see DepthView -----------------------------------------------------------

    /** Draws one of the depth copies of the last frame over the screen: see {@link DepthView#draw}. */
    public static void drawDebugView(int mode) {
        DepthView.draw(mode);
    }

    /** Whether the depth view's "after the entities" is the copy after the translucent step this frame. */
    static boolean lateShown() {
        return FRAME.lateShown;
    }

    /** The game's depth texture this frame's merge or copy used; 0 before any. */
    static int depthTexture() {
        return depthTexture;
    }

    /** For {@code /livinghorizon lod}. */
    public static String state() {
        String state = currentState();
        return outOfOrder == null ? state : state + " (steps out of order: " + outOfOrder + ")";
    }

    private static String currentState() {
        if (!ready && !FarTerrainMods.anyStarted()) return "not started";
        if (broken) return "off";
        return switch (state) {
            // On in an earlier frame says nothing of this one: why this one did nothing, then.
            case 1 -> mergedLastFrame ? "on, " + DepthCopies.width + "x" + DepthCopies.height
                    + (DepthRegion.partialOf(DepthCopies.width, DepthCopies.height) ? " (around the figures: " + DepthRegion.width() + "x" + DepthRegion.height() + ")" : "") : "waiting: " + reason;
            case 2 -> "not needed (" + ownDepthBy + " writes its own depth)";
            default -> "waiting: " + reason;
        };
    }

    // --- Before -------------------------------------------------------------------------

    /**
     * The OpenGL name of the main render target's depth or colour texture, 0 when it has
     * none OpenGL knows (Vulkan from 26.2). Before 1.21.5 the target held the names itself.
     */
    static int mainTexture(boolean depth) {
        Minecraft minecraft = Minecraft.getInstance();
        //? if >=1.21.5 {
        var texture = depth ? minecraft.getMainRenderTarget().getDepthTexture() : minecraft.getMainRenderTarget().getColorTexture();
        return texture instanceof GlTexture gl ? gl.glId() : 0;
        //?} else {
        /*return depth ? minecraft.getMainRenderTarget().getDepthTextureId() : minecraft.getMainRenderTarget().getColorTextureId();
        *///?}
    }

    /** A framebuffer of our own around the main render target's depth texture. */
    private static int ownTarget() {
        int depth = mainTexture(true);
        if (depth == 0) return 0;
        if (ownTargetDepth != depth) {
            FarTerrainMods.depthChanged();
        }
        ownTarget = attachDepth(ownTarget, depth);
        ownTargetDepth = depth;
        return ownTarget;
    }

    /**
     * Notes how much of the depth texture the world is drawn to, at most {@code w} by
     * {@code h}, as the mod merged says ({@link DepthMerge#picture}): under a pack that renders
     * smaller, everything here works in that corner - the far depth written there, the depth view
     * and the occlusion queries.
     */
    private static void notePicture(int w, int h) throws ReflectiveOperationException {
        FarTerrainMod by = merging();
        if (by != null) depthOf(by).picture(w, h, PICTURE);
        else DepthMerge.packScaled(w, h, PICTURE);
        pictureWidth = PICTURE[0];
        pictureHeight = PICTURE[1];
    }

    private static final int[] PICTURE = new int[2];

    /** The width the world is drawn to in the depth this frame, for {@link OcclusionQueries}. */
    static int pictureWidth() {
        return pictureWidth;
    }

    /** The height the world is drawn to in the depth this frame, for {@link OcclusionQueries}. */
    static int pictureHeight() {
        return pictureHeight;
    }

    private static boolean skip(String why) {
        reason = why;
        return false;
    }

    // --- For the adapters' merges ------------------------------------------------------------

    private static int targetWidth, targetHeight, targetFormat;

    /**
     * The framebuffer the merge draws into, and its depth texture: ours around the game's
     * ({@link #ownTarget()}), or another mod's, whose depth attachment must be a texture. False,
     * the reason noted, where there is none or it has no size.
     */
    private static boolean useTarget(int framebuffer) {
        target = framebuffer;
        if (target == 0) return skip("no framebuffer to draw into");
        if (target == ownTarget) {
            // Ours: the main depth texture was attached to it just now.
            depthTexture = ownTargetDepth;
        } else {
            if (GlCache.attachmentType(target, GL30C.GL_DEPTH_ATTACHMENT) != GL11C.GL_TEXTURE) {
                return skip("the depth is not a texture");
            }
            depthTexture = GlCache.attachmentName(target, GL30C.GL_DEPTH_ATTACHMENT);
        }
        targetWidth = GlCache.width(depthTexture);
        targetHeight = GlCache.height(depthTexture);
        targetFormat = GlCache.format(depthTexture);
        if (targetWidth <= 0 || targetHeight <= 0) return skip("the depth texture has no size");
        return true;
    }

    /**
     * The merge starts: the copies are made at the target's size, the picture noted (at most
     * {@code pictureW} by {@code pictureH}), the part worked on worked out (the solid step only),
     * and the depth saved as it is. Returns the copy it was saved to.
     */
    private static int begin(boolean late, int pictureW, int pictureH) throws ReflectiveOperationException {
        prepare(targetWidth, targetHeight, targetFormat);
        notePicture(pictureW, pictureH);
        if (late) DepthCopies.prepareLate();
        else DepthRegion.region(VIEW_PROJECTION, DepthCopies.width, DepthCopies.height, pictureWidth, pictureHeight);
        int before = late ? DepthCopies.lateSaved : DepthCopies.saved;
        DepthCopies.copy(depthTexture, before);
        return before;
    }

    /** The merge drew the far terrain's depth in: it is copied for the restore. True. */
    private static boolean written(boolean late) {
        DepthCopies.copy(depthTexture, late ? DepthCopies.lateWritten : DepthCopies.written);
        state = 1;
        return true;
    }

    /** The mod writes its depth into the game's itself this frame: nothing to merge. False. */
    private static boolean notNeeded() {
        state = 2;
        ownDepthBy = mergingNow != null ? mergingNow.name() : "";
        return false;
    }

    /** The mod that last wrote its own depth into the game's, for {@link #state()}. */
    private static String ownDepthBy = "";

    /** The merge running now, for {@link #notNeeded()}. */
    private static @Nullable FarTerrainMod mergingNow;

    /** The merge of a mod of the list: every one the list chooses has one. */
    private static DepthMerge depthOf(FarTerrainMod mod) {
        DepthMerge depth = mod.depth();
        if (depth == null) throw new IllegalStateException(mod.name() + " has no depth to merge");
        return depth;
    }

    /** Runs {@code mod}'s merge with this frame's {@link MergeFrame}. */
    private static boolean merge(FarTerrainMod mod, boolean late) throws ReflectiveOperationException {
        mergingNow = mod;
        try {
            return depthOf(mod).merge(KIT, late);
        } finally {
            mergingNow = null;
        }
    }

    /** What the merges are handed: this frame's target, copies and region. */
    private static final MergeFrame KIT = new MergeFrame() {
        @Override
        public int ownTarget() {
            return FarDepth.ownTarget();
        }

        @Override
        public boolean useTarget(int framebuffer) {
            return FarDepth.useTarget(framebuffer);
        }

        @Override
        public int target() {
            return target;
        }

        @Override
        public int targetWidth() {
            return targetWidth;
        }

        @Override
        public int targetHeight() {
            return targetHeight;
        }

        @Override
        public int begin(boolean late, int pictureW, int pictureH) throws ReflectiveOperationException {
            return FarDepth.begin(late, pictureW, pictureH);
        }

        @Override
        public boolean written(boolean late) {
            return FarDepth.written(late);
        }

        @Override
        public boolean skip(String why) {
            return FarDepth.skip(why);
        }

        @Override
        public boolean notNeeded() {
            return FarDepth.notNeeded();
        }

        @Override
        public int pictureWidth() {
            return pictureWidth;
        }

        @Override
        public int pictureHeight() {
            return pictureHeight;
        }

        @Override
        public Matrix4fc viewProjection() {
            return VIEW_PROJECTION;
        }

        @Override
        public void scissor() {
            DepthRegion.scissor();
        }

        @Override
        public boolean partial() {
            return DepthRegion.partial();
        }

        @Override
        public boolean scissorWithin(int x, int y, int w, int h) {
            return DepthRegion.scissorWithin(x, y, w, h);
        }

        @Override
        public boolean unscissored() {
            return DepthRegion.unscissored();
        }

        @Override
        public void unscissor() {
            DepthRegion.unscissor();
        }

        @Override
        public int figureRectangles(int[] rectangles, int w, int h) {
            return DepthRegion.figureRectangles(VIEW_PROJECTION, rectangles, w, h);
        }

        @Override
        public int writtenCopy() {
            return DepthCopies.written;
        }

        @Override
        public int drawnCopy() {
            return DepthCopies.drawn;
        }

        @Override
        public int vertexArray() {
            return DepthCopies.vertexArray;
        }

        @Override
        public int attachDepth(int framebuffer, int depth) {
            return FarDepth.attachDepth(framebuffer, depth);
        }
    };

    // --- After --------------------------------------------------------------------------

    /** Gives the depth back after the solid step, or after the translucent one ({@code late}). */
    private static void restore(boolean late) {
        int before = late ? DepthCopies.lateSaved : DepthCopies.saved, withFar = late ? DepthCopies.lateWritten : DepthCopies.written, after = late ? DepthCopies.lateDrawn : DepthCopies.drawn;
        DepthCopies.copy(depthTexture, after);
        // The framebuffer a mod drew into has colour; ours has none, and needs neither blending
        // nor the colour masks touched.
        boolean colour = target != ownTarget;
        GlState gl = GlState.save(3, (colour ? GlState.COLOUR : 0) | GlState.SCISSOR_BOX);
        try {
            GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, target);
            // Outside the part merged, the depth is as the game left it: nothing to put back.
            DepthRegion.scissor();
            GL11C.glDisable(GL11C.GL_CULL_FACE);
            GL11C.glDisable(GL11C.GL_STENCIL_TEST);
            if (colour) {
                GL11C.glDisable(GL11C.GL_BLEND);
                GL11C.glColorMask(false, false, false, false);
            }
            GL11C.glEnable(GL11C.GL_DEPTH_TEST);
            GL11C.glDepthFunc(GL11C.GL_ALWAYS);
            GL11C.glDepthMask(true);
            GL11C.glViewport(0, 0, DepthCopies.width, DepthCopies.height);
            GL20C.glUseProgram(program);
            GL30C.glBindVertexArray(DepthCopies.vertexArray);
            for (int unit = 0; unit < 3; unit++) {
                GL33C.glBindSampler(unit, 0);
                GlCalls.bindTextureUnit(unit, unit == 0 ? before : unit == 1 ? withFar : after);
            }
            GL11C.glDrawArrays(GL11C.GL_TRIANGLES, 0, 3);
        } finally {
            gl.restore();
        }
    }

    // --- What the far terrain's depth must cover: see DepthRegion ------------------------------

    /**
     * Called for anything drawn past the render distance, whose place on screen is handed over
     * with {@link #figure} or {@link #around}. Without it the frame is left alone: copies of
     * the depth texture are no small cost for nothing.
     */
    public static void needed() {
        DepthRegion.needed();
    }

    /**
     * {@link #needed()}, for something whose place on screen is not handed over: the far
     * terrain's depth is worked on over the whole picture this frame.
     */
    public static void neededAnywhere() {
        DepthRegion.neededAnywhere();
    }

    /** The figures of this frame were all handed over, and the entities are not drawn yet. */
    public static void figuresKnown() {
        DepthRegion.figuresKnown();
    }

    /**
     * The rectangle the far terrain's depth is merged into and kept out of its fade on the game's
     * GPU device this frame ({@code x, y, width, height} from the bottom left), or null for the
     * whole picture: Vulkan's scissor counts from the top, so the rectangle goes to OpenGL only.
     */
    public static int @Nullable [] gpuRegion() {
        return gpuPartial ? GPU_REGION : null;
    }

    private static final int[] GPU_REGION = new int[4];
    private static boolean gpuPartial;

    /** Works out {@link #gpuRegion()} for a picture {@code w} by {@code h}; false when nothing in it needs the depth. */
    private static boolean gpuRegion(int w, int h) {
        gpuPartial = false;
        if (!DepthFar.openGl()) return true;
        DepthRegion.region(VIEW_PROJECTION, w, h, w, h);
        if (DepthRegion.empty()) return false;
        if (!DepthRegion.partial()) return true;
        gpuPartial = true;
        GPU_REGION[0] = DepthRegion.x();
        GPU_REGION[1] = DepthRegion.y();
        GPU_REGION[2] = DepthRegion.width();
        GPU_REGION[3] = DepthRegion.height();
        return true;
    }

    /** A new frame: the figures of the last one are forgotten. */
    public static void beginFigures() {
        DepthRegion.beginFigures();
    }

    /** A figure drawn past the render distance: see {@link DepthRegion#figure}. */
    public static void figure(double x, double y, double z, double radius) {
        DepthRegion.figure(x, y, z, radius);
    }

    /** Something else the far terrain's depth must cover: see {@link DepthRegion#around}. */
    public static void around(double x, double y, double z, double radius) {
        DepthRegion.around(x, y, z, radius);
    }

    /** For the game tests: see {@link DepthRegion#report}. */
    public static int[] regionReport() {
        return DepthRegion.report(VIEW_PROJECTION, DepthCopies.width, DepthCopies.height, pictureWidth, pictureHeight);
    }

    /**
     * A framebuffer of our own around a depth texture: {@code framebuffer}, or a new one when
     * 0, with {@code depth} attached again on every call. A texture deleted and made again -
     * the window resized - often gets its old name back, and a framebuffer that was not bound
     * at that moment keeps the deleted texture: kept by its name only, everything drawn
     * through it went to a picture of the old size that nobody reads any more.
     */
    static int attachDepth(int framebuffer, int depth) {
        if (framebuffer == 0) framebuffer = GlCalls.createFramebuffer();
        int kind = GlCache.format(depth);
        boolean stencil = kind == GL30C.GL_DEPTH24_STENCIL8 || kind == GL30C.GL_DEPTH32F_STENCIL8
                || kind == GL30C.GL_DEPTH_STENCIL;
        if (!stencil) GlCalls.framebufferTexture(framebuffer, GL30C.GL_DEPTH_STENCIL_ATTACHMENT, 0);
        GlCalls.framebufferTexture(framebuffer, stencil ? GL30C.GL_DEPTH_STENCIL_ATTACHMENT : GL30C.GL_DEPTH_ATTACHMENT, depth);
        return framebuffer;
    }

    // --- A far-terrain mod's fade -------------------------------------------------------------

    private static int unmaskProgram;
    private static int[] unmaskUniforms;
    private static final Matrix4f UNMASK_INVERSE = new Matrix4f();
    private static final float[] UNMASK_MATRIX = new float[16];

    /**
     * A far-terrain mod is about to fade the game's picture into its terrain (a hook into its
     * renderer; {@link FarTerrainFade}). It takes anything the game drew past the render
     * distance for terrain left over, and paints its own terrain over it - the distant mobs
     * included. For the fade, the pixels of the entities are in front of where it starts, which it leaves alone.
     */
    public static void beforeFade() {
        FarTerrainMods.fadeHooked();
        long started = Profile.begin(Profile.Section.DEPTH_BEFORE_FADE);
        try {
            beforeUnmask();
        } finally {
            Profile.end(Profile.Section.DEPTH_BEFORE_FADE, started);
        }
    }

    private static void beforeUnmask() {
        if (FRAME.armed && (FRAME.merged || FRAME.captured)) outOfOrder("a far-terrain mod's fade ran while the entities were drawn");
        if (!FRAME.fadeMask || FRAME.fading || !DepthFar.openGl()) return;
        try {
            DepthCopies.copy(depthTexture, DepthCopies.faded);
            // Our own framebuffer (the mask is only made there), depth only: blending and the
            // colour masks are left alone.
            GlState gl = GlState.save(3, GlState.SCISSOR_BOX);
            try {
                GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, target);
                // The copies are this frame's only there; the figures are all inside it.
                DepthRegion.scissor();
                GL11C.glDisable(GL11C.GL_CULL_FACE);
                GL11C.glDisable(GL11C.GL_STENCIL_TEST);
                GL11C.glEnable(GL11C.GL_DEPTH_TEST);
                GL11C.glDepthFunc(GL11C.GL_ALWAYS);
                GL11C.glDepthMask(true);
                GL11C.glViewport(0, 0, DepthCopies.width, DepthCopies.height);
                if (unmaskProgram == 0) {
                    unmaskProgram = GlPrograms.fullScreen("Fade mask", UNMASK, "current", "written", "drawn");
                    unmaskUniforms = GlPrograms.uniforms(unmaskProgram, "misread", "empty", "game", "zeroToOne", "inverseViewProjection");
                }
                GL20C.glUseProgram(unmaskProgram);
                setUnmaskUniforms(FarTerrainMods.fadeEmpty());
                GL30C.glBindVertexArray(DepthCopies.vertexArray);
                for (int unit = 0; unit < 3; unit++) {
                    GL33C.glBindSampler(unit, 0);
                    GlCalls.bindTextureUnit(unit, unit == 0 ? DepthCopies.faded : unit == 1 ? DepthCopies.written : DepthCopies.drawn);
                }
                GL11C.glDrawArrays(GL11C.GL_TRIANGLES, 0, 3);
                // The translucent step's figures, drawn after the solid ones: tested against the same copy.
                if (FRAME.lateFade) {
                    GlCalls.bindTextureUnit(1, DepthCopies.lateWritten);
                    GlCalls.bindTextureUnit(2, DepthCopies.lateDrawn);
                    GL11C.glDrawArrays(GL11C.GL_TRIANGLES, 0, 3);
                }
            } finally {
                gl.restore();
            }
            FRAME.fading = true;
        } catch (Throwable e) {
            FRAME.fadeMask = false;
            fail(e);
        }
    }

    /** What {@link #UNMASK} asks, its program in use; {@code empty}: what the fade takes for sky. */
    private static void setUnmaskUniforms(float empty) {
        float[] terms = DepthFar.terms(Minecraft.getInstance());
        GL20C.glUniform1i(unmaskUniforms[0], FarTerrainFade.misreads(empty) ? 1 : 0);
        GL20C.glUniform1f(unmaskUniforms[1], empty);
        GL20C.glUniform2f(unmaskUniforms[2], terms[0], terms[1]);
        GL20C.glUniform1i(unmaskUniforms[3], DepthFar.zeroToOne() ? 1 : 0);
        GL20C.glUniformMatrix4fv(unmaskUniforms[4], false, VIEW_PROJECTION.invert(UNMASK_INVERSE).get(UNMASK_MATRIX));
    }

    /** The mod's fade is done: the entities' depth comes back. */
    public static void afterFade() {
        long started = Profile.begin(Profile.Section.DEPTH_AFTER_FADE);
        try {
            afterUnmask();
        } finally {
            Profile.end(Profile.Section.DEPTH_AFTER_FADE, started);
        }
    }

    private static void afterUnmask() {
        if (!FRAME.fading) return;
        FRAME.fading = false;
        try {
            DepthCopies.copy(DepthCopies.faded, depthTexture);
        } catch (Throwable e) {
            FRAME.fadeMask = false;
            fail(e);
        }
    }

    /**
     * A screen-filling triangle that brings the depth in front of where the fade starts wherever an entity
     * was drawn and nothing was drawn over it since (translucent terrain, which the fade must still see).
     * A fade that misreads the game's depth gets what it takes for sky instead
     * ({@link FarTerrainFade#misreads}).
     */
    private static final String UNMASK = """
            #version 330 core
            #include <livinghorizon:far_depth.glsl>
            uniform sampler2D current;
            uniform sampler2D written;
            uniform sampler2D drawn;
            uniform bool misread;
            uniform float empty;
            uniform vec2 game;
            uniform bool zeroToOne;
            uniform mat4 inverseViewProjection;
            void main() {
                ivec2 at = ivec2(gl_FragCoord.xy);
                float entity = texelFetch(drawn, at, 0).r;
                if (entity == texelFetch(written, at, 0).r || texelFetch(current, at, 0).r != entity) discard;
                float brought = empty;
                vec2 seen = gl_FragCoord.xy / vec2(textureSize(drawn, 0));
                if (!misread && !lhOutOfFade(entity, seen, inverseViewProjection, game, zeroToOne, brought)) discard;
                gl_FragDepth = brought;
            }
            """;

    // --- GPU objects ----------------------------------------------------------------------

    /** The copies at the size of {@code w} by {@code h} in format {@code f}, and the restore's program. */
    private static void prepare(int w, int h, int f) {
        if (program == 0) program = GlPrograms.fullScreen("Depth restore", RESTORE, "saved", "written", "drawn");
        if (DepthCopies.prepare(w, h, f)) FRAME.lateShown = FRAME.lateFade = false;
    }

    /** A screen-filling triangle that puts back the saved depth where the far terrain was merged and no entity drawn. */
    private static final String RESTORE = """
            #version 330 core
            uniform sampler2D saved;
            uniform sampler2D written;
            uniform sampler2D drawn;
            void main() {
                ivec2 at = ivec2(gl_FragCoord.xy);
                float before = texelFetch(saved, at, 0).r, far = texelFetch(written, at, 0).r;
                // An entity, or no far terrain here: the depth is left alone. Written back, even as it was
                // read, a depth kept as an integer (24 or 32 bits) may come out another one, and UNMASK no
                // longer knows the entity.
                if (texelFetch(drawn, at, 0).r != far || before == far) discard;
                gl_FragDepth = before;
            }
            """;

    private static void fail(Throwable e) {
        broken = true;
        FRAME.merged = false;
        LivingHorizonClient.LOGGER.warn("Using the far terrain's depth failed: distant mobs show through it", e);
    }

    // --- For the game tests -------------------------------------------------------------------

    /**
     * Compiles every OpenGL program here, the adapters' too ({@link DepthMerge#compile()}, those
     * only their mods would ask for), and the fragment shaders of {@code FarDepthGpu} (26.3) as
     * OpenGL reads them, and throws at the first that fails: the game tests run without these
     * mods, and on an older game.
     */
    public static void compileAll() {
        int[] programs = {
                GlPrograms.fullScreen("Depth view", DepthView.VIEW, "depth"),
                GlPrograms.fullScreen("Fade mask", UNMASK, "current", "written", "drawn"),
                GlPrograms.fullScreen("Depth restore", RESTORE, "saved", "written", "drawn"),
        };
        for (int program : programs) GL20C.glDeleteProgram(program);
        FarTerrainMods.compile();
        for (String name : new String[]{"far_depth_merge", "far_fade_mask", "far_depth_view", "far_visibility"}) {
            String file = "/assets/livinghorizon/shaders/core/" + name + ".fsh";
            try (InputStream in = FarDepth.class.getResourceAsStream(file)) {
                if (in == null) throw new IllegalStateException("missing " + file);
                String source = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                GL20C.glDeleteShader(GlPrograms.shader(name, GL20C.GL_FRAGMENT_SHADER, source));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }
}
