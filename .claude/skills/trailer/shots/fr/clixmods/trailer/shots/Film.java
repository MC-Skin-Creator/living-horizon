package fr.clixmods.trailer.shots;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import fr.clixmods.trailer.Director;
import fr.clixmods.trailer.Pose;
import fr.clixmods.trailer.Script;
import fr.clixmods.trailer.Take;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Films one take as the storyboard wrote it: where the camera goes, who moves and how, what is
 * followed on the picture, the hour, the mods' settings. Seconds are the shot's: a take may start in
 * the middle of one, and lies over the others of the same shot frame by frame.
 */
public final class Film implements Script {
    @Override
    public Object run(JsonObject a) throws Exception {
        if (a.has("codec")) System.setProperty("lh.director.codec", a.get("codec").getAsString());
        String dimension = a.has("dimension") ? a.get("dimension").getAsString() : "overworld";
        Track track = Track.from(a.getAsJsonObject("track"));
        double start = a.get("start").getAsDouble(), lead = a.has("lead") ? a.get("lead").getAsDouble() : 1;
        int frames = a.get("frames").getAsInt(), fps = a.get("fps").getAsInt();
        if (a.has("time")) Director.command("time set " + a.get("time").getAsInt());
        if (a.has("commands")) for (JsonElement command : a.getAsJsonArray("commands")) Director.command(command.getAsString());
        Settings.apply(a.getAsJsonObject("settings"), !a.has("voxy") || a.get("voxy").getAsBoolean());
        int distance = a.has("chunks") ? a.get("chunks").getAsInt() : Stage.CHUNKS;
        boolean names = a.has("names") && a.get("names").getAsBoolean();
        Director.client(minecraft -> {
            Stage.distances(minecraft, distance, a.has("entities") ? a.get("entities").getAsDouble() : 1);
            // Spores and ash an arm's length from the lens are blots as wide as a house a mile away.
            minecraft.options.particles().set(a.has("particles") ? ParticleStatus.ALL : ParticleStatus.MINIMAL);
            return null;
        });
        Director.hideHud(!names);

        // The cast first, then the camera: nobody is moved out of this client's sight under its eyes.
        List<Cast.Mover> movers = new ArrayList<>();
        if (a.has("movers")) {
            for (JsonElement mover : a.getAsJsonArray("movers")) {
                // Its whole way: where the server moves nothing, a copy goes its own.
                Cast.load(mover.getAsJsonObject().getAsJsonArray("path"), dimension);
                movers.add(new Cast.Mover(mover.getAsJsonObject()));
            }
        }
        Director.server(server -> {
            movers.forEach(mover -> mover.at(Cast.level(server, dimension), start - lead));
            return null;
        });
        Stage.go(track.at(start - lead), dimension);
        int stops = 0;
        for (int round = 0; round < 3; round++) {
            Thread.sleep(1500);
            if (Meeting.strangers(dimension).isEmpty()) break;
            stops += Meeting.all(dimension);
            Stage.go(track.at(start - lead), dimension);
        }
        List<JsonObject> friends = objects(a, "online"), near = objects(a, "actors");
        List<Online> online = Online.join(friends, dimension);
        Director.server(server -> {
            online.forEach(player -> player.at(Cast.level(server, dimension), start - lead));
            return null;
        });
        int gone = Copies.renew(dimension);
        if (a.has("resting")) {
            // They are there a while before the camera: what they do then is what they do of themselves.
            Resting.rest(objects(a, "resting"), dimension);
            Thread.sleep((long) (1000 * (a.has("live") ? a.get("live").getAsDouble() : 45)));
        }
        Followed followed = new Followed(a.getAsJsonObject("marks"), online);
        Director.server(server -> {
            followed.find(Cast.level(server, dimension));
            return null;
        });
        Director.whole(true);
        String settled = settle(a.has("settle") ? a.get("settle").getAsDouble() : 3, followed, dimension);
        List<Actor> actors = Director.client(minecraft -> Actor.enter(minecraft.level, near, start - lead));
        List<Actor.Mount> horses = !a.has("horses") ? List.of()
                : Director.client(minecraft -> Actor.herd(minecraft.level, a.getAsJsonObject("horses"), start - lead));
        List<JsonObject> flocks = objects(a, "flocks"), eggs = objects(a, "eggs");
        // Asked for with the name of a kind: every figure of it, halfway through.
        JsonArray doubles = new JsonArray();
        try {
            JsonObject report = Director.roll(new Take() {
                @Override
                public double seconds() {
                    return frames / (double) fps;
                }

                @Override
                public Pose pose(double t) {
                    return track.at(start + t);
                }

                @Override
                public Path file() {
                    return Path.of(a.get("file").getAsString());
                }

                @Override
                public int fps() {
                    return fps;
                }

                @Override
                public int width() {
                    return a.get("width").getAsInt();
                }

                @Override
                public int height() {
                    return a.get("height").getAsInt();
                }

                @Override
                public double lead() {
                    return lead;
                }

                @Override
                public double shaderTime() {
                    return a.has("clouds") ? a.get("clouds").getAsDouble() + start - lead : Double.NaN;
                }

                @Override
                public int patience() {
                    return a.has("patience") ? a.get("patience").getAsInt() : 6;
                }

                @Override
                public boolean depth(int frame) {
                    if (!a.has("depth")) return false;
                    for (JsonElement range : a.getAsJsonArray("depth")) {
                        JsonArray r = range.getAsJsonArray();
                        if (frame >= r.get(0).getAsInt() && frame < r.get(1).getAsInt()) return true;
                    }
                    return false;
                }

                @Override
                public void serverTick(MinecraftServer server, double t) {
                    ServerLevel level = Cast.level(server, dimension);
                    movers.forEach(mover -> mover.at(level, start + t));
                    online.forEach(player -> player.at(level, start + t));
                }

                private boolean sent;

                @Override
                public void frame(Minecraft minecraft, double t) {
                    // At the lead's first frame: they are on their way when the film begins.
                    if (!sent && !flocks.isEmpty()) Flocks.send(minecraft, flocks, start + t);
                    if (!sent) Eggs.send(minecraft, eggs, start + t);
                    sent = true;
                    Eggs.keep(eggs);
                }

                @Override
                public Map<String, Vec3> marks(Minecraft minecraft, double t, float partialTick) {
                    if (a.has("doubles") && doubles.isEmpty() && t > frames / (double) fps / 2) doubles.addAll(Doubles.list(minecraft, a.get("doubles").getAsString()));
                    return followed.at(minecraft, partialTick);
                }
            });
            report.addProperty("settled", settled + ", " + gone + " copies of nobody forgotten, " + stops + " stops to meet the cast, "
                    + Meeting.strangers(dimension).size() + " never met");
            String mobs = Director.client(minecraft -> FarPlayerTracker.get().mobs().stats().toString());
            report.addProperty("mobs", mobs);
            if (!doubles.isEmpty()) report.add("doubles", doubles);
            return report;
        } finally {
            Director.whole(false);
            Actor.leave(actors);
            Actor.gone(horses);
            Online.leave(online);
            if (a.has("resting")) Resting.leave();
            if (a.has("flocks")) Flocks.leave();
            Eggs.leave();
            Director.hideHud(true);
            Director.client(minecraft -> {
                Stage.distances(minecraft, distance, 1);
                return null;
            });
        }
    }

