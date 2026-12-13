package fr.clixmods.livinghorizon.track;

import com.mojang.authlib.properties.Property;
import fr.clixmods.livinghorizon.ServerConfig;
import fr.clixmods.livinghorizon.compat.mob.mod.MinecraftComesAliveLook;
import fr.clixmods.livinghorizon.platform.Network;
import fr.clixmods.livinghorizon.platform.Platform;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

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
 * <p>What is sent, to whom and when, and what the world's file keeps, is decided by
 * {@link PublisherCore}, which the server plugins run too; this reads the game's world for it:
 * the players, the entities and their saved data, the seed, and the mods that change a look (MCA).
 *
 * <p>Everything here runs on the server's thread, but reading the world's {@code playerdata}
 * the first time, which runs on the game's IO pool.
 */
public final class PositionPublisher implements PublisherCore.Server<ServerPlayer, Entity> {
    /** Ticks between two publications of the players. */
    public static final int PERIOD = PublisherCore.PERIOD;
    /** The file in the world's folder. */
    static final String FILE = PublisherCore.FILE;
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
    private final PublisherCore<ServerPlayer, Entity> core;
    /** The animals of the chunks not generated yet, from the seed: shared with the mobs, never saved. */
    private final SeedMobs seeded = new SeedMobs();
    /** Each kind of entity's number, 0 for those not shared: worked out once, not at every entity of every refresh. */
    private final Map<EntityType<?>, Integer> kinds = new IdentityHashMap<>();
    /** Each level by its dimension's id, as of the last time they were asked for. */
    private final Map<String, ServerLevel> levels = new HashMap<>();

    private PositionPublisher(MinecraftServer server) {
        this.server = server;
        this.core = new PublisherCore<>(this);
    }

    /** One publication; call it every {@link #PERIOD} ticks. */
    public void run() {
        core.run();
    }

    /**
     * The test players the host has placed now, from the host's game: taken at the next
     * publication, on the server's thread. Nothing is handed to the server's queue for it.
     */
    public void offerTestPlayers(List<PositionsMessage.Player> placed) {
        core.offerTestPlayers(placed);
    }

    /** Writes the file at once when the server stops, after the one the IO pool may be writing. */
    public void save() {
        core.save();
    }

    // --- The server ----------------------------------------------------------------------

    @Override
    public boolean running() {
        return server.isRunning();
    }

    @Override
    public boolean tell() {
        if (server.isDedicatedServer()) {
            LOGGER.info("Living Horizon: sharing the positions of this server with the players who have the mod");
            return true;
        }
        if (server.isPublished()) {
            LOGGER.info("Living Horizon: sharing the positions of this LAN world with the players who join with the mod");
            return true;
        }
        return false;
    }

    @Override
    public Path settingsFile() {
        return Platform.configDir().resolve(ServerConfig.FILE);
    }

    @Override
    public Path worldFolder() {
        return server.getWorldPath(LevelResource.ROOT);
    }

    @Override
    public Executor io() {
        return Util.ioPool();
    }

    @Override
    public Supplier<List<PositionsMessage.Player>> importPlayers(boolean leaveOutSpectators) {
        Path folder = server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
        Path world = server.getWorldPath(LevelResource.ROOT);
        return () -> WorldPlayers.read(folder, world, leaveOutSpectators);
    }

    /**
     * Gives the players who logged off before this version, or before MCA was installed, their
     * look with MCA, found by the ids the server keeps beside the world.
     */
    @Override
    public void imported(PublisherCore<ServerPlayer, Entity> core) {
        if (!MinecraftComesAliveLook.present()) return;
        Map<String, UUID> byName = new HashMap<>();
        for (Map.Entry<UUID, String> known : WorldPlayers.names(server.getWorldPath(LevelResource.ROOT)).entrySet()) {
            byName.put(known.getValue(), known.getKey());
        }
        for (Map.Entry<String, PositionsMessage.Player> entry : core.players().entrySet()) {
            PositionsMessage.Player player = entry.getValue();
            UUID id = byName.get(player.name());
            if (player.online() || id == null || player.look() != null && player.look().mca() != null) continue;
            String mca = MinecraftComesAliveLook.of(server, id);
            if (mca == null) continue;
            PositionsMessage.Look look = player.look() != null ? player.look() : new PositionsMessage.Look(null, null, List.of());
            entry.setValue(player.full(player.mount(), look.withMca(mca)));
            core.changed();
        }
    }

