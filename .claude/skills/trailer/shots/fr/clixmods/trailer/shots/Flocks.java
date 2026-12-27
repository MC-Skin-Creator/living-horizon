package fr.clixmods.trailer.shots;

import com.google.gson.JsonObject;
import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.ambient.Ambience;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.trailer.Director;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.RandomSource;

/**
 * Flocks in the sky where a shot wants them. The mod makes each one, its birds, their size and their
 * places in it; it draws their way at random round the player, so that one is set after it: past
 * {@code at}, at the shot's second {@code when}. Nothing of the mod opens this: read by reflection.
 */
final class Flocks {
    private static final String AMBIENCE = Ambience.class.getName();

    private Flocks() {
    }

    /**
     * The game's thread, at the shot's second {@code t}: those already in the sky go, these come.
     * {@code kind} is {@code geese} (a V), {@code birds} (a loose cloud) or {@code raptors} (circling
     * {@code at}); {@code yaw}, {@code speed} in blocks a second, {@code count} (geese 5 to 13, birds
     * 3 to 14), and a {@code seed} for everything else.
     */
    static void send(Minecraft minecraft, List<JsonObject> flocks, double t) {
        try {
            Ambience ambience = FarPlayerTracker.get().ambience();
            List<Object> groups = groups(ambience);
            groups.clear();
            for (int i = 0; i < flocks.size(); i++) {
                JsonObject wanted = flocks.get(i);
                ((RandomSource) field(Ambience.class, "random").get(ambience)).setSeed(wanted.has("seed") ? wanted.get("seed").getAsLong() : i + 1);
                groups.add(wanted.get("kind").getAsString().equals("raptors") ? circle(ambience, minecraft, wanted) : flock(ambience, minecraft, wanted, t));
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("the mod's flocks are not what they were", e);
        }
    }

    /** None of them left for the next shot. */
    static void leave() throws Exception {
        Director.client(minecraft -> {
            send(minecraft, List.of(), 0);
            return null;
        });
    }

    private static Object flock(Ambience ambience, Minecraft minecraft, JsonObject wanted, double t) throws ReflectiveOperationException {
        Class<?> type = Class.forName(AMBIENCE + "$Flock");
        Constructor<?> make = type.getDeclaredConstructor(Ambience.class, ClientLevel.class, LocalPlayer.class, double.class, FarConfig.class, boolean.class, boolean.class);
        make.setAccessible(true);
        Object flock;
        do {
            flock = make.newInstance(ambience, minecraft.level, minecraft.player, 100.0, FarConfig.get(), wanted.get("kind").getAsString().equals("geese"), false);
        } while (wanted.has("count") && birds(flock).size() != wanted.get("count").getAsInt());
        double[] at = Cast.numbers(wanted.getAsJsonArray("at"));
        float yaw = wanted.get("yaw").getAsFloat();
        double step = wanted.get("speed").getAsDouble() / 20, dx = -Math.sin(Math.toRadians(yaw)) * step, dz = Math.cos(Math.toRadians(yaw)) * step;
        double ticks = (wanted.get("when").getAsDouble() - t) * 20;
        field(type, "vx").setDouble(flock, dx);
        field(type, "vz").setDouble(flock, dz);
        field(type, "yaw").setFloat(flock, yaw);
        field(type, "life").setInt(flock, Integer.MAX_VALUE);
        field(type, "x").setDouble(flock, at[0] - dx * ticks);
        field(type, "y").setDouble(flock, at[1]);
        field(type, "z").setDouble(flock, at[2] - dz * ticks);
        return flock;
    }

    private static Object circle(Ambience ambience, Minecraft minecraft, JsonObject wanted) throws ReflectiveOperationException {
        Class<?> type = Class.forName(AMBIENCE + "$Circle");
        Constructor<?> make = type.getDeclaredConstructor(Ambience.class, ClientLevel.class, LocalPlayer.class, double.class, FarConfig.class);
        make.setAccessible(true);
        Object circle;
        do {
            circle = make.newInstance(ambience, minecraft.level, minecraft.player, 100.0, FarConfig.get());
        } while (wanted.has("count") && birds(circle).size() != wanted.get("count").getAsInt());
        double[] at = Cast.numbers(wanted.getAsJsonArray("at"));
        for (int k = 0; k < 3; k++) field(type, List.of("cx", "cy", "cz").get(k)).setDouble(circle, at[k]);
        return circle;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> groups(Ambience ambience) throws ReflectiveOperationException {
        return (List<Object>) field(Ambience.class, "groups").get(ambience);
    }

    private static List<?> birds(Object group) throws ReflectiveOperationException {
        return (List<?>) field(Class.forName(AMBIENCE + "$Group"), "flyers").get(group);
    }

    private static Field field(Class<?> type, String name) throws ReflectiveOperationException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
