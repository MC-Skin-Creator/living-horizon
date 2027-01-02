package fr.clixmods.trailer;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Function;

/**
 * Films the game. A take is played in the film's own time ({@link Clock}): before each frame the
 * clock goes on by one frame, the server does the tick that falls in it if any, the camera goes
 * where the shot has it at that very moment, and the picture drawn goes to ffmpeg. The film is the
 * same however fast the computer draws, and each of its frames is where it was meant to be.
 */
public final class Director implements ClientModInitializer {
    static final Logger LOG = LoggerFactory.getLogger("lh-director");
    /** Frames a second while nothing is filmed: the computer is its user's. */
    private static final int IDLE = 20;

    private static volatile Pose held, pose;
    private static volatile int width, height, limit = IDLE;
    private static volatile boolean hudHidden = true;
    private static volatile long serverWaitsUntil = Long.MIN_VALUE;
    private static volatile Rolling rolling;
    private static volatile CompletableFuture<java.awt.image.BufferedImage> still;

    private static final long TICK = TimeUnit.MILLISECONDS.toNanos(50);
    /** How often a frame is drawn again after the last thing in it that changed at once. */
    private static final int SETTLING = 3;
    /** The game's thread. */
    private static int settling;

    /** A take being filmed. */
    private static final class Rolling {
        final Take take;
        final CompletableFuture<JsonObject> done = new CompletableFuture<>();
        final int lead, frames;
        final long step, started = System.nanoTime();
        Capture capture;
        BufferedWriter notes;
        /** The clock as the take began: the lead's first moment. */
        volatile long began;
        int frame = -1, waited, waitedInAll;
        boolean again;
        double t;

        Rolling(Take take) {
            this.take = take;
            lead = (int) Math.round(take.lead() * take.fps());
            frames = (int) Math.round(take.seconds() * take.fps());
            step = Math.round(1e9 * take.speed() / take.fps());
        }
    }

    @Override
    public void onInitializeClient() {
        Remote.start(Integer.getInteger("lh.director.port", 0));
    }

    // What the hooks ask

    public static Pose pose() {
        return pose;
    }

    public static int width() {
        return width;
    }

    public static int height() {
        return height;
    }

    public static boolean hudHidden() {
        return hudHidden;
    }

    public static int framerateLimit() {
        return rolling != null ? 260 : limit;
    }

