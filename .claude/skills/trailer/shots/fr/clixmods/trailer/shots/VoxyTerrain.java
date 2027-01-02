package fr.clixmods.trailer.shots;

import me.cortex.voxy.client.config.VoxyConfig;
import me.cortex.voxy.client.core.IVoxyRenderSystemHolder;
import me.cortex.voxy.client.core.NormalRenderPipeline.FogMode;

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

    /** The game's thread: its "Fog and fade effect" setting, read as its renderer is made. Only for a game without a shader pack. */
    static void fog(boolean on) {
        FogMode mode = on ? FogMode.FOG_AND_FADE : FogMode.FADE;
        if (VoxyConfig.CONFIG.getFogMode() == mode) return;
        VoxyConfig.CONFIG.setFogMode(mode);
        boolean drawn = VoxyConfig.CONFIG.enableRendering;
        draw(false);
        draw(drawn);
    }
}
