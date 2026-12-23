package fr.clixmods.livinghorizon.ambient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.clixmods.livinghorizon.compat.shader.ShaderPacks;
import fr.clixmods.livinghorizon.render.DepthFar;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;

/**
 * Lights high in the sky for the easter eggs (the saucer's, a falling star): glowing cubes and
 * round lights, drawn near the camera, smaller in proportion, where the game's fog cannot paint
 * them the colour of the sky.
 */
final class SkyGlow {
    /** Blocks from the camera a far light is drawn at, the same on screen. */
    static final double DRAWN_AT = 24;
    /** Corners round a round light, an even count; how much of its middle's alpha is left at its core's edge. */
    private static final int CORNERS = 16;
    private static final float EDGE = 0.25f;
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
            corner(at, out, p, 1, red, green, blue, alpha, plain);
        }
    }

    /**
     * A round light at the pose's origin, turned to the camera, which is towards {@code toCamera}: brightest in
     * its middle, faint past {@code core} blocks from it, and gone at {@code halo}, with no edge to see.
     */
    static void round(PoseStack.Pose at, VertexConsumer out, Vec3 toCamera, float core, float halo,
                      int red, int green, int blue, int alpha, boolean plain) {
        Vec3 side = new Vec3(0, 1, 0).cross(toCamera);
        Vec3 right = side.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : side.normalize(), up = toCamera.cross(right);
        float[][] rim = new float[CORNERS + 1][];
        for (int i = 0; i <= CORNERS; i++) {
            double a = i * Math.PI * 2 / CORNERS, c = Math.cos(a), s = Math.sin(a);
            rim[i] = new float[]{(float) (right.x * c + up.x * s), (float) (right.y * c + up.y * s), (float) (right.z * c + up.z * s)};
        }
        int edge = Math.round(alpha * EDGE);
        // The core: a fan round the middle, two slices a quad.
        for (int i = 0; i < CORNERS; i += 2) {
            corner(at, out, rim[i], 0, red, green, blue, alpha, plain);
            corner(at, out, rim[i], core, red, green, blue, edge, plain);
            corner(at, out, rim[i + 1], core, red, green, blue, edge, plain);
            corner(at, out, rim[i + 2], core, red, green, blue, edge, plain);
        }
        // The halo: a ring round it.
        for (int i = 0; i < CORNERS; i++) {
            corner(at, out, rim[i], core, red, green, blue, edge, plain);
            corner(at, out, rim[i], halo, red, green, blue, 0, plain);
            corner(at, out, rim[i + 1], halo, red, green, blue, 0, plain);
            corner(at, out, rim[i + 1], core, red, green, blue, edge, plain);
        }
    }

    /** One corner, {@code far} blocks out along {@code way}; a position and a colour only when {@code plain}. */
    private static void corner(PoseStack.Pose at, VertexConsumer out, float[] way, float far,
                               int red, int green, int blue, int alpha, boolean plain) {
        float x = way[0] * far, y = way[1] * far, z = way[2] * far;
        if (plain) out.addVertex(at, x, y, z).setColor(red, green, blue, alpha);
        else Ufo.point(at, out, x, y, z, red, green, blue, alpha, Ufo.BRIGHT, 0, 1, 0);
    }
}
