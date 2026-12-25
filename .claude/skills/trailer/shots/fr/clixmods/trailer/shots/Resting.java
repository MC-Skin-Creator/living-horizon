package fr.clixmods.trailer.shots;

import com.google.gson.JsonObject;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.RestingPlayers;
import fr.clixmods.trailer.Director;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Players who logged off: the mod's own test players, who live as any other does once they are there.
 * Each has a default skin of the game's, by its number, and nobody's name is looked up.
 */
final class Resting {
    private Resting() {
    }

    /** {@code name}, {@code skin}, {@code at} (two numbers, on the ground, or three), {@code yaw}, {@code gear} (item ids). */
    static void rest(List<JsonObject> players, String dimension) throws Exception {
        for (int i = 0; i < players.size(); i++) {
            JsonObject json = players.get(i);
            int who = 200 + i;
            double[] p = Cast.numbers(json.getAsJsonArray("at"));
            double y = p.length > 2 ? p[1] : Director.server(server -> Cast.ground(Cast.level(server, dimension), p[0], p[1]));
            List<String> gear = new ArrayList<>();
            if (json.has("gear")) json.getAsJsonArray("gear").forEach(item -> gear.add(item.getAsString()));
            Director.client(minecraft -> {
                RestingPlayers resting = FarPlayerTracker.get().resting();
                String name = json.get("name").getAsString();
                RestingPlayers.Spot spot = new RestingPlayers.Spot(name, Online.id(json.get("skin").getAsInt(), who), null, null,
                        "minecraft:" + dimension, p[0], y, p[p.length - 1], json.has("yaw") ? json.get("yaw").getAsFloat() : 0,
                        System.currentTimeMillis() - 47 * 60_000L, null, gear.isEmpty() ? null : gear);
                try {
                    Field fakes = RestingPlayers.class.getDeclaredField("fakes");
                    fakes.setAccessible(true);
                    @SuppressWarnings("unchecked") Set<String> names = (Set<String>) fakes.get(resting);
                    names.add(name.toLowerCase(Locale.ROOT));
                    Method put = RestingPlayers.class.getDeclaredMethod("put", RestingPlayers.Spot.class);
                    put.setAccessible(true);
                    put.invoke(resting, spot);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
                return null;
            });
        }
    }

    static void leave() throws Exception {
        Director.client(minecraft -> FarPlayerTracker.get().resting().clearFakes());
    }
}
