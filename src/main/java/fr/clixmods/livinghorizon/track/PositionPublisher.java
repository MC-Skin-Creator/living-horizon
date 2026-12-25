package fr.clixmods.livinghorizon.track;

import com.mojang.authlib.properties.Property;
import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.ServerConfig;
import fr.clixmods.livinghorizon.compat.mob.mod.MinecraftComesAliveLook;
import fr.clixmods.livinghorizon.platform.Network;
import fr.clixmods.livinghorizon.platform.Platform;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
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
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.LongSupplier;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * What a server with the mod tells the clients with the mod, so that they draw every player
 * at any distance, as they look and on what they ride, and the remembered mobs past what the
 * server sends them ({@link PositionsMessage}, received by {@link SharedPositions}).
 *
 * <p>Run by {@code MinecraftServerMixin} on every server: a dedicated one, and the one inside the
 * game of a player alone in their world or hosting it on LAN, whose own game reads it back like
 * any other. It touches nothing of the client, so a dedicated server can load it. A client
 * without the mod is sent nothing.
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
 * the world's {@code playerdata} the first time, which run on the game's IO pool.
 */
public final class PositionPublisher {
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
    /** Players sent with how they look and what they ride, the nearest first; the others are known by their position. */
    private static final int MAX_LOOKS = 64;
    /** Publications between two reads of a mob's saved data: thirty seconds. */
    private static final int MOB_READ_EVERY = 150;
    /** Mobs whose saved data is read per publication, those never read first: 80 a second, never all at once. */
    private static final int READS_PER_RUN = 16;
    /** Past this, what a mob wears is left out. */
    private static final int MAX_EXTRA = 4000;
    /** What a mob's look takes from its saved data besides its kind and variant: what it wears. */
    private static final List<String> EXTRA_KEYS = List.of("equipment", "ArmorItems", "HandItems", "body_armor_item",
            "SaddleItem", "Saddle", "ArmorItem", "DecorItem", "ChestedHorse", "Sheared");
    /** Publications between two saves of the file, when something changed: a minute. */
    private static final int SAVE_EVERY = 300;
    /** The file in the world's folder. */
    static final String FILE = "livinghorizon-positions.dat";
    private static final Map<String, Integer> KINDS = new HashMap<>();
    private static final Logger LOGGER = LoggerFactory.getLogger("Living Horizon");
    private static final Map<MinecraftServer, PositionPublisher> PUBLISHERS = new WeakHashMap<>();

    static {
        for (int i = 0; i < MobKinds.TYPES.size(); i++) {
            if (MobKinds.shared(MobKinds.TYPES.get(i))) KINDS.put(MobKinds.TYPES.get(i), i + 1);
        }
    }

    /** The publisher of a server, made the first time it is asked for. */
    public static synchronized PositionPublisher of(MinecraftServer server) {
        return PUBLISHERS.computeIfAbsent(server, PositionPublisher::new);
    }

    /** The publisher of a server, if it has one. */
    public static synchronized @Nullable PositionPublisher existing(MinecraftServer server) {
        return PUBLISHERS.get(server);
    }

