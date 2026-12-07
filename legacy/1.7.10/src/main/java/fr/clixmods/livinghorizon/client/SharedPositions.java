package fr.clixmods.livinghorizon.client;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent;
import fr.clixmods.livinghorizon.track.PositionsMessage;
import io.netty.buffer.ByteBuf;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * What the server with the mod shares with this client: the players online, and those who
 * logged off, read from the mod's channel on the network's thread and handed over whole to the
 * game's thread. A server without the mod shares nothing, and the lists stay empty.
 */
public final class SharedPositions {
    private volatile List<PositionsMessage.Player> online = Collections.emptyList();
    private volatile List<PositionsMessage.Player> offline = Collections.emptyList();
    /** The parts of a list of players who logged off still coming. */
    private final List<PositionsMessage.Player> parts = new ArrayList<PositionsMessage.Player>();

    @SubscribeEvent
    public void onPacket(FMLNetworkEvent.ClientCustomPacketEvent event) {
        ByteBuf buffer = event.packet.payload();
        byte[] bytes = new byte[buffer.readableBytes()];
        buffer.getBytes(buffer.readerIndex(), bytes);
        receive(bytes);
    }

    /** One message, as it came. */
    void receive(byte[] bytes) {
        PositionsMessage.Decoded message = PositionsMessage.read(bytes);
        if (message == null || message.players() == null) return;
        if (message.kind() == PositionsMessage.PLAYERS) {
            online = Collections.unmodifiableList(new ArrayList<PositionsMessage.Player>(message.players()));
        } else if (message.kind() == PositionsMessage.OFFLINE) {
            synchronized (parts) {
                if (message.part().index() == 0) parts.clear();
                parts.addAll(message.players());
                if (message.part().last()) {
                    offline = Collections.unmodifiableList(new ArrayList<PositionsMessage.Player>(parts));
                    parts.clear();
                }
            }
        }
    }

    public List<PositionsMessage.Player> online() {
        return online;
    }

    public List<PositionsMessage.Player> offline() {
        return offline;
    }

    public void clear() {
        online = Collections.emptyList();
        offline = Collections.emptyList();
        synchronized (parts) {
            parts.clear();
        }
    }
}
