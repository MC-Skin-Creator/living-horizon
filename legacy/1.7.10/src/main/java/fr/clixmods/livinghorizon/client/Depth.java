package fr.clixmods.livinghorizon.client;

/**
 * Depth arithmetic of a perspective projection stored as OpenGL keeps it (column-major), with no
 * class of the game: its near and far planes, the same projection with other planes, and where
 * a distance lands in the depth buffer.
 */
public final class Depth {
    private Depth() {
    }

    /** The near plane of a perspective projection. */
    public static double near(float[] m) {
        return m[14] / (m[10] - 1);
    }

    /** The far plane of a perspective projection. */
    public static double far(float[] m) {
        return m[14] / (m[10] + 1);
    }

    /** The same projection (field of view, aspect), with these near and far planes. */
    public static float[] withPlanes(float[] m, double near, double far) {
        float[] out = m.clone();
        out[10] = (float) (-(far + near) / (far - near));
        out[14] = (float) (-2 * far * near / (far - near));
        return out;
    }

    /** Where something this far ahead lands in a depth buffer of 0 to 1, with these planes. */
    public static double window(double distance, double near, double far) {
        double ndc = (far + near) / (far - near) - 2 * far * near / ((far - near) * distance);
        return (ndc + 1) / 2;
    }

    /**
     * The start of a depth range behind everything the game draws: its terrain reaches its render
     * distance (half its far plane) across, diagonals included; past three quarters of the far
     * plane nothing of it is left.
     */
    public static double behindTerrain(double near, double far) {
        return window(far * 0.75, near, far);
    }
}
