package fr.clixmods.trailer.shots;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.clixmods.trailer.Pose;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * A camera's path: where it is, what it looks at, its field of view and its tilt at given moments, and
 * a smooth curve between them. It goes through every key at its very second, speeds up and slows down
 * without a jolt, and starts and ends at rest unless told to be on its way ({@link #moving}).
 */
final class Track {
    private record Key(double t, double[] values) {
    }

    private final List<Key> keys = new ArrayList<>();
    private boolean movingIn, movingOut;

    /** The path the storyboard wrote: camera.py works out the same one. */
    static Track from(JsonObject json) {
        Track track = new Track().moving(json.get("in").getAsBoolean(), json.get("out").getAsBoolean());
        for (JsonElement element : json.getAsJsonArray("keys")) {
            double[] v = element.getAsJsonArray().asList().stream().mapToDouble(JsonElement::getAsDouble).toArray();
            track.key(v[0], new Vec3(v[1], v[2], v[3]), new Vec3(v[4], v[5], v[6]), v[7], v[8]);
        }
        return track;
    }

    /** At {@code t}, the camera is {@code from}, looks at {@code at}. */
    Track key(double t, Vec3 from, Vec3 at, double fov) {
        return key(t, from, at, fov, 0);
    }

    Track key(double t, Vec3 from, Vec3 at, double fov, double roll) {
        // The field of view goes by its logarithm: a zoom then feels as fast at its end as at its start.
        keys.add(new Key(t, new double[]{from.x, from.y, from.z, at.x, at.y, at.z, Math.log(Math.tan(Math.toRadians(fov / 2))), roll}));
        return this;
    }

    /** On its way as the shot starts, as it ends: cut in the move. */
    Track moving(boolean in, boolean out) {
        movingIn = in;
        movingOut = out;
        return this;
    }

    Pose at(double t) {
        double[] v = new double[8];
        for (int i = 0; i < v.length; i++) v[i] = value(i, t);
        return Pose.at(new Vec3(v[0], v[1], v[2]), new Vec3(v[3], v[4], v[5]), v[7],
                Math.toDegrees(2 * Math.atan(Math.exp(v[6]))));
    }

    private double value(int which, double t) {
        int n = keys.size();
        if (n == 1) return keys.getFirst().values[which];
        int i = 0;
        while (i < n - 2 && t > keys.get(i + 1).t) i++;
        Key a = keys.get(i), b = keys.get(i + 1);
        double span = b.t - a.t, u = (t - a.t) / span;
        double from = slope(i, which), to = slope(i + 1, which);
        // Before the first key and after the last, straight on at the speed it has there.
        if (u <= 0) return a.values[which] + from * (t - a.t);
        if (u >= 1) return b.values[which] + to * (t - b.t);
        double u2 = u * u, u3 = u2 * u;
        return (2 * u3 - 3 * u2 + 1) * a.values[which] + (u3 - 2 * u2 + u) * span * from
                + (3 * u2 - 2 * u3) * b.values[which] + (u3 - u2) * span * to;
    }

    /** The speed at a key: none where the value turns back, so that the curve never goes past a key. */
    private double slope(int i, int which) {
        int n = keys.size();
        if (i == 0) return movingIn ? line(0, which) : 0;
        if (i == n - 1) return movingOut ? line(n - 2, which) : 0;
        double before = line(i - 1, which), after = line(i, which);
        if (before * after <= 0) return 0;
        double h0 = keys.get(i).t - keys.get(i - 1).t, h1 = keys.get(i + 1).t - keys.get(i).t;
        double w0 = 2 * h1 + h0, w1 = h1 + 2 * h0;
        return (w0 + w1) / (w0 / before + w1 / after);
    }

    private double line(int i, int which) {
        Key a = keys.get(i), b = keys.get(i + 1);
        return (b.values[which] - a.values[which]) / (b.t - a.t);
    }
}
