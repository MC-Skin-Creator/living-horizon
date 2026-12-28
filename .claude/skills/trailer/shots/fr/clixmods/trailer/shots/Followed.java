package fr.clixmods.trailer.shots;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import fr.clixmods.livinghorizon.track.RestingPlayers;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The points followed on the picture: a place, one of a group (by its rank, or among several ranks the nearest to a place), a player, one who logged off, by name, or a copy the mod shows, by its id. */
final class Followed {
    private record Point(Vec3 place, String group, List<Integer> ranks, double[] near, UUID player, String resting, double up) {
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
                points.put(e.getKey(), new Point(new Vec3(p[0], p[1], p[2]), null, List.of(), null, null, null, 0));
            } else {
                points.put(e.getKey(), new Point(null, json.has("group") ? json.get("group").getAsString() : null,
                        json.has("ranks") ? json.getAsJsonArray("ranks").asList().stream().map(JsonElement::getAsInt).toList()
                                : List.of(json.has("rank") ? json.get("rank").getAsInt() : 0),
                        json.has("near") ? Cast.numbers(json.getAsJsonArray("near")) : new double[]{0, 0},
                        json.has("online") ? online.get(json.get("online").getAsInt()).uuid()
                                : json.has("copy") ? UUID.fromString(json.get("copy").getAsString()) : null,
                        json.has("resting") ? json.get("resting").getAsString() : null,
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

    /** Whose point it is: a player's, a copy's, or that of the mob found in its group. */
    UUID id(String name) {
        UUID player = points.get(name).player;
        return player != null ? player : real.get(name).getUUID();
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

    /** One who logged off, as the mod shows them. */
    private static Entity resting(String name) {
        RestingPlayers players = FarPlayerTracker.get().resting();
        return players.shown().stream().filter(spot -> spot.name().equals(name)).findFirst().map(players::made).orElse(null);
    }

    Map<String, Vec3> at(Minecraft minecraft, float partial) {
        Map<String, Vec3> out = new LinkedHashMap<>();
        points.forEach((name, point) -> {
            if (point.place != null) {
                out.put(name, point.place);
                return;
            }
            Entity drawn = point.resting != null ? resting(point.resting) : drawn(minecraft, point.player != null ? point.player : real.get(name).getUUID());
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
