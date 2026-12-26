package fr.clixmods.livinghorizon.render;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.debug.Benchmark;
import fr.clixmods.livinghorizon.render.impostor.ImpostorThreshold;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.function.IntUnaryOperator;

/**
 * Target FPS ({@link FarConfig#targetFpsOn}): what the settings that cost the most are right now, brought
 * down as far as the frame rate the player asked for needs ({@link FrameTarget}). Everything drawn far away
 * asks here for them, and never reads the settings' own fields; the screens show and set the player's.
 */
public final class TargetFps {
    /** The game's own limit from there on: none. */
    private static final int NO_LIMIT = 260;
    private static final String KEY = "livinghorizon.options.targetFps.";

    private static final FrameTarget TARGET = new FrameTarget();
    /** What stands in for the settings; null while they are as the player chose them. */
    private static @Nullable AdjustedSettings adjusted;
    private static @Nullable ClientLevel level;
    private static int refresh, refreshIn;
    /** For the game tests: the frame rate at each step, instead of this machine's, and its clock. */
    private static @Nullable IntUnaryOperator pretended;
    private static long clock;

    private TargetFps() {
    }

    /** How many mobs, or other entities, are drawn at once among {@code there}, the nearest ones. */
    public static int most(FarConfig config, boolean creature, int there) {
        AdjustedSettings now = adjusted;
        if (now == null) return config.most(creature, there);
        return Math.max(0, Math.min(creature ? now.mobs() : now.entities(), there));
    }

    /** Blocks past which mobs are not drawn, 0 for no limit. */
    public static int mobDistance(FarConfig config) {
        AdjustedSettings now = adjusted;
        return now == null ? config.mobMaxDistance : now.mobDistance();
    }

    /** Blocks past which a figure is a simplified image, 0 to go by its size alone. */
    public static int pictureDistance(FarConfig config) {
        AdjustedSettings now = adjusted;
        return now == null ? config.impostorDistance : now.pictureDistance();
    }

    /**
     * Whether a figure to be a simplified image is one for the target's sake only: within the player's own
     * distance and size. It keeps its model until its image is made, where one past them waits unseen: it
     * was its model a moment ago.
     */
    static boolean early(FarConfig config, double distance, double apparent, boolean pictured) {
        return adjusted != null
                && !ImpostorThreshold.pictured(distance, apparent, pictured, config.impostorDistance, config.impostorPixels);
    }

    public static int birdDensity(FarConfig config) {
        AdjustedSettings now = adjusted;
        return now == null ? config.birdDensity : now.birdDensity();
    }

    public static int birdDistance(FarConfig config) {
        AdjustedSettings now = adjusted;
        return now == null ? config.birdMaxDistance : now.birdDistance();
    }

    /** Blocks past which mobs stand still, 0 for no limit. */
    public static int movingDistance(FarConfig config) {
        AdjustedSettings now = adjusted;
        return now == null ? config.animationMaxDistance : now.movingDistance();
    }

    public static FrameTarget.State state() {
        return TARGET.state();
    }

    /** The frame rate last judged. */
    public static int fps() {
        return TARGET.fps();
    }

    /** The milliseconds of a frame when last judged. */
    public static double frameMillis() {
        return TARGET.frameMillis();
    }

    /** Those of them the mod took on the game's thread ({@link FrameCost}), negative when not known. */
    public static double costMillis() {
        return TARGET.costMillis();
    }

    /** How far down the settings are, 0 to {@link FrameTarget#STEPS}. */
    public static int step() {
        return TARGET.step();
    }

    /** Once a frame of the world, on the render thread. */
    public static void frame() {
        Minecraft minecraft = Minecraft.getInstance();
        FarConfig config = FarConfig.get();
        IntUnaryOperator fake = pretended;
        long cost = FrameCost.frame();
        if (!config.targetFpsOn || Benchmark.running()) {
            TARGET.frame(System.nanoTime(), 0, false, -1);
            adjusted = null;
            return;
        }
        boolean sameWorld = minecraft.level == level;
        level = minecraft.level;
        if (fake != null) {
            // Faster than time goes by: a game test does not wait minutes for the settings to come back.
            for (int i = 0; i < 10; i++) {
                clock += 1_000_000_000L / Math.max(1, fake.applyAsInt(TARGET.step()));
                TARGET.frame(clock, config.targetFps, sameWorld, cost);
            }
        } else {
            TARGET.frame(System.nanoTime(), reachable(minecraft, config.targetFps), sameWorld && playing(minecraft), cost);
        }
        // Worked out again every frame: the player may be changing the settings it comes down from.
        adjusted = TARGET.step() == 0 ? null : AdjustedSettings.of(config, TARGET.step());
    }

    /** Whether the frame rate is the one the player plays at. */
    private static boolean playing(Minecraft minecraft) {
        if (minecraft.isPaused() || !minecraft.isWindowActive()) return false;
        // Brought down by the game itself: the player is away, or the window hidden.
        //? if >=1.21.2 {
        return minecraft.getFramerateLimitTracker().getFramerateLimit() >= minecraft.options.framerateLimit().get();
        //?} else
        /*return true;*/
    }

    /** The target, or the most the game draws when that is less: its Max Framerate, the screen's with VSync. */
    private static int reachable(Minecraft minecraft, int target) {
        int limit = minecraft.options.framerateLimit().get();
        if (limit > 0 && limit < NO_LIMIT) target = Math.min(target, limit);
        if (minecraft.options.enableVsync().get()) {
            if (refreshIn-- <= 0) {
                refreshIn = 200;
                refresh = refreshRate(minecraft);
            }
            if (refresh > 0) target = Math.min(target, refresh);
        }
        return target;
    }

    private static int refreshRate(Minecraft minecraft) {
        //? if >=26.3 {
        /*com.mojang.blaze3d.platform.Monitor monitor = minecraft.getWindow().findBestMonitor();
        return monitor == null || monitor.currentMode() == null ? 0 : Math.round(monitor.currentMode().getRefreshRate());
        *///?} else
        return minecraft.getWindow().getRefreshRate();
    }

    /** What the target does to the settings right now, said under its tooltip; null while there is nothing to say. */
    public static @Nullable Component status() {
        AdjustedSettings now = adjusted;
        Component said = switch (state()) {
            case OFF -> null;
            case FULL -> Component.translatable(KEY + "full").withStyle(ChatFormatting.GREEN);
            case ELSEWHERE -> Component.translatable(KEY + "elsewhere").withStyle(ChatFormatting.GOLD);
            case LOWERED -> now == null ? null : Component.translatable(KEY + "lowered", now.mobs(), now.mobDistance(),
                    now.birdDensity()).withStyle(ChatFormatting.YELLOW);
        };
        if (said == null || fps() <= 0) return said;
        var measured = Component.literal(fps() + " / ").append(Component.translatable("options.framerate", FarConfig.get().targetFps));
        if (costMillis() >= 0) {
            measured.append("\n").append(Component.translatable(KEY + "cost", Profile.millis(costMillis() * 1e6),
                    Profile.millis(frameMillis() * 1e6)));
        }
        return measured.append("\n").append(said);
    }

    /** For the game tests: the frame rate the game would have at each step; null for its own again. */
    public static void pretend(@Nullable IntUnaryOperator framesAtStep) {
        pretended = framesAtStep;
        clock = System.nanoTime();
    }
}
