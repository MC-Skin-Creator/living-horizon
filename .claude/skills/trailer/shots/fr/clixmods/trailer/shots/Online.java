package fr.clixmods.trailer.shots;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import fr.clixmods.livinghorizon.track.PositionPublisher;
import fr.clixmods.trailer.Director;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Other players, far away: online for the server, which shares where they are as it does for real
 * ones, and drawn by the mod from that alone. Each has a default skin of the game's, by its number.
 */
final class Online {
    /** Their ids start here: no real player has one, and the game picks a default skin by them. */
    private static final long IDS = 0x7472_6169_6c65_7200L;

    private final FakePlayer player;
    private final Path3 path;
    private final double speed, from, pitch;
    private final boolean glides;
    private final String mount;
    /** Blocks behind where the way has them, to its right, above it. */
    private final double[] slot;

    private Online(FakePlayer player, JsonObject json) {
        this.player = player;
        path = new Path3(json.getAsJsonArray("path"));
        speed = json.get("speed").getAsDouble();
        from = json.has("from") ? json.get("from").getAsDouble() : 0;
        glides = json.has("glides") && json.get("glides").getAsBoolean();
        // A glider without one leans along the way.
        pitch = json.has("pitch") ? json.get("pitch").getAsDouble() : glides ? Double.NaN : 0;
        mount = json.has("mount") ? json.get("mount").getAsString() : null;
        slot = json.has("slot") ? Cast.numbers(json.getAsJsonArray("slot")) : new double[3];
    }

    /** An id whose default skin is that one: 0 to 17, the slim ones first, by name. */
    static UUID id(int skin, int who) {
        for (long low = (long) who << 20; ; low++) {
            UUID id = new UUID(IDS, low);
            if (Math.floorMod(id.hashCode(), 18) == skin) return id;
        }
    }

    static List<Online> join(List<JsonObject> players, String dimension) throws Exception {
        return Director.server(server -> {
            ServerLevel level = Cast.level(server, dimension);
            List<Online> joined = new ArrayList<>();
            for (int i = 0; i < players.size(); i++) {
                JsonObject json = players.get(i);
                FakePlayer fake = FakePlayer.get(level, new GameProfile(id(json.get("skin").getAsInt(), i + 1), json.get("name").getAsString()));
                if (json.has("gear")) {
                    json.getAsJsonObject("gear").entrySet().forEach(e -> fake.setItemSlot(EquipmentSlot.byName(e.getKey()),
                            new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(e.getValue().getAsString())))));
                }
                Online online = new Online(fake, json);
                online.at(level, 0);
                server.getPlayerList().getPlayers().removeIf(p -> p.getUUID().equals(fake.getUUID()));
                server.getPlayerList().getPlayers().add(fake);
                server.getPlayerList().broadcastAll(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(fake)));
                joined.add(online);
            }
            return joined;
        });
    }

    static void leave(List<Online> players) throws Exception {
        Director.server(server -> {
            for (Online online : players) {
                online.player.stopRiding();
                server.getPlayerList().getPlayers().remove(online.player);
                server.getPlayerList().broadcastAll(new ClientboundPlayerInfoRemovePacket(List.of(online.player.getUUID())));
            }
            return null;
        });
    }

    UUID uuid() {
        return player.getUUID();
    }

    /**
     * The server's thread, at every tick: shared five times a second, they go forward in as many jerks, which a
     * camera a few blocks behind them, or a telescope at four hundred, shows.
     */
    static void share(MinecraftServer server) {
        PositionPublisher.of(server).run();
    }

    /** The server's thread: where they are at the shot's second {@code t}. */
    void at(ServerLevel level, double t) {
        double[] p = path.at(from + speed * t - slot[0]);
        double yaw = Math.toRadians(p[3]);
        p[0] -= Math.cos(yaw) * slot[1];
        p[2] -= Math.sin(yaw) * slot[1];
        double y = Double.isNaN(p[1]) ? Cast.ground(level, p[0], p[2]) : p[1] + (slot.length > 2 ? slot[2] : 0);
        if (mount != null) {
            // Riding one of the cast, which has its own way.
            if (player.getVehicle() == null) {
                List<Entity> mounts = Cast.find(level, mount);
                if (!mounts.isEmpty()) player.startRiding(mounts.getFirst(), true, false);
            }
            if (player.getVehicle() != null) {
                player.setYRot(player.getVehicle().getYRot());
                player.setYHeadRot(player.getVehicle().getYRot());
                player.setPos(player.getVehicle().position());
                return;
            }
        }
        player.setPos(p[0], y, p[2]);
        player.setYRot((float) p[3]);
        player.setYHeadRot((float) p[3]);
        player.setYBodyRot((float) p[3]);
        player.setXRot((float) (Double.isNaN(pitch) ? leans(from + speed * t - slot[0]) : pitch));
        if (glides && !player.isFallFlying()) player.startFallFlying();
    }

    /** How far down the way goes there, in degrees. */
    private double leans(double s) {
        return -Math.toDegrees(Math.atan2(path.at(s + 1)[1] - path.at(s - 1)[1], 2));
    }

    static void clear(MinecraftServer server) {
        server.getPlayerList().getPlayers().removeIf(p -> p instanceof FakePlayer);
    }
}
