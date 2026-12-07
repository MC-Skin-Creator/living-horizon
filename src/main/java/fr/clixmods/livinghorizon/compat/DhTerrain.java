package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.platform.Platform;
import fr.clixmods.livinghorizon.render.DepthFar;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL33C;

/**
 * Distant Horizons: its depth texture converted from its projection to the game's and written
 * where nearer ({@link DhDepth}; with Vulkan, or over its Blaze3D renderer, {@code FarDepthGpu}),
 * the figures kept out of its fade, its fog on the entities ({@link DhFog}) and its world
 * ({@link DhSource}).
 */
final class DhTerrain implements FarTerrainMod {
    private final DhSource source = new DhSource();

    @Override
    public String name() {
        return "Distant Horizons";
    }

    @Override
    public String status() {
        return DhLink.status();
    }

    @Override
    public boolean usable() {
        return DhDepth.available();
    }

    /** Why Distant Horizons is of no use (too old, most often), not what an earlier frame said. */
    @Override
    public @Nullable String whyNot() {
        return Platform.isModLoaded("distanthorizons") ? DhDepth.reason() : null;
    }

    private static final float[] INVERSE = new float[16];

    /**
     * Distant Horizons draws its terrain into a framebuffer of its own and never writes its
     * depth into the game's, so the entities would show through it. Its depth texture is
     * converted from its projection to the game's, and written wherever it is nearer than
     * what is there: the same merge as Voxy's, undone the same way.
     */
    @Override
    public boolean merge(boolean late) throws ReflectiveOperationException {
        DhFrame dh = DhDepth.read();
        if (dh == null) return FarDepth.skip(DhDepth.reason());
        // Our own framebuffer, the main depth texture attached to it just now, and no colour.
        if (!FarDepth.useTarget(FarDepth.ownTarget())) return false;
        int w = FarDepth.targetWidth(), h = FarDepth.targetHeight();
        int dhWidth = GlCache.width(dh.texture()), dhHeight = GlCache.height(dh.texture());
        if (dhWidth <= 0 || dhHeight <= 0) return FarDepth.skip("Distant Horizons has no depth yet");
        FarDepth.begin(late, w, h);
        ForeignDepth.prepare();
        // No colour attached: blending and the colour masks are left alone.
        FarDepth.GlState gl = FarDepth.GlState.save(glSave());
        try {
            GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, FarDepth.target());
            FarDepth.scissor();
            GL11C.glDisable(GL11C.GL_CULL_FACE);
            GL11C.glDisable(GL11C.GL_STENCIL_TEST);
            GL11C.glEnable(GL11C.GL_DEPTH_TEST);
            GL11C.glDepthFunc(DepthFar.reversed() ? GL11C.GL_GREATER : GL11C.GL_LESS);
            GL11C.glDepthMask(true);
            GL11C.glViewport(0, 0, w, h);
            int[] uniforms = ForeignDepth.uniforms;
            GL20C.glUseProgram(ForeignDepth.program());
            GL20C.glUniform2f(uniforms[0], w, h);
            GL20C.glUniform2f(uniforms[1], dhWidth, dhHeight);
            GL20C.glUniform4f(uniforms[2], dh.a(), dh.b(), dh.signedFlag(), dh.nothing());
            float[] terms = DepthFar.terms(Minecraft.getInstance());
            GL20C.glUniform2f(uniforms[3], terms[0], terms[1]);
            GL20C.glUniform2f(uniforms[4], DepthFar.reversed() ? 1f : 0f, DepthFar.zeroToOne() ? 1f : 0f);
            Matrix4fc inverse = dh.inverse();
            GL20C.glUniform1f(uniforms[5], inverse != null ? 1f : 0f);
            if (inverse != null) GL20C.glUniformMatrix4fv(uniforms[6], false, inverse.get(INVERSE));
            GL30C.glBindVertexArray(FarDepth.vertexArray());
            GL33C.glBindSampler(0, ForeignDepth.sampler());
            GlCalls.bindTextureUnit(0, dh.texture());
            GL11C.glDrawArrays(GL11C.GL_TRIANGLES, 0, 3);
        } finally {
            gl.restore();
        }
        return FarDepth.written(late);
    }

    /**
     * Without a shader pack, unless it draws with OpenGL itself (as it does when Iris is
     * installed) and has no depth the game's device can read.
     */
    @Override
    public boolean gpuPath() {
        return !DhDepth.shaderPackOn() && !DhDepth.drawsWithOpenGl();
    }

    @Override
    public void fadeHooked() {
        DhLink.fadeHooked();
    }

    @Override
    public boolean started() {
        return DhDepth.started();
    }

    @Override
    public void compile() {
        ForeignDepth.compile();
    }

    @Override
    public boolean fades() {
        return DhDepth.available() && !DhDepth.shaderPackOn();
    }

    @Override
    public LodSource source() {
        return source;
    }

    // --- Its fog --------------------------------------------------------------------------------

    private static final Fog FOG = new Fog() {
        @Override
        public boolean replaces() {
            return true;
        }

        /** Distant Horizons takes the game's fog away altogether, both ramps; Voxy only the render distance's. */
        @Override
        public DhFog.@Nullable Ramps ramps(float environmentalStart, float environmentalEnd,
                                          float renderDistanceStart, float renderDistanceEnd) {
            if (environmentalStart < FarFog.NO_RENDER_DISTANCE_FOG || renderDistanceStart < FarFog.NO_RENDER_DISTANCE_FOG) {
                return PASS;
            }
            if (!FarConfig.get().optDhFog) return FarFog.game("DH Fog Fix off, no fog at all");
            DhFog.Ramps ramps = DhFog.now();
            FarFog.source(ramps == null ? "the game's: none, Distant Horizons' fog unread or off (" + DhFog.why() + ")"
                    : "Distant Horizons' (" + DhFog.describe() + ")");
            return ramps;
        }

        @Override
        public DhFog.@Nullable Smooth smooth(float start) {
            // A fog that ends close (water, lava, blindness), or Distant Horizons not drawing.
            if (start < FarFog.NO_RENDER_DISTANCE_FOG) return PASS_SMOOTH;
            if (!FarConfig.get().optDhFog) return FarFog.game("DH Fog Fix off, no fog at all");
            DhFog.Smooth fog = DhFog.nowSmooth();
            FarFog.source(fog == null ? "the game's: none, Distant Horizons' fog unread or off (" + DhFog.why() + ")"
                    : "Distant Horizons' (" + DhFog.describe() + ")");
            return fog;
        }
    };

    /** Its far fog, through the game's two ramps ({@link DhFog}): asked whatever is installed, once the game's fog is gone. */
    @Override
    public Fog fog() {
        return FOG;
    }
}
