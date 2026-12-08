package fr.clixmods.livinghorizon.render.impostor;

import fr.clixmods.livinghorizon.GameBoot;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What an impostor key is made of: the values counted in its hash, and the restless ones it
 * learns to leave out. A key that changes while the look does not bakes the figure over and over.
 */
class ImpostorKeyTest {
    private static final String COW = "minecraft:cow";
    private static final long MINUTE = 60_000;

    @BeforeAll
    static void boot() {
        GameBoot.start();
    }

    @Test
    void picturesOfAWalkHaveKeysOfTheirOwn() {
        ImpostorKey rest = new ImpostorKey(COW, 1234L);
        assertEquals(rest, ImpostorKey.frame(rest, 0));
        assertNull(ImpostorKey.walk(rest));
        ImpostorKey first = ImpostorKey.frame(rest, 1), second = ImpostorKey.frame(rest, 2);
        assertNotEquals(rest, first);
        assertNotEquals(first, second);
        assertEquals(COW, first.type());
        // The same in every game, as the resting key is: kept on disk.
        assertEquals(first, ImpostorKey.frame(new ImpostorKey(COW, 1234L), 1));
        assertEquals(new ImpostorKey.Walk(rest, 2), ImpostorKey.walk(second));
        // Never the key of a picture seen from a height.
        for (int height = 0; height < ImpostorViews.HEIGHTS.length; height++) {
            assertNotEquals(first, ImpostorKey.seenFrom(rest, height));
            assertNotEquals(second, ImpostorKey.seenFrom(rest, height));
        }
        ImpostorKey.forget(first);
        assertNull(ImpostorKey.walk(first));
    }

    @Test
    void numbersAndFlagsAreBits() {
        assertEquals(0L, ImpostorKey.bits(null));
        assertEquals(1L, ImpostorKey.bits(true));
        assertEquals(0L, ImpostorKey.bits(false));
        assertEquals(0xFFL, ImpostorKey.bits((byte) -1));
        assertEquals(0xFFFFFFFFL, ImpostorKey.bits(-1));
        assertNull(ImpostorKey.bits("a name"));
        assertNull(ImpostorKey.bits(2.5f));
    }

    @Test
    void theOrderOfTheValuesDoesNotCount() {
        Map<Integer, Object> one = new LinkedHashMap<>(), other = new LinkedHashMap<>();
        one.put(3, 7);
        one.put(17, "variant");
        other.put(17, "variant");
        other.put(3, 7);
        assertEquals(ImpostorKey.hash(17, one, Map.of()), ImpostorKey.hash(17, other, Map.of()));
    }

    @Test
    void sizesAFewPercentApartShareAStep() {
        assertEquals(ImpostorKey.size(1.2f), ImpostorKey.size(1.22f));
        // An Ice and Fire dragon's box from hatchling to adult: no two ages a quarter apart share one.
        assertNotEquals(ImpostorKey.size(1.2f), ImpostorKey.size(1.5f));
        assertNotEquals(ImpostorKey.size(1.2f), ImpostorKey.size(8.4f));
        assertEquals(ImpostorKey.size(0f), ImpostorKey.size(-1f));
    }

    @Test
    void aValueAtZeroCountsAsUnset() {
        assertEquals(ImpostorKey.hash(17, Map.of(), Map.of()), ImpostorKey.hash(17, Map.of(5, 0), Map.of()));
        assertEquals(ImpostorKey.hash(17, Map.of(), Map.of()), ImpostorKey.hash(17, Map.of(5, false), Map.of()));
        assertNotEquals(ImpostorKey.hash(17, Map.of(), Map.of()), ImpostorKey.hash(17, Map.of(5, 1), Map.of()));
    }

    @Test
    void restlessBitsAreLeftOut() {
        Map<Integer, Long> restless = Map.of(5, 0b100L);
        // Only the restless bit differs: the same key.
        assertEquals(ImpostorKey.hash(17, Map.of(5, 0b001), restless), ImpostorKey.hash(17, Map.of(5, 0b101), restless));
        // Nothing but the restless bit set: as if unset.
        assertEquals(ImpostorKey.hash(17, Map.of(), restless), ImpostorKey.hash(17, Map.of(5, 0b100), restless));
        // Another bit still counts.
        assertNotEquals(ImpostorKey.hash(17, Map.of(5, 0b001), restless), ImpostorKey.hash(17, Map.of(5, 0b011), restless));
    }

