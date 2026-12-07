package fr.clixmods.livinghorizon.client.compat;

import fr.clixmods.livinghorizon.client.Depth;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Distant Horizons' depth read back as a distance, then written as the game's, in every layout it may use. */
class DhDepthMathTest {
    /** A perspective's depth terms, row by column, as Distant Horizons' API gives them. */
    private static double[] terms(double near, double far, boolean zeroToOne, boolean reversed) {
        double m22, m23;
        if (zeroToOne) {
            // Clip z from 0 at the near plane to w at the far one; reversed, from w to 0.
            m22 = reversed ? near / (far - near) : -far / (far - near);
            m23 = reversed ? far * near / (far - near) : -far * near / (far - near);
        } else {
            m22 = -(far + near) / (far - near);
            m23 = -2 * far * near / (far - near);
            if (reversed) {
                m22 = -m22;
                m23 = -m23;
            }
        }
        return new double[]{m22, m23, -1};
    }

    /** The texture's value for a distance, from the same terms. */
    private static double window(double distance, double[] t, boolean zeroToOne) {
        double z = -distance;
        double ndc = (t[0] * z + t[1]) / (t[2] * z);
        return zeroToOne ? ndc : (ndc + 1) / 2;
    }

    @Test
    void readsTheDistanceBackInEveryLayout() {
        for (boolean zeroToOne : new boolean[]{false, true}) {
            for (boolean reversed : new boolean[]{false, true}) {
                double[] t = terms(16, 50_000, zeroToOne, reversed);
                for (double distance : new double[]{20, 300, 4000}) {
                    double z = DhDepthMath.eyeZ(window(distance, t, zeroToOne), zeroToOne, t[0], t[1], t[2]);
                    assertEquals(-distance, z, distance * 1e-6, zeroToOne + " " + reversed + " " + distance);
                }
            }
        }
    }

    @Test
    void writesItAsTheGameWould() {
        // The game's projection, column-major: m[10] and m[14], near 0.05, far 512.
        double near = 0.05, far = 512, a = -(far + near) / (far - near), b = -2 * far * near / (far - near);
        assertEquals(Depth.window(300, near, far), DhDepthMath.gameDepth(-300, a, b, 0, 1), 1e-9);
        // Past the game's far plane: more than its whole range, left out by the shader.
        assertTrue(DhDepthMath.gameDepth(-900, a, b, 0, 1) > 1);
    }

    @Test
    void fitsTheFarPassRange() {
        // The far figures' projection, from 400 to 4096 blocks, into the back of the depth range.
        double near = 400, far = 4096, a = -(far + near) / (far - near), b = -2 * far * near / (far - near);
        double lo = 0.9999, hi = 1;
        double front = DhDepthMath.gameDepth(-500, a, b, lo, hi), back = DhDepthMath.gameDepth(-3000, a, b, lo, hi);
        assertTrue(lo < front && front < back && back < hi);
        // Nearer than that projection's near plane: in front of every far figure.
        assertEquals(lo, DhDepthMath.gameDepth(-100, a, b, lo, hi), 1e-12);
    }
}
