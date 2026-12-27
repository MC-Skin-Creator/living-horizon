package fr.clixmods.livinghorizon.compat.terrain;

// The game's fog before 1.21.6, one value for whatever is drawn until it is set again: start,
// end, shape (0 in every direction, 1 across the ground) and colour, red, green, blue, alpha.
// From 1.21.6 it is a buffer of its own, which FogRendererMixin writes.
//? if >=1.21.6 {
final class GameFog {
    private GameFog() {
    }

    static float[] read() {
        throw new UnsupportedOperationException("the fog is a buffer from 1.21.6");
    }

    static void set(float[] fog) {
        throw new UnsupportedOperationException("the fog is a buffer from 1.21.6");
    }
}
//?} elif >=1.21.2 {
/*import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogParameters;
import net.minecraft.client.renderer.FogRenderer;
import org.joml.Vector4f;

final class GameFog {
    private GameFog() {
    }

    static float[] read() {
        FogParameters fog = RenderSystem.getShaderFog();
        return new float[]{fog.start(), fog.end(), fog.shape() == FogShape.SPHERE ? 0 : 1,
                fog.red(), fog.green(), fog.blue(), fog.alpha()};
    }

    // The colour of the fog the game worked out, red, green, blue and alpha. Distant Horizons gives the game no fog
    // at all in place of its own, black and clear: the colour is asked of the game again.
    static float[] colour(float[] fog) {
        if (fog[6] > 0f) return new float[]{fog[3], fog[4], fog[5], fog[6]};
        Minecraft minecraft = Minecraft.getInstance();
        float tick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vector4f colour = FogRenderer.computeFogColor(minecraft.gameRenderer.getMainCamera(), tick, minecraft.level,
                minecraft.options.getEffectiveRenderDistance(), minecraft.gameRenderer.getDarkenWorldAmount(tick));
        return new float[]{colour.x, colour.y, colour.z, colour.w};
    }

    static void set(float[] fog) {
        RenderSystem.setShaderFog(new FogParameters(fog[0], fog[1], fog[2] == 0 ? FogShape.SPHERE : FogShape.CYLINDER,
                fog[3], fog[4], fog[5], fog[6]));
    }
}
*///?} else {
/*import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;

final class GameFog {
    private GameFog() {
    }

    static float[] read() {
        float[] colour = RenderSystem.getShaderFogColor();
        return new float[]{RenderSystem.getShaderFogStart(), RenderSystem.getShaderFogEnd(),
                RenderSystem.getShaderFogShape() == FogShape.SPHERE ? 0 : 1, colour[0], colour[1], colour[2], colour[3]};
    }

    static float[] colour(float[] fog) {
        return new float[]{fog[3], fog[4], fog[5], fog[6]};
    }

    static void set(float[] fog) {
        RenderSystem.setShaderFogStart(fog[0]);
        RenderSystem.setShaderFogEnd(fog[1]);
        RenderSystem.setShaderFogShape(fog[2] == 0 ? FogShape.SPHERE : FogShape.CYLINDER);
        RenderSystem.setShaderFogColor(fog[3], fog[4], fog[5], fog[6]);
    }
}
*///?}
