package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.debug.BenchmarkWorld;
import fr.clixmods.livinghorizon.gametest.Rcon;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobKinds;
import fr.clixmods.livinghorizon.track.PositionsMessage;
import fr.clixmods.livinghorizon.track.PublisherCore;
import fr.clixmods.livinghorizon.track.SharedPositions;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * A Paper or Spigot server with the Living Horizon plugin ({@code plugins/paper}), not the mod: the client
 * with the mod joins it and gets what a modded server shares. The server is started here, from the
 * folder run.sh prepares ({@code --paper} or {@code --spigot}: the server's jar, the plugin, the settings), after a world
 * file is written in the mod's format with a player who logged off on a horse and a mob far away:
 * the plugin reads the mod's file. The client finds the server's sharing, itself where it stands,
 * the offline player with their mount and look, the far mob, and a saddled pig summoned near it;
 * it logs off on a horse, and the server keeps them so in the world's file once stopped.
 *
 * <p>Skipped without {@code -Plh.server}: the server's jar is not downloaded by the build, and
 * running it needs the Minecraft EULA accepted (run.sh's {@code --eula}).
 */
public final class PluginServerScenario implements Scenario {
    private static final int PORT = 25590, RCON_PORT = 25591, PROXY_PORT = 25577;
    private static final String PASSWORD = "livinghorizon";
    private static final UUID FAR_COW = UUID.fromString("7c9e6679-7425-40de-944b-e07fc1f90ae7");
    /** The name the plugin gave its world, as the client received it. */
    private static volatile String sharedWorld;

    @Override
    public String name() {
        return "pluginserver";
    }

    @Override
    public void run(ClientGameTestContext context) {
        String folder = System.getProperty("livinghorizon.server", "");
        if (folder.isBlank()) {
            Scene.log("pluginserver skipped: no server given (run.sh pluginserver --paper, or --spigot)");
            return;
        }
        String platform = System.getProperty("livinghorizon.serverPlatform", "paper");
        Path dir = Path.of(folder);
        try {
            if (!Files.readString(dir.resolve("eula.txt")).contains("eula=true")) throw new IOException("not accepted");
        } catch (IOException e) {
            throw new AssertionError("the Minecraft EULA is not accepted in " + dir + " (run.sh's --eula, with the user's consent)");
        }
        Process server = start(dir, platform);
        String proxyFolder = System.getProperty("livinghorizon.proxy", "");
        Process proxy = proxyFolder.isBlank() ? null : startProxy(Path.of(proxyFolder));
        try {
            play(context, proxy != null ? PROXY_PORT : PORT);
            stop(server);
            checkSaved(dir);
        } finally {
            server.destroy();
            if (proxy != null) proxy.destroy();
        }
    }

    /** The world's file, in the mod's format, and the server started on it. */
    private static Process start(Path dir, String platform) {
        try {
            Path world = dir.resolve("world");
            Files.createDirectories(world);
            PositionsMessage.Player ghost = new PositionsMessage.Player("Ghost", 40, -60, 40, 45f, "minecraft:overworld",
                    false, true, null, new PositionsMessage.Mount("minecraft:horse", "{Tame:1b,Variant:513}", 0, 0.85, 0,
                    45f, 0f), new PositionsMessage.Look(null, null,
                    List.of("", "", "", "", "", "{count:1,id:\"minecraft:iron_helmet\"}")), 1_760_000_000_000L, false);
            PositionsMessage.Mob cow = new PositionsMessage.Mob(FAR_COW, 600, -60, 600, MobKinds.kind("minecraft:cow"),
                    "minecraft:overworld", false, 0);
            Files.write(world.resolve("livinghorizon-positions.dat"), PositionsMessage.saved(List.of(ghost), List.of(cow)));
            Path log = dir.resolve("server.log");
            Process process = new ProcessBuilder(javaBinary(), "-Xmx2G", "-jar", "server.jar", "nogui")
                    .directory(dir.toFile()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
            // Stopped with the game whatever happens: a crashed run must not leave the port taken.
            Runtime.getRuntime().addShutdownHook(new Thread(process::destroyForcibly));
            long until = System.nanoTime() + TimeUnit.MINUTES.toNanos(8);
            while (!Files.exists(log) || !Files.readString(log).contains("Done (")) {
                if (!process.isAlive()) throw new AssertionError("the plugin server stopped as it started, see " + log);
                if (System.nanoTime() > until) throw new AssertionError("the plugin server did not start in 8 minutes, see " + log);
                Thread.sleep(1000);
            }
            String started = Files.readString(log);
            if (!started.contains("sharing the positions of this server")) {
                Thread.sleep(2000);
                started = Files.readString(log);
            }
            if (!started.contains("sharing the positions of this server")) {
                throw new AssertionError("the plugin does not say it shares, see " + log);
            }
            String says = platform.equals("spigot") ? "running on Spigot" : platform.equals("folia") ? "running on Folia" : null;
            if (says != null && !started.contains(says)) {
                throw new AssertionError("the plugin does not say it runs on " + platform + ", see " + log);
            }
            Scene.log("pluginserver " + platform + " started, the plugin shares");
            return process;
        } catch (IOException e) {
            throw new AssertionError("could not start the plugin server in " + dir, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }

    private static String javaBinary() {
        return Path.of(System.getProperty("java.home"), "bin", "java").toString();
    }

    /**
     * The proxy in front of the server (Velocity or BungeeCord, run.sh's {@code --proxy}), which the
     * client joins instead: what the plugin sends must reach the client through it.
     */
    private static Process startProxy(Path dir) {
        try {
            Path log = dir.resolve("proxy.log");
            // Velocity 4 asks for a newer Java than the game's: run.sh gives one.
            String java = System.getProperty("livinghorizon.proxyJava", javaBinary());
            Process process = new ProcessBuilder(java, "-Xmx512M", "-jar", "proxy.jar")
                    .directory(dir.toFile()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
            Runtime.getRuntime().addShutdownHook(new Thread(process::destroyForcibly));
            long until = System.nanoTime() + TimeUnit.MINUTES.toNanos(3);
            while (true) {
                String text = Files.exists(log) ? Files.readString(log) : "";
                if (text.contains("Done (") || text.contains("Listening on")) break;
                if (!process.isAlive()) throw new AssertionError("the proxy stopped as it started, see " + log);
                if (System.nanoTime() > until) throw new AssertionError("the proxy did not start in 3 minutes, see " + log);
                Thread.sleep(500);
            }
            Scene.log("pluginserver proxy " + dir.getFileName() + " started");
            return process;
        } catch (IOException e) {
            throw new AssertionError("could not start the proxy in " + dir, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }

    private void play(ClientGameTestContext context, int port) {
        String address = "localhost:" + port;
        context.runOnClient(minecraft -> ConnectScreen.startConnecting(minecraft.screen, minecraft,
                ServerAddress.parseString(address), new ServerData("Plugin server", address, ServerData.Type.OTHER), false, null));
        context.waitFor(minecraft -> minecraft.level != null && minecraft.player != null, 2400);
        String name = context.computeOnClient(minecraft -> minecraft.player.getScoreboardName());
        try (Rcon console = new Rcon(RCON_PORT, PASSWORD)) {
            console.run("tp " + name + " 20 -60 20 facing 40 -60 40");
            context.waitTicks(60);
            context.runOnClient(minecraft -> {
                FarPlayerTracker tracker = FarPlayerTracker.get();
                if (!tracker.sharing()) throw new AssertionError("the client does not find the plugin's sharing");
                SharedPositions shared = tracker.shared();
                SharedPositions.Report self = shared.read(name);
                if (self == null || Math.abs(self.x() - minecraft.player.getX()) > 1) {
                    throw new AssertionError("the player is not where they stand: " + self);
                }
                SharedPositions.Report ghost = shared.read("Ghost");
                if (ghost == null || ghost.lastSeen() == 0) throw new AssertionError("the offline player of the file is not shared: " + ghost);
                PositionsMessage.Mount mount = shared.mount("Ghost");
                if (mount == null || !mount.type().equals("minecraft:horse")) throw new AssertionError("Ghost's horse is not shared: " + mount);
                PositionsMessage.Look look = shared.look("Ghost");
                if (look == null || !look.gear().get(5).contains("iron_helmet")) throw new AssertionError("Ghost's look is not shared: " + look);
                if (shared.readMob(FAR_COW) == null) throw new AssertionError("the far cow of the file is not shared");
                // Behind a proxy every server has its address: the memory is kept under the world's name too.
                String world = shared.world();
                if (world == null) throw new AssertionError("the plugin does not name its world");
                String key = tracker.memoryKey();
                if (key == null || !key.endsWith("~" + world)) throw new AssertionError("the memory is not kept under the world: " + key);
                sharedWorld = world;
                Scene.log("pluginserver world " + world + ", memory " + key);
                Scene.log("pluginserver self x=" + self.x() + ", Ghost on " + mount.type() + ", far cow kept");
            });
            Scene.screenshot(context, this, "ghost");

            console.run("execute at " + name + " run summon pig ~5 ~ ~5 {NoAI:1b,Saddle:1b,equipment:{saddle:{id:\"minecraft:saddle\",count:1}}}");
            // Found at the next refresh (a second), shared once its saved data is read, then sent at the next round.
            context.waitTicks(220);
            context.runOnClient(minecraft -> {
                SharedPositions shared = FarPlayerTracker.get().shared();
                String saddled = shared.mobs().stream().map(shared::readMob)
                        .filter(mob -> mob != null && mob.extra() != null && mob.extra().contains("saddle"))
                        .map(SharedPositions.MobReport::extra).findFirst().orElse(null);
                if (saddled == null) throw new AssertionError("the saddled pig is not shared: " + shared.mobs().size() + " mobs");
                Scene.log("pluginserver pig shared with " + saddled);
            });

            console.run("tp " + name + " 30 -60 0");
            context.waitTicks(40);
            context.runOnClient(minecraft -> {
                SharedPositions.Report self = FarPlayerTracker.get().shared().read(name);
                if (self == null || Math.abs(self.x() - 30) > 1) throw new AssertionError("the player is not followed: " + self);
                Scene.log("pluginserver followed to x=" + self.x());
            });

            // Logging off on a horse: the server keeps it with their last position.
            console.run("execute at " + name + " run summon horse ~ ~ ~ {Tame:1b,NoAI:1b,Tags:[\"lh.mount\"]}");
            console.run("ride " + name + " mount @e[type=horse,tag=lh.mount,limit=1]");
            context.waitTicks(140);
            context.runOnClient(minecraft -> {
                if (FarPlayerTracker.get().warning() != null) {
                    throw new AssertionError("the chat was told " + FarPlayerTracker.get().warning() + " on a server with the plugin");
                }
            });
            context.runOnClient(BenchmarkWorld::leave);
            context.waitFor(minecraft -> minecraft.level == null, 1200);
            context.setScreen(TitleScreen::new);
            context.waitTicks(40);
            console.run("save-all");
            console.run("stop");
        } catch (IOException e) {
            throw new AssertionError("could not reach the plugin server's console", e);
        }
        Scene.log("pluginserver left, server stopping");
    }

    private static void stop(Process server) {
        try {
            if (!server.waitFor(2, TimeUnit.MINUTES)) throw new AssertionError("the plugin server did not stop");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }

    /** Stopped: what it kept is in the world's file, in the mod's format, for the players who join next time. */
    private static void checkSaved(Path dir) {
        try {
            byte[] data = Files.readAllBytes(dir.resolve("world").resolve("livinghorizon-positions.dat"));
            PositionsMessage.Saved saved = PositionsMessage.readSaved(data);
            if (saved == null) throw new AssertionError("the plugin's file does not read as the mod's");
            String names = saved.players().stream().map(player -> player.name() + (player.mount() != null
                    ? " on " + player.mount().type() : "")).toList().toString();
            boolean mounted = saved.players().stream().anyMatch(player -> !player.name().equals("Ghost")
                    && player.mount() != null && player.mount().type().equals("minecraft:horse"));
            if (!mounted) throw new AssertionError("the horse the player logged off on is not kept: " + names);
            Scene.log("pluginserver saved " + data.length + " bytes: " + names + ", " + saved.mobs().size() + " mobs");
            String kept = Files.readString(dir.resolve("world").resolve(PublisherCore.WORLD_FILE)).strip();
            if (!kept.equals(sharedWorld)) throw new AssertionError("the world's name is not kept: " + kept + ", sent " + sharedWorld);
        } catch (IOException e) {
            throw new AssertionError("could not read the plugin's file", e);
        }
    }
}
