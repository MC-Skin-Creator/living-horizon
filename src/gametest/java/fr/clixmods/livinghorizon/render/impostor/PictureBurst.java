package fr.clixmods.livinghorizon.render.impostor;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Figures made up for the picture thread, tiny, so that it goes from one to the next all the time:
 * a driver closed under it froze as it took up a new one. In the mod's own package for
 * {@link BakeThread#submit}, which nothing outside it may call.
 */
public final class PictureBurst {
    private static final int RENDER = 16;
    private static final Identifier TEXTURE = Identifier.withDefaultNamespace("textures/block/stone.png");

    private PictureBurst() {
    }

    /** Loads the texture the figures wear, some frames before {@link #queue}, as the game has a mob's. */
    public static void load() {
        Minecraft.getInstance().getTextureManager().getTexture(TEXTURE);
    }

    /** Queues {@code figures}, on the game's thread: how many the picture thread took. */
    public static int queue(int figures) {
        BakeReplay.Mesh mesh = new BakeReplay.Mesh(RenderTypes.eyes(TEXTURE));
        mesh.uv = true;
        for (int corner = 0; corner < 4; corner++) {
            mesh.next();
            float x = corner == 0 || corner == 3 ? 0f : 1f, y = corner < 2 ? 0f : 1f;
            mesh.positions[3 * corner] = x * RENDER;
            mesh.positions[3 * corner + 1] = y * RENDER;
            mesh.uvs[2 * corner] = x;
            mesh.uvs[2 * corner + 1] = y;
        }
        BakeBackend.ReadBack nowhere = new BakeBackend.ReadBack() {
            @Override
            public boolean wanted() {
                return true;
            }

            @Override
            public void done(int[][] pictures, float[][] depths, Throwable error) {
            }
        };
        int taken = 0;
        while (taken < figures && BakeThread.submit(List.of(mesh), new Matrix4f[]{new Matrix4f()}, RENDER, RENDER,
                RENDER, 1, true, false, nowhere)) {
            taken++;
        }
        return taken;
    }
}
