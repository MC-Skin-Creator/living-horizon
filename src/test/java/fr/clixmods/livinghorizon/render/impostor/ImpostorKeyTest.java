package fr.clixmods.livinghorizon.render.impostor;

import fr.clixmods.livinghorizon.GameBoot;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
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

    @Test
    void aKindDrawnInTexturesOfItsOwnIsLearnt() {
        Map<String, Map<Integer, Long>> restless = new HashMap<>();
        Map<ImpostorKey, String> first = new HashMap<>();
        // Two cows of one look in the same texture: nothing learnt, the texture stays out of the key.
        assertFalse(ImpostorKey.learnTexture(restless, first, COW, 42, "quark:cow/1"));
        assertFalse(ImpostorKey.learnTexture(restless, first, COW, 42, "quark:cow/1"));
        assertEquals(0, ImpostorKey.textureHash(restless, COW, "quark:cow/1"));
        // Another look in another texture says nothing either: its look may be what dresses it.
        assertFalse(ImpostorKey.learnTexture(restless, first, COW, 43, "quark:cow/2"));
        assertEquals(0, ImpostorKey.textureHash(restless, COW, "quark:cow/2"));
        // One look in two textures: picked from something the key does not see, learnt once.
        assertTrue(ImpostorKey.learnTexture(restless, first, COW, 42, "quark:cow/3"));
        assertFalse(ImpostorKey.learnTexture(restless, first, COW, 42, "quark:cow/4"));
        assertNotEquals(ImpostorKey.textureHash(restless, COW, "quark:cow/1"), ImpostorKey.textureHash(restless, COW, "quark:cow/3"));
        assertNotEquals(0, ImpostorKey.textureHash(restless, COW, "quark:cow/1"));
        // Other kinds are left as they were.
        assertEquals(0, ImpostorKey.textureHash(restless, "minecraft:pig", "quark:pig/1"));
    }

    @Test
    void theOctahedralKeyOfALookIsMadeOnceForTheWayItIsBaked() {
        ImpostorKey cow = new ImpostorKey("minecraft:cow", 0x51A7E5L);
        ImpostorKey octa = ImpostorKey.octahedral(cow, 8, true, true);
        // Asked for every picture drawn: the same key, not another made each time.
        assertSame(octa, ImpostorKey.octahedral(cow, 8, true, true));
        assertEquals(cow, ImpostorKey.octahedral(octa).classic());
        // Baked another way, or another look: a key of its own.
        ImpostorKey coarse = ImpostorKey.octahedral(cow, 4, true, true);
        assertNotEquals(octa, coarse);
        assertEquals(4, ImpostorKey.octahedral(coarse).grid());
        assertEquals(octa, ImpostorKey.octahedral(cow, 8, true, true));
        assertNotEquals(octa, ImpostorKey.octahedral(new ImpostorKey("minecraft:cow", 0xBEEFL), 8, true, true));
        // Its sheet thrown away: asked for again, it is filed again as octahedral.
        ImpostorKey again = ImpostorKey.octahedral(cow, 8, true, true);
        ImpostorKey.forget(again);
        assertNull(ImpostorKey.octahedral(again));
        ImpostorKey back = ImpostorKey.octahedral(cow, 8, true, true);
        assertEquals(again, back);
        assertNotNull(ImpostorKey.octahedral(back));
    }
}
