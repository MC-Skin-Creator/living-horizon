package fr.clixmods.livinghorizon.render.impostor;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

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
        assertEquals(-1, slots.showing(slot), "a tile never drawn shows nothing");
        slots.drawn(slot, 2f);
        slots.endFrame();
        assertEquals(slot, slots.claim(cow, slot, 41));
        assertEquals(slot, slots.showing(slot), "drawn the frame before");
        assertEquals(40, slots.shown(slot), "the quad reads what was drawn, not what is wanted now");
        assertEquals(41, slots.wanted(slot));
        assertEquals(2f, slots.drawnFor(slot), "and is as large as the sheet it was drawn from");
    }

    @Test
    void aTileNotDrawnForAFewFramesStillShowsItsLastPicture() {
        LiveSlots slots = new LiveSlots(SIZE, SIZE);
        Object cow = new Object();
        int slot = slots.claim(cow, -1, 20);
        slots.drawn(slot, 1f);
        slots.endFrame();
        // Hidden behind a hill for a few frames, then back in view: never its model for a frame.
        for (int frame = 0; frame < 3; frame++) slots.endFrame();
        assertEquals(slot, slots.claim(cow, slot, 20));
        assertEquals(slot, slots.showing(slot), "what was drawn there is still there");
    }

    @Test
    void aTileIsKeptForItsOwnerWhileUnclaimedForFewerThanKeepFrames() {
        LiveSlots slots = new LiveSlots(SIZE, SIZE);
        Object cow = new Object();
        int slot = slots.claim(cow, -1, 20);
        slots.drawn(slot, 1f);
        slots.endFrame();
        // Out of view all that time, while a figure new to its tiles, of the same size, comes every frame:
        // given back early, the cow's tile would be one of theirs.
        for (int frame = 1; frame < LiveSlots.KEEP; frame++) {
            int other = slots.claim(new Object(), -1, 20);
            assertNotEquals(slot, other, "frame " + frame);
            slots.drawn(other, 1f);
            slots.endFrame();
        }
        assertEquals(slot, slots.claim(cow, slot, 20), "still the cow's");
        assertEquals(slot, slots.showing(slot));
    }

    @Test
    void anotherOwnerNeverReadsAFiguresTile() {
        LiveSlots slots = new LiveSlots(SIZE, SIZE);
        Object cow = new Object(), pig = new Object();
        int slot = slots.claim(cow, -1, 20);
        slots.drawn(slot, 1f);
        slots.endFrame();
        int other = slots.claim(pig, slot, 20);
        assertNotEquals(slot, other, "a slot handed back by someone else is not theirs");
        assertEquals(-1, slots.showing(other));
    }

    @Test
    void theSameOwnerFindsItsTileUnderAnotherFigure() {
        LiveSlots slots = new LiveSlots(SIZE, SIZE);
        UUID cow = UUID.randomUUID();
        int slot = slots.claim(cow, -1, 30);
        slots.drawn(slot, 1f);
        slots.endFrame();
        // Its copy taking over from the real mob, or a puppet made again: the same id, a figure that knows no tile.
        UUID same = new UUID(cow.getMostSignificantBits(), cow.getLeastSignificantBits());
        assertEquals(slot, slots.claim(same, -1, 30));
        assertEquals(slot, slots.showing(slot), "drawn from it at once");
        assertEquals(1, slots.used());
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
        slots.drawn(slot, 1f);
        slots.endFrame();
        assertEquals(slot, slots.claim(cow, slot, 30), "shrinking a little keeps the tile");
        int grown = slots.claim(cow, slot, 70);
        assertEquals(128, slots.tileSize(grown), "outgrown: a larger tile");
        assertEquals(70, slots.wanted(grown));
    }

    @Test
    void aTileOfAnotherSizeShowsTheOldOneUntilItIsDrawn() {
        LiveSlots slots = new LiveSlots(SIZE, SIZE);
        Object cow = new Object();
        int slot = slots.claim(cow, -1, 50);
        slots.drawn(slot, 1f);
        slots.endFrame();
        int grown = slots.claim(cow, slot, 70);
        assertNotEquals(slot, grown);
        assertEquals(slot, slots.showing(grown), "the old tile, until the new one is drawn: never a frame of model");
        assertEquals(2, slots.used(), "both kept meanwhile");
        slots.drawn(grown, 1f);
        slots.endFrame();
        assertEquals(grown, slots.claim(cow, grown, 70));
        assertEquals(grown, slots.showing(grown));
        assertEquals(1, slots.used(), "the old one given back once the new one is drawn");
    }

    @Test
    void aFigureShrinkingWellUnderTakesASmallerTile() {
        LiveSlots slots = new LiveSlots(SIZE, SIZE);
        Object cow = new Object();
        int slot = slots.claim(cow, -1, 50);
        slots.drawn(slot, 1f);
        slots.endFrame();
        int small = slots.claim(cow, slot, 10);
        assertEquals(16, slots.tileSize(small));
        assertEquals(slot, slots.showing(small));
        slots.drawn(small, 1f);
        slots.endFrame();
        assertEquals(small, slots.claim(cow, small, 10));
        assertEquals(1, slots.used());
    }

    @Test
    void aTileGrowingTwiceBeforeItIsDrawnStillShowsTheFirst() {
        LiveSlots slots = new LiveSlots(SIZE, SIZE);
        Object cow = new Object();
        int slot = slots.claim(cow, -1, 20);
        slots.drawn(slot, 1f);
        slots.endFrame();
        int grown = slots.claim(cow, slot, 50);
        // No tile drawn between (a menu, a frame of no world): grown again.
        slots.endFrame();
        int again = slots.claim(cow, grown, 100);
        assertEquals(128, slots.tileSize(again));
        assertEquals(slot, slots.showing(again), "the last tile drawn for it");
        assertEquals(2, slots.used(), "the one never drawn given back at once");
    }

    @Test
    void aFullTextureNeverTakesATileStillClaimed() {
        LiveSlots slots = new LiveSlots(256, 256);
        // One cell of 256: four tiles of 128.
        Object[] figures = new Object[4];
        int[] held = new int[4];
        for (int i = 0; i < 4; i++) {
            figures[i] = new Object();
            held[i] = slots.claim(figures[i], -1, 120);
            slots.drawn(held[i], 1f);
        }
        slots.endFrame();
        // A newcomer claims first: the four claimed last frame are claimed again later in this one.
        assertEquals(-1, slots.claim(new Object(), -1, 120), "no room: the newcomer is its model");
        for (int i = 0; i < 4; i++) {
            assertEquals(held[i], slots.claim(figures[i], held[i], 120), "figure " + i + " keeps its tile");
            assertEquals(held[i], slots.showing(held[i]));
        }
        assertEquals(4, slots.used());
    }

    @Test
    void aFullTextureGivesWayToTilesNobodyClaimedLastFrame() {
        LiveSlots slots = new LiveSlots(256, 256);
        List<Integer> first = new ArrayList<>();
        for (int i = 0; i < 4; i++) first.add(slots.claim(new Object(), -1, 120));
        assertEquals(-1, slots.claim(new Object(), -1, 120), "full, and every tile claimed this frame");
        assertEquals(-1, slots.claim(new Object(), -1, 10), "a cell holds tiles of one size");
        slots.endFrame();
        // Nobody claims them in a whole frame: out of view.
        slots.endFrame();
        int slot = slots.claim(new Object(), -1, 120);
        assertTrue(first.contains(slot), "a tile nobody claimed last frame gives way");
        // A cell emptied takes tiles of another size.
        slots.clear();
        int small = slots.claim(new Object(), -1, 10);
        assertTrue(small >= 0);
        assertEquals(1, slots.used());
    }

    @Test
    void outOfRoomAFigureKeepsTheTileItHas() {
        LiveSlots slots = new LiveSlots(256, 256);
        Object[] figures = new Object[4];
        int[] held = new int[4];
        for (int i = 0; i < 4; i++) {
            figures[i] = new Object();
            held[i] = slots.claim(figures[i], -1, 120);
            slots.drawn(held[i], 1f);
        }
        slots.endFrame();
        // The first outgrows its 128 tile, no cell is free for a 256 one: it keeps its own, drawn as large as it holds.
        assertEquals(held[0], slots.claim(figures[0], held[0], 200));
        assertEquals(LiveSlots.SIZES[3] - 2 * LiveSlots.GUTTER, slots.wanted(held[0]));
        assertEquals(held[0], slots.showing(held[0]));
        for (int i = 1; i < 4; i++) assertEquals(held[i], slots.claim(figures[i], held[i], 120), "the others keep theirs");
    }

    @Test
    void aTileIsDrawnOnceAFrame() {
        LiveSlots slots = new LiveSlots(SIZE, SIZE);
        UUID cow = UUID.randomUUID();
        int slot = slots.claim(cow, -1, 20);
        // A copy and its real mob both pictured in one frame: one tile, drawn by the first.
        assertEquals(slot, slots.claim(new UUID(cow.getMostSignificantBits(), cow.getLeastSignificantBits()), -1, 20));
        assertTrue(slots.drawn(slot, 1f));
        assertFalse(slots.drawn(slot, 1f));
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
    void tilesNobodyClaimsAreGivenBackInTheEnd() {
        LiveSlots slots = new LiveSlots(SIZE, SIZE);
        int slot = slots.claim(new Object(), -1, 20);
        for (int frame = 0; frame < LiveSlots.KEEP + 2; frame++) slots.endFrame();
        assertEquals(0, slots.used());
        // A world left: its last boards are never drawn from a slot given back (LiveTiles reads it first).
        assertFalse(slots.held(slot));
    }
}