    @Test
    void aRestlessValueThatIsNotANumberIsLeftOutWhole() {
        Map<Integer, Long> restless = Map.of(9, -1L);
        assertEquals(ImpostorKey.hash(17, Map.of(9, "one"), restless), ImpostorKey.hash(17, Map.of(9, "two"), restless));
        assertNotEquals(ImpostorKey.hash(17, Map.of(9, "one"), Map.of()), ImpostorKey.hash(17, Map.of(9, "two"), Map.of()));
    }

    @Test
    void oneChangeTeachesNothing() {
        Map<String, Map<Integer, Long>> restless = new HashMap<>();
        Map<Integer, ImpostorKey.Change> changes = new HashMap<>();
        assertFalse(ImpostorKey.learn(restless, COW, Map.of(5, 1), Map.of(5, 3), changes, 0));
        assertTrue(restless.isEmpty());
        assertEquals(0b010L, changes.get(5).bits());
    }

    @Test
    void aValueChangingTwiceWithinAMinuteIsRestless() {
        Map<String, Map<Integer, Long>> restless = new HashMap<>();
        Map<Integer, ImpostorKey.Change> changes = new HashMap<>();
        ImpostorKey.learn(restless, COW, Map.of(5, 0b001), Map.of(5, 0b011), changes, 0);
        assertTrue(ImpostorKey.learn(restless, COW, Map.of(5, 0b011), Map.of(5, 0b111), changes, MINUTE - 1));
        // The bits that changed both times: those flags, and no others.
        assertEquals(0b110L, restless.get(COW).get(5));
        // The same again teaches nothing new.
        assertFalse(ImpostorKey.learn(restless, COW, Map.of(5, 0b111), Map.of(5, 0b011), changes, MINUTE));
    }

    @Test
    void twoChangesFarApartAreNot() {
        Map<String, Map<Integer, Long>> restless = new HashMap<>();
        Map<Integer, ImpostorKey.Change> changes = new HashMap<>();
        ImpostorKey.learn(restless, COW, Map.of(5, 1), Map.of(5, 2), changes, 0);
        assertFalse(ImpostorKey.learn(restless, COW, Map.of(5, 2), Map.of(5, 3), changes, MINUTE));
        assertTrue(restless.isEmpty());
    }

    @Test
    void aValueThatComesAndGoesIsANumberGoingToZero() {
        Map<String, Map<Integer, Long>> restless = new HashMap<>();
        Map<Integer, ImpostorKey.Change> changes = new HashMap<>();
        ImpostorKey.learn(restless, COW, Map.of(), Map.of(5, 4), changes, 0);
        ImpostorKey.learn(restless, COW, Map.of(5, 4), Map.of(), changes, 1000);
        assertEquals(4L, restless.get(COW).get(5));
    }

    @Test
    void aChangingValueThatIsNotANumberIsRestlessWhole() {
        Map<String, Map<Integer, Long>> restless = new HashMap<>();
        Map<Integer, ImpostorKey.Change> changes = new HashMap<>();
        ImpostorKey.learn(restless, COW, Map.of(9, "a"), Map.of(9, "b"), changes, 0);
        ImpostorKey.learn(restless, COW, Map.of(9, "b"), Map.of(9, "c"), changes, 1000);
        assertEquals(-1L, restless.get(COW).get(9));
    }

    @Test
    void thePostureIsPartOfTheKey() {
        ImpostorKey standing = new ImpostorKey(ImpostorKey.PLAYER, 42);
        assertEquals(ImpostorKey.STANDING, standing.posture());
        assertNotEquals(standing, new ImpostorKey(ImpostorKey.PLAYER, 42, ImpostorKey.SEATED));
        assertNotEquals(new ImpostorKey(ImpostorKey.PLAYER, 42, ImpostorKey.LYING),
                new ImpostorKey(ImpostorKey.PLAYER, 42, ImpostorKey.SEATED));
        assertEquals(standing, new ImpostorKey(ImpostorKey.PLAYER, 42, ImpostorKey.STANDING));
    }

    private enum Colour { RED, GREEN }

    private record Part(int size, String name, Colour colour) {
    }

