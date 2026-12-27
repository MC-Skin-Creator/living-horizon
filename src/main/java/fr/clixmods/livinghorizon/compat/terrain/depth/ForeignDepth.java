package fr.clixmods.livinghorizon.compat.terrain.depth;

import fr.clixmods.livinghorizon.compat.gl.GlCalls;
import fr.clixmods.livinghorizon.compat.gl.GlPrograms;
import fr.clixmods.livinghorizon.compat.gl.GlState;
import fr.clixmods.livinghorizon.render.DepthFar;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL14C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL33C;

/**
 * A far-terrain mod's own depth texture, made with a projection of its own, written into the
 * game's where it is nearer: the merge of any adapter whose mod draws its terrain into a texture
 * of its own. The program and its sampler, made once.
 */
public final class ForeignDepth {
    private static int program, sampler;
    /** Its uniforms, looked up once: screen, farSize, far, game, depthLayout, exact, farInverse. */
    private static int[] uniforms;

    private ForeignDepth() {
    }

    /** The program of {@link #MERGE} and a sampler that reads a depth texture as it is, made once. */
    public static void prepare() {
        if (program != 0) return;
        program = GlPrograms.fullScreen("Far terrain depth", MERGE, "farDepth");
        uniforms = GlPrograms.uniforms(program, "screen", "farSize", "far", "game", "depthLayout", "exact", "farInverse");
        sampler = GL33C.glGenSamplers();
        GL33C.glSamplerParameteri(sampler, GL11C.GL_TEXTURE_MIN_FILTER, GL11C.GL_NEAREST);
        GL33C.glSamplerParameteri(sampler, GL11C.GL_TEXTURE_MAG_FILTER, GL11C.GL_NEAREST);
        GL33C.glSamplerParameteri(sampler, GL14C.GL_TEXTURE_COMPARE_MODE, GL11C.GL_NONE);
    }

    private static final float[] INVERSE = new float[16];

    /**
     * The state every merge into our own framebuffer draws with: its target, this frame's part
     * of the texture, depth only, written where nearer. Inside the merge's {@link GlState} bracket.
     */
    public static void setUp(MergeFrame frame, int w, int h) {
        GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, frame.target());
        frame.scissor();
        GL11C.glDisable(GL11C.GL_CULL_FACE);
        GL11C.glDisable(GL11C.GL_STENCIL_TEST);
        GL11C.glEnable(GL11C.GL_DEPTH_TEST);
        GL11C.glDepthFunc(DepthFar.reversed() ? GL11C.GL_GREATER : GL11C.GL_LESS);
        GL11C.glDepthMask(true);
        GL11C.glViewport(0, 0, w, h);
    }

    /**
     * Draws the mod's depth {@code texture}, {@code textureW} by {@code textureH}, into the game's
     * {@code w} by {@code h}, after {@link #setUp} and {@link #prepare}: its projection's two terms
     * {@code a} and {@code b}, 1 in {@code signed} when its depth is -1..1, its depth of nothing,
     * and the inverse of its whole projection where known.
     */
    public static void draw(MergeFrame frame, int w, int h, int texture, int textureW, int textureH,
                     float a, float b, float signed, float nothing, @Nullable Matrix4fc inverse) {
        GL20C.glUseProgram(program);
        GL20C.glUniform2f(uniforms[0], w, h);
        GL20C.glUniform2f(uniforms[1], textureW, textureH);
        GL20C.glUniform4f(uniforms[2], a, b, signed, nothing);
        float[] terms = DepthFar.terms(Minecraft.getInstance());
        GL20C.glUniform2f(uniforms[3], terms[0], terms[1]);
        GL20C.glUniform2f(uniforms[4], DepthFar.reversed() ? 1f : 0f, DepthFar.zeroToOne() ? 1f : 0f);
        GL20C.glUniform1f(uniforms[5], inverse != null ? 1f : 0f);
        if (inverse != null) GL20C.glUniformMatrix4fv(uniforms[6], false, inverse.get(INVERSE));
        GL30C.glBindVertexArray(frame.vertexArray());
        GL33C.glBindSampler(0, sampler);
        GlCalls.bindTextureUnit(0, texture);
        GL11C.glDrawArrays(GL11C.GL_TRIANGLES, 0, 3);
    }

    static int program() {
        return program;
    }

    public static int sampler() {
        return sampler;
    }

    /** Compiles and deletes {@link #MERGE}, for the game tests: see {@link FarDepth#compileAll()}. */
    public static void compile() {
        GL20C.glDeleteProgram(GlPrograms.fullScreen("Far terrain depth", MERGE, "farDepth"));
    }

    /**
     * The mod's depth to the game's: back to a distance in front of the camera through the
     * mod's own projection, then forward through the game's. The same as
     * {@code far_depth_merge.fsh} on 26.3, both from {@code far_depth.glsl}.
     */
    static final String MERGE = """
            #version 330 core
            uniform sampler2D farDepth;
            uniform vec2 screen;
            uniform vec2 farSize;
            uniform vec4 far;  // projection a, projection b, 1 when the depth is -1..1, depth of nothing
            uniform vec2 game; // the game's projection a and b, see DepthFar.terms
            uniform vec2 depthLayout; // 1 when the game's depth is reversed, 1 when it is 0..1
            uniform float exact;      // 1 when the mod's whole projection is known
            uniform mat4 farInverse;  // its inverse: view bobbing moves its depth too
            """ + GlPrograms.DEPTH_MATH + """

            void main() {
                float d = texelFetch(farDepth, ivec2(gl_FragCoord.xy / screen * farSize), 0).r;
                if (d == far.w) discard;
                float z = lhDhViewZ(d, far, exact > 0.5, farInverse, gl_FragCoord.xy / screen);
                if (!(z < 0.0)) discard;
                float depth = lhGameDepth(z, game, depthLayout.y > 0.5);
                if (depthLayout.x > 0.5 ? !(depth > 0.0) : !(depth < 1.0)) discard;
                gl_FragDepth = clamp(depth, 0.0, 1.0);
            }
            """;
}
