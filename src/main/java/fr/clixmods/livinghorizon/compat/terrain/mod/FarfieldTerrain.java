package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.compat.gl.GlCache;
import fr.clixmods.livinghorizon.compat.gl.GlState;
import fr.clixmods.livinghorizon.compat.terrain.FarTerrainMod;
import fr.clixmods.livinghorizon.compat.terrain.depth.DepthMerge;
import fr.clixmods.livinghorizon.compat.terrain.depth.ForeignDepth;
import fr.clixmods.livinghorizon.compat.terrain.depth.MergeFrame;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorldSource;
import fr.clixmods.livinghorizon.platform.Platform;
import org.jspecify.annotations.Nullable;

/**
 * Farfield: the depth of its terrain, which it shares through its client API
 * ({@link FarfieldLink}), written into the game's around the entities and given back after, like
 * Distant Horizons'. Its world: {@link FarfieldWorld}.
 */
public final class FarfieldTerrain implements FarTerrainMod, DepthMerge {
    private final FarfieldWorld source = new FarfieldWorld();

    @Override
    public String name() {
        return "Farfield";
    }

    @Override
    public String status() {
        return FarfieldLink.status();
    }

    @Override
    public DepthMerge depth() {
        return this;
    }

    @Override
    public boolean usable() {
        return FarfieldLink.linked();
    }

    @Override
    public @Nullable String whyNot() {
        return Platform.isModLoaded(FarfieldLink.MOD_ID) ? "Farfield is not the version this mod knows" : null;
    }

    /**
     * Farfield clears its depth before the game's terrain, so the entities would show through its
     * hills. The copy it shares is converted from its projection to the game's, and written
     * wherever it is nearer than what is there; the restore puts the game's depth back after.
     */
    @Override
    public boolean merge(MergeFrame frame, boolean late) {
        FarfieldLink.Frame farfield = FarfieldLink.frame();
        if (farfield == null) return frame.skip(FarfieldLink.whyNoFrame());
        if (!frame.useTarget(frame.ownTarget())) return false;
        int w = frame.targetWidth(), h = frame.targetHeight();
        int ffWidth = GlCache.width(farfield.texture()), ffHeight = GlCache.height(farfield.texture());
        if (ffWidth <= 0 || ffHeight <= 0) return frame.skip("Farfield has no depth yet");
        try {
            frame.begin(late, w, h);
        } catch (ReflectiveOperationException e) {
            return frame.skip("Farfield: " + e);
        }
        ForeignDepth.prepare();
        // No colour attached: blending and the colour masks are left alone.
        GlState gl = GlState.save(glSave());
        try {
            ForeignDepth.setUp(frame, w, h);
            // Its whole inverse: the two terms are not read with it.
            ForeignDepth.draw(frame, w, h, farfield.texture(), ffWidth, ffHeight,
                    0f, 0f, farfield.zeroToOne() ? 0f : 1f, farfield.nothing(), farfield.inverse());
        } finally {
            gl.restore();
        }
        return frame.written(late);
    }

    @Override
    public void compile() {
        ForeignDepth.compile();
    }

    @Override
    public FarWorldSource source() {
        return source;
    }
}
