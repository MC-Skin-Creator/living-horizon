package fr.clixmods.livinghorizon.track;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The layout of the messages, byte for byte: a change to it without a new {@link PositionsMessage#VERSION}
 * fails here, and so does one that an older client of the same version could not read.
 */
class PositionsMessageTest {
    private static final UUID HORSE = UUID.fromString("0f8fad5b-d9cb-469f-a165-70867728950e");
    private static final String OVERWORLD = "minecraft:overworld";
    private static final String NETHER = "minecraft:the_nether";

    /** Steve, online in the nether, at (1.5, 64, -2), facing 90 degrees. */
    private static final String STEVE = "00000007" + "00000003" + "00"
            // The dimensions: one, by its id.
            + "01" + "0014" + hex(NETHER)
            // One player, 37 bytes: name, x, y, z, yaw, dimension 0, online.
            + "01" + "25" + "0005" + hex("Steve") + "3ff8000000000000" + "4050000000000000" + "c000000000000000"
            + "42b40000" + "00" + "01";

    /** A baby horse (kind 1, variant 513) in the overworld, sent around (0, 0), 2048 blocks. */
    private static final String HORSE_AROUND = "00000007" + "00000003" + "01"
            + "01" + "0013" + hex(OVERWORLD)
            // The circle, 25 bytes: dimension 0, x, z, radius.
            + "19" + "00" + "0000000000000000" + "0000000000000000" + "40a0000000000000"
            // One mob, 48 bytes: id, x, y, z, kind, dimension 0, baby, variant.
            + "01" + "30" + "0f8fad5bd9cb469fa16570867728950e" + "3ff8000000000000" + "4051800000000000"
            + "c004000000000000" + "0001" + "00" + "01" + "00000201";

    /**
     * Alex gliding with an elytra in the overworld, at (0, 120, 0), facing 0 and looking 15 degrees
     * down: the flag version 3 leaves unread, and the pitch at the end of the record, which it skips.
     */
    private static final String ALEX_GLIDING = "00000007" + "00000003" + "00"
            + "01" + "0013" + hex(OVERWORLD)
            // One player, 40 bytes: name, x, y, z, yaw, dimension 0, online and gliding, pitch.
            + "01" + "28" + "0004" + hex("Alex") + "0000000000000000" + "405e000000000000" + "0000000000000000"
            + "00000000" + "00" + "81" + "41700000";

    private static final PositionsMessage.Player STEVE_PLAYER =
            new PositionsMessage.Player("Steve", 1.5, 64, -2, 90f, NETHER, true, false, null);
    private static final PositionsMessage.Mobs HORSE_MOBS = new PositionsMessage.Mobs(
            List.of(new PositionsMessage.Mob(HORSE, 1.5, 70, -2.5, 1, OVERWORLD, true, 513)), OVERWORLD, 0, 0, 2048);

    @Test
    void writesThePlayersByteForByte() {
        assertEquals(STEVE, HexFormat.of().formatHex(PositionsMessage.players(List.of(STEVE_PLAYER))));
        PositionsMessage.Decoded read = PositionsMessage.read(bytes(STEVE));
        assertNotNull(read);
        assertEquals(PositionsMessage.PLAYERS, read.kind());
        assertEquals(List.of(STEVE_PLAYER), read.players());
    }

    @Test
    void writesAGliderByteForByte() {
        PositionsMessage.Player alex = new PositionsMessage.Player("Alex", 0, 120, 0, 0f, OVERWORLD, true, false, null,
                null, null, 0, false, true, 15f);
        assertEquals(ALEX_GLIDING, HexFormat.of().formatHex(PositionsMessage.players(List.of(alex))));
        PositionsMessage.Decoded read = PositionsMessage.read(bytes(ALEX_GLIDING));
        assertNotNull(read);
        assertEquals(List.of(alex), read.players());
        // Sent by position alone, still gliding: it comes with every message, not every few seconds.
        assertTrue(alex.plain().gliding());
    }

    /** The same player from a server of version 3, which never says who glides: standing, looking ahead. */
    @Test
    void readsAServerOfVersion3AsStanding() {
        String record = ALEX_GLIDING.substring(ALEX_GLIDING.indexOf("0004" + hex("Alex")));
        String standing = "00000003" + "00000003" + "00" + "01" + "0013" + hex(OVERWORLD)
                + "01" + "24" + record.substring(0, record.length() - 10) + "01";
        PositionsMessage.Decoded read = PositionsMessage.read(bytes(standing));
        assertNotNull(read);
        assertEquals(List.of(new PositionsMessage.Player("Alex", 0, 120, 0, 0f, OVERWORLD, true, false, null)),
                read.players());
    }

    @Test
    void writesTheMobsByteForByte() {
        assertEquals(HORSE_AROUND, HexFormat.of().formatHex(PositionsMessage.mobs(HORSE_MOBS)));
        PositionsMessage.Decoded read = PositionsMessage.read(bytes(HORSE_AROUND));
        assertNotNull(read);
        assertEquals(HORSE_MOBS, read.mobs());
    }

    /** Two players in two dimensions of mods: each keeps its own, never mistaken for the other's. */
    @Test
    void namesTheDimensionsOfMods() {
        List<PositionsMessage.Player> players = List.of(
                new PositionsMessage.Player("Steve", 1, 2, 3, 0f, "aether:the_aether", true, false, null),
                new PositionsMessage.Player("Alex", 1, 2, 3, 0f, "twilightforest:twilight_forest", true, false, null),
                new PositionsMessage.Player("Sam", 1, 2, 3, 0f, "aether:the_aether", true, false, null));
        PositionsMessage.Decoded read = PositionsMessage.read(PositionsMessage.players(players));
        assertNotNull(read);
        assertEquals(players, read.players());
    }

    /**
     * A later version that adds a field at the end of a record, and something after the
     * records, and says version 3 reads it: read, what is new skipped.
     */
    @Test
    void readsALaterVersionThatOnlyAddsFields() {
        String record = STEVE.substring(STEVE.indexOf("0005" + hex("Steve")));
        String later = "00000008" + "00000003" + "00" + "01" + "0014" + hex(NETHER)
                + "01" + "28" + record + "abcdef" + "0102030405";
        PositionsMessage.Decoded read = PositionsMessage.read(bytes(later));
        assertNotNull(read);
        assertEquals(List.of(STEVE_PLAYER), read.players());
        assertTrue(new PositionsMessage.Format(8, 3).readableBy(PositionsMessage.VERSION));
    }

    /**
     * A player who logged off, with their look and their look with Minecraft Comes Alive, which
     * comes last: read back whole, and by a version 4 reader without it.
     */
    @Test
    void sharesTheLookOfMcaLast() {
        PositionsMessage.Look look = new PositionsMessage.Look("dGV4dHVyZXM=", null, List.of("", "minecraft:iron_helmet"),
                "{Clothes:\"mca:skins/clothing/normal/male/farmer/0.png\",PlayerModel:0}");
        PositionsMessage.Player sam = new PositionsMessage.Player("Sam", 1, 64, 2, 0f, OVERWORLD, false, false, null,
                null, look, 1_700_000_000_000L, false);
        byte[] message = PositionsMessage.players(List.of(sam));
        PositionsMessage.Decoded read = PositionsMessage.read(message);
        assertNotNull(read);
        assertEquals(List.of(sam), read.players());

        // The same record without what version 5 added after it, as version 4 wrote it.
        PositionsMessage.Player plain = sam.full(null, new PositionsMessage.Look(look.textures(), null, look.gear()));
        String hex = HexFormat.of().formatHex(PositionsMessage.players(List.of(plain)));
        int length = hex.indexOf("0003" + hex("Sam")) - 2;
        int bytes = Integer.parseInt(hex.substring(length, length + 2), 16);
        String older = "00000004" + hex.substring(8, length) + String.format("%02x", bytes - 1)
                + hex.substring(length + 2, hex.length() - 2);
        PositionsMessage.Decoded old = PositionsMessage.read(bytes(older));
        assertNotNull(old);
        assertEquals(List.of(plain), old.players());
    }

    @Test
    void refusesAVersionItCannotRead() {
        byte[] message = bytes(STEVE);
        message[7] = 8;
        assertNull(PositionsMessage.read(message));
        PositionsMessage.Format format = PositionsMessage.format(message);
        assertEquals(new PositionsMessage.Format(7, 8), format);
        assertFalse(format.readableBy(PositionsMessage.VERSION));
        assertFalse(new PositionsMessage.Format(1, 1).readableBy(PositionsMessage.VERSION));
    }

    @Test
    void refusesADamagedMessage() {
        byte[] message = bytes(STEVE);
        assertNull(PositionsMessage.read(java.util.Arrays.copyOf(message, message.length - 1)));
        // A record longer than the message: refused, nothing allocated for it.
        message[message.length - 38] = 0x7f;
        assertNull(PositionsMessage.read(message));
        // A dimension past the table.
        byte[] lost = bytes(STEVE);
        lost[lost.length - 2] = 5;
        assertNull(PositionsMessage.read(lost));
    }

    /** A server with version 2: dimensions by number, those of mods all 3, left out. */
    @Test
    void readsTheMessagesOfVersion2() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeInt(2);
            out.writeByte(PositionsMessage.PLAYERS);
            out.writeInt(2);
            for (String name : List.of("Steve", "Alex")) {
                out.writeUTF(name);
                out.writeDouble(1.5);
                out.writeDouble(64);
                out.writeDouble(-2);
                out.writeFloat(90f);
                out.writeByte(name.equals("Steve") ? 1 : 3);
                out.writeByte(1);
            }
        }
        PositionsMessage.Decoded read = PositionsMessage.read(bytes.toByteArray());
        assertNotNull(read);
        assertEquals(List.of(STEVE_PLAYER), read.players());

        bytes.reset();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeInt(2);
            out.writeByte(PositionsMessage.MOBS);
            out.writeByte(3);
            out.writeDouble(0);
            out.writeDouble(0);
            out.writeDouble(2048);
            out.writeInt(0);
        }
        PositionsMessage.Decoded mobs = PositionsMessage.read(bytes.toByteArray());
        assertNotNull(mobs);
        assertEquals(List.of(), mobs.mobs().mobs());
        assertFalse(mobs.mobs().covers(OVERWORLD, 0, 0));
    }

    /** Too many players online with their mounts for one message: the first ones whole, then by position alone. */
    @Test
    void cutsPlayersToTheSize() {
        List<PositionsMessage.Player> players = mounted(200, true);
        int limit = 12_000;
        byte[] message = PositionsMessage.players(PositionsMessage.PLAYERS, players, limit);
        assertTrue(message.length <= limit, message.length + " bytes");
        List<PositionsMessage.Player> read = PositionsMessage.read(message).players();
        assertEquals(players.get(0), read.get(0));
        assertNull(read.get(read.size() - 1).mount());
        assertTrue(read.size() > 5 && read.size() < 200, read.size() + " players");
    }

    /** Too many players who logged off for one message: all of them, whole and in order, in several. */
    @Test
    void sendsEveryPlayerWhoLoggedOffInParts() {
        List<PositionsMessage.Player> players = mounted(200, false);
        int limit = 12_000;
        List<byte[]> parts = PositionsMessage.offline(players, limit);
        assertTrue(parts.size() > 1, parts.size() + " parts");
        List<PositionsMessage.Player> read = new ArrayList<>();
        for (int i = 0; i < parts.size(); i++) {
            assertTrue(parts.get(i).length <= limit, parts.get(i).length + " bytes");
            PositionsMessage.Decoded part = PositionsMessage.read(parts.get(i));
            assertEquals(new PositionsMessage.Part(i, parts.size()), part.part());
            read.addAll(part.players());
        }
        assertEquals(players, read);
        // A short list: one message, the whole of it.
        List<byte[]> one = PositionsMessage.offline(List.of(STEVE_PLAYER));
        assertEquals(1, one.size());
        assertEquals(PositionsMessage.Part.WHOLE, PositionsMessage.read(one.get(0)).part());
    }

    /**
     * Whether the server lets a client list the players who logged off in its player list (Tab):
     * last in the head of their list, byte for byte; a version 5 head, without it, reads as listed.
     */
    @Test
    void saysWhetherOfflinePlayersAreListed() {
        String steve = STEVE.substring(STEVE.indexOf("0005" + hex("Steve")) - 2);
        String unlisted = "00000007" + "00000003" + "02" + "01" + "0014" + hex(NETHER)
                // Which part: the first of one, then not listed.
                + "03" + "00" + "01" + "00"
                + "01" + steve;
        byte[] written = PositionsMessage.offline(List.of(STEVE_PLAYER), false).get(0);
        assertEquals(unlisted, HexFormat.of().formatHex(written));
        PositionsMessage.Decoded read = PositionsMessage.read(written);
        assertNotNull(read);
        assertFalse(read.listed());
        assertEquals(List.of(STEVE_PLAYER), read.players());
        assertTrue(PositionsMessage.read(PositionsMessage.offline(List.of(STEVE_PLAYER), true).get(0)).listed());

        String older = "00000005" + "00000003" + "02" + "01" + "0014" + hex(NETHER) + "02" + "00" + "01"
                + "01" + steve;
        PositionsMessage.Decoded old = PositionsMessage.read(bytes(older));
        assertNotNull(old);
        assertTrue(old.listed());
        assertEquals(List.of(STEVE_PLAYER), old.players());
    }

    /** Too many mobs: the nearest, and a circle that stops short of the first left out, which is not gone. */
    @Test
    void cutsMobsToTheSize() {
        List<PositionsMessage.Mob> mobs = new ArrayList<>();
        // Listed the farthest first.
        for (int i = 999; i >= 0; i--) {
            mobs.add(new PositionsMessage.Mob(new UUID(0, i), i, 64, 0, 1, OVERWORLD, false, 0));
        }
        int limit = 5_000;
        byte[] message = PositionsMessage.mobs(new PositionsMessage.Mobs(mobs, OVERWORLD, 0, 0, 2048), limit);
        assertTrue(message.length <= limit, message.length + " bytes");
        PositionsMessage.Mobs read = PositionsMessage.read(message).mobs();
        int sent = read.mobs().size();
        assertTrue(sent > 10 && sent < 1000, sent + " mobs");
        for (int i = 0; i < sent; i++) assertEquals(i, read.mobs().get(i).x(), 1e-9);
        assertTrue(read.covers(OVERWORLD, sent - 1, 0));
        assertFalse(read.covers(OVERWORLD, sent, 0));
    }

    /**
     * With no limit on the mobs a server remembers, far more than fit in a message are around a
     * player: at the game's size the nearest go, never a message too large.
     */
    @Test
    void cutsAServersWholeMemoryToTheGamesSize() {
        List<PositionsMessage.Mob> mobs = new ArrayList<>();
        String worn = "{equipment:{head:{id:\"minecraft:iron_helmet\",count:1}}}";
        for (int i = 0; i < 60_000; i++) {
            double angle = i * 0.618, distance = i * (2047.0 / 60_000);
            mobs.add(new PositionsMessage.Mob(new UUID(1, i), Math.cos(angle) * distance, 64, Math.sin(angle) * distance,
                    1 + i % 5, OVERWORLD, i % 3 == 0, i % 7, worn));
        }
        byte[] message = PositionsMessage.mobs(new PositionsMessage.Mobs(mobs, OVERWORLD, 0, 0, 2048));
        assertTrue(message.length <= PositionsMessage.MAX_BYTES, message.length + " bytes");
        PositionsMessage.Mobs read = PositionsMessage.read(message).mobs();
        int sent = read.mobs().size();
        assertTrue(sent > 1000 && sent < mobs.size(), sent + " mobs");
        assertTrue(read.radius() < 2048, "the circle shrinks to the mobs sent");
        for (PositionsMessage.Mob mob : read.mobs()) assertTrue(read.covers(OVERWORLD, mob.x(), mob.z()));
    }

    /** Square by square, the nearest first: everything when it fits, in one message. */
    @Test
    void sendsEveryMobOfTheSquaresWhenTheyFit() {
        RememberedMobs remembered = new RememberedMobs();
        for (int i = 0; i < 500; i++) {
            remembered.put(new PositionsMessage.Mob(new UUID(3, i), (i * 37) % 3000 - 1500, 64, (i * 91) % 3000 - 1500,
                    1, OVERWORLD, false, 0));
        }
        List<PositionsMessage.Cell> cells = remembered.around(OVERWORLD, 0, 0, 2048, List.of());
        PositionsMessage.Mobs read = PositionsMessage.read(PositionsMessage.mobs(OVERWORLD, 0, 0, 2048, cells)).mobs();
        int expected = 0;
        for (PositionsMessage.Cell cell : cells) expected += cell.mobs().size();
        assertEquals(expected, read.mobs().size());
        assertEquals(2048, read.radius());
    }

    /**
     * Square by square with far more than fit: within the game's size, and every mob inside the
     * circle sent, so that none left out is taken for gone.
     */
    @Test
    void cutsTheSquaresToTheGamesSize() {
        RememberedMobs remembered = new RememberedMobs();
        String worn = "{equipment:{head:{id:\"minecraft:iron_helmet\",count:1}}}";
        // Ties on purpose: many mobs at the same distance.
        for (int i = 0; i < 60_000; i++) {
            double angle = i * 0.618, distance = i * 7919L % 2048;
            remembered.put(new PositionsMessage.Mob(new UUID(1, i), Math.cos(angle) * distance, 64,
                    Math.sin(angle) * distance, 1 + i % 5, OVERWORLD, i % 3 == 0, i % 7, worn));
        }
        List<PositionsMessage.Cell> cells = remembered.around(OVERWORLD, 0, 0, 2048, List.of());
        byte[] message = PositionsMessage.mobs(OVERWORLD, 0, 0, 2048, cells);
        assertTrue(message.length <= PositionsMessage.MAX_BYTES, message.length + " bytes");
        PositionsMessage.Mobs read = PositionsMessage.read(message).mobs();
        assertTrue(read.mobs().size() > 1000 && read.mobs().size() < 60_000, read.mobs().size() + " mobs");
        assertTrue(read.radius() > 0 && read.radius() < 2048, "circle " + read.radius());
        java.util.Set<UUID> sent = new java.util.HashSet<>();
        for (PositionsMessage.Mob mob : read.mobs()) sent.add(mob.id());
        for (PositionsMessage.Mob mob : remembered.values()) {
            if (read.covers(mob.dimension(), mob.x(), mob.z())) assertTrue(sent.contains(mob.id()), "left out inside the circle: " + mob);
        }
    }

    /** The records the server keeps for each mob give the very bytes it would have encoded, whole or cut. */
    @Test
    void keptRecordsGiveTheSameMessage() {
        RememberedMobs remembered = new RememberedMobs();
        String worn = "{equipment:{head:{id:\"minecraft:iron_helmet\",count:1}}}";
        for (int i = 0; i < 30_000; i++) {
            double angle = i * 0.618, distance = i * (2047.0 / 30_000);
            remembered.put(new PositionsMessage.Mob(new UUID(4, i), Math.cos(angle) * distance, 64,
                    Math.sin(angle) * distance, 1 + i % 5, OVERWORLD, i % 3 == 0, i % 7, i % 2 == 0 ? worn : null));
        }
        for (int limit : new int[] {PositionsMessage.MAX_BYTES, 4 * PositionsMessage.MAX_BYTES}) {
            List<PositionsMessage.Cell> kept = remembered.around(OVERWORLD, 0, 0, 2048, List.of());
            List<PositionsMessage.Cell> bare = new ArrayList<>();
            for (PositionsMessage.Cell cell : kept) bare.add(new PositionsMessage.Cell(cell.nearest(), cell.mobs()));
            assertTrue(java.util.Arrays.equals(PositionsMessage.mobs(OVERWORLD, 0, 0, 2048, bare, limit),
                    PositionsMessage.mobs(OVERWORLD, 0, 0, 2048, kept, limit)), "limit " + limit);
        }
    }

    /** Squares read back as written, kept records or not; the exact bytes of a small one. */
    @Test
    void writesAndReadsSquares() {
        PositionsMessage.Mob horse = new PositionsMessage.Mob(HORSE, 1.5, 70, -2.5, 1, OVERWORLD, true, 513,
                "{SaddleItem:{id:\"minecraft:saddle\"}}");
        List<byte[]> kept = new ArrayList<>();
        kept.add(PositionsMessage.ownRecord(horse));
        List<byte[]> none = new ArrayList<>();
        none.add(null);
        List<PositionsMessage.SquareOut> squares = List.of(PositionsMessage.SquareOut.drop(3, -4),
                new PositionsMessage.SquareOut(0, -1, false, List.of(horse), kept),
                new PositionsMessage.SquareOut(-2, 7, false, List.of(), List.of()));
        PositionsMessage.SquaresWritten written = PositionsMessage.squares(OVERWORLD, 128, true, squares);
        assertEquals(3, written.sent());
        List<PositionsMessage.SquareOut> encodedHere = List.of(squares.get(0),
                new PositionsMessage.SquareOut(0, -1, false, List.of(horse), none), squares.get(2));
        assertEquals(HexFormat.of().formatHex(written.data()),
                HexFormat.of().formatHex(PositionsMessage.squares(OVERWORLD, 128, true, encodedHere).data()));
        PositionsMessage.Squares read = PositionsMessage.read(written.data()).squares();
        assertEquals(OVERWORLD, read.dimension());
        assertEquals(128, read.size());
        assertTrue(read.full());
        assertEquals(List.of(
                new PositionsMessage.Square(3, -4, PositionsMessage.SquareState.DROPPED, List.of()),
                new PositionsMessage.Square(0, -1, PositionsMessage.SquareState.WHOLE, List.of(horse)),
                new PositionsMessage.Square(-2, 7, PositionsMessage.SquareState.WHOLE, List.of())), read.squares());
        byte[] small = PositionsMessage.squares(OVERWORLD, 128, false, List.of(PositionsMessage.SquareOut.drop(1, 2))).data();
        // Versions, the kind, the table, the head (its length, the dimension, 128, not full), one square (dropped, no mob).
        assertEquals("00000007" + "00000003" + "04" + "01" + "0013" + hex(OVERWORLD)
                + "04" + "00" + "8001" + "00"
                + "01" + "0a" + "00000001" + "00000002" + "02" + "00", HexFormat.of().formatHex(small));
    }

    @Test
    void choosesTheNearestPlayers() {
        List<PositionsMessage.Player> players = List.of(
                new PositionsMessage.Player("Far", 500, 64, 0, 0f, OVERWORLD, false, false, null),
                new PositionsMessage.Player("Elsewhere", 1, 64, 0, 0f, NETHER, false, false, null),
                new PositionsMessage.Player("Near", 10, 64, 0, 0f, OVERWORLD, false, false, null),
                new PositionsMessage.Player("Middle", 0, 64, 100, 0f, OVERWORLD, false, false, null));
        assertEquals(List.of("Near", "Middle"), names(PlayerLists.nearest(players, OVERWORLD, 0, 0, 2)));
        assertEquals(List.of("Near", "Middle", "Far", "Elsewhere"), names(PlayerLists.nearest(players, OVERWORLD, 0, 0, 9)));
        assertEquals(List.of("Elsewhere"), names(PlayerLists.nearest(players, NETHER, 0, 0, 1)));
        assertEquals(List.of(), PlayerLists.nearest(players, OVERWORLD, 0, 0, 0));
    }

    /** {@code count} players on 2000 bytes of mount each, a block apart. */
    private static List<PositionsMessage.Player> mounted(int count, boolean online) {
        PositionsMessage.Mount mount = new PositionsMessage.Mount("minecraft:horse", "x".repeat(2000), 0, 0, 0, 0f, 0f);
        List<PositionsMessage.Player> players = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            players.add(new PositionsMessage.Player("P" + i, i, 64, 0, 0f, OVERWORLD, online, true, null, mount));
        }
        return players;
    }

    private static List<String> names(List<PositionsMessage.Player> players) {
        return players.stream().map(PositionsMessage.Player::name).toList();
    }

    private static String hex(String text) {
        return HexFormat.of().formatHex(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static byte[] bytes(String hex) {
        return HexFormat.of().parseHex(hex);
    }

    @Test
    void sharesTheSeedWithTheDimensionsAClientCanBuild() {
        PositionsMessage.Seed seed = new PositionsMessage.Seed(-123456789L, List.of(
                new PositionsMessage.SeedGround("minecraft:overworld", "minecraft:overworld", "minecraft:overworld")));
        PositionsMessage.Decoded read = PositionsMessage.read(PositionsMessage.seed(seed));
        assertNotNull(read);
        assertEquals(PositionsMessage.SEED, read.kind());
        assertEquals(seed, read.seed());
        PositionsMessage.Decoded none = PositionsMessage.read(PositionsMessage.seed(PositionsMessage.Seed.NONE));
        assertNotNull(none);
        assertEquals(PositionsMessage.Seed.NONE, none.seed());
    }
}
