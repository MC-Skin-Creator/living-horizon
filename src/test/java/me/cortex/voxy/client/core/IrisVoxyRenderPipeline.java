package me.cortex.voxy.client.core;

import me.cortex.voxy.client.core.rendering.post.FullscreenBlit;
import me.cortex.voxy.client.core.rendering.util.DepthFramebuffer;
import me.cortex.voxy.client.iris.IrisVoxyRenderPipelineData;

/** A stand-in for Voxy's class of the same name, for {@code VoxyLinkTest}: only what the link looks up. */
public class IrisVoxyRenderPipeline extends AbstractRenderPipeline {
    private IrisVoxyRenderPipelineData data;
    private FullscreenBlit depthBlit;
    public DepthFramebuffer fbTranslucent;
}
