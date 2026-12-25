package fr.clixmods.livinghorizon.ambient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fr.clixmods.livinghorizon.render.Sink;
import net.minecraft.util.Mth;

/**
 * The figures of easter egg 32 ({@link Sleigh}), made of boxes: the sleigh, its load and its
 * driver, and the reindeer that pull it. In blocks of a figure as tall as a player, facing +z,
 * the ground they would stand on at y 0.
 */
final class SleighModel {
    /** A box of one colour, {@code 0xRRGGBB}. */
    private record Box(float x0, float y0, float z0, float x1, float y1, float z1, int colour) {
    }

    private static final int RED = 0xE02424, DARK_RED = 0xA01818, GOLD = 0xFFD060, WOOD = 0x5A3A22;
    private static final int WHITE = 0xF6F6F6, SKIN = 0xF0B894, NOSE = 0xE58A74, BLACK = 0x1E1A1A;
    private static final int SACK = 0x8A6238, SACK_DARK = 0x6E4C2A, GREEN = 0x2E9E4A, BLUE = 0x3C78DC;
    private static final int COAT = 0xA06C44, COAT_DARK = 0x74492E, COAT_PALE = 0xC9A27C, ANTLER = 0xD9BE94;

    private static final Box[] HULL = {
            // The runners and their struts, on both sides, curling up in front.
            new Box(-0.68f, 0f, -1.55f, -0.56f, 0.1f, 1.6f, GOLD), new Box(0.56f, 0f, -1.55f, 0.68f, 0.1f, 1.6f, GOLD),
            new Box(-0.68f, 0.05f, 1.6f, -0.56f, 0.6f, 1.72f, GOLD), new Box(0.56f, 0.05f, 1.6f, 0.68f, 0.6f, 1.72f, GOLD),
            new Box(-0.68f, 0.6f, 1.38f, -0.56f, 0.72f, 1.72f, GOLD), new Box(0.56f, 0.6f, 1.38f, 0.68f, 0.72f, 1.72f, GOLD),
            new Box(-0.66f, 0.1f, -1.05f, -0.58f, 0.42f, -0.93f, GOLD), new Box(0.58f, 0.1f, -1.05f, 0.66f, 0.42f, -0.93f, GOLD),
            new Box(-0.66f, 0.1f, 0.75f, -0.58f, 0.42f, 0.87f, GOLD), new Box(0.58f, 0.1f, 0.75f, 0.66f, 0.42f, 0.87f, GOLD),
            // The floor, the sides, higher at the back, their golden edge.
            new Box(-0.8f, 0.4f, -1.5f, 0.8f, 0.56f, 1.2f, DARK_RED),
            new Box(-0.82f, 0.5f, -1.5f, -0.7f, 1.02f, 0.75f, RED), new Box(0.7f, 0.5f, -1.5f, 0.82f, 1.02f, 0.75f, RED),
            new Box(-0.82f, 0.5f, 0.75f, -0.7f, 0.84f, 1.2f, RED), new Box(0.7f, 0.5f, 0.75f, 0.82f, 0.84f, 1.2f, RED),
            new Box(-0.82f, 1.02f, -1.5f, -0.7f, 1.38f, -0.95f, RED), new Box(0.7f, 1.02f, -1.5f, 0.82f, 1.38f, -0.95f, RED),
            new Box(-0.85f, 1.02f, -0.95f, -0.67f, 1.1f, 0.78f, GOLD), new Box(0.67f, 1.02f, -0.95f, 0.85f, 1.1f, 0.78f, GOLD),
            new Box(-0.85f, 1.38f, -1.55f, -0.67f, 1.46f, -0.92f, GOLD), new Box(0.67f, 1.38f, -1.55f, 0.85f, 1.46f, -0.92f, GOLD),
            new Box(-0.84f, 0.66f, -1.2f, -0.81f, 0.76f, 0.6f, GOLD), new Box(0.81f, 0.66f, -1.2f, 0.84f, 0.76f, 0.6f, GOLD),
            // The back, and the front rising in a curve.
            new Box(-0.82f, 0.5f, -1.6f, 0.82f, 1.55f, -1.48f, RED), new Box(-0.85f, 1.55f, -1.63f, 0.85f, 1.64f, -1.45f, GOLD),
            new Box(-0.8f, 0.5f, 1.15f, 0.8f, 0.95f, 1.27f, RED), new Box(-0.78f, 0.85f, 1.25f, 0.78f, 1.2f, 1.37f, RED),
            new Box(-0.8f, 1.2f, 1.15f, 0.8f, 1.29f, 1.4f, GOLD),
            // The bench.
            new Box(-0.7f, 0.56f, -0.5f, 0.7f, 0.86f, 0.1f, WOOD), new Box(-0.7f, 0.86f, -0.56f, 0.7f, 1.32f, -0.46f, WOOD)};