    private final MinecraftServer server;
    /** Every player who ever played here, online or not, by name; those offline with their look and mount. */
    private final Map<String, PositionsMessage.Player> players = new LinkedHashMap<>();
    /** How each player online looks, by name, read every second. */
    private final Map<String, PositionsMessage.Look> looks = new HashMap<>();
    /** The id of each player seen online, by name: their look with MCA is read by it as they log off. */
    private final Map<String, UUID> ids = new HashMap<>();
    /** What each player online rides alone, by name: the server takes it away with them when they log off. */
    private final Map<String, PositionsMessage.Mount> riding = new HashMap<>();
    /** Which mount {@link #riding} saved, by name: it is saved again when it changes, and every few seconds. */
    private final Map<String, UUID> ridden = new HashMap<>();
    /** Every remembered mob, the one seen longest ago first. */
    private final RememberedMobs mobs = new RememberedMobs();
    /** What each player sent the mobs square by square has of them, by id. */
    private final Map<UUID, SquareSync> squareSyncs = new HashMap<>();
    /** What was last read of each mob's saved data. */
    private final Map<UUID, Read> reads = new HashMap<>();
    /** The animals of the chunks not generated yet, from the seed: shared with the mobs, never saved. */
    private final SeedMobs seeded = new SeedMobs();
    /** Each kind of entity's number, 0 for those not shared: worked out once, not at every entity of every refresh. */
    private final Map<EntityType<?>, Integer> kinds = new IdentityHashMap<>();
    /** Mobs never read: shared once their saved data is, a few at each publication. */
    private final LinkedHashMap<UUID, Entity> unread = new LinkedHashMap<>();
    /** Mobs whose saved data is due to be read again, after those never read. */
    private final LinkedHashMap<UUID, Entity> due = new LinkedHashMap<>();
    /** The players the world saved before the mod, read on the IO pool, taken in once read. */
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
    private boolean dirty;
    private boolean told;
    private int runs;
    /** The publication of the last refresh of the mobs. */
    private int refreshed = -REFRESH_GAP;

    private record Read(int variant, @Nullable String extra, int at) {
    }

