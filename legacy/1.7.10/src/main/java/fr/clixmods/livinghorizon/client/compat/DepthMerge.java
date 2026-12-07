package fr.clixmods.livinghorizon.client.compat;

import fr.clixmods.livinghorizon.LivingHorizon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;

/**
 * Distant Horizons' terrain put into the game's depth while the distant figures are drawn, so
 * that its hills hide them, then the game's depth put back as it was: its rendering, and the
 * game's, see nothing of it (CLAUDE.md, "Never change another mod's rendering"). Only pixels the
 * game left empty (its sky) are filled, from Distant Horizons' own depth converted to the
 * projection the figures are drawn with ({@link DhDepthMath}), in a GLSL 1.20 pass: fixed-function
 * OpenGL cannot turn one depth into another.
 */
public final class DepthMerge {
    private static final String VERTEX = "#version 120\nvoid main() { gl_Position = gl_Vertex; }\n";
    private static final String FRAGMENT = "#version 120\n"
            + "uniform sampler2D dhDepth;\nuniform sampler2D gameDepth;\nuniform vec2 size;\nuniform int restore;\n"
            + "uniform float dhM22, dhM23, dhM32, dhNothing;\nuniform bool dhZeroToOne;\n"
            + "uniform float a, b, lo, hi;\n"
            + "void main() {\n"
            + "  vec2 uv = gl_FragCoord.xy / size;\n"
            + "  float game = texture2D(gameDepth, uv).r;\n"
            + "  if (restore == 1) { gl_FragDepth = game; return; }\n"
            + "  if (game < 1.0) discard;\n"
            + "  float dw = texture2D(dhDepth, uv).r;\n"
            + "  if (dw == dhNothing) discard;\n"
            + "  float ndc = dhZeroToOne ? dw : dw * 2.0 - 1.0;\n"
            + "  float z = dhM23 / (ndc * dhM32 - dhM22);\n"
            + "  float window = ((a * z + b) / -z + 1.0) * 0.5;\n"
            + "  if (window >= 1.0) discard;\n"
            + "  gl_FragDepth = lo + (hi - lo) * max(window, 0.0);\n"
            + "}\n";

    private int program = -1, saved = -1, savedWidth, savedHeight;
    private boolean failed;
    private DistantHorizons.Frame frame;

    /** Saves the game's depth if Distant Horizons drew this frame; false when there is nothing to merge. */
    public boolean begin() {
        frame = null;
        if (failed || !OpenGlHelper.shadersSupported) return false;
        DistantHorizons.Frame now = DistantHorizons.frame();
        if (now == null) return false;
        try {
            if (program < 0) program = link();
            Minecraft mc = Minecraft.getMinecraft();
            int width = mc.getFramebuffer().framebufferWidth, height = mc.getFramebuffer().framebufferHeight;
            if (saved < 0 || width != savedWidth || height != savedHeight) {
                if (saved >= 0) GL11.glDeleteTextures(saved);
                saved = GL11.glGenTextures();
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, saved);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_MODE, GL11.GL_NONE);
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL14.GL_DEPTH_COMPONENT24, width, height, 0,
                        GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, (java.nio.FloatBuffer) null);
                savedWidth = width;
                savedHeight = height;
            }
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, saved);
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
            frame = now;
            return true;
        } catch (RuntimeException e) {
            fail(e);
            return false;
        }
    }

    /** Fills the game's sky with Distant Horizons' depth, for figures drawn with a projection of these terms, into lo to hi. */
    public void merge(float a, float b, double lo, double hi) {
        if (frame == null) return;
        pass(false, a, b, lo, hi);
    }

    /** Puts the game's depth back as {@link #begin} found it. */
    public void end() {
        if (frame == null) return;
        pass(true, 0, 0, 0, 1);
        frame = null;
    }

    private void pass(boolean restore, float a, float b, double lo, double hi) {
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        try {
            GL11.glColorMask(false, false, false, false);
            GL11.glDepthMask(true);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthFunc(GL11.GL_ALWAYS);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_BLEND);
            GL20.glUseProgram(program);
            GL13.glActiveTexture(GL13.GL_TEXTURE1);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, saved);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, frame.texture);
            GL20.glUniform1i(GL20.glGetUniformLocation(program, "dhDepth"), 0);
            GL20.glUniform1i(GL20.glGetUniformLocation(program, "gameDepth"), 1);
            GL20.glUniform2f(GL20.glGetUniformLocation(program, "size"), savedWidth, savedHeight);
            GL20.glUniform1i(GL20.glGetUniformLocation(program, "restore"), restore ? 1 : 0);
            GL20.glUniform1f(GL20.glGetUniformLocation(program, "dhM22"), frame.m22);
            GL20.glUniform1f(GL20.glGetUniformLocation(program, "dhM23"), frame.m23);
            GL20.glUniform1f(GL20.glGetUniformLocation(program, "dhM32"), frame.m32);
            GL20.glUniform1f(GL20.glGetUniformLocation(program, "dhNothing"), frame.nothing);
            GL20.glUniform1i(GL20.glGetUniformLocation(program, "dhZeroToOne"), frame.zeroToOne ? 1 : 0);
            GL20.glUniform1f(GL20.glGetUniformLocation(program, "a"), a);
            GL20.glUniform1f(GL20.glGetUniformLocation(program, "b"), b);
            GL20.glUniform1f(GL20.glGetUniformLocation(program, "lo"), (float) lo);
            GL20.glUniform1f(GL20.glGetUniformLocation(program, "hi"), (float) hi);
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glVertex2f(-1, -1);
            GL11.glVertex2f(1, -1);
            GL11.glVertex2f(1, 1);
            GL11.glVertex2f(-1, 1);
            GL11.glEnd();
        } catch (RuntimeException e) {
            fail(e);
        } finally {
            GL20.glUseProgram(0);
            GL13.glActiveTexture(GL13.GL_TEXTURE1);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    /** Compiles and links the pass, for a test without Distant Horizons: null when it does, otherwise why not. */
    public String check() {
        try {
            if (program < 0) program = link();
            return null;
        } catch (RuntimeException e) {
            return e.getMessage();
        }
    }

    private static int link() {
        int vertex = shader(GL20.GL_VERTEX_SHADER, VERTEX), fragment = shader(GL20.GL_FRAGMENT_SHADER, FRAGMENT);
        int program = GL20.glCreateProgram();
        GL20.glAttachShader(program, vertex);
        GL20.glAttachShader(program, fragment);
        GL20.glLinkProgram(program);
        if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            throw new IllegalStateException("link: " + GL20.glGetProgramInfoLog(program, 4096));
        }
        return program;
    }

    private static int shader(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            throw new IllegalStateException("compile: " + GL20.glGetShaderInfoLog(shader, 4096));
        }
        return shader;
    }

    private void fail(RuntimeException e) {
        failed = true;
        frame = null;
        LivingHorizon.LOG.warn("Living Horizon: Distant Horizons' terrain no longer hides distant figures, a step failed", e);
    }
}