    private static List<JsonObject> objects(JsonObject a, String key) {
        List<JsonObject> out = new ArrayList<>();
        if (a.has(key)) a.getAsJsonArray(key).forEach(e -> out.add(e.getAsJsonObject()));
        return out;
    }

    /** Until the land is drawn and the copies followed stand where the server has their mobs. */
    private static String settle(double least, Followed followed, String dimension) throws Exception {
        long begun = System.nanoTime(), until = begun + 40_000_000_000L;
        Thread.sleep((long) (least * 1000));
        double off = 0;
        while (System.nanoTime() < until) {
            Copies.jump(dimension);
            off = Director.client(followed::off);
            if (off < 1.5 && Copies.built() && Director.client(minecraft -> Stage.terrain()).startsWith("built")) break;
            Thread.sleep(200);
        }
        // Those that came up late, once more.
        Copies.jump(dimension);
        return String.format(java.util.Locale.ROOT, "in %.1f s, the copies %.1f blocks off at most", (System.nanoTime() - begun) / 1e9, off);
    }

    /** The points followed on the picture: a place, one of a group (by its rank, or among several ranks the nearest to a place), a player, or a copy the mod shows, by its id. */
    private static final class Followed {
        private record Point(Vec3 place, String group, List<Integer> ranks, double[] near, UUID player, double up) {
        }

