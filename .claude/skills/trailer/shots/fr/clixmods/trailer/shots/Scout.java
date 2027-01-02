package fr.clixmods.trailer.shots;

import com.google.gson.JsonObject;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.trailer.Director;
import fr.clixmods.trailer.Pose;
import fr.clixmods.trailer.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Path;
import java.util.List;

/**
 * Looks at a place: {@code x y z yaw pitch fov}, a dimension, commands to run first, seconds to wait
 * and a file for the picture. Says where the player is, and what the mod remembers and shows.
 */
public final class Scout implements Script {
    @Override
    public Object run(JsonObject args) throws Exception {
        JsonObject out = new JsonObject();
        if (args.has("do")) {
            for (String command : args.get("do").getAsString().split(";")) {
                List<String> said = Director.command(command.trim());
                out.addProperty(command.trim(), String.join(" | ", said));
            }
        }
        if (args.has("say")) {
            for (String command : args.get("say").getAsString().split(";")) {
                Director.client(minecraft -> {
                    minecraft.player.connection.sendCommand(command.trim());
                    return null;
                });
            }
        }
        if (args.has("w")) Director.size(number(args, "w", 1280), number(args, "h", 720));
        if (args.has("x")) {
            Pose pose = new Pose(real(args, "x", 0), real(args, "y", 0), real(args, "z", 0), real(args, "yaw", 0),
                    real(args, "pitch", 0), 0, real(args, "fov", 70));
            String dimension = args.has("dim") ? args.get("dim").getAsString() : null;
            Stage.go(pose, dimension);
        }
        Director.limit(260);
        try {
            double wait = real(args, "wait", 0);
            if (wait > 0) Thread.sleep((long) (wait * 1000));
            if (args.has("file")) out.addProperty("file", Director.still(Path.of(args.get("file").getAsString())).toString());
        } finally {
            Director.limit(0);
        }
        Director.client(minecraft -> {
            state(minecraft, out);
            return null;
        });
        return out;
    }

    private static void state(Minecraft minecraft, JsonObject out) {
        Vec3 at = minecraft.player.position();
        out.addProperty("at", String.format("%s %.1f %.1f %.1f yaw %.1f pitch %.1f", minecraft.level.dimension().identifier(),
                at.x, at.y, at.z, minecraft.player.getYRot(), minecraft.player.getXRot()));
        out.addProperty("fps", minecraft.getFps());
        out.addProperty("mobs", FarPlayerTracker.get().mobs().stats().toString());
        out.addProperty("terrain", Stage.terrain());
        Runtime runtime = Runtime.getRuntime();
        out.addProperty("heap", (runtime.totalMemory() - runtime.freeMemory()) / 1048576 + " of " + runtime.maxMemory() / 1048576 + " MB");
    }

    private static int number(JsonObject args, String key, int otherwise) {
        return args.has(key) ? args.get(key).getAsInt() : otherwise;
    }

    private static double real(JsonObject args, String key, double otherwise) {
        return args.has(key) ? args.get(key).getAsDouble() : otherwise;
    }
}
