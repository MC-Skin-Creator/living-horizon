package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.compat.gl.GlCache;
import fr.clixmods.livinghorizon.compat.gl.GlState;
import fr.clixmods.livinghorizon.compat.shader.ShaderPacks;
import fr.clixmods.livinghorizon.compat.terrain.FarFog;
import fr.clixmods.livinghorizon.compat.terrain.FarTerrainMod;
import fr.clixmods.livinghorizon.compat.terrain.FarTerrainFade;
import fr.clixmods.livinghorizon.compat.terrain.FarTerrainFog;
import fr.clixmods.livinghorizon.compat.terrain.depth.DepthMerge;
import fr.clixmods.livinghorizon.compat.terrain.depth.ForeignDepth;
import fr.clixmods.livinghorizon.compat.terrain.depth.GpuDepth;
import fr.clixmods.livinghorizon.compat.terrain.depth.MergeFrame;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorldSource;
import fr.clixmods.livinghorizon.platform.Platform;
import org.jspecify.annotations.Nullable;

/**
 * Distant Horizons: its depth texture converted from its projection to the game's and written
 * where nearer ({@link DistantHorizonsDepth}; with Vulkan, or over its Blaze3D renderer, {@code FarDepthGpu}),
 * the figures kept out of its fade, its fog on the entities ({@link DistantHorizonsFog}) and its world
 * ({@link DistantHorizonsWorld}).
 */
public final class DistantHorizonsTerrain implements FarTerrainMod, DepthMerge, FarTerrainFade, GpuDepth {
    private final DistantHorizonsWorld source = new DistantHorizonsWorld();

    @Override
    public String name() {
        return "Distant Horizons";
    }

    @Override
    public String status() {
        return DistantHorizonsLink.status();
    }

    @Override
    public DepthMerge depth() {
        return this;
    }

    @Override
    public FarTerrainFade fade() {
        return this;
    }

    @Override
    public GpuDepth gpu() {
        return this;
    }

    @Override
    public boolean usable() {
        return DistantHorizonsDepth.available();
    }

    /** Why Distant Horizons is of no use (too old, most often), not what an earlier frame said. */
    @Override
    public @Nullable String whyNot() {
        return Platform.isModLoaded("distanthorizons") ? DistantHorizonsDepth.reason() : null;
    }

    /**
     * Distant Horizons draws its terrain into a framebuffer of its own and never writes its
     * depth into the game's, so the entities would show through it. Its depth texture is
     * converted from its projection to the game's, and written wherever it is nearer than
     * what is there: the same merge as Voxy's, undone the same way.
     */
    @Override
    public boolean merge(MergeFrame frame, boolean late) throws ReflectiveOperationException {
        DistantHorizonsFrame dh = DistantHorizonsDepth.read();
        if (dh == null) return frame.skip(DistantHorizonsDepth.reason());
        // Our own framebuffer, the main depth texture attached to it just now, and no colour.
        if (!frame.useTarget(frame.ownTarget())) return false;
        int w = frame.targetWidth(), h = frame.targetHeight();
        int dhWidth = GlCache.width(dh.texture()), dhHeight = GlCache.height(dh.texture());
        if (dhWidth <= 0 || dhHeight <= 0) return frame.skip("Distant Horizons has no depth yet");
        frame.begin(late, w, h);
        ForeignDepth.prepare();
        // No colour attached: blending and the colour masks are left alone.
        GlState gl = GlState.save(glSave());
        try {
            ForeignDepth.setUp(frame, w, h);
            ForeignDepth.draw(frame, w, h, dh.texture(), dhWidth, dhHeight,
                    dh.a(), dh.b(), dh.signedFlag(), dh.nothing(), dh.inverse());
        } finally {
            gl.restore();
        }
        return frame.written(late);
    }

    /**
     * Without a shader pack, unless it draws with OpenGL itself (as it does when Iris is
     * installed) and has no depth the game's device can read.
     */
    @Override
    public boolean preferred() {
        return !DistantHorizonsDepth.drawnByPack() && !DistantHorizonsDepth.drawsWithOpenGl();
    }

    /** Under a shader pack Iris draws its terrain itself: ready when its depth can be read there. */
    @Override
    public boolean ready() {
        return DistantHorizonsDepth.available() && (!DistantHorizonsDepth.drawnByPack() || ShaderPacks.farTerrainDepthView() != null);
    }

    @Override
    public @Nullable DistantHorizonsFrame read() {
        return DistantHorizonsDepth.readView();
    }

    @Override
    public String why() {
        return DistantHorizonsDepth.reason();
    }

    @Override
    public void hooked() {
        DistantHorizonsLink.fadeHooked();
    }

    @Override
    public boolean started() {
        return DistantHorizonsDepth.started();
    }

    @Override
    public void compile() {
        ForeignDepth.compile();
    }

    /** Without a shader pack: under one, the pack composites its terrain. */
    @Override
    public boolean active() {
        return DistantHorizonsDepth.available() && !DistantHorizonsDepth.drawnByPack();
    }

    @Override
    public float empty() {
        return DistantHorizonsDepth.sky();
    }

    @Override
    public FarWorldSource source() {
        return source;
    }

    // --- Its fog --------------------------------------------------------------------------------

    /** Whose fog the entities get, put in words only when asked: its settings formatted on every fog update were a cost of every frame. */
    private static final java.util.function.Supplier<String> FOG_WORDS = () -> "Distant Horizons' (" + DistantHorizonsFog.describe() + ")",
            FOG_NONE = () -> "the game's: none, Distant Horizons' fog unread or off (" + DistantHorizonsFog.why() + ")";

    private static final FarTerrainFog FOG = new FarTerrainFog() {
        @Override
        public boolean replaces() {
            return true;
        }

        /** Distant Horizons takes the game's fog away altogether, both ramps; Voxy only the render distance's. */
        @Override
        public DistantHorizonsFog.@Nullable Ramps ramps(float environmentalStart, float environmentalEnd,
                                          float renderDistanceStart, float renderDistanceEnd, Note note) {
            if (environmentalStart < FarFog.NO_RENDER_DISTANCE_FOG || renderDistanceStart < FarFog.NO_RENDER_DISTANCE_FOG) {
                return PASS;
            }
            if (!FarConfig.get().optDhFog) return note.game("DH Fog Fix off, no fog at all");
            DistantHorizonsFog.Ramps ramps = DistantHorizonsFog.now();
            note.source(ramps == null ? FOG_NONE : FOG_WORDS);
            return ramps;
        }

        @Override
        public DistantHorizonsFog.@Nullable Smooth smooth(float start, Note note) {
            // A fog that ends close (water, lava, blindness), or Distant Horizons not drawing.
            if (start < FarFog.NO_RENDER_DISTANCE_FOG) return PASS_SMOOTH;
            if (!FarConfig.get().optDhFog) return note.game("DH Fog Fix off, no fog at all");
            DistantHorizonsFog.Smooth fog = DistantHorizonsFog.nowSmooth();
            note.source(fog == null ? FOG_NONE : FOG_WORDS);
            return fog;
        }
    };

    /** Its far fog, through the game's two ramps ({@link DistantHorizonsFog}): asked whatever is installed, once the game's fog is gone. */
    @Override
    public FarTerrainFog fog() {
        return FOG;
    }
}
