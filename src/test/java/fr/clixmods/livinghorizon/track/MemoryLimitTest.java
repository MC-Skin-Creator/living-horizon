package fr.clixmods.livinghorizon.track;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Past its limit the memory lets the mobs met longest ago go, never one the player sees or the server brings back. */
class MemoryLimitTest {
    private final List<UUID> met = new ArrayList<>();

    MemoryLimitTest() {
        for (int i = 0; i < 10; i++) met.add(new UUID(0x4000L, 0x8000000000000000L | i));
    }

    @Test
    void theOldestGoFirst() {
        assertEquals(met.subList(0, 4), MobMemory.pastLimit(met, Set.of(), 6));
    }

    @Test
    void thoseDrawnOrSharedStay() {
        Set<UUID> kept = Set.of(met.get(0), met.get(2));
        assertEquals(List.of(met.get(1), met.get(3)), MobMemory.pastLimit(met, kept, 6));
    }

    /** Past <i>Max Mobs</i>, one a block nearer does not take the place of one already drawn. */
    @Test
    void oneDrawnKeepsItsPlace() {
        assertTrue(MobMemory.rank(240, true) < MobMemory.rank(239, false));
        assertTrue(MobMemory.rank(240, true) > MobMemory.rank(200, false));
        assertTrue(MobMemory.rank(240, true) > MobMemory.rank(239, true));
    }

    /** A few places come and go as mobs pass from the game to the mod: those drawn keep theirs, no other takes one for a moment. */
    @Test
    void theLastPlacesAreForThoseDrawn() {
        assertTrue(MobMemory.taken(511, true, 512));
        assertFalse(MobMemory.taken(512, true, 512));
        assertTrue(MobMemory.taken(495, false, 512));
        assertFalse(MobMemory.taken(496, false, 512));
        assertTrue(MobMemory.taken(17, false, 18));
        assertFalse(MobMemory.taken(0, false, 0));
    }

    @Test
    void nothingGoesWithinTheLimit() {
        assertEquals(List.of(), MobMemory.pastLimit(met, Set.copyOf(met.subList(0, 4)), 6));
        assertEquals(List.of(), MobMemory.pastLimit(met, Set.copyOf(met), 0));
    }
}
