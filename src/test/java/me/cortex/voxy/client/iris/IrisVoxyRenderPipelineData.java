package me.cortex.voxy.client.iris;

/**
 * A stand-in for Voxy's class of the same name, for {@code VoxyLinkTest}. The real one refers to
 * Iris's classes and fails to load without Iris, as this one always does.
 */
public class IrisVoxyRenderPipelineData {
    static {
        if (true) throw new NoClassDefFoundError("net/irisshaders/iris/gl/image/ImageHolder");
    }

    public boolean renderToVanillaDepth, useViewportDims;
}
