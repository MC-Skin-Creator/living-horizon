package fr.clixmods.livinghorizon.plugin;

import java.io.ByteArrayOutputStream;

/**
 * The mod's one channel, server to client ({@code platform/Network} in the mod), as a plugin sends
 * on it: every loader's codec carries a message as a byte array, its length first as a VarInt
 * ({@code ByteBufCodecs.BYTE_ARRAY}, {@code FriendlyByteBuf.writeByteArray}), so the plugin writes
 * that length itself before the bytes of {@code PositionsMessage}.
 */
public final class Channel {
    /** The channel's id, which a client with the mod registers ({@code minecraft:register}). */
    public static final String ID = "livinghorizon:positions";

    private Channel() {
    }

    /** What goes on the channel for one message: its length, then the message. */
    public static byte[] frame(byte[] message) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(message.length + 5);
        int value = message.length;
        while ((value & ~0x7F) != 0) {
            out.write(value & 0x7F | 0x80);
            value >>>= 7;
        }
        out.write(value);
        out.write(message, 0, message.length);
        return out.toByteArray();
    }
}
