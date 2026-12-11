package me.cortex.voxy.client.core;

import me.cortex.voxy.client.core.rendering.Viewport;
import me.cortex.voxy.client.core.rendering.post.FullscreenBlit;
import me.cortex.voxy.client.core.rendering.util.DepthFramebuffer;
import org.joml.Matrix4f;

/** A stand-in for Voxy's class of the same name, for {@code VoxyLinkTest}: only what the link looks up. */
public abstract class AbstractRenderPipeline {
    public DepthFramebuffer fb;

    private static void transformBlitDepth(FullscreenBlit blit, int texture, int target, Viewport viewport, Matrix4f transform) {
    }
}
