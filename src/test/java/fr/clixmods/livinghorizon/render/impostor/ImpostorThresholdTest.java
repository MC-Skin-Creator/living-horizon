package fr.clixmods.livinghorizon.render.impostor;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImpostorThresholdTest {
    @Test
    void distanceAloneWhenNoSize() {
        assertFalse(ImpostorThreshold.pictured(100, 2, false, 128, 0));
        assertTrue(ImpostorThreshold.pictured(130, 200, false, 128, 0));
    }

    @Test
    void smallOnScreenIsPicturedBeforeTheDistance() {
        assertTrue(ImpostorThreshold.pictured(60, 15, false, 128, 20));
        assertFalse(ImpostorThreshold.pictured(60, 25, false, 128, 20));
        // Past the distance, a big figure is a picture all the same.
        assertTrue(ImpostorThreshold.pictured(200, 500, false, 128, 20));
    }

    @Test
    void aPictureComesBackOnlyALittleInsideBoth() {
        // Just over the size: still a picture once it is one, a model otherwise.
        assertTrue(ImpostorThreshold.pictured(60, 20.5, true, 128, 20));
        assertFalse(ImpostorThreshold.pictured(60, 20.5, false, 128, 20));
        assertFalse(ImpostorThreshold.pictured(60, 22, true, 128, 20));
        // Just inside the distance, same.
        assertTrue(ImpostorThreshold.pictured(125, 500, true, 128, 20));
        assertFalse(ImpostorThreshold.pictured(120, 500, true, 128, 20));
    }

    @Test
    void sizeAloneWhenNoDistance() {
        assertFalse(ImpostorThreshold.pictured(5000, 200, false, 0, 20));
        assertFalse(ImpostorThreshold.pictured(5000, 200, true, 0, 20));
        assertTrue(ImpostorThreshold.pictured(60, 15, false, 0, 20));
        // Both off: never a picture.
        assertFalse(ImpostorThreshold.pictured(5000, 1, false, 0, 0));
    }

    @Test
    void throughASpyglassOnlyWhatLooksLargeIsWorthItsModel() {
        assertTrue(ImpostorThreshold.worthModel(500, 40, false, 20));
        assertFalse(ImpostorThreshold.worthModel(500, 15, false, 20));
        // A model stays one down to the size, a picture comes back a little over it.
        assertTrue(ImpostorThreshold.worthModel(500, 20.5, true, 20));
        assertFalse(ImpostorThreshold.worthModel(500, 20.5, false, 20));
        // No size set: a speck is no model all the same.
        assertFalse(ImpostorThreshold.worthModel(500, 5, false, 0));
        assertTrue(ImpostorThreshold.worthModel(500, 40, false, 0));
    }

    @Test
    void neverAtTheEye() {
        assertFalse(ImpostorThreshold.pictured(0, 0, true, 128, 20));
    }

    @Test
    void aModelTurnsToItsPictureAsItNearsIt() {
        // 128 blocks: still from 102.4, wholly turned from where a picture comes back, 121.6.
        // Over the last 5 blocks before 121.6, where a picture would come back.
        assertEquals(0, ImpostorThreshold.approach(90, 500, 128, 0, 5));
        assertEquals(0, ImpostorThreshold.approach(116.5, 500, 128, 0, 5));
        double half = ImpostorThreshold.approach(119.1, 500, 128, 0, 5);
        assertTrue(half > 0.3 && half < 0.7, "halfway " + half);
        assertTrue(ImpostorThreshold.approach(120, 500, 128, 0, 5) > half);
        assertEquals(1, ImpostorThreshold.approach(121.6, 500, 128, 0, 5));
        assertEquals(1, ImpostorThreshold.approach(127, 500, 128, 0, 5));
        // The same number of blocks at a short distance: never all at once.
        assertEquals(0, ImpostorThreshold.approach(10, 500, 16, 0, 5));
        double shortHalf = ImpostorThreshold.approach(12.7, 500, 16, 0, 5);
        assertTrue(shortHalf > 0.3 && shortHalf < 0.7, "halfway at 16 blocks " + shortHalf);
        // No span: at once, where the picture comes back.
        assertEquals(0, ImpostorThreshold.approach(121, 500, 128, 0, 0));
        assertEquals(1, ImpostorThreshold.approach(122, 500, 128, 0, 0));
    }

    @Test
    void aModelSmallOnScreenTurnsToo() {
        // 20 pixels: back to its model above 21.05, which it would be 26 * 0.95 / 20 times as far off.
        assertEquals(0, ImpostorThreshold.approach(60, 26, 0, 20, 5));
        double half = ImpostorThreshold.approach(60, 22, 0, 20, 5);
        assertTrue(half > 0 && half < 1, "between " + half);
        assertEquals(1, ImpostorThreshold.approach(60, 21, 0, 20, 5));
        // The nearer of the two counts.
        assertEquals(1, ImpostorThreshold.approach(125, 500, 128, 20, 5));
        // Both off: never turned.
        assertEquals(0, ImpostorThreshold.approach(5000, 1, 0, 0, 5));
        assertEquals(0, ImpostorThreshold.approach(0, 0, 128, 20, 5));
    }

    @Test
    void onlyAFigureJustPastTheThresholdMayStillShowItsModel() {
        // Walking away past 64 blocks: its model until its first tile is drawn, a frame later.
        assertTrue(ImpostorThreshold.pictured(64.5, 100, false, 64, 0));
        assertTrue(ImpostorThreshold.justPast(64.5, 100, 64, 0));
        assertFalse(ImpostorThreshold.justPast(70, 90, 64, 0), "come into view farther: never its model");
        // By its size.
        assertTrue(ImpostorThreshold.justPast(200, 9.9, 0, 10));
        assertFalse(ImpostorThreshold.justPast(200, 9, 0, 10));
        // Far past one, just past the other: a picture already.
        assertFalse(ImpostorThreshold.justPast(200, 9.9, 64, 10));
    }
}
