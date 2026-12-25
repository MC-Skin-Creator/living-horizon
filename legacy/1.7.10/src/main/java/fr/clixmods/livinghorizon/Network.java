package fr.clixmods.livinghorizon;

import cpw.mods.fml.common.network.FMLEventChannel;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.internal.FMLProxyPacket;
import io.netty.buffer.Unpooled;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * The mod's own channel, on which a server with the mod shares where players are
 * ({@code track.PositionPublisher}), in {@code track.PositionsMessage}'s format. 1.7.10 limits a
 * channel's name to 20 characters, so it is {@code lh:positions} here, not the newer versions'
 * {@code livinghorizon:positions}: 1.7.10 servers and clients agree with each other only.
 * Loaded by a dedicated server: nothing here reaches a client class.
 */
public final class Network {
    public static final String CHANNEL = "lh:positions";
    private static FMLEventChannel channel;

    private Network() {
    }

    public static FMLEventChannel channel() {
        if (channel == null) channel = NetworkRegistry.INSTANCE.newEventDrivenChannel(CHANNEL);
        return channel;
    }

    public static void send(byte[] message, EntityPlayerMP player) {
        channel().sendTo(new FMLProxyPacket(Unpooled.wrappedBuffer(message), CHANNEL), player);
    }
}
