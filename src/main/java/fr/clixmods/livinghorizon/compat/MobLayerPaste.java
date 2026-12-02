package fr.clixmods.livinghorizon.compat;

//? if >=26.3 {
/*import com.mojang.blaze3d.opengl.GlTexture;
import fr.clixmods.livinghorizon.render.DepthFar;
import fr.clixmods.livinghorizon.render.impostor.MobLayer;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL13C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.opengl.GL33C;

/^*
 * The picture layer's two steps in the game's frame ({@link MobLayer}, experimental), at the end of
 * the world's solid entities, while the far terrain's depth is still merged: the layer the thread
 * finished last pasted over the image, and the world's depth copied, as distances from the camera,
 * for the thread to leave out what is behind it when it draws this frame's figures.
 ^/
public final class MobLayerPaste {
    private static final String PASTE = """
            #version 330 core
            uniform sampler2D colour;
            out vec4 fragColor;
            void main() {
                vec4 c = texelFetch(colour, ivec2(gl_FragCoord.xy), 0);
                if (c.a < 0.5) discard;
                fragColor = c;
            }
            """;

    private static final String COPY = """
            #version 330 core
            uniform sampler2D sceneDepth;
            uniform vec3 terms; // the world's projection: a, b, and whether its depth runs 0..1
            out vec4 distance;
            void main() {
                float depth = texelFetch(sceneDepth, ivec2(gl_FragCoord.xy), 0).r;
                float ndc = terms.z > 0.5 ? depth : depth * 2.0 - 1.0;
                float d = terms.y / (ndc + terms.x);
                // The sky, or past the far plane: nothing in front.
                distance = vec4(d > 0.0 ? d : 1e30);
            }
            """;

    private static final int COPIES = 3;
    private static int paste, copy, copyTerms, vertexArray, width, height, next;
    private static final int[] TEXTURES = new int[COPIES], FRAMEBUFFERS = new int[COPIES];

    private MobLayerPaste() {
    }

    public static void paste() {
        if (!MobLayer.active() || IrisLink.shadowPass()) return;
        Minecraft minecraft = Minecraft.getInstance();
        int w = minecraft.getMainRenderTarget().width, h = minecraft.getMainRenderTarget().height;
        FarDepth.GlState gl = FarDepth.GlState.save(1, FarDepth.GlState.COLOUR);
        try {
            if (paste == 0) {
                paste = GlPrograms.fullScreen("Picture layer", PASTE, "colour");
                copy = GlPrograms.fullScreen("Picture layer depth", COPY, "sceneDepth");
                copyTerms = GlPrograms.uniforms(copy, "terms")[0];
                vertexArray = GL30C.glGenVertexArrays();
            }
            int drawn = GL11C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING);
            GL30C.glBindVertexArray(vertexArray);
            GL11C.glDisable(GL11C.GL_DEPTH_TEST);
            GL11C.glDepthMask(false);
            GL11C.glDisable(GL11C.GL_CULL_FACE);
            GL11C.glDisable(GL11C.GL_SCISSOR_TEST);
            GL11C.glDisable(GL11C.GL_STENCIL_TEST);
            GL30C.glDisablei(GL11C.GL_BLEND, 0);
            GL30C.glColorMaski(0, true, true, true, true);
            GL11C.glViewport(0, 0, w, h);
            GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
            GL33C.glBindSampler(0, 0);

            // The layer the thread finished last, already hidden where the world was in front.
            MobLayer.Layer layer = MobLayer.ready();
            if (layer != null && layer.width() == w && layer.height() == h) {
                GL32C.glWaitSync(layer.fence(), 0, GL32C.GL_TIMEOUT_IGNORED);
                GL20C.glUseProgram(paste);
                GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, layer.colour());
                GL11C.glDrawArrays(GL11C.GL_TRIANGLES, 0, 3);
            }

            // This frame's figures wait for the world's depth: copied as distances, for the thread.
            int sceneDepth = minecraft.getMainRenderTarget().getDepthTexture() instanceof GlTexture t ? t.glId() : 0;
            if (MobLayer.waiting() && sceneDepth != 0) {
                if (w != width || h != height) resize(w, h);
                int index = next;
                next = (next + 1) % COPIES;
                GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, FRAMEBUFFERS[index]);
                GL20C.glUseProgram(copy);
                float[] terms = DepthFar.terms(minecraft);
                GL20C.glUniform3f(copyTerms, terms[0], terms[1], DepthFar.zeroToOne() ? 1f : 0f);
                GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, sceneDepth);
                GL11C.glDrawArrays(GL11C.GL_TRIANGLES, 0, 3);
                GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, drawn);
                MobLayer.post(TEXTURES[index], GL32C.glFenceSync(GL32C.GL_SYNC_GPU_COMMANDS_COMPLETE, 0));
            }
        } catch (Throwable e) {
            MobLayer.fail(e);
        } finally {
            gl.restore();
        }
    }

    private static void resize(int w, int h) {
        for (int i = 0; i < COPIES; i++) {
            if (FRAMEBUFFERS[i] != 0) {
                GL30C.glDeleteFramebuffers(FRAMEBUFFERS[i]);
                GL11C.glDeleteTextures(TEXTURES[i]);
            }
            TEXTURES[i] = GL11C.glGenTextures();
            GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, TEXTURES[i]);
            GL11C.glTexImage2D(GL11C.GL_TEXTURE_2D, 0, GL30C.GL_R32F, w, h, 0, GL11C.GL_RED, GL11C.GL_FLOAT, 0L);
            GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_MIN_FILTER, GL11C.GL_NEAREST);
            GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_MAG_FILTER, GL11C.GL_NEAREST);
            FRAMEBUFFERS[i] = GL30C.glGenFramebuffers();
            GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, FRAMEBUFFERS[i]);
            GL30C.glFramebufferTexture2D(GL30C.GL_DRAW_FRAMEBUFFER, GL30C.GL_COLOR_ATTACHMENT0, GL11C.GL_TEXTURE_2D, TEXTURES[i], 0);
            int status = GL30C.glCheckFramebufferStatus(GL30C.GL_DRAW_FRAMEBUFFER);
            if (status != GL30C.GL_FRAMEBUFFER_COMPLETE) throw new IllegalStateException("picture layer depth copy " + status);
        }
        width = w;
        height = h;
    }
}
*///?} else {
/**
 * The experimental picture layer's steps in the game's frame, 26.3 only: here nothing.
 */
public final class MobLayerPaste {
    private MobLayerPaste() {
    }

    public static void paste() {
    }
}
//?}
