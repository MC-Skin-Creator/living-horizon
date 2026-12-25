package fr.clixmods.trailer.shots;

import com.google.gson.JsonObject;
import fr.clixmods.trailer.Director;
import fr.clixmods.trailer.Pose;
import fr.clixmods.trailer.Script;

import java.nio.file.Path;

/**
 * Looks at several places in a row: {@code at="x y z yaw pitch fov; ..."}, one picture each in the
 * folder {@code out}, taken once the game's terrain is built and {@code wait} seconds have passed.
 */
public final class Tour implements Script {
    @Override
    public Object run(JsonObject args) throws Exception {
        String[] places = args.get("at").getAsString().split(";");
        Path out = Path.of(args.get("out").getAsString());
        double wait = args.has("wait") ? args.get("wait").getAsDouble() : 2;
        String dimension = args.has("dim") ? args.get("dim").getAsString() : null;
        Director.size(args.has("w") ? args.get("w").getAsInt() : 1280, args.has("h") ? args.get("h").getAsInt() : 720);
        Director.limit(260);
        StringBuilder report = new StringBuilder();
        try {
            for (int i = 0; i < places.length; i++) {
                String[] n = places[i].trim().split("\\s+");
                double[] v = {0, 100, 0, 0, 0, 70};
                for (int k = 0; k < n.length; k++) v[k] = Double.parseDouble(n[k]);
                Pose pose = new Pose(v[0], v[1], v[2], v[3], v[4], 0, v[5]);
                Stage.go(pose, dimension);
                Thread.sleep(600);
                long until = System.nanoTime() + 6_000_000_000L;
                while (System.nanoTime() < until && !Director.client(minecraft -> Stage.terrain()).startsWith("built")) Thread.sleep(100);
                Thread.sleep((long) (wait * 1000));
                Director.still(out.resolve(String.format("%02d.jpg", i)));
                String terrain = Director.client(minecraft -> Stage.terrain());
                report.append(i).append(": ").append(terrain).append("; ");
            }
        } finally {
            Director.limit(0);
        }
        return report.toString();
    }
}
