package fr.clixmods.trailer.shots;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.ambient.Ambience;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.Puppets;
import fr.clixmods.trailer.Director;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

/**
 * The mod's easter eggs where a shot wants one, each by its number: of themselves they come now and
 * then, anywhere. A shot has one for whoever looks closely, never in the middle of the picture.
 * Nothing of the mod opens this: read by reflection.
 */
final class Eggs {
    private static final String AMBIENT = Ambience.class.getPackageName() + ".";

    private Eggs() {
    }

    /**
     * The game's thread, at the shot's second {@code t}: {@code egg}, its number; {@code at}, the ground
     * it is on or over; {@code yaw}, where it goes; {@code age}, how many ticks it has been there at the
     * second {@code when}; {@code size}, for 23.
     */
    static void send(Minecraft minecraft, List<JsonObject> wanted, double t) {
        FarConfig.get().easterEggs = !wanted.isEmpty();
        for (JsonObject one : wanted) {
            double when = one.has("when") ? one.get("when").getAsDouble() : t;
            int age = (int) Math.round((one.has("age") ? one.get("age").getAsDouble() : 0) + (t - when) * 20);
            try {
                place(minecraft.level, minecraft.player, one, age);
            } catch (InvocationTargetException e) {
                throw new IllegalStateException("easter egg " + one.get("egg") + " would not come", e.getCause());
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("easter egg " + one.get("egg") + " is not what it was", e);
            }
        }
    }

    /** The game's thread, every frame: those that would go because the camera sees them stay. */
    static void keep(List<JsonObject> wanted) {
        try {
            for (JsonObject one : wanted) {
                Object egg = egg(one.get("egg").getAsInt());
                switch (one.get("egg").getAsInt()) {
                    case 4 -> {
                        set(egg, "leaveIn", -1);
                        set(egg, "age", 0);
                    }
                    case 23 -> {
                        for (String no : List.of("showsAhead", "leaving")) set(egg, no, false);
                        set(egg, "turning", 0);
                        // As deep behind its ridge as the shot has it, whatever the ground there.
                        set(egg, "readGround", Double.NaN);
                    }
                    default -> {
                    }
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("the mod's easter eggs are not what they were", e);
        }
    }

    /** Off again, which makes every one of them go. */
    static void leave() throws Exception {
        Director.client(minecraft -> {
            FarConfig.get().easterEggs = false;
            return null;
        });
    }

    private static Object egg(int number) {
        Ambience ambience = FarPlayerTracker.get().ambience();
        return switch (number) {
            case 1 -> ambience.ufo();
            case 4 -> ambience.herobrine();
            default -> ambience.egg(number);
        };
    }

    private static void place(ClientLevel level, LocalPlayer self, JsonObject one, int age) throws ReflectiveOperationException {
        int number = one.get("egg").getAsInt();
        Object egg = egg(number);
        double[] at = Cast.numbers(one.getAsJsonArray("at"));
        double yaw = Math.toRadians(one.has("yaw") ? one.get("yaw").getAsDouble() : 0), dx = -Math.sin(yaw), dz = Math.cos(yaw);
        set(egg, "called", false);
        set(egg, "searching", false);
        switch (number) {
            case 1 -> {
                LivingEntity cow = Puppets.create(EntityTypes.COW, level);
                cow.setPos(at[0], at[1], at[2]);
                cow.setOldPosAndRot();
                set(egg, "cow", cow);
                set(egg, "cowShown", true);
                set(egg, "twin", null);
                String[] ground = {"groundX", "groundY", "groundZ"}, from = {"fromX", "fromY", "fromZ"}, now = {"x", "y", "z"}, old = {"xo", "yo", "zo"};
                double[] in = {at[0] - dx * 420, at[1] + 90, at[2] - dz * 420};
                for (int k = 0; k < 3; k++) {
                    set(egg, ground[k], at[k]);
                    set(egg, from[k], in[k]);
                    set(egg, now[k], at[k] + (k == 1 ? 16 : 0));
                    set(egg, old[k], at[k] + (k == 1 ? 16 : 0));
                }
                set(egg, "awayX", dx);
                set(egg, "awayZ", dz);
                set(egg, "heading", (float) Math.toDegrees(yaw));
                for (String zero : List.of("out", "awaySpeed")) set(egg, zero, 0.0);
                float lit = age > 300 && age <= 480 ? 1 : 0;
                set(egg, "beam", lit);
                set(egg, "beamO", lit);
                set(egg, "tilt", 0f);
                set(egg, "tiltO", 0f);
                set(egg, "age", age);
                set(egg, "active", true);
            }
            case 4 -> {
                RemotePlayer figure = Puppets.player(level, new GameProfile(new UUID(0L, 15L), ""));
                figure.setPos(at[0], at[1], at[2]);
                float facing = (float) Math.toDegrees(Math.atan2(-(self.getX() - at[0]), self.getZ() - at[2]));
                figure.setYRot(facing);
                figure.yBodyRot = figure.yBodyRotO = figure.yHeadRot = figure.yHeadRotO = facing;
                figure.setOldPosAndRot();
                set(egg, "figure", figure);
            }
            case 17 -> {
                set(egg, "level", level);
                call(egg, "begin", column(at, true), dx, dz);
                set(egg, "age", age);
            }
            case 23 -> {
                set(egg, "level", level);
                call(egg, "begin", level, self, column(at, false), one.get("size").getAsDouble());
                // Round the camera one way or the other: the one that goes about where it was told.
                double across = Math.atan2(at[0] - self.getX(), at[2] - self.getZ()) + Math.PI / 2;
                set(egg, "side", Math.sin(across) * dx + Math.cos(across) * dz > 0 ? 1 : -1);
                set(egg, "walk", 1000);
                set(egg, "age", age);
            }
            default -> throw new IllegalArgumentException("easter egg " + number + " is not placed by any shot yet");
        }
    }

    /** A column of the land as the mod reads it. */
    private static Object column(double[] at, boolean water) throws ReflectiveOperationException {
        Constructor<?> make = Class.forName(AMBIENT + "Columns$Column").getDeclaredConstructors()[0];
        make.setAccessible(true);
        return make.newInstance(at[0], at[2], at[1], water, "", false, null);
    }

    private static void call(Object egg, String name, Object... with) throws ReflectiveOperationException {
        for (Method method : egg.getClass().getDeclaredMethods()) {
            if (!method.getName().equals(name)) continue;
            method.setAccessible(true);
            method.invoke(egg, with);
            return;
        }
        throw new NoSuchMethodException(name);
    }

    private static void set(Object egg, String name, Object value) throws ReflectiveOperationException {
        Field field = egg.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(egg, value);
    }
}
