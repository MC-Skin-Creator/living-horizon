package fr.clixmods.trailer.shots;

import com.google.gson.JsonArray;
import net.minecraft.util.Mth;

/** A way across the world, walked at a steady pace: its points are close together, straight lines between them. */
final class Path3 {
    private final double[] x, y, z, along;

    /** Points of two numbers (over the ground) or three. */
    Path3(JsonArray points) {
        int n = points.size();
        x = new double[n];
        y = new double[n];
        z = new double[n];
        along = new double[n];
        for (int i = 0; i < n; i++) {
            JsonArray p = points.get(i).getAsJsonArray();
            x[i] = p.get(0).getAsDouble();
            y[i] = p.size() > 2 ? p.get(1).getAsDouble() : Double.NaN;
            z[i] = p.get(p.size() - 1).getAsDouble();
            if (i > 0) along[i] = along[i - 1] + Math.hypot(x[i] - x[i - 1], z[i] - z[i - 1]);
        }
    }

    /** {@code {x, y, z, yaw}} that many blocks along, straight on past either end; y is NaN over the ground. */
    double[] at(double s) {
        int i = 0;
        while (i < along.length - 2 && s > along[i + 1]) i++;
        double span = along[i + 1] - along[i], u = (s - along[i]) / span;
        double dx = x[i + 1] - x[i], dz = z[i + 1] - z[i];
        return new double[]{x[i] + dx * u, y[i] + (y[i + 1] - y[i]) * u, z[i] + dz * u, Math.toDegrees(Mth.atan2(dz, dx)) - 90};
    }
}
