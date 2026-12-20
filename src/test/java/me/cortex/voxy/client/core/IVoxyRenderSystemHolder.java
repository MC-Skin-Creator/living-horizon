package me.cortex.voxy.client.core;

/** A stand-in for Voxy's class of the same name, for {@code VoxyLinkTest}: only what the link looks up. */
public interface IVoxyRenderSystemHolder {
    static VoxyRenderSystem getNullable() {
        return null;
    }
}
