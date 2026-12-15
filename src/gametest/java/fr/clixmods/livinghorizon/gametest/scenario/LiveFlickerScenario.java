package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.LiveTiles;
import fr.clixmods.livinghorizon.render.impostor.LiveTrace;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Octahedral pictures under a shader pack as a player meets them ({@code run.sh liveflicker --shaders <pack>};
 * on 26.4, where they are drawn through live tiles): villagers and cows, a few walking, from just past
 * Simplification Distance to copies the server no longer sends, a crowd close by and mobs behind the
 * player. The camera walks towards them and back while strafing, sprints, turns round, and the crowd is
 * pictured large enough to fill the live texture; then every picture is made again, and the pack loaded again.
 *
 * <p>The server sends mobs to 120 blocks (75 %): within the game's entity distance it would draw them
 * itself and leaves them to the mod as pictures, past it the mod draws the mobs it is sent, and past 120
 * blocks their copies. Every frame each figure is traced ({@link LiveTrace}): drawn from its live tile,
 * as its model because its tile was not ready (and why), as nothing, or as the nearest frame. Logs, part
 * by part, the blinks by cause (a picture that turns into something else for a frame or a few, then
 * back) and saves the frames around the first blinks of each cause on screen, {@code liveflicker-<part>-
 * <n>-<cause>-<step>.png}, and ten frames in a row of each part whatever the trace saw, {@code liveflicker-<part>-
 * row-<step>.png}. Ends with a stay on the title screen longer than the live tiles keep a tile
 * nobody claims, and the world joined again.
 */
public final class LiveFlickerScenario implements Scenario {
    /** The field of view: a narrow one makes the figures as large as on a 1440p screen. */
    private static final int FOV = 30;
    /** Where the ground is, in the flat world. */
    private static final double GROUND = -60;
    /** Bursts of screenshots in all, and for one cause. */
    private static final int BURSTS = 24, BURSTS_PER_CAUSE = 2;
    /** Frames saved before and after the first frame of a blink. */
    private static final int BEFORE = 2, AFTER = 3;
    /** The step of each part from which frames in a row are kept, whatever the trace saw: to look at with one's own eyes. */
    private static final int ROW_FROM = 20;

    private final Ring ring = new Ring();
    private final Map<String, Integer> bursts = new HashMap<>();
    private int burstCount;
    private LiveTrace.@Nullable Change burst;
    private String part = "setup";
    private int step;

