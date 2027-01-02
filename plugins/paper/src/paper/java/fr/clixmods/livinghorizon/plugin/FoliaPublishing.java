package fr.clixmods.livinghorizon.plugin;

import fr.clixmods.livinghorizon.track.PublisherCore;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.plugin.Plugin;

/**
 * The publications on Folia: on its global thread, every {@link PublisherCore#PERIOD} ticks, each
 * one after asking every player's thread for its snapshot ({@link FoliaServer}). Loaded on Folia only.
 */
final class FoliaPublishing implements Publishing {
    private final PublisherCore<FoliaServer.Gamer, FoliaServer.Mob> core;
    private final ScheduledTask task;
    private final boolean[] failed = {false};

    FoliaPublishing(Plugin plugin, BukkitServer bukkit) {
        FoliaServer server = new FoliaServer(bukkit);
        core = new PublisherCore<>(server);
        task = plugin.getServer().getGlobalRegionScheduler().runAtFixedRate(plugin, scheduled -> {
            server.beforePublication(plugin);
            Publishing.run(plugin, core, failed);
        }, 1, PublisherCore.PERIOD);
    }

    @Override
    public void stop() {
        task.cancel();
        core.save();
    }
}
