package fr.clixmods.livinghorizon.plugin;

import fr.clixmods.livinghorizon.track.PublisherCore;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.logging.Level;

/**
 * How the publications are timed, every {@link PublisherCore#PERIOD} ticks: on the server's main
 * thread on Paper and Spigot ({@link #bukkit}), on Folia's global thread from snapshots taken on
 * each player's own ({@code FoliaPublishing}, loaded by name: Paper's API alone has its schedulers).
 */
interface Publishing {
    /** Stops the publications and writes the world's file. */
    void stop();

    static Publishing start(Plugin plugin, BukkitServer server) {
        if (!Platforms.folia()) return bukkit(plugin, server);
        try {
            return (Publishing) Class.forName("fr.clixmods.livinghorizon.plugin.FoliaPublishing")
                    .getDeclaredConstructor(Plugin.class, BukkitServer.class).newInstance(plugin, server);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Folia's scheduling is missing from the plugin", e);
        }
    }

    /** On the main thread, as the mod does from {@code tickServer}. */
    static Publishing bukkit(Plugin plugin, BukkitServer server) {
        PublisherCore<Player, Entity> core = new PublisherCore<>(server);
        boolean[] failed = {false};
        BukkitTask task = plugin.getServer().getScheduler().runTaskTimer(plugin,
                () -> run(plugin, core, failed), 1, PublisherCore.PERIOD);
        return () -> {
            task.cancel();
            core.save();
        };
    }

    /** One publication; the first failure stops them, said once. */
    static void run(Plugin plugin, PublisherCore<?, ?> core, boolean[] failed) {
        if (failed[0]) return;
        try {
            core.run();
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "Could not share the positions of this server, giving up", e);
            failed[0] = true;
        }
    }
}
