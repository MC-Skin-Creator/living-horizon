package fr.clixmods.livinghorizon.plugin;

import fr.clixmods.livinghorizon.track.PositionsMessage;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** A message on the channel is a byte array as the loaders' codecs carry it: a VarInt length, then the bytes. */
class ChannelTest {
    @Test
    void writesTheLengthFirst() {
        assertArrayEquals(new byte[]{0}, Channel.frame(new byte[0]));
        assertArrayEquals(new byte[]{3, 7, 8, 9}, Channel.frame(new byte[]{7, 8, 9}));
        byte[] big = Channel.frame(new byte[300]);
        assertEquals(302, big.length);
        // 300 = 0b10_0101100: the low seven bits with the high bit set, then 2.
        assertEquals((byte) 0xAC, big[0]);
        assertEquals(2, big[1]);
    }

    /** The largest message the mod sends still fits in a plugin message (1 MiB). */
    @Test
    void theLargestMessageFits() {
        assertEquals(PositionsMessage.MAX_BYTES + 3, Channel.frame(new byte[PositionsMessage.MAX_BYTES]).length);
        org.junit.jupiter.api.Assertions.assertTrue(PositionsMessage.MAX_BYTES + 3 <= 1 << 20);
    }

    /** What the client reads after the length is the message itself. */
    @Test
    void carriesTheMessage() {
        byte[] message = PositionsMessage.players(List.of(
                new PositionsMessage.Player("Alex", 1, 2, 3, 90f, "minecraft:overworld", true, false, null)));
        byte[] framed = Channel.frame(message);
        assertArrayEquals(message, Arrays.copyOfRange(framed, framed.length - message.length, framed.length));
        assertEquals(message, PositionsMessage.read(Arrays.copyOfRange(framed, framed.length - message.length,
                framed.length)) != null ? message : null);
    }
}