    private static final Box[] LOAD = {
            // The sack, tied, leaning out over the back.
            new Box(-0.5f, 0.56f, -1.42f, 0.5f, 1.72f, -0.6f, SACK), new Box(-0.42f, 1.72f, -1.34f, 0.42f, 1.98f, -0.68f, SACK),
            new Box(-0.53f, 0.7f, -1.45f, 0.53f, 1.3f, -0.57f, SACK_DARK), new Box(-0.24f, 1.98f, -1.2f, 0.24f, 2.06f, -0.82f, GOLD),
            new Box(-0.3f, 2.06f, -1.26f, 0.3f, 2.2f, -0.76f, SACK),
            // The presents round it, each with its ribbon.
            new Box(-0.8f, 1.38f, -1.4f, -0.36f, 1.82f, -0.96f, GREEN), new Box(-0.81f, 1.38f, -1.23f, -0.35f, 1.84f, -1.13f, RED),
            new Box(0.36f, 1.38f, -1.38f, 0.84f, 1.74f, -0.9f, BLUE), new Box(0.35f, 1.38f, -1.19f, 0.85f, 1.76f, -1.09f, GOLD),
            new Box(0.44f, 1.74f, -1.28f, 0.76f, 2.02f, -0.98f, WHITE), new Box(0.43f, 1.74f, -1.17f, 0.77f, 2.03f, -1.09f, RED),
            new Box(-0.72f, 1.82f, -1.3f, -0.44f, 2.06f, -1.04f, GOLD), new Box(-0.73f, 1.82f, -1.2f, -0.43f, 2.07f, -1.13f, GREEN)};

    private static final Box[] DRIVER = {
            // Seated: the thighs, the boots.
            new Box(-0.34f, 0.86f, -0.1f, -0.06f, 1.12f, 0.5f, RED), new Box(0.06f, 0.86f, -0.1f, 0.34f, 1.12f, 0.5f, RED),
            new Box(-0.36f, 0.56f, 0.36f, -0.04f, 0.98f, 0.62f, BLACK), new Box(0.04f, 0.56f, 0.36f, 0.36f, 0.98f, 0.62f, BLACK),
            new Box(-0.37f, 0.94f, 0.34f, -0.03f, 1.04f, 0.64f, WHITE), new Box(0.03f, 0.94f, 0.34f, 0.37f, 1.04f, 0.64f, WHITE),
            // The coat over a round belly, its white fur, the belt and its buckle.
            new Box(-0.42f, 0.86f, -0.42f, 0.42f, 1.62f, 0.12f, RED), new Box(-0.35f, 0.95f, 0.12f, 0.35f, 1.45f, 0.26f, RED),
            new Box(-0.44f, 0.86f, -0.44f, 0.44f, 0.96f, 0.2f, WHITE), new Box(-0.06f, 0.96f, 0.26f, 0.06f, 1.45f, 0.28f, WHITE),
            new Box(-0.44f, 1.1f, -0.44f, 0.44f, 1.21f, 0.14f, BLACK), new Box(-0.36f, 1.1f, 0.14f, 0.36f, 1.21f, 0.28f, BLACK),
            new Box(-0.1f, 1.08f, 0.28f, 0.1f, 1.23f, 0.3f, GOLD), new Box(-0.36f, 1.56f, -0.36f, 0.36f, 1.66f, 0.14f, WHITE)};