    /** How MCA draws them, which it tells the clients while they are online only. */
    @Override
    public PositionsMessage.Look lookOnLeaving(UUID id, PositionsMessage.Look look) {
        return MinecraftComesAliveLook.present() ? look.withMca(MinecraftComesAliveLook.of(server, id)) : look;
    }

    // --- Players -------------------------------------------------------------------------

    @Override
    public List<ServerPlayer> online() {
        return server.getPlayerList().getPlayers();
    }

    @Override
    public UUID id(ServerPlayer player) {
        return player.getUUID();
    }

    @Override
    public String name(ServerPlayer player) {
        return player.getScoreboardName();
    }

    @Override
    public boolean canSend(ServerPlayer player) {
        return Network.canSend(player);
    }

    @Override
    public void send(ServerPlayer player, byte[] message) {
        Network.send(player, message);
    }

    @Override
    public boolean spectator(ServerPlayer player) {
        return player.isSpectator();
    }

    @Override
    public boolean invisible(ServerPlayer player) {
        return player.isInvisible();
    }

    @Override
    public boolean dead(ServerPlayer player) {
        return gone(player);
    }

    /** Whether the game shows this player the locator bar where they are: its game rule, from 1.21.6. */
    @Override
    public boolean locatorBar(ServerPlayer player) {
        //? if >=1.21.11 {
        return player.level().getGameRules().get(net.minecraft.world.level.gamerules.GameRules.LOCATOR_BAR);
        //?} elif >=1.21.6 {
        /*return player.level().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_LOCATOR_BAR);
        *///?} else
        /*return true;*/
    }

    @Override
    public PositionsMessage.Player position(ServerPlayer player) {
        // What they ride, whatever it is: a client that remembers it (a mob shared, a plane it
        // met) draws it under them, and never on its own again.
        Entity root = player.getRootVehicle();
        UUID published = root != player ? root.getUUID() : null;
        // Gliding with an elytra: their pitch too, which tilts the body along the flight.
        boolean gliding = player.isFallFlying();
        return new PositionsMessage.Player(player.getScoreboardName(), player.getX(), player.getY(), player.getZ(),
                player.getYRot(), dimension(player.level()), true, player.getVehicle() != null, published, null, null,
                0, false, gliding, gliding ? player.getXRot() : 0f);
    }

    @Override
    public PositionsMessage.Look look(ServerPlayer player) {
        Property skin = null;
        for (Property property : Profiles.properties(player.getGameProfile()).get("textures")) {
            skin = property;
            break;
        }
        return new PositionsMessage.Look(skin == null ? null : Profiles.value(skin), skin == null ? null : Profiles.signature(skin),
                Gear.of(player, player.level().registryAccess()));
    }

    @Override
    public PublisherCore.@Nullable Ride ride(ServerPlayer player) {
        if (player.getVehicle() == null) return null;
        Entity root = player.getRootVehicle();
        for (Entity passenger : root.getIndirectPassengers()) {
            if (passenger instanceof Player other && other != player) return null;
        }
        Vec3 seat = player.position().subtract(root.position()).yRot((float) Math.toRadians(root.getYRot()));
        // The body, not the head: a rider looking aside still sits facing the way of their mount.
        return new PublisherCore.Ride(root.getUUID(), EntityType.getKey(root.getType()).toString(), seat.x, seat.y, seat.z,
                root.getYRot(), player.yBodyRot - root.getYRot());
    }

