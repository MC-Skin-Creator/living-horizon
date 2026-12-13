package fr.clixmods.livinghorizon.plugin;

import com.destroystokyo.paper.profile.ProfileProperty;
import fr.clixmods.livinghorizon.ServerConfig;
import fr.clixmods.livinghorizon.track.MobKinds;
import fr.clixmods.livinghorizon.track.PositionsMessage;
import fr.clixmods.livinghorizon.track.PublisherCore;
import fr.clixmods.livinghorizon.track.ShareRules;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scoreboard.Team;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

/**
 * A Paper server's world, as {@link PublisherCore} reads it: the plugin's counterpart of the mod's
 * {@code PositionPublisher}, through the server's API alone (no class of the game's), so that one
 * jar runs on every game version from its {@code api-version} on. The saved data a client needs
 * (a mount, what a mob or a player wears) comes from Paper's serializers, turned into the text the
 * game writes ({@link SavedData}).
 *
 * <p>What the mod's server shares and the plugin does not yet: the animals of unexplored land it
 * works out from the seed (the clients still foresee them when the seed is shared), the players
 * the world saved before the plugin first ran, and looks of other mods (Minecraft Comes Alive).
 */
final class BukkitServer implements PublisherCore.Server<Player, Entity> {
    private static final Map<String, Integer> KINDS = new HashMap<>();

    static {
        for (int i = 0; i < MobKinds.TYPES.size(); i++) {
            if (MobKinds.shared(MobKinds.TYPES.get(i))) KINDS.put(MobKinds.TYPES.get(i), i + 1);
        }
    }

    private final Plugin plugin;
    private final Executor io;
    /** The players whose client registered the channel: those with the mod. */
    private final Set<UUID> listening = ConcurrentHashMap.newKeySet();
    /** Each kind of entity's number, 0 for those not shared: worked out once per type. */
    private final Map<EntityType, Integer> kinds = new HashMap<>();
    /** Each world by its dimension's id, as of the last time they were asked for. */
    private final Map<String, World> worlds = new HashMap<>();

    BukkitServer(Plugin plugin, Executor io) {
        this.plugin = plugin;
        this.io = io;
    }

    /** A player's client registered a channel, or the plugin starts with them online. */
    void listens(Player player, boolean listening) {
        if (listening) {
            this.listening.add(player.getUniqueId());
        } else {
            this.listening.remove(player.getUniqueId());
        }
    }

    // --- The server ----------------------------------------------------------------------

    @Override
    public boolean running() {
        return !Bukkit.isStopping();
    }

    @Override
    public boolean tell() {
        plugin.getLogger().info("Living Horizon: sharing the positions of this server with the players who have the mod");
        return true;
    }

    @Override
    public Path settingsFile() {
        return plugin.getDataFolder().toPath().resolve(ServerConfig.FILE);
    }

    /** The main world's folder, which a vanilla or modded server calls the world: its file moves with it. */
    @Override
    public Path worldFolder() {
        return Bukkit.getWorlds().get(0).getWorldFolder().toPath();
    }

    @Override
    public Executor io() {
        return io;
    }

    @Override
    public @Nullable Supplier<List<PositionsMessage.Player>> importPlayers(boolean leaveOutSpectators) {
        return null;
    }

    // --- Players -------------------------------------------------------------------------

    @Override
    public List<Player> online() {
        return new ArrayList<>(Bukkit.getOnlinePlayers());
    }

    @Override
    public UUID id(Player player) {
        return player.getUniqueId();
    }

    @Override
    public String name(Player player) {
        return player.getName();
    }

    @Override
    public boolean canSend(Player player) {
        return listening.contains(player.getUniqueId());
    }

    @Override
    public void send(Player player, byte[] message) {
        player.sendPluginMessage(plugin, Channel.ID, Channel.frame(message));
    }

    @Override
    public boolean spectator(Player player) {
        return player.getGameMode() == GameMode.SPECTATOR;
    }

    @Override
    public boolean invisible(Player player) {
        return player.isInvisible();
    }

    @Override
    public PositionsMessage.Player position(Player player) {
        Location at = player.getLocation();
        Entity root = root(player);
        boolean gliding = player.isGliding();
        return new PositionsMessage.Player(player.getName(), at.getX(), at.getY(), at.getZ(), at.getYaw(),
                dimension(player.getWorld()), true, player.getVehicle() != null, root != player ? root.getUniqueId() : null,
                null, null, 0, false, gliding, gliding ? at.getPitch() : 0f);
    }

    @Override
    public PositionsMessage.Look look(Player player) {
        String textures = null, signature = null;
        for (ProfileProperty property : player.getPlayerProfile().getProperties()) {
            if (!property.getName().equals("textures")) continue;
            textures = property.getValue();
            signature = property.getSignature();
            break;
        }
        return new PositionsMessage.Look(textures, signature, gear(player));
    }

    /** Hands and armour, in the order of the mod's {@code Gear.SLOTS}. */
    private static List<String> gear(Player player) {
        EntityEquipment equipment = player.getEquipment();
        List<String> gear = new ArrayList<>(6);
        for (ItemStack item : new ItemStack[]{equipment.getItemInMainHand(), equipment.getItemInOffHand(),
                equipment.getBoots(), equipment.getLeggings(), equipment.getChestplate(), equipment.getHelmet()}) {
            gear.add(item == null || item.getType().isAir() || item.getAmount() <= 0 ? "" : SavedData.item(item.serializeAsBytes()));
        }
        return gear;
    }