    /** From the neck up: the face, the beard, the hat falling back on one side. */
    private static final Box[] HEAD = {
            new Box(-0.24f, 0f, -0.24f, 0.24f, 0.5f, 0.24f, SKIN),
            new Box(-0.27f, -0.02f, -0.06f, 0.27f, 0.2f, 0.32f, WHITE), new Box(-0.21f, -0.2f, 0.12f, 0.21f, 0f, 0.35f, WHITE),
            new Box(-0.12f, -0.32f, 0.16f, 0.12f, -0.2f, 0.33f, WHITE), new Box(-0.2f, 0.18f, 0.24f, 0.2f, 0.25f, 0.33f, WHITE),
            new Box(-0.27f, 0.1f, -0.1f, -0.23f, 0.42f, 0.12f, WHITE), new Box(0.23f, 0.1f, -0.1f, 0.27f, 0.42f, 0.12f, WHITE),
            new Box(-0.06f, 0.23f, 0.24f, 0.06f, 0.33f, 0.37f, NOSE),
            new Box(-0.16f, 0.32f, 0.24f, -0.08f, 0.4f, 0.25f, BLACK), new Box(0.08f, 0.32f, 0.24f, 0.16f, 0.4f, 0.25f, BLACK),
            new Box(-0.29f, 0.44f, -0.29f, 0.29f, 0.58f, 0.29f, WHITE), new Box(-0.24f, 0.58f, -0.24f, 0.24f, 0.76f, 0.22f, RED),
            new Box(-0.17f, 0.76f, -0.28f, 0.17f, 0.92f, 0.1f, RED), new Box(-0.1f, 0.84f, -0.46f, 0.1f, 0.99f, -0.12f, RED),
            new Box(-0.07f, 0.66f, -0.54f, 0.07f, 0.9f, -0.4f, RED), new Box(-0.11f, 0.48f, -0.6f, 0.11f, 0.68f, -0.38f, WHITE)};

    /** An arm hanging from its shoulder: the sleeve, its fur, the mitten. */
    private static final Box[] ARM = {
            new Box(-0.12f, -0.52f, -0.13f, 0.12f, 0.08f, 0.13f, RED), new Box(-0.14f, -0.6f, -0.15f, 0.14f, -0.5f, 0.15f, WHITE),
            new Box(-0.11f, -0.78f, -0.12f, 0.11f, -0.6f, 0.12f, BLACK)};

    private static final Box[] DEER = {
            new Box(-0.25f, 0.95f, -0.65f, 0.25f, 1.45f, 0.6f, COAT), new Box(-0.21f, 0.89f, -0.5f, 0.21f, 0.97f, 0.45f, COAT_PALE),
            new Box(-0.09f, 1.3f, -0.78f, 0.09f, 1.52f, -0.63f, WHITE),
            // The harness, its bells.
            new Box(-0.27f, 0.87f, 0.18f, 0.27f, 1.47f, 0.32f, RED), new Box(-0.29f, 1.12f, 0.19f, 0.29f, 1.24f, 0.31f, GOLD),
            new Box(-0.19f, 1.47f, -0.35f, 0.19f, 1.5f, 0.2f, RED)};

