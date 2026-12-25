package fr.clixmods.livinghorizon.track;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a player sent squares is sent: what changed since, and nothing else. */
class SquareSyncTest {
    private static final String OVERWORLD = "minecraft:overworld";
    private static final String NETHER = "minecraft:the_nether";
    private static final double RANGE = 512;
    /** A square's side. */
    private static final int C = RememberedMobs.CELL;

    private static PositionsMessage.Mob mob(int id, double x, double z) {
        return mob(id, x, z, OVERWORLD);
    }

    private static PositionsMessage.Mob mob(int id, double x, double z, String dimension) {
        return new PositionsMessage.Mob(new UUID(0, id), x, 64, z, 1, dimension, false, 0);
    }

    private static PositionsMessage.Squares read(byte[] message) {
        assertNotNull(message);
        PositionsMessage.Decoded decoded = PositionsMessage.read(message);
        assertNotNull(decoded);
        assertEquals(PositionsMessage.SQUARES, decoded.kind());
        return decoded.squares();
    }

    /** The squares that came with mobs, by their corner. */
    private static Set<String> withMobs(PositionsMessage.Squares squares) {
        Set<String> found = new HashSet<>();
        for (PositionsMessage.Square square : squares.squares()) {
            if (!square.mobs().isEmpty()) found.add(square.cx() + "," + square.cz());
        }
        return found;
    }

    @Test
    void sendsEverySquareInReachOnceThenNothing() {
        RememberedMobs mobs = new RememberedMobs();
        mobs.put(mob(1, 10, 10));
        mobs.put(mob(2, 2 * C + 10, 10));
        mobs.put(mob(3, 5000, 10));
        SquareSync sync = new SquareSync();
        PositionsMessage.Squares first = read(sync.next(mobs, OVERWORLD, 0, 0, RANGE));
        assertTrue(first.full());
        assertEquals(Set.of("0,0", "2,0"), withMobs(first));
        // The empty ones in reach too, so that what the player remembers there is checked.
        assertTrue(first.squares().size() > 20, first.squares().size() + " squares");
        for (PositionsMessage.Square square : first.squares()) assertEquals(PositionsMessage.SquareState.WHOLE, square.state());
        assertNull(sync.next(mobs, OVERWORLD, 0, 0, RANGE));
    }

    @Test
    void sendsOnlyTheSquaresThatChanged() {
        RememberedMobs mobs = new RememberedMobs();
        mobs.put(mob(1, 10, 10));
        mobs.put(mob(2, 2 * C + 10, 10));
        SquareSync sync = new SquareSync();
        sync.next(mobs, OVERWORLD, 0, 0, RANGE);
        // A step: nothing worth sending.
        mobs.putLast(mob(1, 10.5, 10));
        assertNull(sync.next(mobs, OVERWORLD, 0, 0, RANGE));
        // Farther, in its square: that square alone.
        mobs.putLast(mob(1, 20, 10));
        PositionsMessage.Squares moved = read(sync.next(mobs, OVERWORLD, 0, 0, RANGE));
        assertFalse(moved.full());
        assertEquals(1, moved.squares().size());
        assertEquals(20, moved.squares().get(0).mobs().get(0).x(), 1e-9);
        // Into the next square: both, the one it left empty.
        mobs.putLast(mob(1, C + 12, 10));
        PositionsMessage.Squares crossed = read(sync.next(mobs, OVERWORLD, 0, 0, RANGE));
        assertEquals(2, crossed.squares().size());
        assertEquals(Set.of("1,0"), withMobs(crossed));
        // Gone: its square, empty.
        mobs.remove(new UUID(0, 2));
        PositionsMessage.Squares gone = read(sync.next(mobs, OVERWORLD, 0, 0, RANGE));
        assertEquals(1, gone.squares().size());
        assertTrue(gone.squares().get(0).mobs().isEmpty());
        assertEquals(PositionsMessage.SquareState.WHOLE, gone.squares().get(0).state());
    }

    @Test
    void dropsWhatLeftTheirReachAndSendsWhatCameIn() {
        RememberedMobs mobs = new RememberedMobs();
        mobs.put(mob(1, 10, 10));
        mobs.put(mob(2, 3000, 10));
        SquareSync sync = new SquareSync();
        sync.next(mobs, OVERWORLD, 0, 0, RANGE);
        int held = sync.held();
        PositionsMessage.Squares walked = read(sync.next(mobs, OVERWORLD, 3000, 0, RANGE));
        String far = (3000 / C) + ",0";
        int dropped = 0;
        for (PositionsMessage.Square square : walked.squares()) {
            if (square.state() == PositionsMessage.SquareState.DROPPED) dropped++;
        }
        assertEquals(held, dropped, "every square near the old place dropped");
        assertEquals(PositionsMessage.SquareState.DROPPED, walked.squares().get(0).state(), "the dropped first");
        assertEquals(Set.of(far), withMobs(walked));
        // Back: sent again.
        assertEquals(Set.of("0,0"), withMobs(read(sync.next(mobs, OVERWORLD, 0, 0, RANGE))));
    }

    @Test
    void startsAgainInAnotherDimensionOrWhenReset() {
        RememberedMobs mobs = new RememberedMobs();
        mobs.put(mob(1, 10, 10));
        mobs.put(mob(2, 10, 10, NETHER));
        SquareSync sync = new SquareSync();
        sync.next(mobs, OVERWORLD, 0, 0, RANGE);
        PositionsMessage.Squares nether = read(sync.next(mobs, NETHER, 0, 0, RANGE));
        assertTrue(nether.full());
        assertEquals(NETHER, nether.dimension());
        assertEquals(Set.of("0,0"), withMobs(nether));
        sync.reset();
        assertTrue(read(sync.next(mobs, NETHER, 0, 0, RANGE)).full());
    }

