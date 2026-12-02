package fr.clixmods.livinghorizon.compat;

//? if >=26.3 {
/*import fr.clixmods.livinghorizon.render.DepthFar;
import fr.clixmods.livinghorizon.render.impostor.MobLayer;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL13C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.opengl.GL33C;

/^*
 * Pastes the picture layer ({@link MobLayer}, experimental) into the game's image: one full-screen
 * pass at the end of the world's solid entities, while the far terrain's depth is still merged,
 * each pixel of the layer kept where it is nearer than what is drawn there, its depth written.
 ^/
public final class MobLayerPaste {
    private static final String FRAGMENT = """
            #version 330 core
            uniform sampler2D colour;
            uniform sampler2D depth;
            uniform vec3 terms; // the world's projection: a, b, and whether its depth runs 0..1
            out vec4 fragColor;
            void main() {
                ivec2 at = ivec2(gl_FragCoord.xy);
                vec4 c = texelFetch(colour, at, 0);
                if (c.a < 0.5) discard;
                float distance = texelFetch(depth, at, 0).r;
                float ndc = terms.y / distance - terms.x;
                gl_FragDepth = terms.z > 0.5 ? ndc : ndc * 0.5 + 0.5;
                fragColor = c;
            }
            """;

    private static int program, vertexArray, layout;

    private MobLayerPaste() {
    }

    public static void paste() {
        if (!MobLayer.active() || IrisLink.shadowPass()) return;
        MobLayer.Layer layer = MobLayer.ready();
        if (layer == null) return;
        Minecraft minecraft = Minecraft.getInstance();
        int width = minecraft.getMainRenderTarget().width, height = minecraft.getMainRenderTarget().height;
        if (layer.width() != width || layer.height() != height) return;
        FarDepth.GlState gl = FarDepth.GlState.save(2, FarDepth.GlState.COLOUR);
        try {
            if (program == 0) {
                program = GlPrograms.fullScreen("Picture layer", FRAGMENT, "colour", "depth");
                layout = GlPrograms.uniforms(program, "terms")[0];
                vertexArray = GL30C.glGenVertexArrays();
            }
            // The GPU waits for the thread's drawing, the game's thread does not.
            GL32C.glWaitSync(layer.fence(), 0, GL32C.GL_TIMEOUT_IGNORED);
            GL20C.glUseProgram(program);
            GL30C.glBindVertexArray(vertexArray);
            GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
            GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, layer.colour());
            GL33C.glBindSampler(0, 0);
            GL13C.glActiveTexture(GL13C.GL_TEXTURE1);
            GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, layer.depth());
            GL33C.glBindSampler(1, 0);
            GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
            boolean reversed = DepthFar.reversed();
            float[] terms = DepthFar.terms(minecraft);
            GL20C.glUniform3f(layout, terms[0], terms[1], DepthFar.zeroToOne() ? 1f : 0f);
            GL11C.glEnable(GL11C.GL_DEPTH_TEST);
            GL11C.glDepthFunc(reversed ? GL11C.GL_GEQUAL : GL11C.GL_LEQUAL);
            GL11C.glDepthMask(true);
            GL11C.glDisable(GL11C.GL_CULL_FACE);
            GL11C.glDisable(GL11C.GL_SCISSOR_TEST);
            GL11C.glDisable(GL11C.GL_STENCIL_TEST);
            GL30C.glDisablei(GL11C.GL_BLEND, 0);
            GL30C.glColorMaski(0, true, true, true, true);
            GL11C.glViewport(0, 0, width, height);
            GL11C.glDrawArrays(GL11C.GL_TRIANGLES, 0, 3);
        } catch (Throwable e) {
            MobLayer.fail(e);
        } finally {
            gl.restore();
        }
    }
}
*///?} else {
/**
 * The experimental picture layer's paste, 26.3 only: here nothing.
 */
public final class MobLayerPaste {
    private MobLayerPaste() {
    }

    public static void paste() {
    }
}
//?}
