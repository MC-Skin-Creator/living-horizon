package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.render.DepthFar;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/**
 * Char's Far View (Forge 1.20.1, alone or inside Char's Toolbox): its terrain at the depth the
 * game would give it, around the entities ({@link CharFarViewLink}), and its world
 * ({@link CharFarViewSource}). Its haze is the game's terrain fog, which the entities share: no
 * fog of its own to give them.
 */
final class CharFarViewTerrain implements FarTerrainMod, DepthMerge {
    private final CharFarViewSource source = new CharFarViewSource();
    private static final Matrix4f MATRIX = new Matrix4f();

    @Override
    public String name() {
        return "Char's Far View";
    }

    @Override
    public String status() {
        return CharFarViewLink.status();
    }

    @Override
    public LodSource source() {
        return source;
    }

    @Override
    public DepthMerge depth() {
        return this;
    }

    @Override
    public boolean usable() {
        return CharFarViewLink.linked();
    }

    @Override
    public @Nullable String whyNot() {
        return CharFarViewLink.installed() && !CharFarViewLink.linked()
                ? "Char's Far View is not the version this mod knows (its API came with Far View 1.3)" : null;
    }

    /**
     * It draws right after the sky and clears the game's depth after itself, keeping a copy for
     * us: written in like Distant Horizons', through its whole projection (its own planes, the
     * game's view and bobbing), and given back by the restore. Under a shader pack whose far-land
     * programs it uses, the copy is the pack's far depth; under one without, it paints its land
     * over the finished picture and has none.
     */
    @Override
    public boolean merge(MergeFrame frame, boolean late) throws ReflectiveOperationException {
        if (!CharFarViewLink.drawing()) return frame.skip("Char's Far View is not drawing");
        // Asked every frame something far is drawn: it stops copying its depth two seconds after the last question.
        int texture = CharFarViewLink.depthTexture();
        if (texture == 0) {
            return frame.skip(IrisLink.shaderPackOn()
                    ? "Char's Far View has no depth under this shader pack: it paints its land over the picture"
                    : "Char's Far View has no depth this frame");
        }
        Matrix4f projection = CharFarViewLink.depthProjection(MATRIX);
        if (projection == null) return frame.skip("Char's Far View gave no projection this frame");
        if (!projection.isFinite() || Math.abs(projection.determinant()) < 1.0e-12f) {
            return frame.skip("Char's Far View's projection does not invert");
        }
        int textureW = GlCache.width(texture), textureH = GlCache.height(texture);
        if (textureW <= 0 || textureH <= 0) return frame.skip("Char's Far View's depth has no size");
        if (!frame.useTarget(frame.ownTarget())) return false;
        int w = frame.targetWidth(), h = frame.targetHeight();
        frame.begin(late, w, h);
        ForeignDepth.prepare();
        // No colour attached: blending and the colour masks are left alone.
        GlState gl = GlState.save(glSave());
        try {
            ForeignDepth.setUp(frame, w, h);
            // Its depth: OpenGL's usual direction, empty at 1, laid out as the game's device is.
            ForeignDepth.draw(frame, w, h, texture, textureW, textureH,
                    0f, 0f, DepthFar.zeroToOne() ? 0f : 1f, 1f, projection.invert());
        } finally {
            gl.restore();
        }
        return frame.written(late);
    }

    @Override
    public void compile() {
        ForeignDepth.compile();
    }
}
