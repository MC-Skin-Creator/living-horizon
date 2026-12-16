package fr.clixmods.livinghorizon.track;

import fr.clixmods.livinghorizon.ServerConfig;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The mobs a server remembers: the owner's limit, the one seen longest ago first, and the grid that finds those near a player. */
class RememberedMobsTest {
    private static final String OVERWORLD = "minecraft:overworld";
    private static final String NETHER = "minecraft:the_nether";

    private static PositionsMessage.Mob mob(int id, double x, double z, String dimension) {
        return new PositionsMessage.Mob(new UUID(0, id), x, 64, z, 1, dimension, false, 0);
    }

    /** Mobs 0 to {@code count - 1}, the one seen longest ago first, as the publisher keeps them. */
    private static RememberedMobs mobs(int count) {
        RememberedMobs mobs = new RememberedMobs();
        for (int i = 0; i < count; i++) mobs.put(mob(i, i, 0, OVERWORLD));
        return mobs;
    }

    private static List<Long> ids(RememberedMobs mobs) {
        List<Long> ids = new ArrayList<>();
        for (PositionsMessage.Mob mob : mobs.values()) ids.add(mob.id().getLeastSignificantBits());
        return ids;
    }

    private static Set<UUID> idsAround(RememberedMobs mobs, String dimension, double x, double z, double range) {
        Set<UUID> ids = new HashSet<>();
        for (PositionsMessage.Cell cell : mobs.around(dimension, x, z, range, List.of())) {
            for (PositionsMessage.Mob mob : cell.mobs()) assertTrue(ids.add(mob.id()), "sent twice: " + mob);
        }
        return ids;
    }

    @Test
    void forgetsTheMobsSeenLongestAgo() {
        RememberedMobs mobs = mobs(10);
        assertTrue(mobs.trim(3));
        assertEquals(List.of(7L, 8L, 9L), ids(mobs));
        // Gone from the grid too.
        assertEquals(3, idsAround(mobs, OVERWORLD, 0, 0, 2048).size());
    }

    @Test
    void keepsEveryMobWithinTheLimit() {
        RememberedMobs mobs = mobs(5);
        assertFalse(mobs.trim(5));
        assertFalse(mobs.trim(ServerConfig.DEFAULT_MAX_SHARED_MOBS));
        assertEquals(5, mobs.size());
    }

    @Test
    void keepsEveryMobWithNoLimit() {
        RememberedMobs mobs = mobs(50_000);
        assertFalse(mobs.trim(ServerConfig.UNLIMITED));
        assertEquals(50_000, mobs.size());
    }

    @Test
    void keepsNoneAtZero() {
        RememberedMobs mobs = mobs(4);
        assertTrue(mobs.trim(0));
        assertEquals(0, mobs.size());
        assertTrue(mobs.around(OVERWORLD, 0, 0, 2048, List.of()).isEmpty());
    }

    @Test
    void aMobSeenAgainGoesLastAndOneReadAgainKeepsItsPlace() {
        RememberedMobs mobs = mobs(3);
        mobs.putLast(mob(0, 0, 0, OVERWORLD));
        assertEquals(List.of(1L, 2L, 0L), ids(mobs));
        mobs.put(mob(1, 1, 0, OVERWORLD));
        assertEquals(List.of(1L, 2L, 0L), ids(mobs));
    }

    @Test
    void aMobThatMovedIsFoundWhereItIsNow() {
        RememberedMobs mobs = new RememberedMobs();
        mobs.put(mob(1, 10, 10, OVERWORLD));
        mobs.putLast(mob(1, 5000, 5000, OVERWORLD));
        assertEquals(Set.of(), idsAround(mobs, OVERWORLD, 0, 0, 2048));
        assertEquals(Set.of(new UUID(0, 1)), idsAround(mobs, OVERWORLD, 5000, 5000, 100));
        // Through a portal.
        mobs.putLast(mob(1, 5000, 5000, NETHER));
        assertEquals(Set.of(), idsAround(mobs, OVERWORLD, 5000, 5000, 100));
        assertEquals(Set.of(new UUID(0, 1)), idsAround(mobs, NETHER, 5000, 5000, 100));
        assertEquals(mobs.get(new UUID(0, 1)), mobs.remove(new UUID(0, 1)));
        assertNull(mobs.remove(new UUID(0, 1)));
        assertEquals(Set.of(), idsAround(mobs, NETHER, 5000, 5000, 100));
    }

    /** The record kept for a mob is made again once it moved: the message says where it is now. */
    @Test
    void aMobThatMovedIsSentWhereItIsNow() {
        RememberedMobs mobs = new RememberedMobs();
        mobs.put(mob(1, 10, 10, OVERWORLD));
        assertEquals(10, sentX(mobs), 1e-9);
        // Seen again where it was: the same.
        mobs.putLast(mob(1, 10, 10, OVERWORLD));
        assertEquals(10, sentX(mobs), 1e-9);
        // A step in its square, then into the next.
        mobs.putLast(mob(1, 11, 10, OVERWORLD));
        assertEquals(11, sentX(mobs), 1e-9);
        mobs.put(mob(1, 300, 10, OVERWORLD));
        assertEquals(300, sentX(mobs), 1e-9);
    }

