package fr.clixmods.livinghorizon.plugin;

import fr.clixmods.livinghorizon.track.PublisherCore;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.event.player.PlayerUnregisterChannelEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.jspecify.annotations.Nullable;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Living Horizon on a Paper or Spigot server: shares the positions of the players and the remembered mobs
 * with the clients that have the mod, in the same bytes as a server with the mod
 * ({@link PublisherCore}, which the mod's own server runs too), so that such a client draws the
 * same as on a modded server. A client without the mod is sent nothing and plays as usual.
 *
 * <p>Runs on the server's thread every {@link PublisherCore#PERIOD} ticks, as the mod does from
 * {@code tickServer}; writes the world's file off it, and once more as the server stops.
 */
public final class LivingHorizonPlugin extends JavaPlugin implements Listener {
    private @Nullable PublisherCore<Player, Entity> core;
    private @Nullable BukkitServer server;
    private @Nullable ExecutorService io;
    private @Nullable BukkitTask task;
    private boolean failed;

    @Override
    public void onEnable() {
        if (!Platforms.paper()) {
            getLogger().info("Living Horizon: running on Spigot" + (SpigotData.sharesEntities() ? ""
                    : ", which gives no entity's data before 1.20.6: mobs are shared without their variant, and players"
                    + " who log off without their mount"));
        }
        io = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "Living Horizon IO");
            thread.setDaemon(true);
            return thread;
        });
        server = new BukkitServer(this, io);
        core = new PublisherCore<>(server);
        getServer().getMessenger().registerOutgoingPluginChannel(this, Channel.ID);
        getServer().getPluginManager().registerEvents(this, this);
        // Started with players online (a reload): those whose client registered the channel already.
        for (Player player : getServer().getOnlinePlayers()) {
            if (player.getListeningPluginChannels().contains(Channel.ID)) server.listens(player, true);
        }
        task = getServer().getScheduler().runTaskTimer(this, this::publish, 1, PublisherCore.PERIOD);
    }

    private void publish() {
        if (failed || core == null) return;
        try {
            core.run();
        } catch (RuntimeException e) {
            getLogger().log(java.util.logging.Level.WARNING, "Could not share the positions of this server, giving up", e);
            failed = true;
        }
    }

    @Override
    public void onDisable() {
        if (task != null) task.cancel();
        if (core != null) core.save();
        if (io != null) {
            io.shutdown();
            try {
                io.awaitTermination(10, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        core = null;
    }

    @EventHandler
    public void onRegister(PlayerRegisterChannelEvent event) {
        if (server != null && event.getChannel().equals(Channel.ID)) server.listens(event.getPlayer(), true);
    }

    @EventHandler
    public void onUnregister(PlayerUnregisterChannelEvent event) {
        if (server != null && event.getChannel().equals(Channel.ID)) server.listens(event.getPlayer(), false);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (server != null) server.listens(event.getPlayer(), false);
    }
}