    @Override
    public @Nullable String saveRide(ServerPlayer player) {
        Entity root = player.getRootVehicle();
        try {
            return EntityNbt.save(root, root.level()).toString();
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The name of a player's team, online or not; null when they have none. */
    @Override
    public @Nullable String team(String name) {
        PlayerTeam team = server.getScoreboard().getPlayersTeam(name);
        return team == null ? null : team.getName();
    }

    // --- Mobs ----------------------------------------------------------------------------

    @Override
    public List<String> dimensions() {
        levels.clear();
        List<String> ids = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) {
            String id = dimension(level);
            levels.put(id, level);
            ids.add(id);
        }
        return ids;
    }

    @Override
    public Iterable<Entity> entities(String dimension) {
        ServerLevel level = levels.get(dimension);
        return level == null ? List.of() : level.getAllEntities();
    }

    /** The number {@link PositionsMessage} gives this kind of entity, 0 when it is not shared. */
    @Override
    public int kind(Entity entity) {
        return kinds.computeIfAbsent(entity.getType(), t -> KINDS.getOrDefault(EntityType.getKey(t).toString(), 0));
    }

    @Override
    public UUID entityId(Entity entity) {
        return entity.getUUID();
    }

    @Override
    public @Nullable String dimensionOf(Entity entity) {
        return gone(entity) || !(entity.level() instanceof ServerLevel level) ? null : dimension(level);
    }

    /** Out of the world, or dying, a player included: a client that saw it die would draw it standing again. */
    static boolean gone(Entity entity) {
        return entity.isRemoved() || entity instanceof LivingEntity living && living.isDeadOrDying();
    }

    @Override
    public boolean entitiesLoaded(String dimension, double x, double z) {
        ServerLevel level = levels.get(dimension);
        return level != null && level.areEntitiesLoaded(chunk(x, z));
    }

    @Override
    public PositionsMessage.Mob mob(Entity entity, int variant, @Nullable String extra) {
        boolean baby = entity instanceof LivingEntity living && living.isBaby();
        return new PositionsMessage.Mob(entity.getUUID(), entity.getX(), entity.getY(), entity.getZ(), kind(entity),
                dimension(entity.level()), baby, variant, extra);
    }

    /** A mob's variant, and what it wears, from its saved data. */
    @Override
    public PublisherCore.@Nullable Saved read(Entity entity) {
        if (!(entity.level() instanceof ServerLevel level)) return null;
        CompoundTag tag;
        try {
            tag = EntityNbt.save(entity, level);
        } catch (RuntimeException e) {
            return null;
        }
        int variant = SavedVariant.of(EntityType.getKey(entity.getType()).toString(), tag);
        CompoundTag kept = new CompoundTag();
        for (String key : PublisherCore.EXTRA_KEYS) {
            Tag value = tag.get(key);
            if (value != null) kept.put(key, value.copy());
        }
        return new PublisherCore.Saved(variant, kept.isEmpty() ? null : kept.toString());
    }

    // --- From the seed -------------------------------------------------------------------

    /**
     * The world's seed, when the owner shares it ({@code shareSeed}), with the dimensions whose
     * generator a client can build again: the game's own, where mobs are shared.
     */
    @Override
    public PositionsMessage.Seed seed(ServerConfig config, ShareRules rules) {
        if (!config.shareSeed || !config.seedMobs) return PositionsMessage.Seed.NONE;
        List<PositionsMessage.SeedGround> grounds = new ArrayList<>();
        long seed = 0;
        for (ServerLevel level : server.getAllLevels()) {
            String dimension = dimension(level);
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
    @Override
    public void foresee(List<ServerPlayer> viewers, ServerConfig config) {
        seeded.update(server, viewers, config.seedMobRange);
    }

    @Override
    public void addForeseen(ServerPlayer player, ServerConfig config, List<PositionsMessage.Mob> around) {
        seeded.addAround((ServerLevel) player.level(), player.getX(), player.getZ(), config.seedMobRange, around);
    }

    // --- Pieces --------------------------------------------------------------------------

    private static String dimension(Level level) {
        ResourceKey<Level> key = level.dimension();
        return SharedPositions.dimensionId(key);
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
}
