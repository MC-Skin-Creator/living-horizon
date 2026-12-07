package fr.clixmods.livinghorizon.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The planes read back from a projection, and the depth range kept behind the game's terrain. */
class DepthTest {
    /** gluPerspective's matrix, column-major, as the game makes it. */
    private static float[] perspective(double fovy, double aspect, double near, double far) {
        double f = 1 / Math.tan(Math.toRadians(fovy) / 2);
        float[] m = new float[16];
        m[0] = (float) (f / aspect);
        m[5] = (float) f;
        m[10] = (float) ((far + near) / (near - far));
        m[11] = -1;
        m[14] = (float) (2 * far * near / (near - far));
        return m;
    }

    @Test
    void readsThePlanesBack() {
        float[] game = perspective(70, 16 / 9.0, 0.05, 512);
        assertEquals(0.05, Depth.near(game), 1e-4);
        assertEquals(512, Depth.far(game), 1);
    }

    @Test
    void pushesTheFarPlaneOutKeepingTheRest() {
        float[] game = perspective(70, 16 / 9.0, 0.05, 512);
        float[] far = Depth.withPlanes(game, 400, 4096);
        assertEquals(4096, Depth.far(far), 8);
        assertEquals(400, Depth.near(far), 1);
        assertEquals(game[0], far[0]);
        assertEquals(game[5], far[5]);
    }

    @Test
    void theFarRangeStartsBehindEveryBlockOfTerrain() {
        // Render distance 16 chunks: terrain to 256 blocks across, 362 on a diagonal, far plane at 512.
        double near = 0.05, far = 512;
        double edge = Depth.behindTerrain(near, far);
        assertTrue(Depth.window(362 + 16, near, far) < edge);
        assertTrue(edge < 1);
        assertEquals(1, Depth.window(far, near, far), 1e-9);
    }
}
