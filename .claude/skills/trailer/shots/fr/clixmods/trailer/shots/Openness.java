package fr.clixmods.trailer.shots;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorld;
import fr.clixmods.trailer.Script;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Where one sees the farthest, asked of the far terrain itself: from each point of a grid ({@code x0 z0
 * x1 z1 step}, at the heights {@code ys}), how far the sight goes all round. The widest views come first.
 */
public final class Openness implements Script {
    private static final int RAYS = 24;

    private record View(double x, double y, double z, double yaw, double score, double[] far) {
    }

    @Override
    public Object run(JsonObject args) throws Exception {
        int x0 = args.get("x0").getAsInt(), z0 = args.get("z0").getAsInt(), x1 = args.get("x1").getAsInt(), z1 = args.get("z1").getAsInt();
        int step = args.get("step").getAsInt();
        double max = args.has("max") ? args.get("max").getAsDouble() : 700, down = args.has("down") ? args.get("down").getAsDouble() : 4;
        List<View> views = new ArrayList<>();
        for (String height : args.get("ys").getAsString().split(" ")) {
            double y = Double.parseDouble(height);
            for (int x = x0; x <= x1; x += step) {
                for (int z = z0; z <= z1; z += step) {
                    List<CompletableFuture<Double>> rays = new ArrayList<>();
                    for (int i = 0; i < RAYS; i++) {
                        double yaw = Math.toRadians(i * 360.0 / RAYS), pitch = Math.toRadians(down);
                        rays.add(FarWorld.probe(new Vec3(x + 0.5, y, z + 0.5),
                                new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch)), max));
                    }
                    double[] far = new double[RAYS];
                    for (int i = 0; i < RAYS; i++) {
                        Double answer = rays.get(i).get(20, TimeUnit.SECONDS);
                        far[i] = answer == null || answer.isNaN() ? 0 : Math.min(answer, max);
                    }
                    // The best 75 degrees, what a camera sees: long all across, and nothing close in front.
                    double best = -1;
                    int at = 0;
                    for (int i = 0; i < RAYS; i++) {
                        double sum = 0, least = max;
                        for (int k = -2; k <= 2; k++) {
                            double d = far[Math.floorMod(i + k, RAYS)];
                            sum += d;
                            least = Math.min(least, d);
                        }
                        double score = sum / 5 + least;
                        if (score > best) {
                            best = score;
                            at = i;
                        }
                    }
                    views.add(new View(x + 0.5, y, z + 0.5, at * 360.0 / RAYS, best, far));
                }
            }
        }
        views.sort(Comparator.comparingDouble(View::score).reversed());
        JsonArray out = new JsonArray();
        List<View> kept = new ArrayList<>();
        for (View view : views) {
            if (kept.stream().anyMatch(k -> Math.hypot(k.x - view.x, k.z - view.z) < 1.5 * step && Math.abs(k.yaw - view.yaw) < 50)) continue;
            kept.add(view);
            StringBuilder far = new StringBuilder();
            int middle = (int) Math.round(view.yaw * RAYS / 360);
            for (int k = -2; k <= 2; k++) far.append((int) view.far[Math.floorMod(middle + k, RAYS)]).append(' ');
            out.add(String.format(Locale.ROOT, "%.1f %.0f %.1f %.0f -> %s", view.x, view.y, view.z, view.yaw, far));
            if (kept.size() == 10) break;
        }
        return out;
    }
}
