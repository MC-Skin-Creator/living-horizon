package fr.clixmods.livinghorizon.render;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The view and size tests of the figures ({@link Sight}), which the render thread and the copy
 * threads share: the same answers as the tests the render thread made before they were shared.
 */
class SightTest {
    private static final double PIXELS_PER_RADIAN = 1080 / (2 * Math.tan(Math.toRadians(35)));

    /** The test as {@code GhostRenderer.why} wrote it, reading the settings each time. */
    private static byte before(double dx, double dy, double dz, double size, boolean mayVanish, double lookX, double lookY,
                               double lookZ, double viewCos, double viewSin, boolean viewCulling, boolean tinyCulling,
                               double minApparentPixels) {
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (distance < size * 2 + 4) return Sight.SEEN;
        if (viewCulling && Apparent.outsideView((dx * lookX + dy * lookY + dz * lookZ) / distance, size / distance, viewCos, viewSin)) {
            return Sight.OUTSIDE;
        }
        if (mayVanish && tinyCulling && minApparentPixels <= 0 && size / distance * PIXELS_PER_RADIAN < 0.6) return Sight.TINY;
        return Sight.SEEN;
    }

    @Test
    void sameAnswersAsTheTestsItReplaces() {
        Random random = new Random(42);
        for (int i = 0; i < 200_000; i++) {
            double yaw = random.nextDouble() * Math.PI * 2, pitch = (random.nextDouble() - 0.5) * Math.PI;
            double lookX = Math.cos(pitch) * Math.sin(yaw), lookY = Math.sin(pitch), lookZ = Math.cos(pitch) * Math.cos(yaw);
            double angle = 0.3 + random.nextDouble() * 1.4;
            boolean viewCulling = random.nextInt(8) != 0, tinyCulling = random.nextInt(8) != 0;
            double minPixels = random.nextInt(6) == 0 ? 8 : 0;
            Sight sight = new Sight(0, 0, 0, lookX, lookY, lookZ, Math.cos(angle), Math.sin(angle), PIXELS_PER_RADIAN,
                    viewCulling, tinyCulling && minPixels <= 0);
            double reach = Math.pow(10, random.nextDouble() * 4);
            double dx = (random.nextDouble() - 0.5) * reach, dy = (random.nextDouble() - 0.5) * reach * 0.2,
                    dz = (random.nextDouble() - 0.5) * reach;
            double size = 0.5 + random.nextDouble() * (random.nextInt(20) == 0 ? 40 : 3);
            boolean mayVanish = random.nextBoolean();
            assertEquals(before(dx, dy, dz, size, mayVanish, lookX, lookY, lookZ, Math.cos(angle), Math.sin(angle), viewCulling,
                    tinyCulling, minPixels), sight.why(dx, dy, dz, size, mayVanish));
        }
    }

    @Test
    void aBoxIsTestedByItsMiddleAndLongestSide() {
        Random random = new Random(7);
        for (int i = 0; i < 100_000; i++) {
            Sight sight = new Sight(random.nextDouble() * 100, 64, random.nextDouble() * 100, 0, 0, 1, Math.cos(1.0),
                    Math.sin(1.0), PIXELS_PER_RADIAN, true, true);
            double x = (random.nextDouble() - 0.5) * 4000, y = 60 + random.nextDouble() * 40, z = (random.nextDouble() - 0.5) * 4000;
            double minX = -random.nextDouble(), maxX = random.nextDouble(), minY = 0, maxY = random.nextDouble() * 3,
                    minZ = -random.nextDouble() * 2, maxZ = random.nextDouble() * 0.1;
            // As GhostRenderer.why(AABB) worked it out from the box CullBox.of makes of a kept box.
            double bMinX = x + minX, bMaxX = x + maxX, bMinY = y + minY, bMaxY = y + maxY, bMinZ = z + minZ, bMaxZ = z + maxZ;
            double size = Math.max(0.5, Math.max(bMaxY - bMinY, Math.max(bMaxX - bMinX, bMaxZ - bMinZ)));
            byte expected = sight.why((bMinX + bMaxX) * 0.5 - sight.eyeX(), (bMinY + bMaxY) * 0.5 - sight.eyeY(),
                    (bMinZ + bMaxZ) * 0.5 - sight.eyeZ(), size, true);
            assertEquals(expected, sight.why(x + minX, y + minY, z + minZ, x + maxX, y + maxY, z + maxZ, true));
        }
    }

    @Test
    void nothingIsLeftOutRightByTheCamera() {
        Sight sight = new Sight(0, 0, 0, 0, 0, 1, Math.cos(0.5), Math.sin(0.5), PIXELS_PER_RADIAN, true, true);
        // Behind the camera, yet within twice its size and four blocks.
        assertEquals(Sight.SEEN, sight.why(0, 0, -5, 1, true));
        assertEquals(Sight.OUTSIDE, sight.why(0, 0, -50, 1, true));
        // A speck far ahead: left out only when it may vanish.
        assertEquals(Sight.TINY, sight.why(0, 0, 5000, 0.5, true));
        assertEquals(Sight.SEEN, sight.why(0, 0, 5000, 0.5, false));
    }
}
