package fr.clixmods.trailer.shots;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.trailer.Director;
import fr.clixmods.trailer.Pose;
import fr.clixmods.trailer.Script;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerLevel;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * One picture of a take, before it is filmed: the scene as {@link Film} is given it, at its second
 * {@code t}, seen from {@code pose} (place, yaw, pitch, field of view), in {@code file}.
 */
public final class Look implements Script {
    @Override
    public Object run(JsonObject a) throws Exception {
        String dimension = a.get("dimension").getAsString();
        double t = a.get("t").getAsDouble();
        double[] p = Cast.numbers(a.getAsJsonArray("pose"));
        Pose pose = new Pose(p[0], p[1], p[2], p[3], p[4], 0, p[5]);
        if (a.has("time")) Director.command("time set " + a.get("time").getAsInt());
        Settings.apply(a.getAsJsonObject("settings"), !a.has("voxy") || a.get("voxy").getAsBoolean());
        Director.client(minecraft -> {
            Stage.distances(minecraft, a.has("chunks") ? a.get("chunks").getAsInt() : Stage.CHUNKS, a.has("entities") ? a.get("entities").getAsDouble() : 1);
            minecraft.options.particles().set(ParticleStatus.MINIMAL);
            return null;
        });
        List<Cast.Mover> movers = new ArrayList<>();
        if (a.has("movers")) for (JsonElement mover : a.getAsJsonArray("movers")) movers.add(new Cast.Mover(mover.getAsJsonObject()));
        Director.server(server -> {
            ServerLevel level = Cast.level(server, dimension);
            movers.forEach(mover -> mover.at(level, t));
            return null;
        });
        Stage.go(pose, dimension);
        Director.size(2560, 1440);
        long until = System.nanoTime() + 25_000_000_000L;
        Thread.sleep((long) (1000 * a.get("wait").getAsDouble()));
        while (System.nanoTime() < until && !Director.client(minecraft -> Stage.terrain()).startsWith("built")) Thread.sleep(200);
        int moved = Copies.jump(dimension);
        Thread.sleep(300);
        Director.still(Path.of(a.get("file").getAsString()));
        String mobs = Director.client(minecraft -> FarPlayerTracker.get().mobs().stats().toString());
        return moved + " put in place, " + mobs.replaceAll(", waiting.*", "");
    }
}
