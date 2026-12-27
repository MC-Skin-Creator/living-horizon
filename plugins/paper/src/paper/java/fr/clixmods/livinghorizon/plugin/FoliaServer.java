package fr.clixmods.livinghorizon.plugin;

import fr.clixmods.livinghorizon.ServerConfig;
import fr.clixmods.livinghorizon.track.PositionsMessage;
import fr.clixmods.livinghorizon.track.PublisherCore;
import fr.clixmods.livinghorizon.track.ShareRules;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

/**
 * A Folia server's world, as {@link PublisherCore} reads it. Folia has no main thread: each player
 * and each mob belongs to the thread of its region, and may be read only there. So every
 * publication each player's own thread takes a snapshot of them and of the mobs around them
 * ({@link #capture}, through {@link BukkitServer}'s own reading), and the core runs on Folia's global
 * thread from the last snapshots: one publication late, a fifth of a second.
 *
 * <p>The mobs shared are those around a player, within the simulation distance (the only ones Folia
 * keeps ticking); a mob's saved data is read on its own thread too, a few at each snapshot and again
 * every half minute, and until then the core waits for it ({@link PublisherCore.Saved#LATER}).
 */
final class FoliaServer implements PublisherCore.Server<FoliaServer.Gamer, FoliaServer.Mob> {
    /** Publications after which a snapshot is too old to be shared: a second. */
    private static final int STALE = 5;
    /** Publications between two reads of what a player wears, and of the mount they ride. */
    private static final int LOOK_EVERY = 5, RIDE_EVERY = 25;
    /** Publications between two reads of a mob's saved data. */
    private static final int READ_EVERY = 150;
    /** Mobs whose saved data a player's snapshot reads at most. */
    private static final int READS_PER_CAPTURE = 16;
    /** How far around a player its mobs are taken, at most. */
    private static final int MAX_RADIUS = 160;

    private final BukkitServer bukkit;
    private final Map<UUID, Gamer> gamers = new ConcurrentHashMap<>();
    private final Map<UUID, Mob> mobs = new ConcurrentHashMap<>();
    private final Map<UUID, Read> reads = new ConcurrentHashMap<>();
    /** Publications so far: the clock snapshots are dated by. */
    private volatile int now;

    /** A player as their own thread saw them. */
    record Gamer(Player player, UUID id, String name, boolean spectator, boolean invisible, boolean dead, boolean locatorBar,
                 PositionsMessage.Player position, PositionsMessage.Look look, PublisherCore.@Nullable Ride ride,
                 @Nullable String rideData, double radius, int at) {
    }

    /** A mob as its thread saw it, with its saved data. */
    record Mob(UUID id, int kind, String dimension, PositionsMessage.Mob at, PublisherCore.@Nullable Saved saved, int seen) {
    }

    private record Read(PublisherCore.@Nullable Saved saved, int at) {
    }

    FoliaServer(BukkitServer bukkit) {
        this.bukkit = bukkit;
    }