    /** A record's values, ids in any order: the key the sorted stream and the record's parts gave, kept on disk. */
    @Test
    void hashIsTheOneKeptOnDisk() {
        java.util.Random random = new java.util.Random(448);
        for (int round = 0; round < 2000; round++) {
            Map<Integer, Object> values = new HashMap<>();
            Map<Integer, Long> restless = new HashMap<>();
            for (int i = random.nextInt(12); i > 0; i--) {
                int id = random.nextInt(40);
                values.put(id, switch (random.nextInt(5)) {
                    case 0 -> random.nextInt(4);
                    case 1 -> random.nextBoolean();
                    case 2 -> "name" + random.nextInt(3);
                    case 3 -> new Part(random.nextInt(3), "part" + random.nextInt(2), Colour.values()[random.nextInt(2)]);
                    default -> java.util.Optional.of(Colour.values()[random.nextInt(2)]);
                });
                if (random.nextInt(4) == 0) restless.put(id, random.nextBoolean() ? -1L : 1L);
            }
            assertEquals(hashAsItWas(17, values, restless), ImpostorKey.hash(17, values, restless), values.toString());
        }
    }

    /** Learning value by value gives what the union of both maps' ids gave. */
    @Test
    void learnIsAsItWas() {
        java.util.Random random = new java.util.Random(448);
        Map<String, Map<Integer, Long>> restless = new HashMap<>(), expected = new HashMap<>();
        Map<Integer, ImpostorKey.Change> changes = new HashMap<>(), expectedChanges = new HashMap<>();
        Map<Integer, Object> before = new HashMap<>();
        for (int round = 0; round < 2000; round++) {
            Map<Integer, Object> after = new HashMap<>();
            for (int i = random.nextInt(8); i > 0; i--) {
                int id = random.nextInt(16);
                after.put(id, random.nextInt(3) == 0 ? "text" + random.nextInt(2) : random.nextInt(8));
            }
            long now = round * 7000L;
            assertEquals(learnAsItWas(expected, COW, before, after, expectedChanges, now),
                    ImpostorKey.learn(restless, COW, before, after, changes, now));
            assertEquals(expected, restless);
            assertEquals(expectedChanges, changes);
            before = after;
        }
    }

    private static long hashAsItWas(long hash, Map<Integer, Object> values, Map<Integer, Long> restless) {
        for (int id : values.keySet().stream().sorted().toList()) {
            Object data = values.get(id);
            long mask = restless.getOrDefault(id, 0L);
            Long bits = ImpostorKey.bits(data);
            long seen;
            if (bits != null) {
                seen = bits & ~mask;
                if (seen == 0) continue;
            } else {
                if (mask != 0) continue;
                seen = stableAsItWas(data);
            }
            hash = hash * 31 + id;
            hash = hash * 31 + seen;
        }
        return hash;
    }

    private static long stableAsItWas(Object value) {
        if (value instanceof Number || value instanceof Boolean || value instanceof String) return value.hashCode();
        if (value instanceof Enum<?> constant) return constant.name().hashCode();
        if (value instanceof java.util.Optional<?> optional) return optional.isPresent() ? 31 + stableAsItWas(optional.get()) : 0;
        try {
            long hash = 7;
            for (java.lang.reflect.RecordComponent part : value.getClass().getRecordComponents()) {
                hash = hash * 31 + stableAsItWas(part.getAccessor().invoke(value));
            }
            return hash;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static boolean learnAsItWas(Map<String, Map<Integer, Long>> restless, String type, Map<Integer, Object> before,
                                        Map<Integer, Object> after, Map<Integer, ImpostorKey.Change> changes, long now) {
        boolean any = false;
        java.util.Set<Integer> ids = new java.util.HashSet<>(before.keySet());
        ids.addAll(after.keySet());
        for (int id : ids) {
            Object was = before.get(id), is = after.get(id);
            if (java.util.Objects.equals(was, is)) continue;
            Long a = ImpostorKey.bits(was), b = ImpostorKey.bits(is);
            long changed = a != null && b != null ? a ^ b : -1L;
            ImpostorKey.Change last = changes.get(id);
            if (last != null && now - last.when() < 60_000) {
                Map<Integer, Long> masks = restless.computeIfAbsent(type, ignoredType -> new HashMap<>());
                long mask = masks.getOrDefault(id, 0L), more = mask | changed | last.bits();
                if (more != mask) {
                    masks.put(id, more);
                    any = true;
                }
            }
            changes.put(id, new ImpostorKey.Change(now, changed));
        }
        return any;
    }
}
