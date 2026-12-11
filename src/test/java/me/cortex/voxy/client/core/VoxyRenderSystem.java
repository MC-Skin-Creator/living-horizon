package me.cortex.voxy.client.core;

import me.cortex.voxy.client.core.rendering.Viewport;

/** A stand-in for Voxy's class of the same name, for {@code VoxyLinkTest}: only what the link looks up. */
public class VoxyRenderSystem {
    private AbstractRenderPipeline pipeline;

    public Viewport getViewport() {
        return null;
    }
}
