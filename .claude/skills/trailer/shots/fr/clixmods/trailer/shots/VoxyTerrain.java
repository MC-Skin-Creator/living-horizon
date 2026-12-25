package fr.clixmods.trailer.shots;

import me.cortex.voxy.client.config.VoxyConfig;
import me.cortex.voxy.client.core.IVoxyRenderSystemHolder;

/** Voxy's terrain, on or off for a take. Apart from the rest: a game filmed with Distant Horizons has no Voxy. */
final class VoxyTerrain {
    private VoxyTerrain() {
    }

    /** The game's thread. */
    static void draw(boolean on) {
        IVoxyRenderSystemHolder holder = IVoxyRenderSystemHolder.getNullableHolder();
        VoxyConfig.CONFIG.enableRendering = on;
        if (holder == null || on != (holder.voxy$getRenderSystem() == null)) return;
        if (on) holder.voxy$createRenderer();
        else holder.voxy$shutdownRenderer();
    }
}
