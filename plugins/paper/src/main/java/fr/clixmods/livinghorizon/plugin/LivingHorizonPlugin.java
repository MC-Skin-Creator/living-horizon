package fr.clixmods.livinghorizon.plugin;

import fr.clixmods.livinghorizon.track.PublisherCore;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.event.player.PlayerUnregisterChannelEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Living Horizon on a Paper, Spigot or Folia server: shares the positions of the players and the remembered mobs
 * with the clients that have the mod, in the same bytes as a server with the mod
 * ({@link PublisherCore}, which the mod's own server runs too), so that such a client draws the
 * same as on a modded server. A client without the mod is sent nothing and plays as usual.
 *
 * <p>Runs every {@link PublisherCore#PERIOD} ticks ({@link Publishing}), as the mod does from
 * {@code tickServer}; writes the world's file off the server's threads, and once more as it stops.
 */
public final class LivingHorizonPlugin extends JavaPlugin implements Listener {
    private @Nullable BukkitServer server;
    private @Nullable ExecutorService io;
    private @Nullable Publishing publishing;

    @Override
    public void onEnable() {
        if (Platforms.folia()) {
            getLogger().info("Living Horizon: running on Folia, each player's region sharing what is around them");
        } else if (!Platforms.paper()) {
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
        getServer().getMessenger().registerOutgoingPluginChannel(this, Channel.ID);
        getServer().getPluginManager().registerEvents(this, this);
        // Started with players online (a reload): those whose client registered the channel already.
        for (Player player : getServer().getOnlinePlayers()) {
            if (player.getListeningPluginChannels().contains(Channel.ID)) server.listens(player, true);
        }
        publishing = Publishing.start(this, server);
    }

    @Override
    public void onDisable() {
        if (publishing != null) publishing.stop();
        publishing = null;
        if (io != null) {
            io.shutdown();
            try {
                io.awaitTermination(10, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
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
