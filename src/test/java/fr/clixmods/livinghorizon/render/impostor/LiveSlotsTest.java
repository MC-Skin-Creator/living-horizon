package fr.clixmods.livinghorizon.render.impostor;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Live tiles are kept, sized, drawn and given back as the frames go, with no game running. */
class LiveSlotsTest {
    private static final int SIZE = 1024;

    @Test
    void aFigureKeepsItsTileFromOneFrameToTheNext() {
        LiveSlots slots = new LiveSlots(SIZE, SIZE);
        Object cow = new Object();
        int slot = slots.claim(cow, -1, 40);
        assertFalse(slots.ready(slot), "a tile never drawn is not ready");
        slots.drawn(slot);
        slots.endFrame();
        assertEquals(slot, slots.claim(cow, slot, 41));
        assertTrue(slots.ready(slot), "drawn the frame before");
        assertEquals(40, slots.shown(slot), "the quad reads what was drawn, not what is wanted now");
        assertEquals(41, slots.wanted(slot));
    }

    @Test
    void aTileNotDrawnLastFrameIsNotReady() {
        LiveSlots slots = new LiveSlots(SIZE, SIZE);
        Object cow = new Object();
        int slot = slots.claim(cow, -1, 20);
        slots.drawn(slot);
        slots.endFrame();
        slots.endFrame();
        assertEquals(slot, slots.claim(cow, slot, 20));
        assertFalse(slots.ready(slot), "drawn two frames ago: the frame between drew nothing there");
    }

    @Test
    void anotherOwnerNeverReadsAFiguresTile() {
        LiveSlots slots = new LiveSlots(SIZE, SIZE);
        Object cow = new Object(), pig = new Object();
        int slot = slots.claim(cow, -1, 20);
        slots.drawn(slot);
        slots.endFrame();
        int other = slots.claim(pig, slot, 20);
        assertNotEquals(slot, other, "a slot handed back by someone else is not theirs");
        assertFalse(slots.ready(other));
    }

    @Test
    void tilesGrowAtOnceAndShrinkOnlyWellUnder() {
        assertEquals(0, LiveSlots.sizeFor(14));
        assertEquals(1, LiveSlots.sizeFor(15));
        assertEquals(3, LiveSlots.sizeFor(126));
        assertEquals(4, LiveSlots.sizeFor(127));
        assertEquals(LiveSlots.SIZES.length - 1, LiveSlots.sizeFor(500), "past the largest, the largest");
        // A 64 pixel tile shows 62; the 32 under it 30: kept down to 23 pixels, three quarters of 30.
        assertTrue(LiveSlots.keeps(2, 62));
        assertFalse(LiveSlots.keeps(2, 63));
        assertTrue(LiveSlots.keeps(2, 23));
        assertFalse(LiveSlots.keeps(2, 22));
        LiveSlots slots = new LiveSlots(SIZE, SIZE);
        Object cow = new Object();
        int slot = slots.claim(cow, -1, 50);
        assertEquals(64, slots.tileSize(slot));
        slots.drawn(slot);
        slots.endFrame();
        assertEquals(slot, slots.claim(cow, slot, 30), "shrinking a little keeps the tile");
        assertTrue(slots.ready(slot));
        int grown = slots.claim(cow, slot, 70);
        assertEquals(128, slots.tileSize(grown), "outgrown: a larger tile");
        assertFalse(slots.ready(grown), "a new tile, not drawn yet");
        assertEquals(70, slots.wanted(grown));
    }

    @Test
    void tilesNeverOverlapAndStayInTheTexture() {
        LiveSlots slots = new LiveSlots(SIZE, SIZE);
        List<int[]> rects = new ArrayList<>();
        double[] sizes = {10, 30, 60, 120, 14, 28, 62, 126};
        for (int i = 0; i < 100; i++) {
            int slot = slots.claim(new Object(), -1, sizes[i % sizes.length]);
            assertTrue(slot >= 0);
            int x = slots.x(slot), y = slots.y(slot), w = slots.wanted(slot);
            assertTrue(x >= LiveSlots.GUTTER && y >= LiveSlots.GUTTER && x + w <= SIZE - LiveSlots.GUTTER && y + w <= SIZE - LiveSlots.GUTTER);
            // With the empty pixel round it, which no other tile may take.
            rects.add(new int[]{x - LiveSlots.GUTTER, y - LiveSlots.GUTTER, w + 2 * LiveSlots.GUTTER});
        }
        for (int i = 0; i < rects.size(); i++) {
            for (int j = i + 1; j < rects.size(); j++) {
                int[] a = rects.get(i), b = rects.get(j);
                boolean apart = a[0] + a[2] <= b[0] || b[0] + b[2] <= a[0] || a[1] + a[2] <= b[1] || b[1] + b[2] <= a[1];
                assertTrue(apart, "tiles " + i + " and " + j + " overlap");
            }
        }
    }

    @Test
    void aFullTextureGivesWayToTilesNobodyClaimed() {
        LiveSlots slots = new LiveSlots(256, 256);
        // One cell of 256: four tiles of 128.
        Set<Integer> first = new HashSet<>();
        for (int i = 0; i < 4; i++) first.add(slots.claim(new Object(), -1, 120));
        assertEquals(4, first.size());
        assertEquals(-1, slots.claim(new Object(), -1, 120), "full, and every tile claimed this frame");
        assertEquals(-1, slots.claim(new Object(), -1, 10), "a cell holds tiles of one size");
        slots.endFrame();
        int slot = slots.claim(new Object(), -1, 120);
        assertTrue(first.contains(slot), "a tile left unclaimed gives way");
        // A cell emptied takes tiles of another size.
        slots.clear();
        int small = slots.claim(new Object(), -1, 10);
        assertTrue(small >= 0);
        assertEquals(1, slots.used());
    }

    @Test
    void tilesNobodyClaimsAreGivenBackInTheEnd() {
        LiveSlots slots = new LiveSlots(SIZE, SIZE);
        int slot = slots.claim(new Object(), -1, 20);
        for (int frame = 0; frame < LiveSlots.KEEP + 2; frame++) slots.endFrame();
        assertEquals(0, slots.used());
        // A world left: its last boards are never drawn from a slot given back (LiveTiles reads it first).
        assertFalse(slots.held(slot));
    }
}
