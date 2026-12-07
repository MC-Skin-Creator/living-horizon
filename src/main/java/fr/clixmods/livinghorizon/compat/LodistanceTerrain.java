package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.platform.Platform;
import fr.clixmods.livinghorizon.render.DepthFar;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL33C;

/**
 * Lodistance (Fabric 26.3): its terrain at the depth the game would give it, around the entities
 * ({@link LodistanceLink}), its fog on them and its world ({@link LodistanceSource}).
 */
final class LodistanceTerrain implements FarTerrainMod {
    private final LodistanceSource source = new LodistanceSource();

    @Override
    public String name() {
        return "Lodistance";
    }

    @Override
    public String status() {
        return LodistanceLink.status();
    }

    @Override
    public boolean usable() {
        return LodistanceLink.linked();
    }

    @Override
    public @Nullable String whyNot() {
        return Platform.isModLoaded("lodistance") ? "Lodistance is not the version this mod knows" : null;
    }

    private static int lodProgram;
    private static int[] lodUniforms;
    private static final Matrix4f LOD_MATRIX = new Matrix4f();
    private static final float[] LOD_INVERSE = new float[16];

    /**
     * Lodistance's terrain at the depth the game would give it, around the entities
     * ({@link LodistanceLink}). With Sodium its terrain is in the game's depth already, but
     * twice as far as it stands: the pixels that can only be its terrain are moved to their
     * real depth. Without Sodium it is in a texture of its own, written in like Distant
     * Horizons'. Either way the restore gives the game's depth back as it was.
     */
    @Override
    public boolean merge(boolean late) throws ReflectiveOperationException {
        String why = LodistanceLink.drawing();
        if (why != null) return FarDepth.skip(why);
        // Not checked under a pack yet: what Iris does with its passes is unknown there.
        if (IrisLink.shaderPackOn()) return FarDepth.skip("Lodistance under a shader pack is not supported yet");
        boolean inGame = LodistanceLink.intoGameDepth();
        int lodTexture = inGame ? 0 : LodistanceLink.ownDepth();
        int[] lodSize = inGame ? null : LodistanceLink.ownSize();
        if (!inGame && (lodTexture == 0 || lodSize[0] <= 0 || lodSize[1] <= 0)) return FarDepth.skip("Lodistance has no depth yet");
        if (!FarDepth.useTarget(FarDepth.ownTarget())) return false;
        int w = FarDepth.targetWidth(), h = FarDepth.targetHeight();
        int before = FarDepth.begin(late, w, h);
        ForeignDepth.prepare();
        if (lodProgram == 0) {
            lodProgram = GlPrograms.fullScreen("Lodistance depth", MERGE, "gameDepth");
            lodUniforms = GlPrograms.uniforms(lodProgram, "screen", "lod", "game", "depthLayout", "inverseView", "reach");
        }

        Minecraft minecraft = Minecraft.getInstance();
        float[] terms = DepthFar.terms(minecraft);
        boolean reversed = DepthFar.reversed(), zeroToOne = DepthFar.zeroToOne();
        // No colour attached: blending and the colour masks are left alone.
        FarDepth.GlState gl = FarDepth.GlState.save(glSave());
        try {
            GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, FarDepth.target());
            FarDepth.scissor();
            GL11C.glDisable(GL11C.GL_CULL_FACE);
            GL11C.glDisable(GL11C.GL_STENCIL_TEST);
            GL11C.glEnable(GL11C.GL_DEPTH_TEST);
            GL11C.glDepthMask(true);
            GL11C.glViewport(0, 0, w, h);
            GL30C.glBindVertexArray(FarDepth.vertexArray());
            GL33C.glBindSampler(0, ForeignDepth.sampler());
            if (inGame) {
                // Its pixels only, which may move either way: nearer, or past the game's far plane.
                GL11C.glDepthFunc(GL11C.GL_ALWAYS);
                GL20C.glUseProgram(lodProgram);
                GL20C.glUniform2f(lodUniforms[0], w, h);
                float[] lod = LodistanceLink.terms();
                GL20C.glUniform2f(lodUniforms[1], lod[0], lod[1]);
                GL20C.glUniform2f(lodUniforms[2], terms[0], terms[1]);
                GL20C.glUniform2f(lodUniforms[3], reversed ? 1f : 0f, zeroToOne ? 1f : 0f);
                GL20C.glUniformMatrix4fv(lodUniforms[4], false, LOD_MATRIX.set(FarDepth.viewProjection()).invert().get(LOD_INVERSE));
                // Farther than any of the game's own chunks reach: Lodistance leaves out those
                // within the render distance less a chunk, and the game draws none past it.
                GL20C.glUniform1f(lodUniforms[5], minecraft.options.getEffectiveRenderDistance() * 16f + 32f);
                GlCalls.bindTextureUnit(0, before);
            } else {
                // Nearer only: written over what the game drew where it is in front.
                GL11C.glDepthFunc(reversed ? GL11C.GL_GREATER : GL11C.GL_LESS);
                GL20C.glUseProgram(ForeignDepth.program());
                GL20C.glUniform2f(ForeignDepth.uniforms[0], w, h);
                GL20C.glUniform2f(ForeignDepth.uniforms[1], lodSize[0], lodSize[1]);
                // Its own depth: OpenGL's usual direction, empty at 1, laid out as the game's device is.
                GL20C.glUniform4f(ForeignDepth.uniforms[2], 0f, 0f, zeroToOne ? 0f : 1f, 1f);
                GL20C.glUniform2f(ForeignDepth.uniforms[3], terms[0], terms[1]);
                GL20C.glUniform2f(ForeignDepth.uniforms[4], reversed ? 1f : 0f, zeroToOne ? 1f : 0f);
                GL20C.glUniform1f(ForeignDepth.uniforms[5], 1f);
                GL20C.glUniformMatrix4fv(ForeignDepth.uniforms[6], false, LodistanceLink.ownProjection(LOD_MATRIX).invert().get(LOD_INVERSE));
                GlCalls.bindTextureUnit(0, lodTexture);
            }
            GL11C.glDrawArrays(GL11C.GL_TRIANGLES, 0, 3);
        } finally {
            gl.restore();
        }
        return FarDepth.written(late);
    }

    /**
     * Lodistance's depth, read from a copy of the game's, to the depth the game gives the same
     * distance. Its terrain was written with {@code lod} for the projection's two terms, which
     * puts it at twice its distance up to half the game's far plane, and in front of it past
     * that: past the far plane, it goes to the far plane, behind any figure. A pixel is taken for
     * its terrain only where, read as the game's own, it would lie farther across than any of
     * the game's chunks: everything nearer is left as it is.
     */
    private static final String MERGE = """
            #version 330 core
            uniform sampler2D gameDepth;
            uniform vec2 screen;
            uniform vec2 lod;         // the two terms Lodistance's depth was written with
            uniform vec2 game;        // the game's projection a and b, see DepthFar.terms
            uniform vec2 depthLayout; // 1 when the game's depth is reversed, 1 when it is 0..1
            uniform mat4 inverseView; // the view-projection's inverse, from the camera
            uniform float reach;      // blocks across: none of the game's chunks lies farther
            """ + GlPrograms.DEPTH_MATH + """

            void main() {
                float d = texelFetch(gameDepth, ivec2(gl_FragCoord.xy), 0).r;
                bool reversed = depthLayout.x > 0.5, zeroToOne = depthLayout.y > 0.5;
                if (reversed ? !(d > 0.0) : !(d < 1.0)) discard;
                // Where the pixel would be if it were the game's terrain.
                float ndc = zeroToOne ? d : d * 2.0 - 1.0;
                vec4 p = inverseView * vec4(gl_FragCoord.xy / screen * 2.0 - 1.0, ndc, 1.0);
                if (!(abs(p.w) > 0.0)) discard;
                if (!(length(p.xz / p.w) > reach)) discard;
                float w = lhDistance(d, lod, zeroToOne);
                if (!(w > 0.0)) discard;
                gl_FragDepth = clamp(lhGameDepth(-w, game, zeroToOne), 0.0, 1.0);
            }
            """;


    @Override
    public void compile() {
        ForeignDepth.compile();
        GL20C.glDeleteProgram(GlPrograms.fullScreen("Lodistance depth", MERGE, "gameDepth"));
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

        /**
         * Lodistance's fog on the entities. It pushes the game's render distance fog out to where
         * its own terrain's fog runs, but leaves the game's other ramp, the atmospheric fog (1024
         * blocks in a clear overworld), which its terrain does not have: a mob a thousand blocks
         * away was a flat patch of fog colour on clear hills. The entities get its ramp alone.
         * Within the game's own render distance they are then a little clearer than the game's
         * terrain behind them, at most by what that fog reaches at the render distance: the far
         * ones matter more. Where the atmospheric fog ends before the render distance (the
         * Nether, thick weather, water), and with Lodistance not drawing or not extending the
         * fog, the game's is left: not Lodistance's to say then.
         */
        @Override
        public DhFog.@Nullable Ramps ramps(float environmentalStart, float environmentalEnd,
                                          float renderDistanceStart, float renderDistanceEnd) {
            if (!LodistanceLink.linked() || LodistanceLink.drawing() != null || !LodistanceLink.extendsFog()) return PASS;
            float view = Minecraft.getInstance().options.getEffectiveRenderDistance() * 16f;
            if (environmentalEnd <= view || !(renderDistanceEnd > renderDistanceStart)) return PASS;
            FarFog.source("Lodistance's, " + Math.round(renderDistanceStart) + ".." + Math.round(renderDistanceEnd) + " blocks");
            return new DhFog.Ramps(FarFog.NO_FOG, FarFog.NO_FOG, renderDistanceStart, renderDistanceEnd, 1f);
        }
    };

    @Override
    public Fog fog() {
        return FOG;
    }
}
