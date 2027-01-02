package fr.clixmods.trailer.shots;

import com.google.gson.JsonObject;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.PositionPublisher;
import fr.clixmods.livinghorizon.track.PositionsMessage;
import fr.clixmods.livinghorizon.track.RestingPlayers;
import fr.clixmods.livinghorizon.track.Walkway;
import fr.clixmods.trailer.Director;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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

    /**
     * What each does as the camera rolls, one of the things they do of themselves, so that no two choose the
     * same place: {@code does} a name of the mod's own ({@code SIT}, {@code WARM}), turned to {@code yaw}, or
     * to the fire at {@code by}; {@code WALK} goes along {@code way}, the blocks it steps on. The game's thread.
     */
    static void direct(List<JsonObject> players) {
        RestingPlayers resting = FarPlayerTracker.get().resting();
        for (JsonObject json : players) {
            if (!json.has("does")) continue;
            String name = json.get("name").getAsString(), does = json.get("does").getAsString();
            RestingPlayers.Spot spot = resting.shown().stream().filter(one -> one.name().equals(name)).findFirst().orElse(null);
            Entity puppet = spot == null ? null : resting.made(spot);
            if (puppet == null) throw new IllegalStateException(name + " is not there");
            double[] p = Cast.numbers(json.getAsJsonArray("at"));
            try {
                call(puppet, "snap", new Class<?>[]{double.class, double.class, double.class}, p[0], spot.y(), p[p.length - 1]);
                puppet.setYBodyRot(json.get("yaw").getAsFloat());
                puppet.setYHeadRot(json.get("yaw").getAsFloat());
                Class<?> activity = Class.forName(puppet.getClass().getName() + "$Activity");
                Object chosen = List.of(activity.getEnumConstants()).stream().filter(one -> one.toString().equals(does)).findFirst().orElseThrow();
                call(puppet, "start", new Class<?>[]{activity, int.class}, chosen, 100_000);
                if (json.has("by")) {
                    double[] fire = Cast.numbers(json.getAsJsonArray("by"));
                    set(puppet, "focus", new Vec3(fire[0] + 0.5, fire[1] + 0.5, fire[2] + 0.5));
                    set(puppet, "warmAt", puppet.blockPosition());
                }
                if (json.has("way")) {
                    List<Walkway.Step> way = new ArrayList<>();
                    json.getAsJsonArray("way").forEach(step -> {
                        double[] at = Cast.numbers(step.getAsJsonArray());
                        BlockPos block = BlockPos.containing(at[0], puppet.getY(), at[1]);
                        way.add(new Walkway.Step(block.getX(), block.getY(), block.getZ(), puppet.getY()));
                    });
                    set(puppet, "path", way);
                    set(puppet, "pathIndex", 0);
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(name + " does not " + does, e);
            }
        }
    }

    private static void call(Object of, String name, Class<?>[] takes, Object... values) throws ReflectiveOperationException {
        Method method = of.getClass().getDeclaredMethod(name, takes);
        method.setAccessible(true);
        method.invoke(of, values);
    }

    private static void set(Object of, String name, Object value) throws ReflectiveOperationException {
        Field field = of.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(of, value);
    }

    /**
     * Nobody else is known to have logged off here. Whoever was online in another take would be one of them
     * once gone, where they were last, and in the skin of the real player who has their name.
     */
    static void nobody() throws Exception {
        Director.server(server -> {
            PositionPublisher publisher = PositionPublisher.existing(server);
            if (publisher == null) return null;
            try {
                Field players = PositionPublisher.class.getDeclaredField("players");
                players.setAccessible(true);
                @SuppressWarnings("unchecked") Map<String, PositionsMessage.Player> known = (Map<String, PositionsMessage.Player>) players.get(publisher);
                known.values().removeIf(player -> !player.online());
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            return null;
        });
        // The server's last word on them may still be on its way.
        Thread.sleep(300);
        Director.client(minecraft -> {
            FarPlayerTracker.get().resting().forgetAll();
            return null;
        });
    }

    static void leave() throws Exception {
        Director.client(minecraft -> FarPlayerTracker.get().resting().clearFakes());
    }
}