    /** Before a publication, on the global thread: each player online is asked for a snapshot on their own. */
    void beforePublication(Plugin plugin) {
        int tick = ++now;
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.getScheduler().run(plugin, task -> capture(player, tick), null);
        }
        gamers.values().removeIf(gamer -> tick - gamer.at() > STALE);
        mobs.values().removeIf(mob -> tick - mob.seen() > STALE);
    }

    /** On the player's own thread: them, and the mobs around them. */
    private void capture(Player player, int tick) {
        if (!player.isOnline()) return;
        Gamer last = gamers.get(player.getUniqueId());
        PositionsMessage.Player position = bukkit.position(player);
        PositionsMessage.Look look = last != null && tick % LOOK_EVERY != 0 ? last.look() : bukkit.look(player);
        PublisherCore.Ride ride = bukkit.ride(player);
        String rideData = null;
        if (ride != null) {
            boolean same = last != null && last.ride() != null && last.ride().id().equals(ride.id());
            rideData = same && tick % RIDE_EVERY != 0 ? last.rideData() : bukkit.saveRide(player);
        }
        double radius = Math.min(MAX_RADIUS, player.getWorld().getSimulationDistance() * 16.0);
        gamers.put(player.getUniqueId(), new Gamer(player, player.getUniqueId(), player.getName(),
                bukkit.spectator(player), bukkit.invisible(player), bukkit.dead(player), bukkit.locatorBar(player), position, look, ride, rideData, radius, tick));
        int budget = READS_PER_CAPTURE;
        for (Entity entity : player.getNearbyEntities(radius, radius, radius)) {
            int kind = bukkit.kind(entity);
            if (kind == 0 || !entity.isValid()) continue;
            UUID id = entity.getUniqueId();
            Read read = reads.get(id);
            if ((read == null || tick - read.at() >= READ_EVERY + (id.hashCode() & 63)) && budget > 0) {
                budget--;
                read = new Read(bukkit.read(entity), tick);
                reads.put(id, read);
            }
            PositionsMessage.Mob at = bukkit.mob(entity, 0, null);
            mobs.put(id, new Mob(id, kind, at.dimension(), at, read == null ? PublisherCore.Saved.LATER : read.saved(), tick));
        }
    }

    // --- The server ----------------------------------------------------------------------

    @Override
    public boolean running() {
        return !Bukkit.isStopping();
    }

    @Override
    public boolean tell() {
        return bukkit.tell();
    }

    @Override
    public Path settingsFile() {
        return bukkit.settingsFile();
    }

    @Override
    public Path worldFolder() {
        return bukkit.worldFolder();
    }

    @Override
    public Executor io() {
        return bukkit.io();
    }

    @Override
    public @Nullable Supplier<List<PositionsMessage.Player>> importPlayers(boolean leaveOutSpectators) {
        return bukkit.importPlayers(leaveOutSpectators);
    }

    // --- Players -------------------------------------------------------------------------

    @Override
    public List<Gamer> online() {
        return new ArrayList<>(gamers.values());
    }

    @Override
    public UUID id(Gamer player) {
        return player.id();
    }

    @Override
    public String name(Gamer player) {
        return player.name();
    }

    @Override
    public boolean canSend(Gamer player) {
        return bukkit.canSend(player.player());
    }

    @Override
    public void send(Gamer player, byte[] message) {
        bukkit.send(player.player(), message);
    }

    @Override
    public boolean spectator(Gamer player) {
        return player.spectator();
    }

    @Override
    public boolean invisible(Gamer player) {
        return player.invisible();
    }

    @Override
    public boolean dead(Gamer player) {
        return player.dead();
    }

    @Override
    public boolean locatorBar(Gamer player) {
        return player.locatorBar();
    }

    @Override
    public PositionsMessage.Player position(Gamer player) {
        return player.position();
    }

    @Override
    public PositionsMessage.Look look(Gamer player) {
        return player.look();
    }

    @Override
    public PublisherCore.@Nullable Ride ride(Gamer player) {
        return player.ride();
    }

    @Override
    public @Nullable String saveRide(Gamer player) {
        return player.rideData();
    }

    /** The game's teams are not shared on Folia, whose scoreboards are not there to read. */
    @Override
    public @Nullable String team(String name) {
        try {
            return bukkit.team(name);
        } catch (RuntimeException e) {
            return null;
        }
    }

    // --- Mobs ----------------------------------------------------------------------------

    @Override
    public List<String> dimensions() {
        return bukkit.dimensions();
    }

    @Override
    public Iterable<Mob> entities(String dimension) {
        List<Mob> found = new ArrayList<>();
        for (Mob mob : mobs.values()) if (mob.dimension().equals(dimension)) found.add(mob);
        return found;
    }

    @Override
    public int kind(Mob entity) {
        return entity.kind();
    }

    @Override
    public UUID entityId(Mob entity) {
        return entity.id();
    }

    @Override
    public @Nullable String dimensionOf(Mob entity) {
        return now - entity.seen() <= STALE ? entity.dimension() : null;
    }

    /**
     * Within a player's snapshot, a chunk away from its edge: every mob there was seen, so one
     * remembered there and missing is gone. Anywhere else, out of sight, kept.
     */
    @Override
    public boolean entitiesLoaded(String dimension, double x, double z) {
        for (Gamer gamer : gamers.values()) {
            PositionsMessage.Player at = gamer.position();
            double reach = gamer.radius() - 16;
            double dx = x - at.x(), dz = z - at.z();
            if (at.dimension().equals(dimension) && reach > 0 && dx * dx + dz * dz <= reach * reach) return true;
        }
        return false;
    }

    @Override
    public PositionsMessage.Mob mob(Mob entity, int variant, @Nullable String extra) {
        PositionsMessage.Mob at = entity.at();
        return new PositionsMessage.Mob(at.id(), at.x(), at.y(), at.z(), at.kind(), at.dimension(), at.baby(), variant, extra);
    }

    @Override
    public PublisherCore.@Nullable Saved read(Mob entity) {
        return entity.saved();
    }

    // --- From the seed -------------------------------------------------------------------

    @Override
    public PositionsMessage.Seed seed(ServerConfig config, ShareRules rules) {
        return bukkit.seed(config, rules);
    }
}
