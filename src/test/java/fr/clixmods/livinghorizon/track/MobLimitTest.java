package fr.clixmods.livinghorizon.track;

import fr.clixmods.livinghorizon.ServerConfig;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The owner's {@code maxSharedMobs}: the mobs seen longest ago go first, none with no limit. */
class MobLimitTest {
    /** Mobs 0 to {@code count - 1}, the one seen longest ago first, as the publisher keeps them. */
    private static LinkedHashMap<Integer, String> mobs(int count) {
        LinkedHashMap<Integer, String> mobs = new LinkedHashMap<>();
        for (int i = 0; i < count; i++) mobs.put(i, "mob " + i);
        return mobs;
    }

    @Test
    void forgetsTheMobsSeenLongestAgo() {
        LinkedHashMap<Integer, String> mobs = mobs(10);
        assertTrue(MobLimit.trim(mobs, 3));
        assertEquals(List.of(7, 8, 9), List.copyOf(mobs.keySet()));
    }

    @Test
    void keepsEveryMobWithinTheLimit() {
        LinkedHashMap<Integer, String> mobs = mobs(5);
        assertFalse(MobLimit.trim(mobs, 5));
        assertFalse(MobLimit.trim(mobs, 20000));
        assertEquals(5, mobs.size());
    }

    @Test
    void keepsEveryMobWithNoLimit() {
        LinkedHashMap<Integer, String> mobs = mobs(50_000);
        assertFalse(MobLimit.trim(mobs, ServerConfig.UNLIMITED));
        assertEquals(50_000, mobs.size());
    }

    @Test
    void keepsNoneAtZero() {
        LinkedHashMap<Integer, String> mobs = mobs(4);
        assertTrue(MobLimit.trim(mobs, 0));
        assertTrue(mobs.isEmpty());
    }
}
