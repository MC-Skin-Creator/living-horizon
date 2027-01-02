package fr.clixmods.livinghorizon.render;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.debug.Benchmark;
import fr.clixmods.livinghorizon.ui.SideOptionsScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.function.IntUnaryOperator;

/**
 * Target FPS ({@link FarConfig#targetFpsOn}): how far and how many are drawn right now, from the player's
 * settings, up while the game holds the frame rate they asked for and down while it does not
 * ({@link FrameTarget}). Everything drawn far away asks here for them ({@link AdjustedSettings} says which),
 * and never reads the settings' own fields, which are never written: off, the player's are used again.
 */
public final class TargetFps {
    /** The game's own limit from there on: none. */
    private static final int NO_LIMIT = 260;
    private static final String KEY = "livinghorizon.options.targetFps.";

    private static final FrameTarget TARGET = new FrameTarget();
    /** What stands in for the settings; null while they are all as the player chose them. */
    private static @Nullable AdjustedSettings adjusted;
    /** Where it can go, from the player's settings, when last looked at: it starts from those, and again once they change (a preset). */
    private static AdjustedSettings.@Nullable Ends ends;
    private static @Nullable ClientLevel level;
    private static int refresh, refreshIn;
    /** For the game tests: the frame rate at each step, instead of this machine's, and its clock. */
    private static @Nullable IntUnaryOperator pretended;
    private static long clock;

    private TargetFps() {
    }

    /** What stands in for the settings right now; null while the player's own are used. */
    private static @Nullable AdjustedSettings now(FarConfig config) {
        // Off, the player's own at once, the frame after not waited for.
        return config.targetFpsOn ? adjusted : null;
    }

    /** How many mobs, or other entities (which the target leaves alone), are drawn at once among {@code there}, the nearest ones. */
    public static int most(FarConfig config, boolean creature, int there) {
        AdjustedSettings now = now(config);
        if (now == null || !creature) return config.most(creature, there);
        return Math.max(0, Math.min(now.mobs(), there));
    }

    /** How many players who logged off are drawn at once. */
    public static int mostOffline(FarConfig config) {
        AdjustedSettings now = now(config);
        return now == null ? config.maxOfflinePlayers : now.offlinePlayers();
    }

    /** Blocks past which mobs are not drawn, 0 for no limit. */
    public static int mobDistance(FarConfig config) {
        AdjustedSettings now = now(config);
        return now == null ? config.mobMaxDistance : now.mobDistance();
    }

    /** The same for boats, vehicles and mannequins. */
    public static int entityDistance(FarConfig config) {
        AdjustedSettings now = now(config);
        return now == null ? config.entityMaxDistance : now.entityDistance();
    }

    /** The same for players. */
    public static int playerDistance(FarConfig config) {
        AdjustedSettings now = now(config);
        return now == null ? config.playerMaxDistance : now.playerDistance();
    }

    public static int birdDensity(FarConfig config) {
        AdjustedSettings now = now(config);
        return now == null ? config.birdDensity : now.birdDensity();
    }

    public static int birdDistance(FarConfig config) {
        AdjustedSettings now = now(config);
        return now == null ? config.birdMaxDistance : now.birdDistance();
    }

    /** What the setting of this name ({@link FarConfig}'s field) is right now, as its field holds it; null while it is the player's. */
    public static @Nullable Integer now(String setting) {
        FarConfig config = FarConfig.get();
        AdjustedSettings now = now(config);
        return now == null || !AdjustedSettings.follows(config, setting) ? null : now.named(setting);
    }

    /** Where the settings are next to the player's: yellow below, green above. */
    public static ChatFormatting colour() {
        return step() < 0 ? ChatFormatting.GREEN : ChatFormatting.YELLOW;
    }

    /** The same for the setting of this name alone, which the most allowed may hold under the player's while others are above. */
    public static ChatFormatting colour(String setting) {
        FarConfig config = FarConfig.get();
        AdjustedSettings now = now(config);
        return now != null && AdjustedSettings.follows(setting) && under(now.named(setting), AdjustedSettings.own(config).named(setting),
                setting.endsWith("MaxDistance")) ? ChatFormatting.YELLOW : colour();
    }

    /** With {@code endless}, 0 is no limit. */
    private static boolean under(int now, int own, boolean endless) {
        if (endless && now <= 0) return false;
        return endless && own <= 0 || now < own;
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

    /** How far down the settings are, to {@link FrameTarget#STEPS}, or up when negative. */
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
            ends = null;
            return;
        }
        AdjustedSettings.Ends allowed = AdjustedSettings.Ends.of(config);
        if (!allowed.equals(ends)) TARGET.restart(allowed.rises());
        ends = allowed;
        // Everything left out, or held where it is: nothing to aim with.
        int target = allowed.moves() ? config.targetFps : 0;
        boolean sameWorld = minecraft.level == level;
        level = minecraft.level;
        if (fake != null) {
            // Faster than time goes by: a game test does not wait minutes for the settings to come back.
            for (int i = 0; i < 30; i++) {
                clock += 1_000_000_000L / Math.max(1, fake.applyAsInt(TARGET.step()));
                TARGET.frame(clock, target, sameWorld, cost);
            }
        } else {
            TARGET.frame(System.nanoTime(), reachable(minecraft, target), sameWorld && playing(minecraft), cost);
        }
        // At step 0 too: the most allowed may be under the player's own.
        AdjustedSettings now = AdjustedSettings.of(config, TARGET.step());
        adjusted = TARGET.step() == 0 && now.equals(AdjustedSettings.own(config)) ? null : now;
    }

    /** Whether the frame rate is the one the player plays at. */
    private static boolean playing(Minecraft minecraft) {
        if (!minecraft.isWindowActive()) return false;
        // Paused by the mod's own settings: the world is drawn all the same behind them, and the player watches.
        if (minecraft.isPaused() && !(minecraft.screen instanceof SideOptionsScreen)) return false;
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
        AdjustedSettings now = now(FarConfig.get());
        Component said = switch (state()) {
            case OFF -> null;
            case FULL -> now == null ? Component.translatable(KEY + "full").withStyle(ChatFormatting.GREEN) : numbers(now);
            case ELSEWHERE -> Component.translatable(KEY + "elsewhere").withStyle(ChatFormatting.GOLD);
            case LOWERED, RAISED -> now == null ? null : numbers(now);
        };
        if (said == null || fps() <= 0) return said;
        var measured = Component.literal(fps() + " / ").append(Component.translatable("options.framerate", FarConfig.get().targetFps));
        if (costMillis() >= 0) {
            measured.append("\n").append(Component.translatable(KEY + "cost", Profile.millis(costMillis() * 1e6),
                    Profile.millis(frameMillis() * 1e6)));
        }
        return measured.append("\n").append(said);
    }

    private static Component numbers(AdjustedSettings now) {
        return Component.translatable(KEY + (step() < 0 ? "raised" : "lowered"), now.mobs() >= FarConfig.UNLIMITED_MOBS ? "∞" : now.mobs(),
                now.mobDistance() <= 0 ? "∞" : now.mobDistance(), now.birdDensity()).withStyle(colour());
    }

    /** For the game tests: the frame rate the game would have at each step; null for its own again. */
    public static void pretend(@Nullable IntUnaryOperator framesAtStep) {
        pretended = framesAtStep;
        clock = System.nanoTime();
    }
}