        private final Map<String, Point> points = new LinkedHashMap<>();
        private final Map<String, Entity> real = new HashMap<>();
        private final List<Online> online;

        Followed(JsonObject marks, List<Online> online) {
            this.online = online;
            if (marks == null) return;
            marks.entrySet().forEach(e -> {
                JsonObject json = e.getValue().isJsonObject() ? e.getValue().getAsJsonObject() : null;
                if (json == null) {
                    double[] p = Cast.numbers(e.getValue().getAsJsonArray());
                    points.put(e.getKey(), new Point(new Vec3(p[0], p[1], p[2]), null, List.of(), null, null, 0));
                } else {
                    points.put(e.getKey(), new Point(null, json.has("group") ? json.get("group").getAsString() : null,
                            json.has("ranks") ? json.getAsJsonArray("ranks").asList().stream().map(JsonElement::getAsInt).toList()
                                    : List.of(json.has("rank") ? json.get("rank").getAsInt() : 0),
                            json.has("near") ? Cast.numbers(json.getAsJsonArray("near")) : new double[]{0, 0},
                            json.has("online") ? online.get(json.get("online").getAsInt()).uuid()
                                    : json.has("copy") ? UUID.fromString(json.get("copy").getAsString()) : null,
                            json.has("up") ? json.get("up").getAsDouble() : 0));
                }
            });
        }

        /** The server's thread. */
        void find(ServerLevel level) {
            points.forEach((name, point) -> {
                if (point.group == null) return;
                List<Entity> mobs = Cast.find(level, point.group);
                if (Collections.max(point.ranks) >= mobs.size()) throw new IllegalStateException("nobody at ranks " + point.ranks + " of " + point.group);
                real.put(name, point.ranks.stream().map(mobs::get)
                        .min(Comparator.comparingDouble(mob -> Math.hypot(mob.getX() - point.near[0], mob.getZ() - point.near[1]))).orElseThrow());
            });
        }

        /** What this client draws there: the mod's copy, or the mob itself where the game has it. */
        private static Entity drawn(Minecraft minecraft, UUID id) {
            for (MobMemory.Remembered mob : FarPlayerTracker.get().mobs().shown()) {
                if (mob.id().equals(id) && mob.puppet() != null) return mob.puppet();
            }
            for (var far : FarPlayerTracker.get().players()) {
                if (far.id().equals(id) && far.puppet() != null) return far.puppet();
            }
            for (Entity entity : minecraft.level.entitiesForRendering()) if (entity.getUUID().equals(id)) return entity;
            return null;
        }

        Map<String, Vec3> at(Minecraft minecraft, float partial) {
            Map<String, Vec3> out = new LinkedHashMap<>();
            points.forEach((name, point) -> {
                if (point.place != null) {
                    out.put(name, point.place);
                    return;
                }
                Entity drawn = drawn(minecraft, point.player != null ? point.player : real.get(name).getUUID());
                Vec3 at = drawn != null ? drawn.getPosition(partial) : real.containsKey(name) ? real.get(name).position() : null;
                if (at != null) out.put(name, at.add(0, point.up, 0));
            });
            return out;
        }

        /** How far the copy drawn stands from the mob it is of, at most; a thousand for one not drawn. */
        double off(Minecraft minecraft) {
            double most = 0;
            for (var entry : real.entrySet()) {
                Entity drawn = drawn(minecraft, entry.getValue().getUUID());
                most = Math.max(most, drawn == null ? 1000 : drawn.position().distanceTo(entry.getValue().position()));
            }
            return most;
        }
    }
}
