package me.cortex.voxy.client.core.rendering;

import org.joml.Matrix4f;

/** A stand-in for Voxy's class of the same name, for {@code VoxyLinkTest}: only what the link looks up. */
public class Viewport {
    public Matrix4f vanillaProjection, modelView, projection;
    public int width, height;
}
