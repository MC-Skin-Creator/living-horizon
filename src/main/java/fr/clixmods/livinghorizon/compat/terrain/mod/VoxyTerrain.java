package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.compat.gl.GlCalls;
import fr.clixmods.livinghorizon.compat.gl.GlPrograms;
import fr.clixmods.livinghorizon.compat.gl.GlState;
import fr.clixmods.livinghorizon.compat.shader.ShaderPacks;
import fr.clixmods.livinghorizon.compat.terrain.FarTerrainMod;
import fr.clixmods.livinghorizon.compat.terrain.FarTerrainFog;
import fr.clixmods.livinghorizon.compat.terrain.depth.DepthMerge;
import fr.clixmods.livinghorizon.compat.terrain.depth.FigureDepth;
import fr.clixmods.livinghorizon.compat.terrain.depth.MergeFrame;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorldSource;
import fr.clixmods.livinghorizon.render.DepthFar;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL33C;

/**
 * Voxy: its terrain's depth, written by its own depth blit under a shader pack that keeps it
 * apart ({@link VoxyLink}), our far figures into its depth for the pack's shadows, its fog's
 * limit on the entities, and its world ({@link VoxyWorld}).
 *
 * <p>Voxy writes its terrain's depth into the game's after drawing it - unless a shader pack says
 * not to, which Photon does ({@code excludeLodsFromVanillaDepth}): the pack composites Voxy's
 * terrain itself later, and finds it by where the game's depth is empty. Without a pack, Voxy
 * already writes its depth for good and the merge does nothing.
 */
public final class VoxyTerrain implements FarTerrainMod, DepthMerge, FigureDepth {
    private final VoxyWorld source = new VoxyWorld();

    @Override
    public String name() {
        return "Voxy";
    }

    @Override
    public String status() {
        return VoxyLink.status();
    }

    @Override
    public DepthMerge depth() {
        return this;
    }

    @Override
    public FigureDepth figures() {
        return this;
    }

    @Override
    public boolean usable() {
        return VoxyLink.linked();
    }

    /** Nothing to add: an unknown Voxy says so in its status. */
    @Override
    public @Nullable String whyNot() {
        return null;
    }

    /** Voxy's blit is not ours, and draws into a framebuffer with colour: all it might touch. */
    @Override
    public int glSave() {
        return GlState.needs(3, GlState.COLOUR | GlState.SCISSOR_BOX
                | GlState.READ_FRAMEBUFFER);
    }

    @Override
    public FarWorldSource source() {
        return source;
    }

    @Override
    public void compile() {
        GL20C.glDeleteProgram(GlPrograms.fullScreen("Voxy depth", INTO_VOXY, "written", "drawn"));
    }

    // --- Where Voxy draws ---------------------------------------------------------------------

    /** Where Voxy drew its terrain this frame, and over how much of it. */
    private static int voxyTarget, voxyWidth, voxyHeight;
    private static final int[] VOXY_VIEWPORT = new int[4];

