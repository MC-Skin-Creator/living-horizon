package me.cortex.voxy.client.core;

import me.cortex.voxy.client.core.rendering.Viewport;
import me.cortex.voxy.common.world.WorldEngine;

/** A stand-in for Voxy's class of the same name, for {@code VoxyLinkTest}: only what the link looks up. */
public class VoxyRenderSystem {
    private AbstractRenderPipeline pipeline;

    public WorldEngine getEngine() {
        return null;
    }

    public Viewport getViewport() {
        return null;
    }
}