    /** From the base of the neck: the neck and its pale ruff, the head, the ears, the antlers. */
    private static final Box[] DEER_HEAD = {
            new Box(-0.15f, -0.2f, -0.18f, 0.15f, 0.55f, 0.14f, COAT), new Box(-0.17f, -0.15f, 0.02f, 0.17f, 0.32f, 0.2f, COAT_PALE),
            new Box(-0.17f, 0.45f, -0.2f, 0.17f, 0.8f, 0.24f, COAT), new Box(-0.12f, 0.45f, 0.24f, 0.12f, 0.67f, 0.52f, COAT_PALE),
            new Box(-0.18f, 0.62f, 0.08f, -0.16f, 0.71f, 0.17f, BLACK), new Box(0.16f, 0.62f, 0.08f, 0.18f, 0.71f, 0.17f, BLACK),
            new Box(-0.34f, 0.68f, -0.14f, -0.17f, 0.78f, -0.04f, COAT_DARK), new Box(0.17f, 0.68f, -0.14f, 0.34f, 0.78f, -0.04f, COAT_DARK),
            new Box(-0.15f, 0.8f, -0.1f, -0.08f, 1.12f, -0.02f, ANTLER), new Box(0.08f, 0.8f, -0.1f, 0.15f, 1.12f, -0.02f, ANTLER),
            new Box(-0.42f, 1.08f, -0.12f, -0.1f, 1.16f, -0.02f, ANTLER), new Box(0.1f, 1.08f, -0.12f, 0.42f, 1.16f, -0.02f, ANTLER),
            new Box(-0.43f, 1.14f, -0.12f, -0.36f, 1.5f, -0.02f, ANTLER), new Box(0.36f, 1.14f, -0.12f, 0.43f, 1.5f, -0.02f, ANTLER),
            new Box(-0.27f, 1.14f, -0.11f, -0.21f, 1.38f, -0.03f, ANTLER), new Box(0.21f, 1.14f, -0.11f, 0.27f, 1.38f, -0.03f, ANTLER),
            new Box(-0.14f, 0.92f, -0.02f, -0.09f, 0.98f, 0.24f, ANTLER), new Box(0.09f, 0.92f, -0.02f, 0.14f, 0.98f, 0.24f, ANTLER)};
    private static final Box[] DEER_NOSE = {new Box(-0.06f, 0.56f, 0.52f, 0.06f, 0.67f, 0.57f, BLACK)};
    private static final Box[] THIGH = {new Box(-0.09f, -0.5f, -0.11f, 0.09f, 0.08f, 0.11f, COAT)};
    private static final Box[] SHIN = {
            new Box(-0.065f, -0.42f, -0.07f, 0.065f, 0.02f, 0.07f, COAT_DARK), new Box(-0.08f, -0.52f, -0.09f, 0.08f, -0.4f, 0.09f, BLACK)};

    /** Where the traces are tied: on the sleigh, ahead of its middle and above its runners. */
    static final float TIED_Z = 1.4f, TIED_Y = 1.1f;

    /** The height of the bench; the driver's size against the sleigh's, and how far forward he sits. */
    private static final float BENCH = 0.86f, DRIVER_SIZE = 1.4f, DRIVER_Z = 0.14f;

    private SleighModel() {
    }

    /**
     * The sleigh, its load and its driver at the pose's origin. He holds the reins in one hand and
     * waves the other, on the side {@code side} says (1 for +x, -1 for -x), his head turned
     * {@code headYaw} degrees towards +x; {@code t} is the time in ticks.
     */
    static void sleigh(PoseStack pose, Sink sink, float t, int side, float headYaw, int light) {
        draw(pose, sink, HULL, light);
        draw(pose, sink, LOAD, light);
        // The driver, larger than his sleigh would have him: he is who one looks for.
        pose.pushPose();
        pose.translate(0f, BENCH, DRIVER_Z);
        pose.scale(DRIVER_SIZE, DRIVER_SIZE, DRIVER_SIZE);
        pose.translate(0f, -BENCH, 0f);
        draw(pose, sink, DRIVER, light);
        pose.pushPose();
        pose.translate(0f, 1.64f, -0.12f);
        pose.mulPose(Axis.YP.rotationDegrees(headYaw));
        draw(pose, sink, HEAD, light);
        pose.popPose();
        for (int s = -1; s <= 1; s += 2) {
            pose.pushPose();
            pose.translate(s * 0.48f, 1.5f, -0.14f);
            if (s == side) {
                // Up and ahead of his face, never across it.
                pose.mulPose(Axis.XP.rotationDegrees(42f + 20f * Mth.sin(t * 0.3f)));
                pose.mulPose(Axis.ZP.rotationDegrees(s * 155f));
            } else pose.mulPose(Axis.XP.rotationDegrees(-68f + 5f * Mth.sin(t * 0.25f)));
            draw(pose, sink, ARM, light);
            pose.popPose();
        }
        pose.popPose();
        // The lanterns, one at each corner of the front.
        boolean plain = SkyGlow.plain();
        sink.drawOver(pose, SkyGlow.type(plain), (at, out) -> {
            for (int s = -1; s <= 1; s += 2) {
                SkyGlow.cube(at, out, s * 0.72f, 1.42f, 1.28f, 0.11f, 255, 236, 170, 255, plain);
                SkyGlow.cube(at, out, s * 0.72f, 1.42f, 1.28f, 0.22f, 255, 190, 90, 70, plain);
            }
        });
    }

