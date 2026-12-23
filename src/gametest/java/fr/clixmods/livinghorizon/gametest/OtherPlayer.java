package fr.clixmods.livinghorizon.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.Entity;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Another player in a single player world, one its server alone knows, with no game behind: the
 * server lists, sends and shares them like anyone, and ticks them only as a scenario says.
 */
public final class OtherPlayer {
    public final UUID id;
    private final String name;
    private volatile ServerPlayer player;

    private OtherPlayer(String name) {
        this.name = name;
        this.id = UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
    }

    /** Joins the world, standing there. */
    public static OtherPlayer join(TestSingleplayerContext world, String name, double x, double y, double z) {
        OtherPlayer other = new OtherPlayer(name);
        world.getServer().runOnServer(server -> {
            GameProfile profile = new GameProfile(other.id, name);
            ServerPlayer joined = new ServerPlayer(server, server.overworld(), profile, ClientInformation.createDefault());
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            new EmbeddedChannel(connection);
            server.getPlayerList().placeNewPlayer(connection, joined, CommonListenerCookie.createInitial(profile, false));
            joined.teleportTo(x, y, z);
            other.player = joined;
        });
        return other;
    }

    /** The player as the server has them, to use on its thread. */
    public ServerPlayer onServer() {
        return player;
    }

    /** Killed, not by command: the game spares a player whose own game has not said it is loaded. */
    public void die(TestSingleplayerContext world) {
        world.getServer().runOnServer(server -> {
            player.setHealth(0);
            player.die(server.overworld().damageSources().genericKill());
        });
    }

    public void respawn(TestSingleplayerContext world) {
        world.getServer().runOnServer(server ->
                player = server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED));
    }

    public void leave(TestSingleplayerContext world) {
        world.getServer().runOnServer(server -> server.getPlayerList().remove(player));
    }

    /** Waits, these players ticked by the server meanwhile. */
    public static void wait(ClientGameTestContext context, TestSingleplayerContext world, int ticks, OtherPlayer... players) {
        for (int i = 0; i < ticks; i++) {
            world.getServer().runOnServer(server -> {
                for (OtherPlayer other : players) {
                    if (!other.player.isRemoved()) other.player.doTick();
                }
            });
            context.waitTick();
        }
    }
}
