package fr.clixmods.livinghorizon.compat;

import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL14C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL33C;

/**
 * A far-terrain mod's own depth texture, made with a projection of its own, written into the
 * game's where it is nearer: the merge of any adapter whose mod draws its terrain into a texture
 * of its own. The program and its sampler, made once.
 */
final class ForeignDepth {
    private static int program, sampler;
    /** Its uniforms, looked up once: screen, farSize, far, game, depthLayout, exact, farInverse. */
    static int[] uniforms;

    private ForeignDepth() {
    }

    /** The program of {@link #MERGE} and a sampler that reads a depth texture as it is, made once. */
    static void prepare() {
        if (program != 0) return;
        program = GlPrograms.fullScreen("Far terrain depth", MERGE, "farDepth");
        uniforms = GlPrograms.uniforms(program, "screen", "farSize", "far", "game", "depthLayout", "exact", "farInverse");
        sampler = GL33C.glGenSamplers();
        GL33C.glSamplerParameteri(sampler, GL11C.GL_TEXTURE_MIN_FILTER, GL11C.GL_NEAREST);
        GL33C.glSamplerParameteri(sampler, GL11C.GL_TEXTURE_MAG_FILTER, GL11C.GL_NEAREST);
        GL33C.glSamplerParameteri(sampler, GL14C.GL_TEXTURE_COMPARE_MODE, GL11C.GL_NONE);
    }

    static int program() {
        return program;
    }

    static int sampler() {
        return sampler;
    }

    /** Compiles and deletes {@link #MERGE}, for the game tests: see {@link FarDepth#compileAll()}. */
    static void compile() {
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