    /**
     * Voxy is about to draw its terrain into whatever is bound: the framebuffer the entities'
     * depth goes to as well. Nothing is bound between Minecraft's render passes, so this is the
     * moment to note it.
     */
    @Override
    public void beforeTerrain(boolean chosen) {
        VoxyLink.targetHooked();
        if (!DepthFar.openGl()) return;
        // Only read by the merge, which runs under a pack that keeps Voxy's depth apart: asking
        // OpenGL costs a wait for the driver, so not on the frames that cannot use the answer.
        FarConfig config = FarConfig.get();
        try {
            if (!config.anyFar() || !config.depthOcclusion || !chosen || !keepsOwnDepth()) return;
        } catch (ReflectiveOperationException e) {
            return;
        }
        voxyTarget = GL11C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING);
        GL11C.glGetIntegerv(GL11C.GL_VIEWPORT, VOXY_VIEWPORT);
        voxyWidth = VOXY_VIEWPORT[2];
        voxyHeight = VOXY_VIEWPORT[3];
    }

    @Override
    public void depthChanged() {
        voxyWidth = voxyHeight = 0;
    }

    /** Voxy draws under a shader pack that keeps its terrain out of the game's depth. */
    private static boolean keepsOwnDepth() throws ReflectiveOperationException {
        if (VoxyLink.alwaysWritesDepth()) return false;
        Object system = VoxyLink.renderSystem();
        return system != null && VoxyLink.keepsOwnDepth(VoxyLink.pipeline(system));
    }

    /**
     * Under a pack that renders smaller, the pack tells Voxy where with {@code useViewportDims}:
     * Voxy then reads the game's depth in the corner, at its own viewport's size.
     */
    @Override
    public void picture(int w, int h, int[] size) throws ReflectiveOperationException {
        size[0] = w;
        size[1] = h;
        if (VoxyLink.alwaysWritesDepth()) return;
        Object system = VoxyLink.renderSystem();
        if (system == null) return;
        Object pipeline = VoxyLink.pipeline(system);
        if (!VoxyLink.underShaders(pipeline) || !VoxyLink.useViewportDims(pipeline)) return;
        Object viewport = VoxyLink.viewport(system);
        if (viewport == null) return;
        int vw = VoxyLink.viewportWidth(viewport), vh = VoxyLink.viewportHeight(viewport);
        if (vw <= 0 || vh <= 0) return;
        size[0] = Math.min(vw, w);
        size[1] = Math.min(vh, h);
    }

    // --- The merge ----------------------------------------------------------------------------

    /**
     * Writes Voxy's depth into the game's with Voxy's own depth blit, the one it runs when a pack
     * allows it, in the framebuffer Voxy drew into (or ours); the translucent step ({@code late})
     * keeps the solid step's.
     */
    @Override
    public boolean merge(MergeFrame frame, boolean late) throws ReflectiveOperationException {
        if (VoxyLink.alwaysWritesDepth()) return frame.notNeeded();
        Object system = VoxyLink.renderSystem();
        if (system == null) return frame.skip("Voxy is not rendering");
        Object pipeline = VoxyLink.pipeline(system);
        if (!VoxyLink.keepsOwnDepth(pipeline)) return frame.notNeeded();
        Object viewport = VoxyLink.viewport(system);
        if (viewport == null) return frame.skip("Voxy has no viewport");
        int voxyTexture = VoxyLink.translucentDepth(pipeline);
        if (voxyTexture == 0) return frame.skip("Voxy has no depth texture");

        // The game's depth texture: the one Voxy drew into, or else the main one.
        int framebuffer = frame.target();
        if (!late) {
            framebuffer = voxyTarget != 0 ? voxyTarget : frame.ownTarget();
            voxyTarget = 0;
        }
        if (!frame.useTarget(framebuffer)) return false;
        int w = frame.targetWidth(), h = frame.targetHeight();
        frame.begin(late, voxyWidth > 0 ? voxyWidth : w, voxyHeight > 0 ? voxyHeight : h);
        GlState gl = GlState.save(glSave());
        try {
            frame.scissor();
            GL11C.glColorMask(false, false, false, false);
            GL11C.glDepthMask(true);
            //? if >=26.3 {
            /*// Voxy's blit keeps the comparison it finds. From 26.3 the world's pass is already open
            // here, and what the game left set rejects Voxy's terrain: the game's own, nearer wins.
            GL11C.glDepthFunc(DepthFar.reversed() ? GL11C.GL_GEQUAL : GL11C.GL_LEQUAL);
            *///?}
            // Voxy's blit reads its picture in screen fractions: stretched over the part of the
            // texture the world is drawn to, it lands where the pack draws the entities.
            GL11C.glViewport(0, 0, frame.pictureWidth(), frame.pictureHeight());
            Matrix4f transform = new Matrix4f(VoxyLink.gameProjection(viewport)).mul(VoxyLink.modelView(viewport));
            VoxyLink.blitDepth(pipeline, voxyTexture, frame.target(), viewport, transform);
            // Voxy's blit leaves the scissor alone (0.2.16 to 0.2.20). One that turns it off wrote
            // its depth outside the part put back this frame: from the next one on, all of it is.
            if (!GL11C.glIsEnabled(GL11C.GL_SCISSOR_TEST) && frame.partial() && !frame.unscissored()) {
                frame.unscissor();
                LivingHorizonClient.LOGGER.warn("Voxy's depth blit turned the scissor off: the far terrain's depth is merged over the whole screen from now on");
            }
        } finally {
            gl.restore();
        }
        return frame.written(late);
    }

    // --- Into Voxy's depth --------------------------------------------------------------------

    /** The rectangles of Voxy's picture our figures cover this frame: see {@link MergeFrame#figureRectangles}. */
    private static final int[] RECTANGLES = new int[4 * 512];
    /** Our framebuffers around Voxy's opaque and translucent depth textures. */
    private static int voxyOpaqueTarget, voxyTranslucentTarget;
    private static int intoVoxyProgram;
    /** Its uniforms, looked up once. */
    private static int[] intoVoxyUniforms;
    private static final Matrix4f FROM_GAME = new Matrix4f();
    private static final float[] FROM_GAME_VALUES = new float[16], TO_VOXY_VALUES = new float[16];

    /**
     * A pack that keeps Voxy's depth apart reads it past the game's, for its shadows there: our
     * far figures go there too, unless its profile says it shades otherwise.
     */
    @Override
    public boolean wanted() throws ReflectiveOperationException {
        return keepsOwnDepth() && ShaderPacks.shadowsFromFarDepth();
    }

    /**
     * Writes our far figures into Voxy's opaque and translucent depth, so that a pack that
     * shades past the render distance from Voxy's depth (Photon's shadows) finds the mob there,
     * not the terrain behind it. Only the pixels where one of our figures was just drawn, in
     * front of everything, inside the rectangles they cover and past the render distance:
     * anywhere else Voxy's depth, and so what Voxy draws, is left exactly as it was.
     * Voxy's pixels are the game's, one for one, from the bottom left corner; the depth goes
     * back to a distance in front of the camera through the game's projection, then forward
     * through Voxy's.
     */
    @Override
    public void write(MergeFrame frame) throws ReflectiveOperationException {
        Object system = VoxyLink.renderSystem();
        if (system == null) return;
        Object pipeline = VoxyLink.pipeline(system);
        Object viewport = VoxyLink.viewport(system);
        if (!VoxyLink.underShaders(pipeline) || viewport == null) return;
        int opaque = VoxyLink.opaqueDepth(pipeline), translucent = VoxyLink.translucentDepth(pipeline);
        int vw = VoxyLink.viewportWidth(viewport), vh = VoxyLink.viewportHeight(viewport);
        if (opaque == 0 || translucent == 0 || vw <= 0 || vh <= 0) return;
        int count = frame.figureRectangles(RECTANGLES, vw, vh);
        if (count <= 0) return;
        boolean[] layout = VoxyLink.depthLayout(pipeline);
        boolean reversed = layout[0], zeroToOne = layout[1];
        float[] fromGame = FROM_GAME.set(VoxyLink.gameProjection(viewport)).invert().get(FROM_GAME_VALUES);
        float[] toVoxy = VoxyLink.voxyProjection(viewport).get(TO_VOXY_VALUES);
        if (intoVoxyProgram == 0) {
            intoVoxyProgram = GlPrograms.fullScreen("Voxy depth", INTO_VOXY, "written", "drawn");
            intoVoxyUniforms = GlPrograms.uniforms(intoVoxyProgram, "size", "fromGame", "toVoxy", "beyond", "depthLayout");
        }
        voxyOpaqueTarget = frame.attachDepth(voxyOpaqueTarget, opaque);
        voxyTranslucentTarget = frame.attachDepth(voxyTranslucentTarget, translucent);
        // Our framebuffers, depth only: blending and the colour masks are left alone.
        GlState gl = GlState.save(2, GlState.SCISSOR_BOX);
        try {
            GL11C.glDisable(GL11C.GL_SCISSOR_TEST);
            GL11C.glDisable(GL11C.GL_CULL_FACE);
            GL11C.glDisable(GL11C.GL_STENCIL_TEST);
            GL11C.glEnable(GL11C.GL_DEPTH_TEST);
            GL11C.glDepthFunc(reversed ? GL11C.GL_GREATER : GL11C.GL_LESS);
            GL11C.glDepthMask(true);
            GL11C.glViewport(0, 0, vw, vh);
            GL20C.glUseProgram(intoVoxyProgram);
            GL20C.glUniform2f(intoVoxyUniforms[0], vw, vh);
            GL20C.glUniformMatrix4fv(intoVoxyUniforms[1], false, fromGame);
            GL20C.glUniformMatrix4fv(intoVoxyUniforms[2], false, toVoxy);
            // Nothing the game draws itself is past its render distance: only our figures are.
            float renderDistance = Minecraft.getInstance().options.getEffectiveRenderDistance() * 16f - 16f;
            GL20C.glUniform1f(intoVoxyUniforms[3], renderDistance);
            GL20C.glUniform4f(intoVoxyUniforms[4],
                    DepthFar.reversed() ? 1f : 0f, DepthFar.zeroToOne() ? 1f : 0f, reversed ? 1f : 0f, zeroToOne ? 1f : 0f);
            GL30C.glBindVertexArray(frame.vertexArray());
            for (int unit = 0; unit < 2; unit++) {
                GL33C.glBindSampler(unit, 0);
                GlCalls.bindTextureUnit(unit, unit == 0 ? frame.writtenCopy() : frame.drawnCopy());
            }
            GL11C.glEnable(GL11C.GL_SCISSOR_TEST);
            for (int framebuffer : new int[]{voxyOpaqueTarget, voxyTranslucentTarget}) {
                GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, framebuffer);
                for (int i = 0; i < count; i++) {
                    // Held to this frame's part of the copies: outside it they hold an older frame.
                    if (!frame.scissorWithin(RECTANGLES[i * 4], RECTANGLES[i * 4 + 1], RECTANGLES[i * 4 + 2], RECTANGLES[i * 4 + 3])) {
                        continue;
                    }
                    GL11C.glDrawArrays(GL11C.GL_TRIANGLES, 0, 3);
                }
            }
        } finally {
            gl.restore();
        }
    }

    /** A screen-filling triangle that writes, in Voxy's projection, wherever an entity was drawn. */
    private static final String INTO_VOXY = """
            #version 330 core
            uniform sampler2D written;
            uniform sampler2D drawn;
            uniform vec2 size;     // Voxy's viewport
            uniform mat4 fromGame; // the inverse of the game's projection
            uniform mat4 toVoxy;   // Voxy's projection
            uniform vec4 depthLayout; // reversed, 0..1: the game's, then Voxy's
            uniform float beyond;     // the game's render distance, in blocks
            void main() {
                ivec2 at = ivec2(gl_FragCoord.xy);
                float entity = texelFetch(drawn, at, 0).r;
                if (entity == texelFetch(written, at, 0).r) discard;
                if (depthLayout.x > 0.5 ? !(entity > 0.0) : !(entity < 1.0)) discard;
                float z = depthLayout.y > 0.5 ? entity : entity * 2.0 - 1.0;
                vec4 view = fromGame * vec4(gl_FragCoord.xy / size * 2.0 - 1.0, z, 1.0);
                if (length(view.xyz / view.w) < beyond) discard;
                vec4 clip = toVoxy * vec4(view.xyz / view.w, 1.0);
                float depth = clip.z / clip.w;
                if (depthLayout.w < 0.5) depth = depth * 0.5 + 0.5;
                // Nearer than Voxy's near plane, or past its far one: nothing to write.
                if (!(depth > 0.0 && depth < 1.0)) discard;
                gl_FragDepth = depth;
            }
            """;

    @Override
    public FarTerrainFog fog() {
        return VoxyFog.INSTANCE;
    }
}