    @Override
    public String name() {
        return "liveflicker";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> {
            minecraft.options.fov().set(FOV);
            minecraft.options.bobView().set(false);
            Scene.hideGui(minecraft, true);
            LiveTrace.clear();
            LiveTrace.on = true;
        });
        Properties properties = new Properties();
        properties.setProperty("entity-broadcast-range-percentage", "75");
        properties.setProperty("view-distance", "12");
        properties.setProperty("simulation-distance", "10");
        // The server runs in step with frames slow under a pack: its watchdog would take it for hung.
        properties.setProperty("max-tick-time", "-1");
        List<String> totals = new ArrayList<>();
        try (TestDedicatedServerContext server = context.worldBuilder().setUseConsistentSettings(true).createServer(properties)) {
            server.runCommand("forceload add -80 -96 80 176");
            try (var connection = server.connect()) {
                context.waitTicks(40);
                server.runCommand("gamemode creative @a");
                server.runCommand("time set noon");
                server.runCommand("weather clear");
                server.runCommand(String.format(Locale.ROOT, "tp @a 0 %.1f -10 0 0", GROUND));
                context.waitTicks(20);
                summon(server);
                // Every mob met up close, so that those past the server's range are remembered: their copies.
                for (int z = -10; z <= 70; z += 10) {
                    server.runCommand(String.format(Locale.ROOT, "tp @a 0 %.1f %d 0 0", GROUND, z));
                    context.waitTicks(10);
                }
                for (int z = 70; z >= -10; z -= 10) {
                    server.runCommand(String.format(Locale.ROOT, "tp @a 0 %.1f %d 0 0", GROUND, z));
                    context.waitTicks(10);
                }
                context.runOnClient(minecraft -> {
                    minecraft.player.getAbilities().flying = true;
                    minecraft.player.onUpdateAbilities();
                });
                // The pictures baked, the copies built.
                for (int i = 0; i < 300; i += 20) {
                    place(context, 0, -10, 0);
                    context.waitTicks(20);
                }
                context.runOnClient(minecraft -> Scene.log(String.format(Locale.ROOT,
                        "liveflicker ready: live tiles %b, %d copies shown, %d tiles in use, mobs sent %d",
                        ImpostorAtlas.octahedralLive(), copies(), LiveTiles.used(), FarPlayerTracker.get().mobs().live().size())));
                Scene.screenshotFrame(context, this, "start");

                // Walking towards them and back, strafing.
                glide(context, 0, -10);
                begin(context, "walk");
                for (int step = 0; step < 200; step++) {
                    double t = step / 200.0;
                    double z = 7.5 - 17.5 * Math.cos(2 * Math.PI * t);
                    double x = 12 * Math.sin(2 * Math.PI * step / 50.0);
                    frame(context, x, z, 0);
                }
                end(context, totals);

                // Sprinting: the field of view widens by about 15 % over a few frames, and back.
                glide(context, 0, 0);
                begin(context, "sprint");
                for (int step = 0; step < 90; step++) {
                    int within = step % 30;
                    double widen = within < 15 ? Math.min(1, within / 5.0) : Math.max(0, 1 - (within - 15) / 5.0);
                    int fov = (int) Math.round(FOV * (1 + 0.15 * widen));
                    context.runOnClient(minecraft -> minecraft.options.fov().set(fov));
                    frame(context, 0, 0, 0);
                }
                context.runOnClient(minecraft -> minecraft.options.fov().set(FOV));
                end(context, totals);

                // The crowd close by pictured too, large: Simplification Distance down to 12 blocks.
                glide(context, 0, -5);
                Scene.configure(context, config -> config.impostorDistance = 12);
                begin(context, "crowd");
                for (int step = 0; step < 160; step++) {
                    double t = step / 160.0;
                    double z = 7.5 - 12.5 * Math.cos(2 * Math.PI * t);
                    double x = 8 * Math.sin(2 * Math.PI * step / 40.0);
                    frame(context, x, z, 0);
                }
                end(context, totals);
                Scene.configure(context, config -> config.impostorDistance = new FarConfig().impostorDistance);

                // Turning round: figures leave the view at one side and come back at the other.
                glide(context, 0, 0);
                begin(context, "turn");
                for (int step = 0; step <= 120; step++) {
                    frame(context, 0, 0, step * 3f);
                }
                end(context, totals);

                // Every picture made again, as a change of resource packs does: sheets re-placed while figures show them.
                glide(context, 0, -10);
                begin(context, "rebake");
                context.runOnClient(minecraft -> ImpostorAtlas.regenerate());
                for (int step = 0; step < 150; step++) {
                    double t = step / 150.0;
                    frame(context, 6 * Math.sin(2 * Math.PI * t), 7.5 - 17.5 * Math.cos(2 * Math.PI * t), 0);
                }
                end(context, totals);

                // The shader pack loaded again, as when its options change.
                glide(context, 0, 0);
                begin(context, "packreload");
                long reloaded = context.computeOnClient(minecraft -> {
                    reloadPack();
                    return LiveTrace.frame();
                });
                for (int step = 0; step < 80; step++) {
                    frame(context, 0, 0, 0);
                    // The frames after the reload kept, whatever the trace saw: the game's own models too.
                    if (step == Ring.SIZE - 1) {
                        ring.settle(context);
                        Scene.log("liveflicker packreload frames: " + ring.save(reloaded, reloaded + Ring.SIZE - 1, reloaded,
                                "liveflicker-packreload-reload"));
                    }
                }
                end(context, totals);

                for (String line : totals) Scene.log("liveflicker total " + line);
                context.runOnClient(minecraft -> {
                    LiveTrace.resetCounts();
                    Scene.log("liveflicker before the title screen: tiles in use " + LiveTiles.used() + ", failed "
                            + LiveTiles.failed());
                });
            }
            // On the title screen for longer than a tile nobody claims is kept (LiveSlots.KEEP frames).
            context.waitTicks(200);
            context.runOnClient(minecraft -> {
                for (String line : LiveTrace.report()) Scene.log("liveflicker title screen: " + line);
                Scene.log("liveflicker title screen: live tiles failed " + LiveTiles.failed() + ", in use " + LiveTiles.used()
                        + ", live " + ImpostorAtlas.octahedralLive());
            });
            try (var again = server.connect()) {
                context.waitTicks(60);
                Scene.screenshotFrame(context, this, "joined-again");
                context.runOnClient(minecraft -> Scene.log("liveflicker joined again: live tiles failed " + LiveTiles.failed()
                        + ", in use " + LiveTiles.used() + ", drawn last frame " + LiveTiles.drawnLastFrame()));
            }
        } finally {
            ring.settle(context);
            ring.delete();
            context.runOnClient(minecraft -> {
                LiveTrace.on = false;
                LiveTrace.clear();
                minecraft.options.fov().set(70);
                minecraft.options.bobView().set(true);
                Scene.hideGui(minecraft, false);
            });
        }
    }

    /**
     * The mobs: a field from 60 to 110 blocks ahead (left to the mod by the game, or sent past its
     * distance), a row past the server's range (copies), a crowd 35 to 40 blocks ahead, and a ring
     * behind and beside the player.
     */
    private static void summon(TestDedicatedServerContext server) {
        int n = 0;
        for (int z = 62; z <= 110; z += 16) {
            for (int x = -24; x <= 24; x += 12) {
                // A third of them walking.
                mob(server, n % 2 == 0 ? "villager" : "cow", x, z, n * 45f, n % 3 == 0);
                n++;
            }
        }
        for (int x = -16; x <= 16; x += 16) mob(server, "cow", x, 118, x * 4f, false);
        for (int z = 142; z <= 160; z += 18) {
            for (int x = -20; x <= 20; x += 13) mob(server, n++ % 2 == 0 ? "villager" : "cow", x, z, n * 30f, false);
        }
        for (int row = 0; row < 2; row++) {
            for (int x = -9; x <= 9; x += 2) mob(server, "villager", x, 34 + row * 5, 180f + x * 10f, false);
        }
        for (int i = 0; i < 10; i++) {
            double angle = Math.toRadians(100 + i * 160.0 / 9);
            mob(server, i % 2 == 0 ? "cow" : "villager", 55 * Math.sin(angle), -10 + 55 * Math.cos(angle), i * 36f, false);
        }
    }

    private static void mob(TestDedicatedServerContext server, String type, double x, double z, float yaw, boolean walks) {
        String still = walks ? "" : "NoAI:1b,";
        String villager = type.equals("villager")
                ? ",VillagerData:{profession:\"minecraft:farmer\",level:2,type:\"minecraft:plains\"}" : "";
        server.runCommand(String.format(Locale.ROOT, "summon %s %.1f %.1f %.1f {%sSilent:1b,PersistenceRequired:1b,Rotation:[%.0ff,0f]%s}",
                type, x, GROUND, z, still, yaw, villager));
    }

    /** Iris loads its shader pack again, through reflection: Iris is no dependency of the mod. */
    private static void reloadPack() {
        try {
            Class.forName("net.irisshaders.iris.Iris").getMethod("reload").invoke(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            Scene.log("liveflicker: no shader pack to reload: " + e);
        }
    }

    private static int copies() {
        int count = 0;
        for (MobMemory.Remembered mob : FarPlayerTracker.get().mobs().shown()) {
            if (mob.puppet() != null) count++;
        }
        return count;
    }

    /** The player where the camera is to be, on the client, as a player moving: the server follows. */
    private static void place(ClientGameTestContext context, double x, double z, float yaw) {
        context.runOnClient(minecraft -> {
            var player = minecraft.player;
            player.setPos(x, GROUND, z);
            player.setDeltaMovement(0, 0, 0);
            player.setYRot(yaw);
            player.yRotO = yaw;
            player.setYHeadRot(yaw);
            player.setXRot(2f);
            player.xRotO = 2f;
        });
    }

    /**
     * The player walked to where the next part starts, at most a block a frame, facing ahead: a longer
     * step is refused by the server ("moved too quickly"), which puts the player back.
     */
    private static void glide(ClientGameTestContext context, double x, double z) {
        double[] from = context.computeOnClient(minecraft -> new double[]{minecraft.player.getX(), minecraft.player.getZ()});
        int steps = (int) Math.ceil(Math.hypot(x - from[0], z - from[1]) / 0.8);
        for (int step = 1; step <= steps; step++) {
            double t = step / (double) steps;
            place(context, from[0] + (x - from[0]) * t, from[1] + (z - from[1]) * t, 0);
            context.waitTicks(1);
        }
        context.waitTicks(10);
    }

    private void begin(ClientGameTestContext context, String name) {
        part = name;
        step = 0;
        context.runOnClient(minecraft -> LiveTrace.resetCounts());
    }

    /** One frame of a part: the camera moved, the frame drawn and kept, a blink caught on screen. */
    private void frame(ClientGameTestContext context, double x, double z, float yaw) {
        place(context, x, z, yaw);
        context.waitTicks(1);
        long drawn = context.computeOnClient(minecraft -> {
            long last = LiveTrace.frame() - 1;
            ring.capture(minecraft, last);
            return last;
        });
        List<LiveTrace.Change> changes = context.computeOnClient(minecraft -> LiveTrace.changes());
        if (burst == null && burstCount < BURSTS) {
            for (LiveTrace.Change change : changes) {
                String cause = part + "-" + change.shown().name().toLowerCase(Locale.ROOT) + "-"
                        + change.cause().name().toLowerCase(Locale.ROOT);
                if (bursts.getOrDefault(cause, 0) >= BURSTS_PER_CAUSE) continue;
                bursts.merge(cause, 1, Integer::sum);
                burst = change;
                break;
            }
        }
        if (burst != null && drawn >= burst.frame() + AFTER) {
            LiveTrace.Change caught = burst;
            burst = null;
            int number = ++burstCount;
            String cause = caught.shown().name().toLowerCase(Locale.ROOT) + "-" + caught.cause().name().toLowerCase(Locale.ROOT);
            ring.settle(context);
            String saved = ring.save(caught.frame() - BEFORE, caught.frame() + AFTER, caught.frame(),
                    "liveflicker-" + part + "-" + number + "-" + cause);
            Scene.log(String.format(Locale.ROOT, "liveflicker burst %d (%s): frame %d, %s %s %s, at %.0f,%.0f, %.0f px; %s",
                    number, part, caught.frame(), caught.kind(), caught.id().toString().substring(0, 8), caught.caller(),
                    caught.x(), caught.y(), caught.pixels(), saved));
        }
        if (++step == ROW_FROM + Ring.SIZE) {
            ring.settle(context);
            Scene.log("liveflicker " + part + " frames in a row: "
                    + ring.save(drawn - Ring.SIZE + 1, drawn, drawn - Ring.SIZE + 1, "liveflicker-" + part + "-row"));
        }
    }

    private void end(ClientGameTestContext context, List<String> totals) {
        ring.settle(context);
        context.runOnClient(minecraft -> {
            List<String> report = LiveTrace.report();
            for (String line : report) Scene.log("liveflicker " + part + ": " + line);
            totals.add(part + ": " + report.get(report.size() - 3));
            totals.add(part + ": " + report.get(report.size() - 2));
            List<LiveTrace.Blink> blinks = LiveTrace.blinks();
            int shown = 0;
            for (LiveTrace.Blink blink : blinks) {
                if (!blink.onScreen() || shown >= 40) continue;
                Scene.log("liveflicker " + part + " blink " + blink.describe());
                shown++;
            }
            Scene.log("liveflicker " + part + ": " + blinks.size() + " blinks, " + shown + " on screen listed");
            List<String> spells = LiveTrace.spells();
            for (int i = 0; i < Math.min(30, spells.size()); i++) Scene.log("liveflicker " + part + " spell " + spells.get(i));
        });
    }

    /** The last frames drawn, kept as screenshots, a few at a time. */
    private static final class Ring {
        private static final int SIZE = 10;
        private final long[] frames = new long[SIZE];
        private final AtomicInteger pending = new AtomicInteger();

        Ring() {
            java.util.Arrays.fill(frames, -1);
        }

        private static Path folder() {
            return FabricLoader.getInstance().getGameDir().resolve("screenshots");
        }

        /** The frame just drawn, read back and written to its place in the ring. */
        void capture(Minecraft minecraft, long frame) {
            int slot = (int) Math.floorMod(frame, (long) SIZE);
            frames[slot] = -1;
            pending.incrementAndGet();
            Path path = folder().resolve("ring-" + slot + ".png");
            //? if >=1.21.5 {
            net.minecraft.client.Screenshot.takeScreenshot(minecraft.getMainRenderTarget(), image -> {
                try (image) {
                    Files.createDirectories(path.getParent());
                    image.writeToFile(path);
                    frames[slot] = frame;
                } catch (IOException e) {
                    Scene.log("liveflicker: could not keep frame " + frame + ": " + e);
                } finally {
                    pending.decrementAndGet();
                }
            });
            //?} else {
            /*// Read back at once before 1.21.5: the main target still holds the frame just drawn.
            try (com.mojang.blaze3d.platform.NativeImage image = net.minecraft.client.Screenshot.takeScreenshot(minecraft.getMainRenderTarget())) {
                Files.createDirectories(path.getParent());
                image.writeToFile(path);
                frames[slot] = frame;
            } catch (IOException e) {
                Scene.log("liveflicker: could not keep frame " + frame + ": " + e);
            } finally {
                pending.decrementAndGet();
            }
            *///?}
        }

        /** Waits for every frame asked for to be written. */
        void settle(ClientGameTestContext context) {
            for (int i = 0; i < 40 && pending.get() > 0; i++) context.waitTick();
        }

        /** The ring's own files gone: only the frames saved around a blink stay. */
        void delete() {
            for (int slot = 0; slot < SIZE; slot++) {
                try {
                    Files.deleteIfExists(folder().resolve("ring-" + slot + ".png"));
                } catch (IOException e) {
                    Scene.log("liveflicker: could not delete ring-" + slot + ".png: " + e);
                }
            }
        }

        /** The frames from {@code from} to {@code to} copied out under {@code name}; which. */
        String save(long from, long to, long first, String name) {
            StringBuilder saved = new StringBuilder();
            for (long frame = from; frame <= to; frame++) {
                int slot = (int) Math.floorMod(frame, (long) SIZE);
                if (frames[slot] != frame) continue;
                long at = frame - first;
                Path target = folder().resolve(name + "-" + (at < 0 ? "m" + -at : "p" + at) + "-f" + frame + ".png");
                try {
                    Files.copy(folder().resolve("ring-" + slot + ".png"), target, StandardCopyOption.REPLACE_EXISTING);
                    saved.append(saved.length() == 0 ? "" : " ").append(target.getFileName());
                } catch (IOException e) {
                    Scene.log("liveflicker: could not save frame " + frame + ": " + e);
                }
            }
            return saved.length() == 0 ? "no frame kept" : saved.toString();
        }
    }
}