    @Override
    public PublisherCore.@Nullable Ride ride(Player player) {
        if (player.getVehicle() == null) return null;
        Entity root = root(player);
        if (carriesAnotherPlayer(root, player)) return null;
        Location rider = player.getLocation(), mount = root.getLocation();
        // As the mod's Vec3.yRot: the rider's feet from the mount's, turned into the mount's frame.
        double angle = Math.toRadians(mount.getYaw());
        double dx = rider.getX() - mount.getX(), dz = rider.getZ() - mount.getZ();
        double cos = Math.cos(angle), sin = Math.sin(angle);
        // The body, not the head: a rider looking aside still sits facing the way of their mount.
        return new PublisherCore.Ride(root.getUniqueId(), root.getType().getKey().toString(), dx * cos + dz * sin,
                rider.getY() - mount.getY(), dz * cos - dx * sin, mount.getYaw(), player.getBodyYaw() - mount.getYaw());
    }

    @Override
    public @Nullable String saveRide(Player player) {
        Entity root = root(player);
        try {
            return Nbt.text(SavedData.entity(Bukkit.getUnsafe().serializeEntity(root)));
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    @Override
    public @Nullable String team(String name) {
        Team team = Bukkit.getScoreboardManager().getMainScoreboard().getEntryTeam(name);
        return team == null ? null : team.getName();
    }

    private static Entity root(Entity entity) {
        Entity root = entity;
        for (Entity vehicle = entity.getVehicle(); vehicle != null; vehicle = vehicle.getVehicle()) root = vehicle;
        return root;
    }

    private static boolean carriesAnotherPlayer(Entity vehicle, Player player) {
        for (Entity passenger : vehicle.getPassengers()) {
            if (passenger instanceof Player other && !other.equals(player) || carriesAnotherPlayer(passenger, player)) {
                return true;
            }
        }
        return false;
    }

    // --- Mobs ----------------------------------------------------------------------------

    @Override
    public List<String> dimensions() {
        worlds.clear();
        List<String> ids = new ArrayList<>();
        for (World world : Bukkit.getWorlds()) {
            String id = dimension(world);
            worlds.put(id, world);
            ids.add(id);
        }
        return ids;
    }

    @Override
    public Iterable<Entity> entities(String dimension) {
        World world = worlds.get(dimension);
        return world == null ? List.of() : world.getEntities();
    }

    @Override
    public int kind(Entity entity) {
        return kinds.computeIfAbsent(entity.getType(), type -> {
            if (type.getKey() == null) return 0;
            return KINDS.getOrDefault(type.getKey().toString(), 0);
        });
    }

    @Override
    public UUID entityId(Entity entity) {
        return entity.getUniqueId();
    }

    @Override
    public @Nullable String dimensionOf(Entity entity) {
        return entity.isValid() ? dimension(entity.getWorld()) : null;
    }

    @Override
    public boolean entitiesLoaded(String dimension, double x, double z) {
        World world = worlds.get(dimension);
        if (world == null) return false;
        int chunkX = (int) Math.floor(x) >> 4, chunkZ = (int) Math.floor(z) >> 4;
        return world.isChunkLoaded(chunkX, chunkZ) && world.getChunkAt(chunkX, chunkZ).isEntitiesLoaded();
    }

    @Override
    public PositionsMessage.Mob mob(Entity entity, int variant, @Nullable String extra) {
        Location at = entity.getLocation();
        boolean baby = entity instanceof Ageable ageable && !ageable.isAdult();
        return new PositionsMessage.Mob(entity.getUniqueId(), at.getX(), at.getY(), at.getZ(), kind(entity),
                dimension(entity.getWorld()), baby, variant, extra);
    }

    @Override
    public PublisherCore.@Nullable Saved read(Entity entity) {
        try {
            return SavedData.mob(entity.getType().getKey().toString(),
                    SavedData.entity(Bukkit.getUnsafe().serializeEntity(entity)));
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    // --- From the seed -------------------------------------------------------------------

    /**
     * The world's seed, when the owner shares it ({@code shareSeed}), with the dimensions whose
     * generator a client can build again: the game's own, where mobs are shared. Only the main
     * overworld, whose kind the server's {@code level-type} names, and the End: a plugin's
     * generator or biomes, or a world of another kind, are left out.
     */
    @Override
    public PositionsMessage.Seed seed(ServerConfig config, ShareRules rules) {
        if (!config.shareSeed || !config.seedMobs) return PositionsMessage.Seed.NONE;
        List<PositionsMessage.SeedGround> grounds = new ArrayList<>();
        long seed = 0;
        List<World> all = Bukkit.getWorlds();
        for (World world : all) {
            String dimension = dimension(world);
            if (!rules.mobs(dimension) || world.getGenerator() != null || world.getBiomeProvider() != null) continue;
            String[] keys = SeedKeys.of(world.getEnvironment().name(), world == all.get(0), Bukkit.getWorldType());
            if (keys == null) continue;
            grounds.add(new PositionsMessage.SeedGround(dimension, keys[0], keys[1]));
            seed = world.getSeed();
        }
        return grounds.isEmpty() ? PositionsMessage.Seed.NONE : new PositionsMessage.Seed(seed, grounds);
    }

    // --- Pieces --------------------------------------------------------------------------

    /** The dimension's id, as the game names it: {@code minecraft:overworld} for the main world. */
    static String dimension(World world) {
        return world.getKey().toString().toLowerCase(Locale.ROOT);
    }
}