    /** One reindeer at the pose's origin, at {@code phase} radians of its gallop; the one in front, {@code leads}, with a nose that shines. */
    static void reindeer(PoseStack pose, Sink sink, float phase, boolean leads, int light) {
        pose.pushPose();
        // Its body rocks as it gallops, round its middle.
        pose.translate(0f, 1.2f, 0f);
        pose.mulPose(Axis.XP.rotationDegrees(5f * Mth.sin(phase + 0.6f)));
        pose.translate(0f, -1.2f, 0f);
        draw(pose, sink, DEER, light);
        for (int s = -1; s <= 1; s += 2) {
            leg(pose, sink, s * 0.16f, 0.45f, 40f * Mth.sin(phase + s * 0.25f), 30f + 30f * Mth.cos(phase), light);
            leg(pose, sink, s * 0.16f, -0.5f, 40f * Mth.sin(phase + 2.4f + s * 0.25f), 20f + 20f * Mth.cos(phase + 2.4f), light);
        }
        pose.translate(0f, 1.4f, 0.52f);
        pose.mulPose(Axis.XP.rotationDegrees(24f + 5f * Mth.sin(phase + 1.2f)));
        draw(pose, sink, DEER_HEAD, light);
        if (leads) {
            boolean plain = SkyGlow.plain();
            sink.drawOver(pose, SkyGlow.type(plain), (at, out) -> {
                SkyGlow.cube(at, out, 0f, 0.62f, 0.57f, 0.11f, 255, 60, 50, 255, plain);
                SkyGlow.cube(at, out, 0f, 0.62f, 0.57f, 0.24f, 255, 40, 30, 90, plain);
            });
        } else {
            draw(pose, sink, DEER_NOSE, light);
        }
        pose.popPose();
    }

    /** A leg from its hip at {@code (x, z)}, forwards {@code -swing} degrees, its knee bent back. */
    private static void leg(PoseStack pose, Sink sink, float x, float z, float swing, float knee, int light) {
        pose.pushPose();
        pose.translate(x, 1.02f, z);
        pose.mulPose(Axis.XP.rotationDegrees(swing));
        draw(pose, sink, THIGH, light);
        pose.translate(0f, -0.48f, 0f);
        pose.mulPose(Axis.XP.rotationDegrees(knee));
        draw(pose, sink, SHIN, light);
        pose.popPose();
    }

    /** A trace of the harness, straight ahead from {@code (x, y0, z0)} to {@code (x, y1, z1)}. */
    static void trace(PoseStack pose, Sink sink, float x, float y0, float z0, float y1, float z1, int light) {
        float length = (float) Math.sqrt((y1 - y0) * (y1 - y0) + (z1 - z0) * (z1 - z0));
        pose.pushPose();
        pose.translate(x, y0, z0);
        pose.mulPose(Axis.XP.rotationDegrees((float) -Math.toDegrees(Math.atan2(y1 - y0, z1 - z0))));
        sink.draw(pose, Ufo.SOLID, (at, out) -> box(at, out, new Box(-0.025f, -0.025f, 0f, 0.025f, 0.025f, length, GOLD), light));
        pose.popPose();
    }

    private static void draw(PoseStack pose, Sink sink, Box[] boxes, int light) {
        sink.draw(pose, Ufo.SOLID, (at, out) -> {
            for (Box box : boxes) box(at, out, box, light);
        });
    }

    private static void box(PoseStack.Pose at, VertexConsumer out, Box b, int light) {
        Ufo.box(at, out, b.x0, b.y0, b.z0, b.x1, b.y1, b.z1, b.colour >> 16 & 0xFF, b.colour >> 8 & 0xFF, b.colour & 0xFF, light);
    }
}