    @Test
    void sendsTheRestOfACutMessageNext() {
        RememberedMobs mobs = new RememberedMobs();
        for (int i = 0; i < 400; i++) mobs.put(mob(i, (i % 20) * 40 - 400, (i / 20) * 40 - 400));
        SquareSync sync = new SquareSync();
        int total = 0, messages = 0;
        Set<UUID> seen = new HashSet<>();
        for (byte[] message; (message = sync.next(mobs, OVERWORLD, 0, 0, 1024, 3_000)) != null; messages++) {
            assertTrue(message.length <= 3_000, message.length + " bytes");
            for (PositionsMessage.Square square : read(message).squares()) {
                for (PositionsMessage.Mob mob : square.mobs()) assertTrue(seen.add(mob.id()), "sent twice");
                total += square.mobs().size();
            }
            assertTrue(messages < 100);
        }
        assertEquals(400, total);
        assertTrue(messages > 1);
    }

    @Test
    void sendsASquareTooLargeForAMessageInPart() {
        RememberedMobs mobs = new RememberedMobs();
        for (int i = 0; i < 200; i++) mobs.put(mob(i, 10 + i * 0.1, 10));
        SquareSync sync = new SquareSync();
        PositionsMessage.Squares first = read(sync.next(mobs, OVERWORLD, C / 2.0, C / 2.0, 0, 2_000));
        assertEquals(1, first.squares().size());
        PositionsMessage.Square part = first.squares().get(0);
        assertEquals(PositionsMessage.SquareState.PART, part.state());
        assertTrue(part.mobs().size() > 0 && part.mobs().size() < 200);
        // Not sent again and again.
        assertNull(sync.next(mobs, OVERWORLD, C / 2.0, C / 2.0, 0, 2_000));
    }

    @Test
    void sendsTheSeedsMobsWithTheirSquares() {
        RememberedMobs mobs = new RememberedMobs();
        mobs.put(mob(1, 10, 10));
        SquareSync sync = new SquareSync();
        sync.seeds(OVERWORLD, List.of(mob(-1, 2 * C + 10, 10)));
        assertEquals(Set.of("0,0", "2,0"), withMobs(read(sync.next(mobs, OVERWORLD, 0, 0, RANGE))));
        sync.seeds(OVERWORLD, List.of(mob(-1, 2 * C + 10, 10)));
        assertNull(sync.next(mobs, OVERWORLD, 0, 0, RANGE));
        // Its land generated: no longer foreseen.
        sync.seeds(OVERWORLD, List.of());
        PositionsMessage.Squares gone = read(sync.next(mobs, OVERWORLD, 0, 0, RANGE));
        assertEquals(1, gone.squares().size());
        assertTrue(gone.squares().get(0).mobs().isEmpty());
        // Those of another dimension are not sent here.
        sync.seeds(NETHER, List.of(mob(-2, 2 * C + 10, 10, NETHER)));
        assertNull(sync.next(mobs, OVERWORLD, 0, 0, RANGE));
    }

    @Test
    void saysOnceThatNoMobIsShared() {
        RememberedMobs mobs = new RememberedMobs();
        mobs.put(mob(1, 10, 10));
        SquareSync sync = new SquareSync();
        sync.next(mobs, OVERWORLD, 0, 0, RANGE);
        PositionsMessage.Squares none = read(sync.none(OVERWORLD));
        assertTrue(none.full());
        assertTrue(none.squares().isEmpty());
        assertNull(sync.none(OVERWORLD));
        // Shared again: everything.
        assertTrue(read(sync.next(mobs, OVERWORLD, 0, 0, RANGE)).full());
    }

    /** Standing still, they are sent what the log of changes holds; past what it forgot, every square is looked at again. */
    @Test
    void findsTheChangesThroughTheLogOrByLookingAgain() {
        RememberedMobs mobs = new RememberedMobs();
        mobs.put(mob(1, 10, 10));
        mobs.put(mob(2, 2 * C + 10, 10));
        SquareSync sync = new SquareSync();
        sync.next(mobs, OVERWORLD, 5, 5, RANGE);
        assertEquals(mobs.clock(), sync.upTo());
        mobs.forgetChanges(sync.upTo());
        assertTrue(mobs.changedSince(OVERWORLD, sync.upTo()).isEmpty());
        mobs.putLast(mob(1, 40, 10));
        assertEquals(1, mobs.changedSince(OVERWORLD, sync.upTo()).size());
        assertEquals(1, read(sync.next(mobs, OVERWORLD, 5, 5, RANGE)).squares().size());
        // Changes they were not sent, then forgotten: found all the same.
        long before = sync.upTo();
        mobs.putLast(mob(2, 2 * C + 40, 10));
        mobs.forgetChanges(mobs.clock());
        assertNull(mobs.changedSince(OVERWORLD, before));
        PositionsMessage.Squares found = read(sync.next(mobs, OVERWORLD, 5, 5, RANGE));
        assertEquals(1, found.squares().size());
        assertEquals(2 * C + 40, found.squares().get(0).mobs().get(0).x(), 1e-9);
    }

    @Test
    void holdsNoChangeBackWhileNothingIsShared() {
        SquareSync sync = new SquareSync();
        sync.none(OVERWORLD);
        assertEquals(Long.MAX_VALUE, sync.upTo());
    }
}
