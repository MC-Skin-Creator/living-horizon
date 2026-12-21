package fr.clixmods.livinghorizon.compat.terrain.depth;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.compat.gl.GlCalls;
import fr.clixmods.livinghorizon.compat.gl.GlPrograms;
import fr.clixmods.livinghorizon.compat.gl.GlState;
import fr.clixmods.livinghorizon.render.DepthFar;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL33C;

/**
 * The depth view of the debug settings: one of {@link FarDepth}'s copies of the last frame drawn
 * in a corner of the screen, with OpenGL. A debug tool only: it reads the copies, never the
 * merge. On the GPU path, {@code FarDepthGpu} draws it.
 */
final class DepthView {
    private DepthView() {
    }

    /**
     * The world is drawn: the depth view's fourth picture is copied, with whatever was drawn after
     * the entities. A far-terrain mod that draws after the entities, tested against our figures'
     * depth, has drawn by then: this is where its hills and our mobs can be seen at the same
     * distances.
     */
    static void worldDrawn() {
        if (FarConfig.get().debugDepthView != 4 || DepthCopies.saved == 0 || FarDepth.depthTexture() == 0 || !DepthFar.openGl() || FarDepth.gpuPath()) {
            return;
        }
        try {
            if (DepthCopies.finished == 0) DepthCopies.finished = DepthCopies.texture();
            DepthCopies.copy(FarDepth.depthTexture(), DepthCopies.finished);
        } catch (Throwable e) {
            LivingHorizonClient.LOGGER.warn("Copying the depth for the depth view failed", e);
            FarConfig.get().debugDepthView = 0;
        }
    }


    private static int viewProgram, viewTarget;
    /** Its uniforms, looked up once: each lookup waits for the driver. */
    private static int[] viewUniforms;

    /**
     * Draws one of the depth copies of the last frame in the bottom right corner of the
     * screen, near white to far black, the sky in dark blue: {@code 1} the game's depth,
     * {@code 2} with the far terrain merged in, {@code 3} after the entities were drawn, {@code 4}
     * once the whole world is drawn (what a far terrain drawn after the entities added).
     * Called with the HUD, after the world, before the HUD itself is drawn over it.
     */
    static void draw(int mode) {
        if (mode < 1 || mode > 4 || DepthCopies.saved == 0 || mode == 4 && DepthCopies.finished == 0 || !DepthFar.openGl() || FarDepth.gpuPath()) return;
        try {
            Minecraft minecraft = Minecraft.getInstance();
            int colorId = FarDepth.mainTexture(false);
            if (colorId == 0) return;
            if (viewProgram == 0) {
                viewProgram = GlPrograms.fullScreen("Depth view", VIEW, "depth");
                viewUniforms = GlPrograms.uniforms(viewProgram, "area", "size", "planes", "terms", "depthLayout");
            }
            if (viewTarget == 0) viewTarget = GlCalls.createFramebuffer();
            // Every frame: see attachDepth.
            GlCalls.framebufferTexture(viewTarget, GL30C.GL_COLOR_ATTACHMENT0, colorId);
            int screenW = minecraft.getMainRenderTarget().width, screenH = minecraft.getMainRenderTarget().height;
            int w = screenW * 2 / 5, h = screenH * 2 / 5, x = screenW - w - 8, y = 8;
            GlState gl = GlState.save(1, GlState.COLOUR);
            try {
                GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, viewTarget);
                GL11C.glDisable(GL11C.GL_SCISSOR_TEST);
                GL11C.glDisable(GL11C.GL_CULL_FACE);
                GL11C.glDisable(GL11C.GL_STENCIL_TEST);
                GL11C.glDisable(GL11C.GL_BLEND);
                GL11C.glDisable(GL11C.GL_DEPTH_TEST);
                GL11C.glDepthMask(false);
                GL11C.glColorMask(true, true, true, true);
                GL11C.glViewport(x, y, w, h);
                GL20C.glUseProgram(viewProgram);
                GL20C.glUniform4f(viewUniforms[0], x, y, w, h);
                // The part the world is drawn to, so that the view matches the screen under a render scale.
                GL20C.glUniform2f(viewUniforms[1], FarDepth.pictureWidth(), FarDepth.pictureHeight());
                float[] terms = DepthFar.terms(minecraft), planes = DepthFar.planes(minecraft);
                GL20C.glUniform2f(viewUniforms[2], planes[0], VIEW_FAR);
                GL20C.glUniform2f(viewUniforms[3], terms[0], terms[1]);
                GL20C.glUniform2f(viewUniforms[4], DepthFar.reversed() ? 1f : 0f, DepthFar.zeroToOne() ? 1f : 0f);
                GL30C.glBindVertexArray(DepthCopies.vertexArray);
                GL33C.glBindSampler(0, 0);
                GlCalls.bindTextureUnit(0, mode == 1 ? DepthCopies.saved : mode == 2 ? DepthCopies.written : mode == 4 ? DepthCopies.finished
                        : FarDepth.lateShown() ? DepthCopies.lateDrawn : DepthCopies.drawn);
                GL11C.glDrawArrays(GL11C.GL_TRIANGLES, 0, 3);
            } finally {
                gl.restore();
            }
        } catch (Throwable e) {
            LivingHorizonClient.LOGGER.warn("Drawing the depth view failed", e);
            FarConfig.get().debugDepthView = 0;
        }
    }

    /**
     * The distance the depth view shades black, the same every frame. The game's far plane moves
     * out to the farthest distant figure drawn ({@code GhostRenderer.farPlane}): shaded against
     * it, the view grew darker or lighter as far mobs were hidden or shown, its terrain unchanged.
     */
    static final float VIEW_FAR = 4096f;

    /** The depth view: the same as {@code far_depth_view.fsh} on 26.3, both from {@code far_depth.glsl}. */
    static final String VIEW = """
            #version 330 core
            uniform sampler2D depth;
            uniform vec4 area;
            uniform vec2 size;
            uniform vec2 planes;
            uniform vec2 terms;  // the projection's two terms, see DepthFar.terms
            uniform vec2 depthLayout; // 1 when the depth is reversed, 1 when it is 0..1
            out vec4 color;
            """ + GlPrograms.DEPTH_MATH + """

            void main() {
                vec2 uv = (gl_FragCoord.xy - area.xy) / area.zw;
                float d = texelFetch(depth, ivec2(uv * size), 0).r;
                color = lhDepthShade(d, terms, planes, depthLayout.x > 0.5, depthLayout.y > 0.5);
            }
            """;
}
