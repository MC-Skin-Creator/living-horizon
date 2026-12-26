package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.compat.InstalledMod;
import fr.clixmods.livinghorizon.compat.Links;
import fr.clixmods.livinghorizon.compat.VersionTable;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Voxy's pipeline under a shader pack: what the pack asks of it, and the depth it keeps. Only looked
 * up with Iris installed: its data class hands its own classes to Iris's methods, and fails to load
 * without Iris (issue #467).
 */
abstract class VoxyShaderPipeline {
    static final VersionTable<VoxyShaderPipeline> VERSIONS = VersionTable.<VoxyShaderPipeline>of("shader pipeline")
            .from("0.2.5", AsThePackSays::new)
            // Told by what it had: a newer version that renames what the pack says is not this one.
            .from("0.2.4", mod -> Links.optionalMethod(mod.find(VoxyLink.CORE + "IGetVoxyRenderSystem"), "getNullable") == null
                    ? new InTheGames(mod) : null);

    private final Class<?> type;

    private VoxyShaderPipeline(InstalledMod mod) throws ReflectiveOperationException {
        type = mod.find(VoxyLink.CORE + "IrisVoxyRenderPipeline");
    }

    /** Whether Voxy draws through a shader pack, with that pipeline. */
    final boolean is(@Nullable Object pipeline) {
        return type.isInstance(pipeline);
    }

    /** Whether the pack keeps Voxy's terrain out of the game's depth, and reads Voxy's own. */
    abstract boolean keepsOwnDepth(Object pipeline) throws ReflectiveOperationException;

    /** Whether the pack tells Voxy that it draws the world in a corner, smaller. */
    abstract boolean inACorner(Object pipeline) throws ReflectiveOperationException;

    /** The OpenGL name of its opaque depth texture; 0 when it has none. */
    abstract int opaqueDepth(Object pipeline) throws ReflectiveOperationException;

    /** The OpenGL name of its depth texture with its translucent terrain in it; 0 when it has none. */
    abstract int translucentDepth(Object pipeline) throws ReflectiveOperationException;

    /**
     * Voxy's own depth blit, the one it runs when a pack allows it: its terrain's depth from
     * {@code texture} written into {@code target}, through {@code transform}.
     */
    abstract void blitDepth(Object pipeline, int texture, int target, Object viewport, Matrix4f transform) throws ReflectiveOperationException;

    /** From 0.2.5: the pack chooses, and Voxy's depth is in textures of its own. */
    private static final class AsThePackSays extends VoxyShaderPipeline {
        private final Field data, toTheGames, viewportDims, opaque, translucent, textureId, blitShader;
        private final Method depthTexture, blit;

        AsThePackSays(InstalledMod mod) throws ReflectiveOperationException {
            super(mod);
            Class<?> pipeline = mod.find(VoxyLink.CORE + "IrisVoxyRenderPipeline");
            Class<?> said = mod.find("me.cortex.voxy.client.iris.IrisVoxyRenderPipelineData");
            data = opened(pipeline, "data");
            toTheGames = said.getField("renderToVanillaDepth");
            viewportDims = said.getField("useViewportDims");
            // Its own up to 0.2.6, every pipeline's from 0.2.7: found on it either way.
            opaque = pipeline.getField("fb");
            translucent = pipeline.getField("fbTranslucent");
            depthTexture = mod.find(VoxyLink.CORE + "rendering.util.DepthFramebuffer").getMethod("getDepthTex");
            textureId = mod.find(VoxyLink.CORE + "gl.GlTexture").getField("id");
            blitShader = opened(pipeline, "depthBlit");
            blit = mod.find(VoxyLink.CORE + "AbstractRenderPipeline").getDeclaredMethod("transformBlitDepth",
                    mod.find(VoxyLink.CORE + "rendering.post.FullscreenBlit"), int.class, int.class,
                    mod.find(VoxyLink.CORE + "rendering.Viewport"), Matrix4f.class);
            blit.setAccessible(true);
        }

        private static Field opened(Class<?> type, String name) throws ReflectiveOperationException {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        }

        @Override
        boolean keepsOwnDepth(Object pipeline) throws ReflectiveOperationException {
            return !toTheGames.getBoolean(data.get(pipeline));
        }

        @Override
        boolean inACorner(Object pipeline) throws ReflectiveOperationException {
            return viewportDims.getBoolean(data.get(pipeline));
        }

        @Override
        int opaqueDepth(Object pipeline) throws ReflectiveOperationException {
            return texture(opaque.get(pipeline));
        }

        @Override
        int translucentDepth(Object pipeline) throws ReflectiveOperationException {
            return texture(translucent.get(pipeline));
        }

        private int texture(@Nullable Object framebuffer) throws ReflectiveOperationException {
            Object texture = framebuffer == null ? null : depthTexture.invoke(framebuffer);
            return texture == null ? 0 : textureId.getInt(texture);
        }

        @Override
        void blitDepth(Object pipeline, int texture, int target, Object viewport, Matrix4f transform) throws ReflectiveOperationException {
            blit.invoke(null, blitShader.get(pipeline), texture, target, viewport, transform);
        }
    }

    /** 0.2.4: it writes its depth into the game's whatever the pack says, over the whole screen, and nothing reads its own. */
    private static final class InTheGames extends VoxyShaderPipeline {
        InTheGames(InstalledMod mod) throws ReflectiveOperationException {
            super(mod);
        }

        @Override
        boolean keepsOwnDepth(Object pipeline) {
            return false;
        }

        @Override
        boolean inACorner(Object pipeline) {
            return false;
        }

        @Override
        int opaqueDepth(Object pipeline) {
            return 0;
        }

        @Override
        int translucentDepth(Object pipeline) {
            return 0;
        }

        @Override
        void blitDepth(Object pipeline, int texture, int target, Object viewport, Matrix4f transform) {
        }
    }
}
