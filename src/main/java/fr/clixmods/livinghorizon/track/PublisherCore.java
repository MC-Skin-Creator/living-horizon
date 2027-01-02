package fr.clixmods.livinghorizon.track;

import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.ServerConfig;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * What a server shares with the clients with the mod and keeps between its runs, whatever runs it:
 * the mod's own server ({@link PositionPublisher}) and the server plugins ({@code plugins/}).
 * Plain Java, no type of the game's: each of them hands in its players {@code P} and entities
 * {@code E} through a {@link Server}, which reads them from the world, and this decides what is sent
 * to whom and when, what is remembered, and what the file of the world keeps
 * ({@link PositionsMessage}).
 *
 * <p>It keeps the last position of every player who logged off, with how they looked and the
 * mount they took away with them, and of the mobs in chunks no longer loaded, in a file of the
 * world ({@link #FILE}), so that a player who joins later sees them too. A mob is forgotten when
 * its chunk is loaded and it is not there any more.
 *
 * <p>What it shares, and with whom, follows the owner's settings ({@link ServerConfig},
 * {@link ShareRules}), read again a few seconds after the file changes.
 *
 * <p>Everything here runs on the server's thread, but writing the file every minute and reading
 * the world's saved players the first time, which run on {@link Server#io()}.
 */
public final class PublisherCore<P, E> {
    /** Ticks between two publications of the players. */
    public static final int PERIOD = 4;
    /**
     * Publications between two of everything else (looks, mounts, offline players, mobs): five
     * seconds. Each player is sent it at a publication of their own ({@link PublishPhase}).
     */
    private static final int FULL_EVERY = 25;
    /** Publications between two refreshes of the mobs at the least, whoever is due: a second. */
    private static final int REFRESH_GAP = 5;
    /** Publications between two reads of what an online player wears: a second. */
    private static final int LOOK_EVERY = 5;
    /** How far around a player the mobs sent to them reach, in blocks. */
    private static final double MOB_RANGE = 2048;
    /** Bounds the file and the messages; the mobs seen longest ago go first. */
    private static final int MAX_MOBS = 4000;
    /** Players sent with how they look and what they ride, the nearest first; the others are known by their position. */
    private static final int MAX_LOOKS = 64;
    /** Publications between two reads of a mob's saved data: thirty seconds. */
    private static final int MOB_READ_EVERY = 150;
    /** Mobs whose saved data is read per publication, those never read first: 80 a second, never all at once. */
    private static final int READS_PER_RUN = 16;
    /** Past this, what a mob wears is left out. */
    private static final int MAX_EXTRA = 4000;
    /** What a mob's look takes from its saved data besides its kind and variant: what it wears. */
    public static final List<String> EXTRA_KEYS = List.of("equipment", "ArmorItems", "HandItems", "body_armor_item",
            "SaddleItem", "Saddle", "ArmorItem", "DecorItem", "ChestedHorse", "Sheared");
    /** Publications between two saves of the file, when something changed: a minute. */
    private static final int SAVE_EVERY = 300;
    /** The file in the world's folder. */
    public static final String FILE = "livinghorizon-positions.dat";
    /**
     * The name of the world ({@link PositionsMessage#WORLD}), made once at random and kept beside
     * {@link #FILE}: a copy of the world keeps it, another world gets its own.
     */
    public static final String WORLD_FILE = "livinghorizon-world.txt";
    private static final Logger LOGGER = LoggerFactory.getLogger("Living Horizon");

    /**
     * The world, as a server reads it: a mod's server from the game's classes, a plugin from its
     * platform's API. Called on the server's thread, but {@link #importPlayers()}'s answer, run on
     * {@link #io()}.
     */
    public interface Server<P, E> {
        /** False while it starts or stops: nothing is sent. */
        boolean running();

        /** Says once in the console that it shares, when it does; true once said. */
        boolean tell();

        /** The settings file. */
        Path settingsFile();

        /** The folder of the world, where {@link #FILE} is kept. */
        Path worldFolder();

        /** Where the file is written and the world's players read, off the server's thread. */
        Executor io();

        /**
         * The players the world saved before this one saw them, logged off where they were, read
         * on {@link #io()}; null when it cannot read them.
         */
        @Nullable Supplier<List<PositionsMessage.Player>> importPlayers(boolean leaveOutSpectators);

        /** Once the imported players are taken in: a chance to give them more (their look with a mod). */
        default void imported(PublisherCore<P, E> core) {
        }

        /** How a player who just logged off looks with a mod that tells the clients while they are online only. */
        default PositionsMessage.Look lookOnLeaving(UUID id, PositionsMessage.Look look) {
            return look;
        }

        // --- Players ---------------------------------------------------------------------

        List<P> online();

        UUID id(P player);

        /** The name the scoreboard knows them by. */
        String name(P player);

        /** Whether they have the mod: they are sent nothing otherwise. */
        boolean canSend(P player);

        void send(P player, byte[] message);

        boolean spectator(P player);

        boolean invisible(P player);

        /** Dead and not respawned yet: still online, and a client would draw them standing where they fell. */
        default boolean dead(P player) {
            return false;
        }

        /** Whether the game shows this player the locator bar where they are (its game rule, from 1.21.6). */
        default boolean locatorBar(P player) {
            return true;
        }

        /**
         * Where they are now, online: position, yaw, dimension, whether they ride, the id of what
         * they ride at the bottom, gliding and pitch. No mount nor look: those come apart.
         */
        PositionsMessage.Player position(P player);

        /** How they look now: their skin and what they wear. */
        PositionsMessage.Look look(P player);

        /**
         * What they ride, as it would rest under them once they log off, apart from its saved data;
         * null when they ride nothing, or share it with another player (the server leaves it to them).
         */
        @Nullable Ride ride(P player);

        /** The saved data of what they ride ({@link Ride#id()}); null when it cannot be saved. */
        @Nullable String saveRide(P player);

        /** The name of a player's team, online or not; null when they have none. */
        @Nullable String team(String name);

        // --- Mobs ------------------------------------------------------------------------

        /** The dimensions the server runs, by id. */
        List<String> dimensions();

        /** The entities loaded in a dimension: those not shared are passed over by {@link #kind}. */
        Iterable<E> entities(String dimension);

        /** The number {@link PositionsMessage} gives its kind, 0 for one not shared ({@link MobKinds}). */
        int kind(E entity);

        UUID entityId(E entity);

        /** The dimension it is in now; null once it is removed, or out of any. */
        @Nullable String dimensionOf(E entity);

        /** Whether the entities of the chunk at this place are loaded: a mob remembered there and not found is gone. */
        boolean entitiesLoaded(String dimension, double x, double z);

        /** A mob as shared now, where it stands, with its variant and what it wears. */
        PositionsMessage.Mob mob(E entity, int variant, @Nullable String extra);

        /**
         * Its variant and what it wears ({@link #EXTRA_KEYS}), from its saved data; null when it cannot
         * be saved, {@link Saved#LATER} when it is not read yet.
         */
        @Nullable Saved read(E entity);

        // --- From the seed ---------------------------------------------------------------

        /** The world's seed for the clients, or {@link PositionsMessage.Seed#NONE}. */
        default PositionsMessage.Seed seed(ServerConfig config, ShareRules rules) {
            return PositionsMessage.Seed.NONE;
        }

        /** Works out the mobs of unexplored land around those players, when the server can. */
        default void foresee(List<P> viewers, ServerConfig config) {
        }

        /** Adds those mobs around {@code player} to {@code around}. */
        default void addForeseen(P player, ServerConfig config, List<PositionsMessage.Mob> around) {
        }
    }

    /**
     * What a player rides at the bottom: its id and type, where the rider sits on it (the rider's
     * feet from the mount's, in the mount's frame), the way it faces, and the way the rider faces from it.
     */
    public record Ride(UUID id, String type, double seatX, double seatY, double seatZ, float yaw, float riderYaw) {
    }

    /** A mob's variant and what it wears, read from its saved data. */
    public record Saved(int variant, @Nullable String extra) {
        /**
         * Not read yet, by a server that reads saved data on another thread (Folia): asked again at
         * the next refresh, the mob left as it was meanwhile. Compared by identity.
         */
        public static final Saved LATER = new Saved(0, null);
    }

    private final Server<P, E> server;
    /** Every player who ever played here, online or not, by name; those offline with their look and mount. */
    private final Map<String, PositionsMessage.Player> players = new LinkedHashMap<>();
    /** How each player online looks, by name, read every second. */
    private final Map<String, PositionsMessage.Look> looks = new HashMap<>();
    /** The id of each player seen online, by name: their look with a mod is read by it as they log off. */
    private final Map<String, UUID> ids = new HashMap<>();
    /** What each player online rides alone, by name: the server takes it away with them when they log off. */
    private final Map<String, PositionsMessage.Mount> riding = new HashMap<>();
    /** Which mount {@link #riding} saved, by name: it is saved again when it changes, and every few seconds. */
    private final Map<String, UUID> ridden = new HashMap<>();
    /** Every remembered mob, the one seen longest ago first. */
    private final LinkedHashMap<UUID, PositionsMessage.Mob> mobs = new LinkedHashMap<>();
    /** What was last read of each mob's saved data. */
    private final Map<UUID, Read> reads = new HashMap<>();
    /** Mobs never read: shared once their saved data is, a few at each publication. */
    private final LinkedHashMap<UUID, E> unread = new LinkedHashMap<>();
    /** Mobs whose saved data is due to be read again, after those never read. */
    private final LinkedHashMap<UUID, E> due = new LinkedHashMap<>();
    /** The players the world saved before, read on the IO pool, taken in once read. */
    private @Nullable CompletableFuture<List<PositionsMessage.Player>> imported;
    /** The last file handed to the IO pool: the next one is written after it, and so is the one at the stop. */
    private CompletableFuture<Void> saving = CompletableFuture.completedFuture(null);
    /** Test players the host placed with the debug command: shared, never saved. */
    private Map<String, PositionsMessage.Player> tests = Map.of();
    /** Test players handed over by the host's game, not taken yet. */
    private volatile @Nullable List<PositionsMessage.Player> offered;
    /** The owner's settings, read again when their file changes. */
    private final ServerConfig.Watched settings;
    /** The players online left out right now, by name: in spectator mode or invisible. */
    private final Set<String> hidden = new HashSet<>();
    /** The players already sent everything: one who is not gets it all at once. */
    private Set<UUID> greeted = new HashSet<>();
    private boolean loaded;
    /** The message naming the world, read or made as the world is first shared. */
    private byte @Nullable [] world;
    private boolean dirty;
    private boolean told;
    private int runs;
    /** The publication of the last refresh of the mobs. */
    private int refreshed = -REFRESH_GAP;

    private record Read(int variant, @Nullable String extra, int at) {
    }

    public PublisherCore(Server<P, E> server) {
        this.server = server;
        this.settings = new ServerConfig.Watched(server.settingsFile());
    }

    /** One publication; call it every {@link #PERIOD} ticks. */
    public void run() {
        timed(Profile.Section.PUBLISH, this::publish);
    }

    /** Times a part of the publication; {@code work} answers the bytes it sent. */
    private static void timed(Profile.Section section, LongSupplier work) {
        long started = Profile.begin(section);
        long bytes = -1;
        try {
            bytes = work.getAsLong();
        } finally {
            Profile.end(section, started, bytes);
        }
    }

    private static void timed(Profile.Section section, Runnable work) {
        timed(section, () -> {
            work.run();
            return -1;
        });
    }

    /** Whether this publication is the one of {@code player}'s full update. */
    private boolean due(P player) {
        return PublishPhase.due(runs, server.id(player), FULL_EVERY);
    }

    /** The bytes sent. */
    private long publish() {
        if (!server.running()) return 0;
        // Settings changed: everyone is sent everything again, as they now say.
        if (runs % FULL_EVERY == 0 && settings.refresh()) greeted = new HashSet<>();
        ServerConfig config = settings.get();
        if (!loaded) load(config);
        takeImported(false);
        if (!told) told = server.tell();
        List<PositionsMessage.Player> placed = offered;
        if (placed != null) {
            offered = null;
            testPlayers(placed);
        }
        ShareRules rules = new ShareRules(config, server::team);
        List<P> online = server.online();
        update(online, config);
        // A player who just joined is sent the mobs as they are now, not as they were a few seconds ago;
        // one due for everything, as they were a second ago at most.
        boolean joined = false, due = false;
        for (P player : online) {
            if (!server.canSend(player)) continue;
            joined |= !greeted.contains(server.id(player));
            due |= due(player);
        }
        if (joined || due && runs - refreshed >= REFRESH_GAP) {
            refreshed = runs;
            timed(Profile.Section.PUBLISH_MOBS, this::refreshMobs);
            timed(Profile.Section.PUBLISH_FORESEE, () -> foresee(online, config, rules));
        }
        timed(Profile.Section.PUBLISH_MOBS, this::readSome);

        long[] sentBytes = {0};
        timed(Profile.Section.PUBLISH_SEND, () -> sentBytes[0] = send(online, config, rules));
        if (++runs % SAVE_EVERY == 0 && dirty) saveLater();
        return sentBytes[0];
    }

    /** The messages of this publication, to every player online with the mod; answers the bytes sent. */
    private long send(List<P> online, ServerConfig config, ShareRules rules) {
        long sentBytes = 0;
        Set<UUID> sent = new HashSet<>();
        List<PositionsMessage.Player> shown = onlinePlayers();
        byte[] plain = null;
        byte[] seed = null;
        for (P player : online) {
            if (!server.canSend(player)) continue;
            UUID id = server.id(player);
            sent.add(id);
            ShareRules.Viewer viewer = viewer(player);
            if (due(player) || !greeted.contains(id)) {
                // Every few seconds, and at once to a player who just joined: everything, which world first.
                byte[] named = world;
                if (named != null) {
                    sentBytes += named.length;
                    server.send(player, named);
                }
                byte[] everyone = PositionsMessage.players(withLooks(rules.online(shown, viewer), viewer));
                List<byte[]> offline = PositionsMessage.offline(
                        withLooks(rules.offline(offlinePlayers(), viewer), viewer), config.offlineInTabList,
                        config.offlineInLocatorBar && server.locatorBar(player));
                byte[] around = PositionsMessage.mobs(
                        rules.mobs(viewer.dimension()) ? mobsAround(player, viewer, config) : noMobs(viewer));
                sentBytes += everyone.length + around.length;
                server.send(player, everyone);
                for (byte[] part : offline) {
                    sentBytes += part.length;
                    server.send(player, part);
                }
                server.send(player, around);
                if (seed == null) seed = PositionsMessage.seed(server.seed(config, rules));
                sentBytes += seed.length;
                server.send(player, seed);
            } else if (rules.sameForAll()) {
                if (plain == null) plain = PositionsMessage.players(rules.online(shown, null));
                sentBytes += plain.length;
                server.send(player, plain);
            } else {
                byte[] own = PositionsMessage.players(rules.online(shown, viewer));
                sentBytes += own.length;
                server.send(player, own);
            }
        }
        greeted = sent;
        return sentBytes;
    }

    /**
     * The test players the host has placed now, from the host's game: taken at the next
     * publication, on the server's thread. Nothing is handed to the server's queue for it.
     */
    public void offerTestPlayers(List<PositionsMessage.Player> placed) {
        offered = List.copyOf(placed);
    }

    private void testPlayers(List<PositionsMessage.Player> placed) {
        Map<String, PositionsMessage.Player> now = new LinkedHashMap<>();
        for (PositionsMessage.Player player : placed) {
            if (!players.containsKey(player.name()) || !players.get(player.name()).online()) now.put(player.name(), player);
        }
        if (!now.equals(tests)) greeted = new HashSet<>();
        tests = now;
    }

    private void update(List<P> online, ServerConfig config) {
        Set<String> names = new HashSet<>();
        hidden.clear();
        for (P player : online) {
            String name = server.name(player);
            names.add(name);
            ids.put(name, server.id(player));
            // Left as they were last seen, online or not: they log off from there.
            // Dead, they are still online until they respawn, and a client drew them standing where they fell.
            if (server.dead(player) || config.hideSpectators && server.spectator(player)
                    || config.hideInvisible && server.invisible(player)) {
                hidden.add(name);
                continue;
            }
            PositionsMessage.Player now = server.position(player);
            PositionsMessage.Mount mount = now.riding() ? mountOf(player, name) : null;
            if (mount != null) {
                riding.put(name, mount);
            } else {
                riding.remove(name);
                ridden.remove(name);
            }
            if (runs % LOOK_EVERY == 0 || !looks.containsKey(name)) looks.put(name, server.look(player));
            players.put(name, now);
            dirty = true;
        }
        // Those who logged off stay where they were last, as they looked, on what they rode.
        for (Map.Entry<String, PositionsMessage.Player> entry : players.entrySet()) {
            PositionsMessage.Player player = entry.getValue();
            if (player.online() && !names.contains(entry.getKey())) entry.setValue(loggedOff(player));
        }
    }

    /** An online player as they are now, kept once they log off. */
    private PositionsMessage.Player loggedOff(PositionsMessage.Player player) {
        PositionsMessage.Mount mount = riding.remove(player.name());
        UUID taken = ridden.remove(player.name());
        // The server took the mount away with them: it rests under them now, no longer a mob of its own.
        if (mount != null && taken != null && mobs.remove(taken) != null) reads.remove(taken);
        PositionsMessage.Look look = looks.remove(player.name());
        UUID id = ids.get(player.name());
        if (look != null && id != null) look = server.lookOnLeaving(id, look);
        return new PositionsMessage.Player(player.name(), player.x(), player.y(), player.z(), player.yaw(),
                player.dimension(), false, mount != null, null, mount, look, System.currentTimeMillis(), false);
    }

    /**
     * What {@code player} rides, as it would rest under them once they log off; null when they
     * share it with another player (the server leaves it to them), or it cannot be saved.
     */
    private PositionsMessage.@Nullable Mount mountOf(P player, String name) {
        Ride ride = server.ride(player);
        if (ride == null) return null;
        PositionsMessage.Mount last = riding.get(name);
        String nbt;
        if (last != null && ride.id().equals(ridden.get(name)) && !due(player)) {
            nbt = last.nbt();
        } else {
            nbt = server.saveRide(player);
            if (nbt == null || nbt.getBytes(StandardCharsets.UTF_8).length > PositionsMessage.Mount.MAX_NBT) return null;
            ridden.put(name, ride.id());
        }
        return new PositionsMessage.Mount(ride.type(), nbt, ride.seatX(), ride.seatY(), ride.seatZ(), ride.yaw(),
                ride.riderYaw());
    }

    /** The players online, but those left out right now. */
    private List<PositionsMessage.Player> onlinePlayers() {
        List<PositionsMessage.Player> now = new ArrayList<>();
        for (PositionsMessage.Player player : players.values()) {
            if (player.online() && !hidden.contains(player.name())) now.add(player);
        }
        return now;
    }

    private ShareRules.Viewer viewer(P player) {
        String name = server.name(player);
        PositionsMessage.Player at = server.position(player);
        return new ShareRules.Viewer(name, at.dimension(), at.x(), at.z(), server.team(name));
    }

    /**
     * Every player who logged off, but those online again and left out, and the host's test
     * players. A client chooses how many it shows.
     */
    private List<PositionsMessage.Player> offlinePlayers() {
        List<PositionsMessage.Player> gone = new ArrayList<>();
        for (PositionsMessage.Player player : players.values()) {
            if (!player.online() && !tests.containsKey(player.name()) && !hidden.contains(player.name())) gone.add(player);
        }
        gone.addAll(tests.values());
        return gone;
    }

    /**
     * The players, the {@link #MAX_LOOKS} nearest {@code to} first, with how they look and what
     * they ride, then the others by their position alone, which keeps the message small on a big
     * server. Should the message still be too large, those at the end are by their position
     * alone (players online) or sent in a message after it (players who logged off).
     */
    private List<PositionsMessage.Player> withLooks(List<PositionsMessage.Player> list, ShareRules.Viewer to) {
        List<PositionsMessage.Player> nearest = PlayerLists.nearest(list, to.dimension(), to.x(), to.z(), MAX_LOOKS);
        Set<String> dressed = new HashSet<>();
        List<PositionsMessage.Player> sent = new ArrayList<>(list.size());
        for (PositionsMessage.Player player : nearest) {
            dressed.add(player.name());
            sent.add(player.online() ? player.full(riding.get(player.name()), looks.get(player.name())) : player);
        }
        for (PositionsMessage.Player player : list) {
            if (!dressed.contains(player.name())) sent.add(player.plain());
        }
        return sent;
    }

    /**
     * Where every mob is now. Its saved data is not read here but a few mobs at a time
     * ({@link #readSome}): a mob never read waits for it, one read before keeps what was read
     * (or what the file kept) until it is read again.
     */
    private void refreshMobs() {
        Set<UUID> seen = new HashSet<>();
        for (String dimension : server.dimensions()) {
            for (E entity : server.entities(dimension)) {
                if (server.kind(entity) == 0 || server.dimensionOf(entity) == null) continue;
                UUID id = server.entityId(entity);
                seen.add(id);
                Read read = reads.get(id);
                PositionsMessage.Mob known = mobs.get(id);
                if (read == null && known == null) {
                    unread.putIfAbsent(id, entity);
                    continue;
                }
                // Its saved data now and then only, each mob at its own time: what it wears seldom changes.
                if (read == null || runs - read.at() >= MOB_READ_EVERY + (id.hashCode() & 63)) due.putIfAbsent(id, entity);
                // Moved to the end: the mob seen longest ago comes first, and goes first.
                mobs.remove(id);
                mobs.put(id, read != null ? server.mob(entity, read.variant(), read.extra())
                        : server.mob(entity, known.variant(), known.extra()));
                dirty = true;
            }
            // Its chunk is loaded and it is not there: dead, despawned, or gone through a portal.
            mobs.values().removeIf(mob -> mob.dimension().equals(dimension) && !seen.contains(mob.id())
                    && server.entitiesLoaded(dimension, mob.x(), mob.z()));
        }
        trimMobs();
        unread.keySet().retainAll(seen);
        due.keySet().retainAll(mobs.keySet());
    }

    /** Reads the saved data of a few mobs, at every publication: those never read first, then those due again. */
    private void readSome() {
        int left = readFrom(unread, READS_PER_RUN, true);
        if (left > 0) readFrom(due, left, false);
        if (left < READS_PER_RUN) trimMobs();
    }

    /** Reads up to {@code budget} mobs of {@code queue}; what is left of the budget. */
    private int readFrom(LinkedHashMap<UUID, E> queue, int budget, boolean fresh) {
        Iterator<Map.Entry<UUID, E>> waiting = queue.entrySet().iterator();
        while (budget > 0 && waiting.hasNext()) {
            Map.Entry<UUID, E> next = waiting.next();
            waiting.remove();
            UUID id = next.getKey();
            E entity = next.getValue();
            // Gone since, or forgotten since (a mount taken away by a player who logged off).
            if (server.dimensionOf(entity) == null || (!fresh && !mobs.containsKey(id))) continue;
            Read read = read(entity);
            // Not read yet by its own thread: in the queue again at the next refresh.
            if (read == null) continue;
            budget--;
            reads.put(id, read);
            // A mob read again keeps its place; one read for the first time comes last, as just seen.
            mobs.put(id, server.mob(entity, read.variant(), read.extra()));
            dirty = true;
        }
        return budget;
    }

    private void trimMobs() {
        while (mobs.size() > MAX_MOBS) mobs.remove(mobs.keySet().iterator().next());
        reads.keySet().retainAll(mobs.keySet());
    }

    /** A mob's variant, and what it wears, from its saved data; null when the server has not read it yet. */
    private @Nullable Read read(E entity) {
        Saved saved;
        try {
            saved = server.read(entity);
        } catch (RuntimeException e) {
            saved = null;
        }
        if (saved == Saved.LATER) return null;
        if (saved == null) return new Read(0, null, runs);
        String extra = saved.extra();
        return new Read(saved.variant() & 2047, extra != null && extra.length() <= MAX_EXTRA ? extra : null, runs);
    }

    private PositionsMessage.Mobs mobsAround(P player, ShareRules.Viewer at, ServerConfig config) {
        PositionsMessage.Mobs around = new PositionsMessage.Mobs(new ArrayList<>(), at.dimension(), at.x(), at.z(),
                MOB_RANGE);
        for (PositionsMessage.Mob mob : mobs.values()) {
            if (around.covers(mob.dimension(), mob.x(), mob.z())) around.mobs().add(mob);
        }
        if (config.seedMobs) server.addForeseen(player, config, around.mobs());
        return around;
    }

    /** The animals of the chunks not generated yet, worked out around the players they are shared with. */
    private void foresee(List<P> online, ServerConfig config, ShareRules rules) {
        List<P> viewers = new ArrayList<>();
        if (config.seedMobs) {
            for (P player : online) {
                if (server.canSend(player) && rules.mobs(server.position(player).dimension())) viewers.add(player);
            }
        }
        server.foresee(viewers, config);
    }

    /** No mobs, in a circle that covers nothing: the client keeps the mobs it remembers. */
    private static PositionsMessage.Mobs noMobs(ShareRules.Viewer at) {
        return new PositionsMessage.Mobs(List.of(), at.dimension(), at.x(), at.z(), -1);
    }

    // --- What a server's adapter may read ------------------------------------------------

    /** Every player known, online or not, by name: for an adapter that gives them more ({@link Server#imported}). */
    public Map<String, PositionsMessage.Player> players() {
        return players;
    }

    /** Something was changed in {@link #players()}: saved with the next file. */
    public void changed() {
        dirty = true;
    }

    // --- The file ------------------------------------------------------------------------

    private Path file() {
        return server.worldFolder().resolve(FILE);
    }

    private void load(ServerConfig config) {
        loaded = true;
        world = PositionsMessage.world(worldName(server.worldFolder().resolve(WORLD_FILE)));
        if (readFile()) return;
        // The first share in this world, or a file that did not read or is older: the players the
        // world saved before saw them log off, read off the server's thread.
        Supplier<List<PositionsMessage.Player>> reader = server.importPlayers(config.hideSpectators);
        if (reader != null) imported = CompletableFuture.supplyAsync(reader, server.io());
    }

    /** Adds the players the world saved, logged off where they were, once read; {@code wait} for them at the stop. */
    private void takeImported(boolean wait) {
        CompletableFuture<List<PositionsMessage.Player>> pending = imported;
        if (pending == null || !wait && !pending.isDone()) return;
        imported = null;
        List<PositionsMessage.Player> read;
        try {
            read = pending.join();
        } catch (CompletionException e) {
            LOGGER.warn("Could not read the players of this world", e);
            return;
        }
        int found = 0;
        // One who came online since is known better already.
        for (PositionsMessage.Player player : read) {
            if (players.putIfAbsent(player.name(), player) == null) found++;
        }
        if (found > 0) {
            dirty = true;
            // Sent to everyone at the next publication, not at the next round a few seconds later.
            greeted = new HashSet<>();
            LOGGER.info("Living Horizon: {} players of this world shown where they logged off", found);
        }
        server.imported(this);
    }

    /**
     * The world's name, from its file, or made at random and written there. One that cannot be
     * written is used all the same, until the server stops: the next start names the world again.
     */
    static String worldName(Path file) {
        try {
            if (Files.isRegularFile(file)) {
                String read = Files.readString(file, StandardCharsets.UTF_8).strip();
                if (!read.isEmpty() && read.length() <= PositionsMessage.MAX_WORLD) return read;
            }
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not read the name of this world, named again", e);
        }
        String made = UUID.randomUUID().toString();
        try {
            Files.writeString(file, made + System.lineSeparator(), StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not save the name of this world", e);
        }
        return made;
    }

    /** Reads the file; whether it was there and read, at this file version or a newer one. */
    private boolean readFile() {
        Path file = file();
        if (!Files.isRegularFile(file)) return false;
        try {
            byte[] data = Files.readAllBytes(file);
            PositionsMessage.Saved saved = PositionsMessage.readSaved(data);
            if (saved == null) {
                // Kept aside, never written over: the next save starts a new file beside it.
                Path bad = file.resolveSibling(FILE + ".bad");
                Files.move(file, bad, StandardCopyOption.REPLACE_EXISTING);
                PositionsMessage.Format format = PositionsMessage.format(data);
                LOGGER.warn("Living Horizon: could not read the shared positions of this world ({}), kept the file as {}",
                        format == null || format.readableBy(PositionsMessage.FILE_VERSION) ? "damaged"
                                : "version " + format.version() + ", this one reads " + PositionsMessage.FILE_VERSION,
                        bad.getFileName());
                return false;
            }
            PositionsMessage.Format format = PositionsMessage.format(data);
            if (format != null && format.version() > PositionsMessage.FILE_VERSION) {
                // Saving it again leaves out what this version does not know: a copy first.
                Path copy = file.resolveSibling(FILE + ".v" + format.version());
                Files.copy(file, copy, StandardCopyOption.REPLACE_EXISTING);
                LOGGER.warn("Living Horizon: the shared positions of this world were saved by a newer version of the mod, "
                        + "kept a copy as {}", copy.getFileName());
            }
            // Whoever was online when it was saved logged off then.
            for (PositionsMessage.Player player : saved.players()) {
                players.put(player.name(), new PositionsMessage.Player(player.name(), player.x(), player.y(), player.z(),
                        player.yaw(), player.dimension(), false, player.mount() != null, null, player.mount(),
                        player.look(), player.lastSeen(), false));
            }
            for (PositionsMessage.Mob mob : saved.mobs()) mobs.put(mob.id(), mob);
            // An older file may have left players out (version 2 those in a dimension of a mod): the world's own save names them.
            return format == null || format.version() >= PositionsMessage.FILE_VERSION;
        } catch (IOException e) {
            LOGGER.warn("Could not read the shared positions of this world", e);
            return false;
        }
    }

    /**
     * Every minute, when something changed: the server's thread only copies the records, which
     * never change, and the IO pool encodes and writes them, one file after the other.
     */
    private void saveLater() {
        dirty = false;
        List<PositionsMessage.Player> kept = kept();
        List<PositionsMessage.Mob> keptMobs = new ArrayList<>(mobs.values());
        Path file = file();
        // After the last one, even should it have failed: a save refused once must not stop the next ones.
        saving = saving.exceptionally(error -> null).thenRunAsync(() -> write(file, kept, keptMobs), server.io());
    }

    /** Writes the file at once when the server stops, after the one the IO pool may be writing. */
    public void save() {
        if (!loaded) return;
        takeImported(true);
        saving.exceptionally(error -> null).join();
        if (!dirty) return;
        dirty = false;
        write(file(), kept(), new ArrayList<>(mobs.values()));
    }

    /** The players to save: those still online log off as they are now, on what they ride. */
    private List<PositionsMessage.Player> kept() {
        List<PositionsMessage.Player> kept = new ArrayList<>(players.size());
        for (PositionsMessage.Player player : players.values()) {
            kept.add(player.online()
                    ? new PositionsMessage.Player(player.name(), player.x(), player.y(), player.z(), player.yaw(),
                            player.dimension(), true, riding.containsKey(player.name()), null,
                            riding.get(player.name()), looks.get(player.name()), System.currentTimeMillis(), false)
                    : player);
        }
        return kept;
    }

    /** Into a temporary file moved over the file: a stop halfway leaves the last one whole. Never throws. */
    private static void write(Path file, List<PositionsMessage.Player> kept, List<PositionsMessage.Mob> keptMobs) {
        long started = Profile.begin(Profile.Section.SAVE_POSITIONS);
        long bytes = -1;
        try {
            Path written = file.resolveSibling(FILE + ".tmp");
            byte[] saved = PositionsMessage.saved(kept, keptMobs);
            bytes = saved.length;
            Files.write(written, saved);
            Files.move(written, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not save the shared positions of this world", e);
        } finally {
            Profile.end(Profile.Section.SAVE_POSITIONS, started, bytes);
        }
    }
}
