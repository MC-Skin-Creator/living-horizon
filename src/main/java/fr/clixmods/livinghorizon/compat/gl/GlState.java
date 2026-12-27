package fr.clixmods.livinghorizon.compat.gl;

import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL13C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL33C;

/**
 * The GL state a step changes, as it was, so that the game, Iris and the far-terrain mods find it again. Each
 * value read waits for the driver, so only what the step touches is read: texture units 0 to
 * {@code units - 1}, and the extras it asks for:
 *
 * <ul>
 *   <li>{@link #COLOUR}: blending and the colour mask, per draw buffer. From 26.3 the game
 *       caches them per buffer and skips the call when its cache says the value is already
 *       set, so a state put back for every buffer at once, from the first one's value, leaves
 *       its cache wrong for the others. A shader pack draws into several at a time: the
 *       water's data was written with the wrong blending, and the pack no longer took it
 *       for water. A step drawing into a framebuffer of ours, with no colour, never touches them;</li>
 *   <li>{@link #SCISSOR_BOX}, for a step that moves it, not just the scissor test;</li>
 *   <li>{@link #READ_FRAMEBUFFER}: ours never bind one, a mod's own draw might.</li>
 * </ul>
 *
 * <p>A bracket that runs several steps opens one save around them all: a step's own save while
 * it is open reads and puts back nothing, and throws if it would change more than the bracket
 * saved. One object, reused: the render thread only.
 */
public final class GlState {
    public static final int COLOUR = 1, SCISSOR_BOX = 2, READ_FRAMEBUFFER = 4;
    /** Draw buffers whose blending and colour mask are kept: the GPU's, 16 at most. */
    private static int drawBuffers;

    private static final GlState OPEN = new GlState(), INSIDE = new GlState();
    private static final java.nio.ByteBuffer MASK = org.lwjgl.BufferUtils.createByteBuffer(4);

    private boolean open;
    private int units, extras;
    private int program, vertexArray, drawFramebuffer, readFramebuffer, activeTexture, depthFunc;
    private boolean depthTest, stencilTest, scissor, cull, depthMask;
    private final int[] textures = new int[3], samplers = new int[3], viewport = new int[4], scissorBox = new int[4];
    private final boolean[] blend = new boolean[16];
    private final boolean[][] colorMask = new boolean[16][4];

    private GlState() {
    }

    /** What a step changes, as one number: {@code units} texture units (0 to 3) and the {@code extras}. */
    public static int needs(int units, int extras) {
        return units << 8 | extras;
    }

    /** Saves the state a step changes, given by {@link #needs}. */
    public static GlState save(int needs) {
        return save(needs >>> 8, needs & 0xff);
    }

    /** Saves the state a step changes: {@code units} texture units (0 to 3) and the {@code extras}. */
    public static GlState save(int units, int extras) {
        if (OPEN.open) {
            if (units > OPEN.units || (extras & ~OPEN.extras) != 0) {
                throw new IllegalStateException("a step changes GL state its bracket did not save");
            }
            return INSIDE;
        }
        OPEN.read(units, extras);
        OPEN.open = true;
        return OPEN;
    }

    private void read(int units, int extras) {
        this.units = units;
        this.extras = extras;
        if (units > 0) {
            activeTexture = GL11C.glGetInteger(GL13C.GL_ACTIVE_TEXTURE);
            for (int unit = 0; unit < units; unit++) {
                GL13C.glActiveTexture(GL13C.GL_TEXTURE0 + unit);
                textures[unit] = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
                samplers[unit] = GL11C.glGetInteger(GL33C.GL_SAMPLER_BINDING);
            }
            GL13C.glActiveTexture(activeTexture);
        }
        if ((extras & COLOUR) != 0) {
            if (drawBuffers == 0) drawBuffers = Math.max(1, Math.min(16, GL11C.glGetInteger(GL20C.GL_MAX_DRAW_BUFFERS)));
            for (int buffer = 0; buffer < drawBuffers; buffer++) {
                blend[buffer] = GL30C.glIsEnabledi(GL11C.GL_BLEND, buffer);
                MASK.clear();
                GL30C.glGetBooleani_v(GL11C.GL_COLOR_WRITEMASK, buffer, MASK);
                for (int i = 0; i < 4; i++) colorMask[buffer][i] = MASK.get(i) != 0;
            }
        }
        GL11C.glGetIntegerv(GL11C.GL_VIEWPORT, viewport);
        if ((extras & SCISSOR_BOX) != 0) GL11C.glGetIntegerv(GL11C.GL_SCISSOR_BOX, scissorBox);
        program = GL11C.glGetInteger(GL20C.GL_CURRENT_PROGRAM);
        vertexArray = GL11C.glGetInteger(GL30C.GL_VERTEX_ARRAY_BINDING);
        drawFramebuffer = GL11C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING);
        if ((extras & READ_FRAMEBUFFER) != 0) readFramebuffer = GL11C.glGetInteger(GL30C.GL_READ_FRAMEBUFFER_BINDING);
        depthTest = GL11C.glIsEnabled(GL11C.GL_DEPTH_TEST);
        stencilTest = GL11C.glIsEnabled(GL11C.GL_STENCIL_TEST);
        scissor = GL11C.glIsEnabled(GL11C.GL_SCISSOR_TEST);
        cull = GL11C.glIsEnabled(GL11C.GL_CULL_FACE);
        depthFunc = GL11C.glGetInteger(GL11C.GL_DEPTH_FUNC);
        depthMask = GL11C.glGetBoolean(GL11C.GL_DEPTH_WRITEMASK);
    }

    public void restore() {
        if (this != OPEN || !open) return;
        open = false;
        GL20C.glUseProgram(program);
        GL30C.glBindVertexArray(vertexArray);
        GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
        if ((extras & READ_FRAMEBUFFER) != 0) GL30C.glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, readFramebuffer);
        if (units > 0) {
            for (int unit = 0; unit < units; unit++) {
                GL13C.glActiveTexture(GL13C.GL_TEXTURE0 + unit);
                GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, textures[unit]);
                GL33C.glBindSampler(unit, samplers[unit]);
            }
            GL13C.glActiveTexture(activeTexture);
        }
        toggle(GL11C.GL_DEPTH_TEST, depthTest);
        toggle(GL11C.GL_STENCIL_TEST, stencilTest);
        toggle(GL11C.GL_SCISSOR_TEST, scissor);
        toggle(GL11C.GL_CULL_FACE, cull);
        if ((extras & COLOUR) != 0) {
            for (int buffer = 0; buffer < drawBuffers; buffer++) {
                if (blend[buffer]) GL30C.glEnablei(GL11C.GL_BLEND, buffer);
                else GL30C.glDisablei(GL11C.GL_BLEND, buffer);
                boolean[] mask = colorMask[buffer];
                GL30C.glColorMaski(buffer, mask[0], mask[1], mask[2], mask[3]);
            }
        }
        GL11C.glDepthFunc(depthFunc);
        GL11C.glDepthMask(depthMask);
        GL11C.glViewport(viewport[0], viewport[1], viewport[2], viewport[3]);
        if ((extras & SCISSOR_BOX) != 0) GL11C.glScissor(scissorBox[0], scissorBox[1], scissorBox[2], scissorBox[3]);
    }

    private static void toggle(int capability, boolean on) {
        if (on) GL11C.glEnable(capability);
        else GL11C.glDisable(capability);
    }
}