    private static double sentX(RememberedMobs mobs) {
        byte[] message = PositionsMessage.mobs(OVERWORLD, 0, 0, 2048, mobs.around(OVERWORLD, 0, 0, 2048, List.of()));
        PositionsMessage.Mobs read = PositionsMessage.read(message).mobs();
        assertEquals(1, read.mobs().size());
        return read.mobs().get(0).x();
    }

    @Test
    void forgetsTheGoneInOneDimensionOnly() {
        RememberedMobs mobs = new RememberedMobs();
        mobs.put(mob(1, 0, 0, OVERWORLD));
        mobs.put(mob(2, 300, 0, OVERWORLD));
        mobs.put(mob(3, 0, 0, NETHER));
        mobs.removeIf(OVERWORLD, mob -> mob.x() < 100);
        assertEquals(List.of(2L, 3L), ids(mobs));
        assertEquals(Set.of(new UUID(0, 2)), idsAround(mobs, OVERWORLD, 0, 0, 2048));
        assertEquals(Set.of(new UUID(0, 3)), idsAround(mobs, NETHER, 0, 0, 2048));
    }

    /** The grid finds exactly the mobs a look at every one finds, square by square, the nearest square first. */
    @Test
    void findsWhatALookAtEveryMobFinds() {
        Random random = new Random(42);
        RememberedMobs mobs = new RememberedMobs();
        List<PositionsMessage.Mob> all = new ArrayList<>();
        for (int i = 0; i < 20_000; i++) {
            PositionsMessage.Mob mob = mob(i, random.nextGaussian() * 3000, random.nextGaussian() * 3000,
                    i % 4 == 0 ? NETHER : OVERWORLD);
            mobs.put(mob);
            all.add(mob);
        }
        for (int look = 0; look < 20; look++) {
            double x = random.nextGaussian() * 3000, z = random.nextGaussian() * 3000;
            PositionsMessage.Mobs circle = new PositionsMessage.Mobs(List.of(), OVERWORLD, x, z, 2048);
            Set<UUID> expected = new HashSet<>();
            for (PositionsMessage.Mob mob : all) if (circle.covers(mob.dimension(), mob.x(), mob.z())) expected.add(mob.id());
            assertEquals(expected, idsAround(mobs, OVERWORLD, x, z, 2048));
            double last = -1;
            for (PositionsMessage.Cell cell : mobs.around(OVERWORLD, x, z, 2048, List.of())) {
                assertTrue(cell.nearest() >= last);
                last = cell.nearest();
                for (PositionsMessage.Mob mob : cell.mobs()) {
                    assertTrue(Math.hypot(mob.x() - x, mob.z() - z) >= cell.nearest() - 1e-9, "nearer than its square");
                }
            }
        }
    }

    /** Many squares held, more than round a player: the window is looked at square by square, seeds included. */
    @Test
    void putsTheSeedsMobsInTheirSquaresInABusyWorld() {
        RememberedMobs mobs = new RememberedMobs();
        int id = 0;
        for (int cx = -40; cx < 40; cx++) {
            for (int cz = -40; cz < 40; cz++) mobs.put(mob(id++, cx * RememberedMobs.CELL + 5, cz * RememberedMobs.CELL + 5, OVERWORLD));
        }
        List<PositionsMessage.Mob> seeds = List.of(mob(-1, 10, 10, OVERWORLD), mob(-2, 9000, 0, OVERWORLD));
        Set<UUID> found = new HashSet<>();
        for (PositionsMessage.Cell cell : mobs.around(OVERWORLD, 0, 0, 2048, seeds)) {
            for (PositionsMessage.Mob mob : cell.mobs()) found.add(mob.id());
        }
        assertTrue(found.contains(new UUID(0, -1)));
        assertFalse(found.contains(new UUID(0, -2)));
    }

    @Test
    void putsTheSeedsMobsInTheirSquares() {
        RememberedMobs mobs = new RememberedMobs();
        mobs.put(mob(1, 1000, 0, OVERWORLD));
        List<PositionsMessage.Mob> seeds = List.of(mob(2, 10, 0, OVERWORLD), mob(3, 9000, 0, OVERWORLD));
        List<PositionsMessage.Cell> cells = mobs.around(OVERWORLD, 0, 0, 2048, seeds);
        assertEquals(2, cells.size());
        assertEquals(List.of(seeds.get(0)), cells.get(0).mobs());
        assertEquals(1, cells.get(1).mobs().size());
    }
}
