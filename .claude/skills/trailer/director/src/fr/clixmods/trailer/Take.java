package fr.clixmods.trailer;

import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Path;
import java.util.Map;

/** One shot to film: how long, how large, where the camera is at any moment, and what moves in it. */
public interface Take {
    /** Seconds of film. */
    double seconds();

    /** Where the camera is, {@code t} seconds into the film. */
    Pose pose(double t);

    /** Where the film is written. */
    Path file();

    default int fps() {
        return 60;
    }

    /** The size the game draws at; {@link #scale} times smaller in the film. */
    int width();

    int height();

    /** How many pixels drawn, a side, make one of the film's. */
    default int scale() {
        return 1;
    }

    /** How fast the world goes: 1 as in the game, 0.5 half as fast. */
    default double speed() {
        return 1.0;
    }

    /** Seconds played before the first frame kept: what moves is on its way already. */
    default double lead() {
        return 0.5;
    }

    /**
     * The shaders' clock as the film starts, in seconds: clouds and water move with it, so two takes of
     * one place with the same hour lay over each other. NaN leaves it going on from the take before.
     */
    default double shaderTime() {
        return Double.NaN;
    }

    /**
     * Whether how far each point of the picture is goes beside the film for this frame, the far
     * terrain's included: the edit's waves run over the land by it.
     */
    default boolean depth(int frame) {
        return false;
    }

    /** How many times a frame may be drawn again, the clock stopped, while the game's terrain is not whole. */
    default int patience() {
        return 6;
    }

    /** The server's thread, before each of its ticks; {@code t} is when it was due, negative in the lead and before. */
    default void serverTick(MinecraftServer server, double t) {
    }

    /** The game's thread, before each frame; {@code t} is negative in the lead. */
    default void frame(Minecraft minecraft, double t) {
    }

    /** Points of the world followed for the edit: written frame by frame next to the film. */
    default Map<String, Vec3> marks(Minecraft minecraft, double t, float partialTick) {
        return Map.of();
    }
}
