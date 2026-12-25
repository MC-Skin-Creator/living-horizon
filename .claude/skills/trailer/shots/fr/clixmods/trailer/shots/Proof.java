package fr.clixmods.trailer.shots;

import com.google.gson.JsonObject;
import fr.clixmods.trailer.Director;
import fr.clixmods.trailer.Pose;
import fr.clixmods.trailer.Script;
import fr.clixmods.trailer.Take;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Path;

/** A few seconds to check the director itself: a straight dolly over the river, the world living under it. */
public final class Proof implements Script {
    @Override
    public Object run(JsonObject args) throws Exception {
        double seconds = args.has("s") ? args.get("s").getAsDouble() : 4;
        int w = args.has("w") ? args.get("w").getAsInt() : 1280, h = args.has("h") ? args.get("h").getAsInt() : 720;
        Track track = new Track()
                .key(0, new Vec3(-1461, 110, 756), new Vec3(-1561, 92, 700), 70)
                .key(seconds, new Vec3(-1481, 104, 746), new Vec3(-1581, 86, 700), 70);
        Path file = Path.of(args.get("file").getAsString());
        Stage.go(track.at(0), null);
        Thread.sleep(1500);
        return Director.roll(new Take() {
            @Override
            public double seconds() {
                return seconds;
            }

            @Override
            public Pose pose(double t) {
                return track.at(t);
            }

            @Override
            public Path file() {
                return file;
            }

            @Override
            public int width() {
                return w;
            }

            @Override
            public int height() {
                return h;
            }
        });
    }
}
