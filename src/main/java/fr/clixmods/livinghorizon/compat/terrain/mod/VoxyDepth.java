package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.compat.shader.ShaderPipelines;
import fr.clixmods.livinghorizon.compat.terrain.depth.FarDepth;
import org.jspecify.annotations.Nullable;

/**
 * What {@link FarDepth} reaches of Voxy's renderer, through {@link VoxyTerrain}: the pipeline it draws with, its
 * viewport, and under a shader pack the depth it keeps apart. Something renamed turns the depth off for
 * the session, said in the log and in {@code /livinghorizon lod}; its world is still read.
 */
final class VoxyDepth {
    private static boolean ready, linked;
    private static VoxyPipeline pipelines;
    /** Null without Iris: Voxy then never draws through a shader pack. */
    private static @Nullable VoxyShaderPipeline shaders;
    private static VoxyDepthLayout layouts;

    private VoxyDepth() {
    }

    /** Whether Voxy is there and draws in a way this mod knows. */
    static synchronized boolean linked() {
        if (ready) return linked;
        ready = true;
        if (!VoxyLink.linked()) return false;
        try {
            link(ShaderPipelines.iris().installed());
            linked = true;
        } catch (ReflectiveOperationException | LinkageError e) {
            VoxyLink.fallback("its depth not used: " + e);
            LivingHorizonClient.LOGGER.warn("Voxy found, but its depth cannot be used: distant mobs show through its terrain", e);
        }
        return linked;
    }

    static void link(boolean iris) throws ReflectiveOperationException {
        pipelines = VoxyLink.choose(VoxyPipeline.VERSIONS);
        layouts = VoxyLink.choose(VoxyDepthLayout.VERSIONS);
        shaders = null;
        if (iris) {
            shaders = VoxyLink.choose(VoxyShaderPipeline.VERSIONS);
        } else {
            VoxyLink.fallback("no Iris: its shader pipeline not looked up");
        }
    }

    /** Voxy's renderer, or null while it is not rendering. */
    static @Nullable Object renderer() throws ReflectiveOperationException {
        try {
            return VoxyLink.renderer().now();
        } catch (ReflectiveOperationException | RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new ReflectiveOperationException(e);
        }
    }

    /** What it draws through a shader pack with now, that keeps Voxy's terrain out of the game's depth or not; null without a pack. */
    static @Nullable Shaded shaded(Object renderer) throws ReflectiveOperationException {
        VoxyShaderPipeline how = shaders;
        if (how == null) return null;
        Object pipeline = pipelines.of(renderer);
        return how.is(pipeline) ? new Shaded(how, pipeline) : null;
    }

    /** Voxy's pipeline of the moment under a shader pack, and how it is read. */
    record Shaded(VoxyShaderPipeline how, Object pipeline) {
        boolean keepsOwnDepth() throws ReflectiveOperationException {
            return how.keepsOwnDepth(pipeline);
        }

        VoxyDepthLayout.Layout layout() throws ReflectiveOperationException {
            return layouts.of(pipeline);
        }
    }

    static VoxyPipeline.@Nullable View view(Object renderer) throws ReflectiveOperationException {
        return pipelines.view(renderer);
    }
}
