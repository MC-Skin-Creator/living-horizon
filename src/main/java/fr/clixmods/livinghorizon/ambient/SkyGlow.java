package fr.clixmods.livinghorizon.ambient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.clixmods.livinghorizon.compat.shader.ShaderPacks;
import fr.clixmods.livinghorizon.render.DepthFar;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/**
 * Lights high in the sky for the easter eggs (the saucer's, a falling star): glowing cubes a few
 * pixels across however far they are, drawn near the camera, smaller in proportion, where the
 * game's fog cannot paint them the colour of the sky.
 */
final class SkyGlow {
    /** Blocks from the camera a far light is drawn at, the same on screen. */
    static final double DRAWN_AT = 24;
    //? if >=1.21.11
    private static final RenderType PLAIN = RenderTypes.debugQuads();

    private SkyGlow() {
    }

    /**
     * Whether the lights are drawn as the game's debug quads, never fogged, which the night's fog
     * would dim to a speck of the sky's colour: from 1.21.11, without a shader pack (Iris gives
     * them no program of the pack, as {@code DistancePreview} found). The glowing type otherwise.
     */
    static boolean plain() {
        //? if >=1.21.11 {
        return !ShaderPacks.packPrograms();
        //?} else {
        /*return false;
        *///?}
    }

    /** The render type of {@link #cube}, as {@code plain} says. */
    static RenderType type(boolean plain) {
        //? if >=1.21.11 {
        return plain ? PLAIN : Ufo.GLOW;
        //?} else {
        /*return Ufo.GLOW;
        *///?}
    }

    /** Blocks across {@code pixels} pixels of the screen are at {@link #DRAWN_AT}. */
    static float pixels(double pixels) {
        return (float) (DRAWN_AT * pixels / DepthFar.pixelsPerRadian(Minecraft.getInstance()));
    }

    /** A cube {@code r} from its middle at {@code (x, y, z)} to each face, glowing; a position and a colour only when {@code plain}. */
    static void cube(PoseStack.Pose at, VertexConsumer out, float x, float y, float z, float r,
                     int red, int green, int blue, int alpha, boolean plain) {
        if (!plain) {
            Ufo.box(at, out, x - r, y - r, z - r, x + r, y + r, z + r, red, green, blue, alpha, Ufo.BRIGHT);
            return;
        }
        // The six faces, each corner once; no face is culled.
        float[][] faces = {
                {-r, r, -r, -r, r, r, r, r, r, r, r, -r}, {-r, -r, -r, r, -r, -r, r, -r, r, -r, -r, r},
                {-r, -r, -r, -r, r, -r, r, r, -r, r, -r, -r}, {-r, -r, r, r, -r, r, r, r, r, -r, r, r},
                {-r, -r, -r, -r, -r, r, -r, r, r, -r, r, -r}, {r, -r, -r, r, r, -r, r, r, r, r, -r, r}};
        for (float[] f : faces) {
            for (int k = 0; k < 12; k += 3) {
                out.addVertex(at, x + f[k], y + f[k + 1], z + f[k + 2]).setColor(red, green, blue, alpha);
            }
        }
    }

    /** A flat quad of four corners, glowing, seen from both sides; a position and a colour only when {@code plain}. */
    static void quad(PoseStack.Pose at, VertexConsumer out, float[] a, float[] b, float[] c, float[] d,
                     int red, int green, int blue, int alpha, boolean plain) {
        float[][] corners = {a, b, c, d, d, c, b, a};
        for (int i = 0; i < 8; i++) {
            float[] p = corners[i];
            if (plain) {
                out.addVertex(at, p[0], p[1], p[2]).setColor(red, green, blue, alpha);
            } else {
                Ufo.point(at, out, p[0], p[1], p[2], red, green, blue, alpha, Ufo.BRIGHT, 0, 1, 0);
            }
        }
    }
}
