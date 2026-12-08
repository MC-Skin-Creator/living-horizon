package fr.clixmods.livinghorizon.render.impostor;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImpostorViewsTest {
    @Test
    void facingTheCameraShowsPictureZero() {
        // A figure at the origin facing south (yaw 0), the camera due south of it.
        assertEquals(0, ImpostorViews.view(0, 0, 100));
        // Facing west (yaw 90), the camera due west.
        assertEquals(0, ImpostorViews.view(90, -100, 0));
    }

    @Test
    void seenFromBehindShowsTheOppositePicture() {
        assertEquals(ImpostorViews.VIEWS / 2, ImpostorViews.view(0, 0, -100));
        assertEquals(ImpostorViews.VIEWS / 2, ImpostorViews.view(90, 100, 0));
    }

    @Test
    void turningTheFigureTurnsThePicture() {
        int first = ImpostorViews.view(0, 0, 100);
        int turned = ImpostorViews.view(45, 0, 100);
        assertEquals(Math.floorMod(first - 1, ImpostorViews.VIEWS), turned);
    }

    @Test
    void everyAngleGivesAValidPicture() {
        for (int yaw = -720; yaw <= 720; yaw += 7) {
            for (int angle = 0; angle < 360; angle += 5) {
                double dx = Math.cos(Math.toRadians(angle)) * 300, dz = Math.sin(Math.toRadians(angle)) * 300;
                int view = ImpostorViews.view(yaw, dx, dz);
                assertTrue(view >= 0 && view < ImpostorViews.VIEWS, "yaw " + yaw + " angle " + angle + " -> " + view);
            }
        }
    }

    @Test
    void aFigureWaveringRoundAnEdgeKeepsItsPicture() {
        // The camera due south; the edge between pictures 0 and 1 is at 22.5 degrees.
        int shown = ImpostorViews.view(-20, 0, 100, -1);
        assertEquals(0, shown);
        for (double yaw = -20; yaw >= -22.5 - ImpostorViews.STICK + 0.5; yaw -= 0.5) {
            assertEquals(shown, ImpostorViews.view(yaw, 0, 100, shown), "yaw " + yaw);
        }
        assertEquals(1, ImpostorViews.view(-22.5 - ImpostorViews.STICK - 1, 0, 100, shown));
    }

    @Test
    void aPictureFarFromTheRightOneIsDropped() {
        assertEquals(ImpostorViews.VIEWS / 2, ImpostorViews.view(0, 0, -100, 0));
    }

    @Test
    void eachPictureIsBakedTurnedAStepFurther() {
        assertEquals(180f, ImpostorViews.facing(0));
        for (int v = 1; v < ImpostorViews.VIEWS; v++) {
            assertEquals(360f / ImpostorViews.VIEWS, ImpostorViews.facing(v - 1) - ImpostorViews.facing(v), 1e-4f);
        }
    }

    @Test
    void aFigureTurnedAsAPictureWasBakedShowsThatPicture() {
        // The bake's camera stands north of the figure, looking along +z.
        for (int v = 0; v < ImpostorViews.VIEWS; v++) assertEquals(v, ImpostorViews.view(ImpostorViews.facing(v), 0, -10));
    }

    @Test
    void aLongBodyGetsAWiderTile() {
        assertTrue(ImpostorViews.worldSize(1.0, 0.9) > ImpostorViews.worldSize(1.0, 0.5));
    }

    @Test
    void aFlyerIsPicturedFromTheNearestHeight() {
        assertEquals(0, ImpostorViews.height(-89));
        assertEquals(0, ImpostorViews.height(-50));
        assertEquals(1, ImpostorViews.height(-40));
        assertEquals(1, ImpostorViews.height(-20));
        assertEquals(2, ImpostorViews.height(-5));
        assertEquals(2, ImpostorViews.height(10));
        assertEquals(3, ImpostorViews.height(20));
        assertEquals(3, ImpostorViews.height(89));
    }

    @Test
    void aModelTurnedToAPictureShowsThatPicture() {
        for (int angle = 0; angle < 360; angle += 15) {
            double dx = Math.cos(Math.toRadians(angle)) * 100, dz = Math.sin(Math.toRadians(angle)) * 100;
            for (int v = 0; v < ImpostorViews.VIEWS; v++) {
                assertEquals(v, ImpostorViews.view(ImpostorViews.yaw(v, dx, dz), dx, dz), "angle " + angle + " view " + v);
            }
        }
        // As baked: the camera north of the figure.
        for (int v = 0; v < ImpostorViews.VIEWS; v++) {
            assertEquals(0, Math.IEEEremainder(ImpostorViews.yaw(v, 0, -10) - ImpostorViews.facing(v), 360), 1e-3);
        }
    }

    private static final int[] GRIDS = {4, 5, 8, 11, 16};

    @Test
    void octahedralGridSpansTheHalfSphereAbove() {
        for (int grid : GRIDS) {
            // The edge of the grid lies on the horizon; an odd grid has a frame straight above.
            for (int i = 0; i < grid; i++) {
                assertEquals(0f, ImpostorViews.frameElevation(i, grid), 1e-3);
                assertEquals(0f, ImpostorViews.frameElevation(ImpostorViews.frames(grid) - 1 - i, grid), 1e-3);
            }
            if (grid % 2 == 1) assertEquals(90f, ImpostorViews.frameElevation(grid / 2 * (grid + 1), grid), 1e-3);
            for (int frame = 0; frame < ImpostorViews.frames(grid); frame++) {
                double[] d = ImpostorViews.frameDirection(frame, grid);
                assertEquals(1.0, Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]), 1e-9);
                assertTrue(d[1] >= -1e-9);
            }
        }
    }

    @Test
    void aCameraOnAFrameSeesThatFrame() {
        double[] weights = new double[3];
        for (int grid : GRIDS) {
            for (int frame = 0; frame < ImpostorViews.frames(grid); frame++) {
                double[] d = ImpostorViews.frameDirection(frame, grid);
                // The figure faces south (yaw 0): its own frame is the world's.
                int[] picked = ImpostorViews.pick(grid, 0, d[0] * 50, d[1] * 50, d[2] * 50, weights);
                assertEquals(frame, picked[0], "grid " + grid + " frame " + frame);
                assertEquals(frame, ImpostorViews.nearest(grid, 0, d[0] * 50, d[1] * 50, d[2] * 50), "grid " + grid + " frame " + frame);
                double sum = weights[0] + weights[1] + weights[2];
                assertEquals(1.0, sum, 1e-9);
            }
        }
    }

    @Test
    void turningTheFigureTurnsTheFrames() {
        double[] weights = new double[3];
        int grid = 8;
        for (int frame = 0; frame < ImpostorViews.frames(grid); frame++) {
            double[] d = ImpostorViews.frameDirection(frame, grid);
            // The figure turned 90 degrees (facing west), the camera turned with it.
            double yaw = Math.toRadians(90);
            double x = d[0] * Math.cos(yaw) - d[2] * Math.sin(yaw), z = d[0] * Math.sin(yaw) + d[2] * Math.cos(yaw);
            assertEquals(frame, ImpostorViews.pick(grid, 90, x, d[1], z, weights)[0], "frame " + frame);
            assertEquals(frame, ImpostorViews.nearest(grid, 90, x, d[1], z), "frame " + frame);
        }
    }

    /** Keeping the last picture: the gap folded once is the remainder it was, to the last bit. */
    @Test
    void keptPictureIsTheOneTheRemainderKept() {
        for (int previous = 0; previous < ImpostorViews.VIEWS; previous++) {
            for (int k = 0; k < 360_000; k++) {
                double relative = k / 1000.0, gap = relative - previous * (360.0 / ImpostorViews.VIEWS);
                double off = Math.abs(gap);
                if (off > 180.0) off = 360.0 - off;
                assertEquals(Math.abs(Math.IEEEremainder(gap, 360.0)), off, 0.0, previous + " " + relative);
            }
        }
    }

    /** The nearest frame without the weights is pick's, from any side, height and distance. */
    @Test
    void nearestIsPicksFirst() {
        java.util.Random random = new java.util.Random(448);
        double[] weights = new double[3];
        for (int grid = 4; grid <= 16; grid++) {
            for (int i = 0; i < 20_000; i++) {
                double yaw = random.nextDouble() * 720 - 360, scale = Math.exp(random.nextDouble() * 9);
                double dx = random.nextGaussian() * scale, dy = random.nextGaussian() * scale, dz = random.nextGaussian() * scale;
                assertEquals(ImpostorViews.pick(grid, yaw, dx, dy, dz, weights)[0], ImpostorViews.nearest(grid, yaw, dx, dy, dz),
                        "grid " + grid + " yaw " + yaw + " " + dx + " " + dy + " " + dz);
            }
        }
    }

    @Test
    void framesFillTheirSheetFourToATile() {
        for (int grid : GRIDS) {
            int tall = ImpostorViews.tall(grid);
            for (int frame = 0; frame < ImpostorViews.frames(grid); frame++) {
                assertTrue(ImpostorViews.frameX(frame) + ImpostorViews.FRAME <= ImpostorViews.TILE * ImpostorViews.VIEWS);
                assertTrue(ImpostorViews.frameY(frame) + ImpostorViews.FRAME <= ImpostorViews.TILE * tall);
            }
        }
        assertEquals(2, ImpostorViews.tall(8));
        assertEquals(8, ImpostorViews.tall(16));
    }
}