    /** The game's thread, before a frame. */
    public static void beforeFrame() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) return;
        Clock.install();
        Rolling now = rolling;
        if (now == null) {
            pose = held;
            if (held != null) follow(minecraft.player, held);
            return;
        }
        try {
            if (now.frame < 0) {
                Clock.roll();
                now.began = Clock.nanos();
                now.frame = 0;
                now.capture = new Capture(now.take);
                now.notes = Files.newBufferedWriter(now.take.file().resolveSibling(now.take.file().getFileName() + ".jsonl"));
            }
            if (now.again) {
                // The same moment once more: what was missing in it has had time to come.
                now.again = false;
            } else {
                Clock.advance(now.step);
                awaitServer(minecraft, now);
            }
            now.t = (now.frame - now.lead) / (double) now.take.fps();
            now.take.frame(minecraft, now.t);
            pose = now.take.pose(now.t);
            follow(minecraft.player, now.take.player(now.t));
        } catch (Throwable e) {
            cut(now, e);
        }
    }

    /** How near the camera starts to draw this frame: {@code game}, its own distance, unless the take says otherwise. */
    public static float near(float game) {
        Rolling now = rolling;
        return now == null || now.frame < 0 || Float.isNaN(now.take.near()) ? game : now.take.near();
    }

    /** The shaders' clock for the frame being drawn, or NaN where nothing sets it. */
    public static double shaderTime() {
        Rolling now = rolling;
        return now == null || now.frame < 0 ? Double.NaN : now.take.shaderTime() + now.lead / (double) now.take.fps() + now.t;
    }

    /**
     * The game's thread: a piece of the game's own terrain came in or went, or someone before the camera
     * changed their pose at once. The pack mixes a frame with those before it: it is drawn until it is itself.
     */
    public static void unsettled() {
        settling = SETTLING;
    }

    /** Whether the game's own terrain in view is all built, and drawn as it is. */
    private static boolean terrainWhole() {
        boolean settled = settling == 0;
        if (!settled) settling--;
        SodiumWorldRenderer renderer = SodiumWorldRenderer.instanceNullable();
        return settled && (renderer == null || renderer.isTerrainRenderComplete());
    }

    /** The player there: the game loads the chunks round them, and the mod looks from the camera. */
    private static void follow(LocalPlayer player, Pose at) {
        double feet = at.y() - player.getEyeHeight();
        player.snapTo(at.x(), feet, at.z(), (float) at.yaw(), (float) at.pitch());
        player.setDeltaMovement(Vec3.ZERO);
    }

    /** The server's ticks due by now are done, and what they sent is on its way. */
    private static void awaitServer(Minecraft minecraft, Rolling now) throws InterruptedException {
        MinecraftServer server = minecraft.getSingleplayerServer();
        if (server == null) return;
        long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (serverWaitsUntil <= Clock.nanos()) {
            LockSupport.unpark(server.getRunningThread());
            Thread.sleep(0, 200_000);
            if (System.nanoTime() > until) throw new IllegalStateException("the server does not answer");
        }
    }

    /** The server's thread, before each tick. */
    public static void serverTick(MinecraftServer server) {
        Rolling now = rolling;
        if (now == null || now.frame < 0) return;
        try {
            // By when it was due, not by how many there were: a server that was late does several at once.
            long due = server.getNextTickTime() - TICK;
            now.take.serverTick(server, (due - now.began) / 1e9 / now.take.speed() - now.take.lead());
        } catch (Throwable e) {
            LOG.error("The shot failed on the server", e);
            now.done.completeExceptionally(e);
        }
    }

    /** The server's thread: its tick is done, and it waits for the next. */
    public static void serverWaits(MinecraftServer server) {
        serverWaitsUntil = server.getNextTickTime();
    }

    /** The game's thread: the world is drawn, the interface not yet. */
    public static void worldDrawn() {
        Minecraft minecraft = Minecraft.getInstance();
        CompletableFuture<java.awt.image.BufferedImage> wanted = still;
        if (wanted != null && minecraft.level != null) {
            still = null;
            try {
                wanted.complete(Capture.picture(minecraft.gameRenderer.mainRenderTarget()));
            } catch (Throwable e) {
                wanted.completeExceptionally(e);
            }
        }
        Rolling now = rolling;
        if (now == null || now.frame < now.lead) return;
        if (now.waited < (now.frame == now.lead ? 50 : 1) * now.take.patience() && !terrainWhole()) {
            now.waited++;
            now.waitedInAll++;
            now.again = true;
            return;
        }
        now.waited = 0;
        try {
            now.capture.grab(minecraft.gameRenderer.mainRenderTarget());
            if (now.take.depth(now.frame - now.lead)) Depth.save(minecraft, now.take, now.frame - now.lead);
            note(minecraft, now);
        } catch (Throwable e) {
            cut(now, e);
        }
    }

    private static void note(Minecraft minecraft, Rolling now) throws IOException {
        JsonObject line = new JsonObject();
        line.addProperty("frame", now.frame - now.lead);
        Pose at = pose;
        line.add("pose", numbers(at.x(), at.y(), at.z(), at.yaw(), at.pitch(), at.roll(), at.fov()));
        float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Map<String, Vec3> marks = now.take.marks(minecraft, now.t, partial);
        if (!marks.isEmpty()) {
            JsonObject places = new JsonObject();
            marks.forEach((name, place) -> places.add(name, numbers(place.x, place.y, place.z)));
            line.add("marks", places);
        }
        now.notes.write(line + "\n");
    }

    private static JsonArray numbers(double... values) {
        JsonArray array = new JsonArray();
        for (double value : values) array.add(Math.round(value * 1e5) / 1e5);
        return array;
    }

    /** The game's thread: the frame is done. */
    public static void afterRender() {
        Rolling now = rolling;
        if (now != null && now.frame >= 0 && !now.again && (++now.frame >= now.lead + now.frames || now.done.isDone())) cut(now, null);
    }

    private static void cut(Rolling now, Throwable error) {
        held = pose;
        rolling = null;
        Clock.cut();
        WholeFrames.want(false);
        try {
            if (now.capture != null) now.capture.close();
            if (now.notes != null) now.notes.close();
        } catch (Throwable e) {
            if (error == null) error = e;
        }
        if (error != null) {
            LOG.error("The take failed", error);
            now.done.completeExceptionally(error);
            return;
        }
        JsonObject report = new JsonObject();
        double took = (System.nanoTime() - now.started) / 1e9;
        report.addProperty("file", now.take.file().toString());
        report.addProperty("frames", now.frames);
        report.addProperty("took", Math.round(took * 10) / 10.0);
        report.addProperty("fps", Math.round(10 * (now.frames + now.lead) / took) / 10.0);
        report.addProperty("drawnAgain", now.waitedInAll);
        report.addProperty("wholeFrames", WholeFrames.renderers());
        now.done.complete(report);
    }

    // What the scripts do

    /** Whether frames are drawn only once their terrain is all there: while filming, and just before. */
    public static void whole(boolean on) throws Exception {
        client(minecraft -> {
            WholeFrames.want(on);
            return null;
        });
    }

    /** Films a take; its report once done. Never on the game's thread. */
    public static JsonObject roll(Take take) throws Exception {
        size(take.width(), take.height());
        hold(take.pose(-take.lead()));
        whole(true);
        // Drawn at its size once before the first frame, on every buffer of the pack's.
        frames(3);
        Rolling next = new Rolling(take);
        rolling = next;
        return next.done.get(60, TimeUnit.MINUTES);
    }

    /** Holds the camera there while nothing is filmed; null gives it back to the player. */
    public static void hold(Pose at) {
        held = at;
    }

    /** The size the game draws at; 0 for its window's. */
    public static void size(int w, int h) {
        width = w;
        height = h;
    }

    /** Frames a second while nothing is filmed; 0 for the usual few. */
    public static void limit(int framesPerSecond) {
        limit = framesPerSecond <= 0 ? IDLE : framesPerSecond;
    }

    public static void hideHud(boolean hidden) {
        hudHidden = hidden;
    }

    /** The picture now on screen, without the interface, saved there. */
    public static Path still(Path file) throws Exception {
        CompletableFuture<java.awt.image.BufferedImage> wanted = new CompletableFuture<>();
        still = wanted;
        Capture.save(wanted.get(60, TimeUnit.SECONDS), file);
        return file;
    }

    /** Waits for as many frames to be drawn. */
    public static void frames(int count) throws Exception {
        for (int i = 0; i < count; i++) {
            CompletableFuture<Void> drawn = new CompletableFuture<>();
            Minecraft.getInstance().schedule(() -> drawn.complete(null));
            drawn.get(60, TimeUnit.SECONDS);
        }
    }

    /** Asked on the game's thread. */
    public static <T> T client(Function<Minecraft, T> what) throws Exception {
        Minecraft minecraft = Minecraft.getInstance();
        CompletableFuture<T> answer = new CompletableFuture<>();
        minecraft.execute(() -> {
            try {
                answer.complete(what.apply(minecraft));
            } catch (Throwable e) {
                answer.completeExceptionally(e);
            }
        });
        return answer.get(10, TimeUnit.MINUTES);
    }

    /** Asked on the server's thread. */
    public static <T> T server(Function<MinecraftServer, T> what) throws Exception {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null) throw new IllegalStateException("no world open");
        CompletableFuture<T> answer = new CompletableFuture<>();
        server.execute(() -> {
            try {
                answer.complete(what.apply(server));
            } catch (Throwable e) {
                answer.completeExceptionally(e);
            }
        });
        return answer.get(10, TimeUnit.MINUTES);
    }

    /** Runs a command as the player, wherever they are; what it answered. */
    public static List<String> command(String command) throws Exception {
        return server(server -> command(server, command));
    }

    /** The same, on the server's thread. */
    public static List<String> command(MinecraftServer server, String command) {
        List<String> said = new ArrayList<>();
        CommandSource heard = new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                said.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        CommandSourceStack source = server.createCommandSourceStack().withSource(heard);
        if (!players.isEmpty()) {
            ServerPlayer player = players.getFirst();
            source = source.withLevel(player.level()).withPosition(player.position()).withRotation(player.getRotationVector()).withEntity(player);
        }
        server.getCommands().performPrefixedCommand(source, command);
        return said;
    }

    static String json(Object value) {
        return new Gson().toJson(value);
    }
}