    private PositionPublisher(MinecraftServer server) {
        this.server = server;
        this.settings = new ServerConfig.Watched(Platform.configDir().resolve(ServerConfig.FILE));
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
    private boolean due(ServerPlayer player) {
        return PublishPhase.due(runs, player.getUUID(), FULL_EVERY);
    }

    /** The bytes sent. */
    private long publish() {
        if (!server.isRunning()) return 0;
        // Settings changed: everyone is sent everything again, as they now say.
        if (runs % FULL_EVERY == 0 && settings.refresh()) greeted = new HashSet<>();
        ServerConfig config = settings.get();
        if (!loaded) load(config);
        takeImported(false);
        tell();
        List<PositionsMessage.Player> placed = offered;
        if (placed != null) {
            offered = null;
            testPlayers(placed);
        }
        ShareRules rules = new ShareRules(config, this::teamOf);
        List<ServerPlayer> online = server.getPlayerList().getPlayers();
        update(online, config);
        // A player who just joined is sent the mobs as they are now, not as they were a few seconds ago;
        // one due for everything, as they were a second ago at most.
        // A player sent squares is sent what changed every second: the mobs are looked at as often.
        boolean joined = false, due = false, squares = false;
        for (ServerPlayer player : online) {
            if (!Network.canSend(player)) continue;
            joined |= !greeted.contains(player.getUUID());
            due |= due(player);
            squares |= Network.canSendSquares(player);
        }
        boolean refreshing = joined || (due || squares) && runs - refreshed >= REFRESH_GAP;
        if (refreshing) {
            refreshed = runs;
            timed(Profile.Section.PUBLISH_MOBS, this::refreshMobs);
            timed(Profile.Section.PUBLISH_FORESEE, () -> foresee(online, config, rules));
        }
        timed(Profile.Section.PUBLISH_MOBS, this::readSome);

        long[] sentBytes = {0};
        timed(Profile.Section.PUBLISH_SEND, () -> sentBytes[0] = send(online, config, rules, refreshing));
        if (++runs % SAVE_EVERY == 0 && dirty) saveLater();
        return sentBytes[0];
    }

    /**
     * The messages of this publication, to every player online with the mod; answers the bytes
     * sent. {@code refreshed}: the mobs were just looked at, and what changed goes to those sent squares.
     */
    private long send(List<ServerPlayer> online, ServerConfig config, ShareRules rules, boolean refreshed) {
        long sentBytes = 0;
        Set<UUID> sent = new HashSet<>();
        List<PositionsMessage.Player> shown = onlinePlayers();
        byte[] plain = null;
        byte[] seed = null;
        for (ServerPlayer player : online) {
            if (!Network.canSend(player)) continue;
            sent.add(player.getUUID());
            ShareRules.Viewer viewer = viewer(player);
            boolean joined = !greeted.contains(player.getUUID());
            boolean everything = due(player) || joined;
            // A client that reads squares is sent the mobs that changed, every second; an older one all of them every few.
            SquareSync squares = Network.canSendSquares(player)
                    ? squareSyncs.computeIfAbsent(player.getUUID(), id -> new SquareSync()) : null;
            if (squares != null && joined) squares.reset();
            if (everything) {
                // Every few seconds, and at once to a player who just joined: everything.
                byte[] everyone = PositionsMessage.players(withLooks(rules.online(shown, viewer), player));
                List<byte[]> offline = PositionsMessage.offline(
                        withLooks(rules.offline(offlinePlayers(), viewer), player), config.offlineInTabList);
                sentBytes += everyone.length;
                Network.send(player, everyone);
                for (byte[] part : offline) {
                    sentBytes += part.length;
                    Network.send(player, part);
                }
                if (squares != null) {
                    squares.seeds(viewer.dimension(), rules.mobs(viewer.dimension()) ? seedsAround(player, config) : List.of());
                } else {
                    byte[] around = rules.mobs(viewer.dimension()) ? mobsAround(player, config)
                            : PositionsMessage.mobs(noMobs(player));
                    sentBytes += around.length;
                    Network.send(player, around);
                }
                if (seed == null) seed = PositionsMessage.seed(seed(config, rules));
                sentBytes += seed.length;
                Network.send(player, seed);
            } else if (rules.sameForAll()) {
                if (plain == null) plain = PositionsMessage.players(rules.online(shown, null));
                sentBytes += plain.length;
                Network.send(player, plain);
            } else {
                byte[] own = PositionsMessage.players(rules.online(shown, viewer));
                sentBytes += own.length;
                Network.send(player, own);
            }
            if (squares != null && (refreshed || everything)) {
                String dimension = viewer.dimension();
                byte[] changed = rules.mobs(dimension)
                        ? squares.next(mobs, dimension, player.getX(), player.getZ(), MOB_RANGE)
                        : squares.none(dimension);
                if (changed != null) {
                    sentBytes += changed.length;
                    Network.sendSquares(player, changed);
                }
            }
        }
        greeted = sent;
        squareSyncs.keySet().retainAll(sent);
        // The changes every player sent squares has been sent are not needed any more.
        long upTo = mobs.clock();
        for (SquareSync squares : squareSyncs.values()) upTo = Math.min(upTo, squares.upTo());
        mobs.forgetChanges(upTo);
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

    private void tell() {
        if (told) return;
        if (server.isDedicatedServer()) {
            LOGGER.info("Living Horizon: sharing the positions of this server with the players who have the mod");
            told = true;
        } else if (server.isPublished()) {
            LOGGER.info("Living Horizon: sharing the positions of this LAN world with the players who join with the mod");
            told = true;
        }
    }

    private void update(List<ServerPlayer> online, ServerConfig config) {
        Set<String> names = new HashSet<>();
        hidden.clear();
        for (ServerPlayer player : online) {
            String name = player.getScoreboardName();
            names.add(name);
            ids.put(name, player.getUUID());
            // Left as they were last seen, online or not: they log off from there.
            if (config.hideSpectators && player.isSpectator() || config.hideInvisible && player.isInvisible()) {
                hidden.add(name);
                continue;
            }
            Entity vehicle = player.getVehicle();
            PositionsMessage.Mount mount = vehicle != null ? mountOf(player, name) : null;
            if (mount != null) {
                riding.put(name, mount);
            } else {
                riding.remove(name);
                ridden.remove(name);
            }
            if (runs % LOOK_EVERY == 0 || !looks.containsKey(name)) looks.put(name, lookOf(player));
            // What they ride, whatever it is: a client that remembers it (a mob shared, a plane it
            // met) draws it under them, and never on its own again.
            Entity root = player.getRootVehicle();
            UUID published = root != player ? root.getUUID() : null;
            // Gliding with an elytra: their pitch too, which tilts the body along the flight.
            boolean gliding = player.isFallFlying();
            players.put(name, new PositionsMessage.Player(name, player.getX(), player.getY(), player.getZ(),
                    player.getYRot(), SharedPositions.dimensionId(player.level().dimension()), true,
                    vehicle != null, published, null, null, 0, false, gliding, gliding ? player.getXRot() : 0f));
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
        // How MCA draws them, which it tells the clients while they are online only.
        UUID id = ids.get(player.name());
        if (look != null && id != null && MinecraftComesAliveLook.present()) look = look.withMca(MinecraftComesAliveLook.of(server, id));
        return new PositionsMessage.Player(player.name(), player.x(), player.y(), player.z(), player.yaw(),
                player.dimension(), false, mount != null, null, mount, look, System.currentTimeMillis(), false);
    }

    private static PositionsMessage.Look lookOf(ServerPlayer player) {
        Property skin = null;
        for (Property property : Profiles.properties(player.getGameProfile()).get("textures")) {
            skin = property;
            break;
        }
        return new PositionsMessage.Look(skin == null ? null : Profiles.value(skin), skin == null ? null : Profiles.signature(skin),
                Gear.of(player, player.level().registryAccess()));
    }

    /**
     * What {@code player} rides, as it would rest under them once they log off; null when they
     * share it with another player (the server leaves it to them), or it cannot be saved.
     */
    private PositionsMessage.@Nullable Mount mountOf(ServerPlayer player, String name) {
        Entity root = player.getRootVehicle();
        for (Entity passenger : root.getIndirectPassengers()) {
            if (passenger instanceof Player other && other != player) return null;
        }
        PositionsMessage.Mount last = riding.get(name);
        String nbt;
        if (last != null && root.getUUID().equals(ridden.get(name)) && !due(player)) {
            nbt = last.nbt();
        } else {
            try {
                nbt = EntityNbt.save(root, root.level()).toString();
            } catch (RuntimeException e) {
                return null;
            }
            if (nbt.getBytes(StandardCharsets.UTF_8).length > PositionsMessage.Mount.MAX_NBT) return null;
            ridden.put(name, root.getUUID());
        }
        Vec3 seat = player.position().subtract(root.position()).yRot((float) Math.toRadians(root.getYRot()));
        // The body, not the head: a rider looking aside still sits facing the way of their mount.
        return new PositionsMessage.Mount(EntityType.getKey(root.getType()).toString(), nbt, seat.x, seat.y, seat.z,
                root.getYRot(), player.yBodyRot - root.getYRot());
    }

    /** The players online, but those left out right now. */
    private List<PositionsMessage.Player> onlinePlayers() {
        List<PositionsMessage.Player> now = new ArrayList<>();
        for (PositionsMessage.Player player : players.values()) {
            if (player.online() && !hidden.contains(player.name())) now.add(player);
        }
        return now;
    }

    private ShareRules.Viewer viewer(ServerPlayer player) {
        String name = player.getScoreboardName();
        return new ShareRules.Viewer(name, SharedPositions.dimensionId(player.level().dimension()), player.getX(),
                player.getZ(), teamOf(name));
    }

    /** The name of a player's team, online or not; null when they have none. */
    private @Nullable String teamOf(String name) {
        PlayerTeam team = server.getScoreboard().getPlayersTeam(name);
        return team == null ? null : team.getName();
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
    private List<PositionsMessage.Player> withLooks(List<PositionsMessage.Player> list, ServerPlayer to) {
        List<PositionsMessage.Player> nearest = PlayerLists.nearest(list,
                SharedPositions.dimensionId(to.level().dimension()), to.getX(), to.getZ(), MAX_LOOKS);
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
        for (ServerLevel level : server.getAllLevels()) {
            String dimension = SharedPositions.dimensionId(level.dimension());
            for (Entity entity : level.getAllEntities()) {
                if (entity.isRemoved()) continue;
                int kind = kindOf(entity.getType());
                if (kind == 0) continue;
                UUID id = entity.getUUID();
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
                mobs.putLast(read != null ? mob(entity, kind, dimension, read.variant(), read.extra())
                        : mob(entity, kind, dimension, known.variant(), known.extra()));
                dirty = true;
            }
            // Its chunk is loaded and it is not there: dead, despawned, or gone through a portal.
            mobs.removeIf(dimension, mob -> !seen.contains(mob.id()) && level.areEntitiesLoaded(chunk(mob.x(), mob.z())));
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
    private int readFrom(LinkedHashMap<UUID, Entity> queue, int budget, boolean fresh) {
        Iterator<Entity> waiting = queue.values().iterator();
        while (budget > 0 && waiting.hasNext()) {
            Entity entity = waiting.next();
            waiting.remove();
            UUID id = entity.getUUID();
            // Gone since, or forgotten since (a mount taken away by a player who logged off).
            if (entity.isRemoved() || !(entity.level() instanceof ServerLevel level) || (!fresh && !mobs.containsKey(id))) continue;
            budget--;
            Read read = read(entity, level, EntityType.getKey(entity.getType()).toString());
            reads.put(id, read);
            // A mob read again keeps its place; one read for the first time comes last, as just seen.
            mobs.put(mob(entity, kindOf(entity.getType()), SharedPositions.dimensionId(level.dimension()),
                    read.variant(), read.extra()));
            dirty = true;
        }
        return budget;
    }

    /** Forgets the mobs seen longest ago past the owner's {@code maxSharedMobs}, which bounds the file too. */
    private void trimMobs() {
        mobs.trim(settings.get().maxSharedMobs);
        reads.keySet().retainAll(mobs.keySet());
    }

    private static PositionsMessage.Mob mob(Entity entity, int kind, String dimension, int variant, @Nullable String extra) {
        boolean baby = entity instanceof LivingEntity living && living.isBaby();
        return new PositionsMessage.Mob(entity.getUUID(), entity.getX(), entity.getY(), entity.getZ(), kind, dimension,
                baby, variant, extra);
    }

    /** The number {@link PositionsMessage} gives this kind of entity, 0 when it is not shared. */
    private int kindOf(EntityType<?> type) {
        return kinds.computeIfAbsent(type, t -> KINDS.getOrDefault(EntityType.getKey(t).toString(), 0));
    }

    /** A mob's variant, and what it wears, from its saved data. */
    private Read read(Entity entity, ServerLevel level, String type) {
        CompoundTag tag;
        try {
            tag = EntityNbt.save(entity, level);
        } catch (RuntimeException e) {
            return new Read(0, null, runs);
        }
        String field = MobKinds.variantField(type);
        int variant = field != null ? number(tag, field) & 2047 : 0;
        CompoundTag kept = new CompoundTag();
        for (String key : EXTRA_KEYS) {
            Tag value = tag.get(key);
            if (value != null) kept.put(key, value.copy());
        }
        String extra = kept.isEmpty() ? null : kept.toString();
        return new Read(variant, extra != null && extra.length() <= MAX_EXTRA ? extra : null, runs);
    }

    /**
     * The message of the mobs within {@link #MOB_RANGE} of a player, the remembered ones and the
     * seed's: only the squares of the grid near them are looked at, the nearest first.
     */
    private byte[] mobsAround(ServerPlayer player, ServerConfig config) {
        String dimension = SharedPositions.dimensionId(player.level().dimension());
        return PositionsMessage.mobs(dimension, player.getX(), player.getZ(), MOB_RANGE,
                mobs.around(dimension, player.getX(), player.getZ(), MOB_RANGE, seedsAround(player, config)));
    }

    /** The animals foreseen from the seed round a player, when the owner shares them. */
    private List<PositionsMessage.Mob> seedsAround(ServerPlayer player, ServerConfig config) {
        List<PositionsMessage.Mob> seeds = new ArrayList<>();
        if (config.seedMobs) {
            seeded.addAround((ServerLevel) player.level(), player.getX(), player.getZ(), config.seedMobRange, seeds);
        }
        return seeds;
    }

    /**
     * The world's seed, when the owner shares it ({@code shareSeed}), with the dimensions whose
     * generator a client can build again: the game's own, where mobs are shared.
     */
    private PositionsMessage.Seed seed(ServerConfig config, ShareRules rules) {
        if (!config.shareSeed || !config.seedMobs) return PositionsMessage.Seed.NONE;
        List<PositionsMessage.SeedGround> grounds = new ArrayList<>();
        long seed = 0;
        for (ServerLevel level : server.getAllLevels()) {
            String dimension = SharedPositions.dimensionId(level.dimension());
            if (!rules.mobs(dimension)) continue;
            String[] keys;
            try {
                keys = SeedDraws.vanillaKeys(level);
            } catch (RuntimeException e) {
                keys = null;
            }
            if (keys == null) continue;
            grounds.add(new PositionsMessage.SeedGround(dimension, keys[0], keys[1]));
            seed = level.getSeed();
        }
        return grounds.isEmpty() ? PositionsMessage.Seed.NONE : new PositionsMessage.Seed(seed, grounds);
    }

    /** The animals of the chunks not generated yet, worked out around the players they are shared with. */
    private void foresee(List<ServerPlayer> online, ServerConfig config, ShareRules rules) {
        List<ServerPlayer> viewers = new ArrayList<>();
        if (config.seedMobs) {
            for (ServerPlayer player : online) {
                if (Network.canSend(player) && rules.mobs(SharedPositions.dimensionId(player.level().dimension()))) {
                    viewers.add(player);
                }
            }
        }
        seeded.update(server, viewers, config.seedMobRange);
    }

    /** No mobs, in a circle that covers nothing: the client keeps the mobs it remembers. */
    private static PositionsMessage.Mobs noMobs(ServerPlayer player) {
        return new PositionsMessage.Mobs(List.of(), SharedPositions.dimensionId(player.level().dimension()),
                player.getX(), player.getZ(), -1);
    }

    // --- The file ------------------------------------------------------------------------

    private Path file() {
        return server.getWorldPath(LevelResource.ROOT).resolve(FILE);
    }

    private void load(ServerConfig config) {
        loaded = true;
        if (readFile()) return;
        // The first share in this world, or a file that did not read or is older: the players the
        // world saved before the mod saw them log off, read off the server's thread.
        Path folder = server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
        Path world = server.getWorldPath(LevelResource.ROOT);
        boolean leaveOutSpectators = config.hideSpectators;
        imported = CompletableFuture.supplyAsync(() -> WorldPlayers.read(folder, world, leaveOutSpectators), Util.ioPool());
    }

    /** Adds the players {@link WorldPlayers} read, logged off where they were, once read; {@code wait} for them at the stop. */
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
        if (MinecraftComesAliveLook.present()) dressWithMca();
    }

    /**
     * Gives the players who logged off before this version, or before MCA was installed, their
     * look with MCA, found by the ids the server keeps beside the world.
     */
    private void dressWithMca() {
        Map<String, UUID> byName = new HashMap<>();
        for (Map.Entry<UUID, String> known : WorldPlayers.names(server.getWorldPath(LevelResource.ROOT)).entrySet()) {
            byName.put(known.getValue(), known.getKey());
        }
        for (Map.Entry<String, PositionsMessage.Player> entry : players.entrySet()) {
            PositionsMessage.Player player = entry.getValue();
            UUID id = byName.get(player.name());
            if (player.online() || id == null || player.look() != null && player.look().mca() != null) continue;
            String mca = MinecraftComesAliveLook.of(server, id);
            if (mca == null) continue;
            PositionsMessage.Look look = player.look() != null ? player.look() : new PositionsMessage.Look(null, null, List.of());
            entry.setValue(player.full(player.mount(), look.withMca(mca)));
            dirty = true;
        }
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
            for (PositionsMessage.Mob mob : saved.mobs()) mobs.put(mob);
            // An older file may have left players out (version 2 those in a dimension of a mod): playerdata names them.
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
        saving = saving.exceptionally(error -> null).thenRunAsync(() -> write(file, kept, keptMobs), Util.ioPool());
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

    // ChunkPos became a record in 26.1, its packed form a method of its own.
    static long chunk(double x, double z) {
        ChunkPos pos = new ChunkPos((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
        //? if >=26.1 {
        /*return pos.pack();
        *///?} else {
        return pos.toLong();
        //?}
    }

    private static int number(CompoundTag tag, String key) {
        //? if >=1.21.5 {
        return tag.getIntOr(key, 0);
        //?} else {
        /*return tag.getInt(key);
        *///?}
    }
}
