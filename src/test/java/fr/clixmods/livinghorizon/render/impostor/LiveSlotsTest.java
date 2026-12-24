package fr.clixmods.livinghorizon.render.impostor;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Live tiles are kept, sized, drawn and given back as the frames go, with no game running. */
class LiveSlotsTest {
    private static final int SIZE = 1024;

    @Test
    void theReachHoldsEveryTile() {
        LiveSlots slots = new LiveSlots(SIZE, SIZE);
        assertEquals(0, slots.reach(), "nothing taken");
        int slot = slots.claim(new Object(), -1, 10);
        assertEquals(slots.tileSize(slot), slots.reach(), "one tile, in the corner");
        slots.claim(new Object(), -1, 200);
        assertTrue(slots.reach() > LiveSlots.CELL && slots.reach() <= SIZE, "a tile of another size takes a cell of its own");
    }

    @Test
    void aFigureKeepsItsTileFromOneFrameToTheNext() {
        LiveSlots slots = new LiveSlots(SIZE, SIZE);
        Object cow = new Object();
        int slot = slots.claim(cow, -1, 35);
        assertEquals(-1, slots.showing(slot), "a tile never drawn shows nothing");
        slots.drawn(slot, 2f);
        slots.endFrame();
        assertEquals(slot, slots.claim(cow, slot, 36));
        assertEquals(slot, slots.showing(slot), "drawn the frame before");
        assertEquals(35, slots.shown(slot), "the quad reads what was drawn, not what is wanted now");
        assertEquals(36, slots.wanted(slot));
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
        assertEquals(128, LiveSlots.SIZES[LiveSlots.sizeFor(126)]);
        assertEquals(256, LiveSlots.SIZES[LiveSlots.sizeFor(127)]);
        assertEquals(LiveSlots.SIZES.length - 1, LiveSlots.sizeFor(500), "past the largest, the largest");
        // A 64 pixel tile shows 62; the 51 under it 49: kept down to 37 pixels, three quarters of 49.
        int size = LiveSlots.sizeFor(62);
        assertEquals(64, LiveSlots.SIZES[size]);
        assertTrue(LiveSlots.keeps(size, 62));
        assertFalse(LiveSlots.keeps(size, 63));
        assertTrue(LiveSlots.keeps(size, 37));
        assertFalse(LiveSlots.keeps(size, 36));
        LiveSlots slots = new LiveSlots(SIZE, SIZE);
        Object cow = new Object();
        int slot = slots.claim(cow, -1, 50);
        assertEquals(64, slots.tileSize(slot));
        slots.drawn(slot, 1f);
        slots.endFrame();
        assertEquals(slot, slots.claim(cow, slot, 40), "shrinking a little keeps the tile");
        int grown = slots.claim(cow, slot, 100);
        assertEquals(128, slots.tileSize(grown), "outgrown: a larger tile");
        assertEquals(100, slots.wanted(grown));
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
    void aFigureHiddenAMomentKeepsItsTileWhileOneGoneLongGivesWay() {
        LiveSlots slots = new LiveSlots(256, 256);
        // One cell of 256: four tiles of 128.
        Object gone = new Object(), hidden = new Object(), left = new Object(), right = new Object();
        Object[] all = {gone, hidden, left, right};
        int[] held = new int[4];
        for (int i = 0; i < 4; i++) {
            held[i] = slots.claim(all[i], -1, 120);
            slots.drawn(held[i], 1f);
        }
        slots.endFrame();
        // The first out of view for good; the second behind a hill for the last two frames only.
        for (int frame = 1; frame <= 70; frame++) {
            for (int i = frame <= 68 ? 1 : 2; i < 4; i++) slots.drawn(slots.claim(all[i], held[i], 120), 1f);
            slots.endFrame();
        }
        assertEquals(held[0], slots.claim(new Object(), -1, 120), "the tile nobody claimed for longest gives way");
        assertEquals(held[1], slots.claim(hidden, held[1], 120), "the figure hidden a moment keeps its own");
        assertEquals(held[1], slots.showing(held[1]), "and is drawn from it at once");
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
        assertEquals(128 - 2 * LiveSlots.GUTTER, slots.wanted(held[0]));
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

    @Test
    void aCrowdMakesTheTextureGrowInsteadOfLeavingFiguresOut() {
        LiveSlots slots = new LiveSlots(SIZE, 4 * SIZE);
        // A crowd as it is seen: few near, most of them far. A texture of 1024 holds a few hundred.
        double[] sizes = new double[50];
        for (int i = 0; i < sizes.length; i++) sizes[i] = i < 1 ? 200 : i < 4 ? 100 : i < 12 ? 40 : i < 40 ? 25 : 12;
        Map<Integer, int[]> places = new HashMap<>();
        int figures = 3000;
        int[] held = new int[figures];
        for (int i = 0; i < figures; i++) {
            held[i] = slots.claim("mob " + i, -1, sizes[i % sizes.length]);
            assertTrue(held[i] >= 0, "mob " + i + " left out");
            places.put(held[i], new int[]{slots.x(held[i]), slots.y(held[i])});
            slots.drawn(held[i], 1f);
        }
        assertEquals(figures, places.size());
        assertTrue(slots.side() > SIZE, "it grew");
        slots.endFrame();
        for (int i = 0; i < figures; i++) {
            assertEquals(held[i], slots.claim("mob " + i, held[i], sizes[i % sizes.length]), "growing took a tile");
            assertEquals(places.get(held[i])[0], slots.x(held[i]));
            assertEquals(places.get(held[i])[1], slots.y(held[i]));
        }
    }

    @Test
    void theCellsStayWhereTheyWereAsTheTextureGrowsAndNeverOverlap() {
        LiveSlots slots = new LiveSlots(SIZE, 4 * SIZE);
        Set<Integer> taken = new HashSet<>();
        for (int cell = 0; cell < 256; cell++) {
            int slot = slots.claim("mob " + cell, -1, 250);
            int side = slots.side(), x = slots.x(slot) - LiveSlots.GUTTER, y = slots.y(slot) - LiveSlots.GUTTER;
            assertEquals(cell < 16 ? SIZE : cell < 64 ? 2 * SIZE : 4 * SIZE, side, "no larger than needed");
            assertTrue(x >= 0 && y >= 0 && x + LiveSlots.CELL <= side && y + LiveSlots.CELL <= side, "cell " + cell + " out of the texture");
            assertTrue(taken.add(y / LiveSlots.CELL * 256 + x / LiveSlots.CELL), "cell " + cell + " over another");
        }
        assertEquals(-1, slots.claim("one more", -1, 250), "full at its largest: its model");
    }

    @Test
    void tilesNobodyClaimedGiveWayBeforeTheTextureGrows() {
        LiveSlots slots = new LiveSlots(256, 512);
        slots.claim("gone", -1, 250);
        slots.endFrame();
        slots.endFrame();
        assertTrue(slots.claim("new", -1, 250) >= 0);
        assertEquals(256, slots.side());
    }

    @Test
    void aTextureMadeAgainShowsNothingUntilItsTilesAreDrawn() {
        LiveSlots slots = new LiveSlots(256, 512);
        int cow = slots.claim("cow", -1, 250);
        slots.drawn(cow, 1f);
        slots.endFrame();
        slots.claim("cow", cow, 250);
        int pig = slots.claim("pig", -1, 250);
        assertEquals(512, slots.side());
        assertEquals(cow, slots.showing(cow), "from the texture before, this frame still");
        // The texture is made again after the world drew: the tiles claimed this frame are drawn in it at once.
        slots.redraw();
        assertEquals(-1, slots.showing(cow));
        assertTrue(slots.drawn(cow, 1f));
        assertTrue(slots.drawn(pig, 1f));
        slots.endFrame();
        assertEquals(cow, slots.showing(slots.claim("cow", cow, 250)), "no frame of model");
    }

    @Test
    void theTextureShrinksBackOnceTheCrowdIsGoneForAWhile() {
        LiveSlots slots = new LiveSlots(256, 1024);
        int cow = slots.claim("cow", -1, 250);
        slots.drawn(cow, 1f);
        for (int i = 0; i < 10; i++) slots.claim("crowd " + i, -1, 250);
        assertEquals(1024, slots.side());
        for (int frame = 0; frame < LiveSlots.SHRINK_AFTER; frame++) {
            assertEquals(cow, slots.claim("cow", cow, 250));
            slots.endFrame();
        }
        assertEquals(1024, slots.side(), "not at once: the crowd may come back into view");
        for (int frame = 0; frame < LiveSlots.KEEP + 2; frame++) {
            assertEquals(cow, slots.claim("cow", cow, 250), "the figure left keeps its tile");
            slots.endFrame();
        }
        assertEquals(256, slots.side());
        slots.claim("pig", cow, 250);
        assertEquals(512, slots.side());
        slots.clear();
        assertEquals(256, slots.side(), "a world left gives the room back");
        assertEquals(0, slots.used());
    }

    @Test
    void theFiguresLeftMoveInSoThatTheTextureShrinksAndNoneShowsItsModel() {
        LiveSlots slots = new LiveSlots(SIZE, 4 * SIZE);
        int[] held = new int[100];
        for (int i = 0; i < 100; i++) held[i] = slots.claim("mob " + i, -1, 250);
        assertEquals(4 * SIZE, slots.side());
        // Four left, in the outermost cells, and never out of view.
        for (int i = 0; i < 100; i++) slots.drawn(held[i], 1f);
        slots.endFrame();
        for (int frame = 0; frame < 2 * LiveSlots.KEEP + 2 * LiveSlots.SHRINK_AFTER; frame++) {
            int before = slots.side();
            for (int i = 96; i < 100; i++) {
                held[i] = slots.claim("mob " + i, held[i], 250);
                assertTrue(slots.showing(held[i]) >= 0, "mob " + i + " its model in frame " + frame);
            }
            assertEquals(before, slots.side(), "shrinks between frames only");
            for (int i = 96; i < 100; i++) slots.drawn(held[i], 1f);
            slots.endFrame();
        }
        assertEquals(SIZE, slots.side());
        assertEquals(4, slots.used());
    }

    /** A crowd in view, each figure as large on screen as {@code pixels} says, played as {@link LiveTiles} plays its frames. */
    private static final class Crowd {
        final LiveSlots slots;
        final double[] pixels;
        final int[] held;
        int side;

        Crowd(LiveSlots slots, double... pixels) {
            this.slots = slots;
            this.pixels = pixels;
            held = new int[pixels.length];
            Arrays.fill(held, -1);
            side = slots.side();
        }

        /** A frame with the first {@code inView} figures: how many of them are drawn as models. */
        int frame(int inView) {
            int models = 0;
            Map<Integer, Integer> boards = new HashMap<>();
            for (int i = 0; i < inView; i++) {
                held[i] = slots.claim(i, held[i], pixels[i]);
                if (slots.showing(held[i]) < 0) models++;
                if (held[i] >= 0) boards.put(i, held[i]);
            }
            int[] went = slots.settle();
            if (went != null) boards.replaceAll((figure, slot) -> went[slot]);
            if (side != slots.side()) {
                side = slots.side();
                slots.redraw();
            }
            Set<Integer> taken = new HashSet<>();
            boards.forEach((figure, slot) -> {
                if (slot < 0) return;
                assertTrue(taken.add(slot), "two figures share slot " + slot);
                assertTrue(slots.held(slot));
                assertTrue(slots.drawn(slot, 1f));
            });
            slots.endFrame();
            return models;
        }

        /** Frames until the crowd is settled: how many until no figure is a model. */
        int settle(int inView) {
            for (int frame = 0; frame < 50; frame++) {
                if (frame(inView) == 0) return frame;
            }
            throw new AssertionError(frame(inView) + " figures of " + inView + " stay models, detail " + slots.detail());
        }
    }

    /** {@code count} figures between {@code from} and {@code to} pixels large. */
    private static double[] sizes(int count, double from, double to) {
        Random random = new Random(551);
        return random.doubles(count, from, to).toArray();
    }

    @Test
    void aCrowdPastTheLargestTextureIsDrawnSmallerNeverAsModels() {
        // Issue #551: 14 000 mobs in view, 5 000 of them with a tile in a texture of 4096.
        Crowd crowd = new Crowd(new LiveSlots(SIZE, 4 * SIZE), sizes(14_000, 30, 60));
        int frames = crowd.settle(14_000);
        assertTrue(frames <= 4, "models for " + frames + " frames");
        assertTrue(crowd.slots.detail() < 1);
        assertEquals(4 * SIZE, crowd.slots.side());
        assertEquals(14_000, crowd.slots.used());
        for (int frame = 0; frame < 2 * LiveSlots.SHRINK_AFTER; frame++) assertEquals(0, crowd.frame(14_000), "frame " + frame);
        // Twice as large a texture along each side: every figure as sharp as on screen.
        Crowd sharp = new Crowd(new LiveSlots(SIZE, 8 * SIZE), sizes(14_000, 30, 60));
        sharp.settle(14_000);
        assertEquals(1, sharp.slots.detail());
    }

    @Test
    void figuresKeepComingWithoutAnyLeftAsAModel() {
        Crowd crowd = new Crowd(new LiveSlots(256, SIZE), sizes(3000, 20, 60));
        for (int inView = 100; inView <= 3000; inView += 100) {
            assertTrue(crowd.settle(inView) <= 4, "with " + inView);
        }
    }

    @Test
    void aCrowdGoneGivesTheDetailBackThenTheTexture() {
        Crowd crowd = new Crowd(new LiveSlots(256, SIZE), sizes(2000, 58, 62));
        crowd.settle(2000);
        double crowded = crowd.slots.detail();
        assertTrue(crowded < 1);
        for (int frame = 0; frame < LiveSlots.SHRINK_AFTER; frame++) assertEquals(0, crowd.frame(5));
        assertEquals(crowded, crowd.slots.detail(), "not at once: the crowd may come back into view");
        for (int frame = 0; frame < 3 * LiveSlots.SHRINK_AFTER; frame++) {
            assertEquals(0, crowd.frame(5), "the figures left are never models meanwhile");
        }
        assertEquals(1, crowd.slots.detail());
        assertEquals(256, crowd.slots.side());
        assertEquals(5, crowd.slots.used());
    }

    @Test
    void aFigureComingCloseInAFullTextureGetsALargeTileInTheEnd() {
        double[] pixels = sizes(256, 58, 62);
        Crowd crowd = new Crowd(new LiveSlots(SIZE, SIZE), pixels);
        for (int frame = 0; frame < 30; frame++) crowd.frame(256);
        pixels[0] = 200;
        for (int frame = 0; frame < 30; frame++) assertEquals(0, crowd.frame(256), "never its model meanwhile");
        assertTrue(crowd.slots.wanted(crowd.held[0]) >= 200 * crowd.slots.detail(), "still as small as it was");
    }

    @Test
    void aTextureNoLongerAllowedIsLaidOutInASmallerOne() {
        Crowd crowd = new Crowd(new LiveSlots(256, 2 * SIZE), sizes(1000, 40, 60));
        crowd.settle(1000);
        assertEquals(2 * SIZE, crowd.slots.side());
        crowd.slots.limit(SIZE);
        for (int frame = 0; frame < 5; frame++) assertEquals(0, crowd.frame(1000));
        assertEquals(SIZE, crowd.slots.side());
        assertEquals(1000, crowd.slots.used());
    }

    @Test
    void moreFiguresThanTheSmallestTilesHoldAreNotLaidOutAgainEveryFrame() {
        Crowd crowd = new Crowd(new LiveSlots(256, 256), sizes(400, 30, 60));
        for (int frame = 0; frame < 5; frame++) crowd.frame(400);
        assertEquals(LiveSlots.PER_CELL, crowd.slots.used(), "as many as it holds");
        for (int i = 0; i < 400; i++) crowd.slots.claim(i, crowd.held[i], 40);
        assertNull(crowd.slots.settle(), "nothing more to gain");
    }

    /**
     * Frames of figures coming and going, growing and shrinking, handed over between two entities and
     * crowding the texture: a figure is only ever drawn from a tile last drawn with its own picture, two
     * figures never share a tile, the tiles never overlap, and once nobody claims any, all are given back.
     */
    @Test
    void manyFiguresNeverReadAnotherFiguresTile() {
        Random random = new Random(20261213);
        for (int round = 0; round < 20; round++) {
            // One round in three growing from the smallest, its texture made again as LiveTiles does.
            LiveSlots slots = round % 3 == 0 ? new LiveSlots(256, SIZE) : new LiveSlots(round % 2 == 0 ? SIZE : 256, round % 2 == 0 ? SIZE : 256);
            int side = slots.side();
            int figures = 20 + random.nextInt(round % 2 == 0 ? 400 : 40);
            UUID[] ids = new UUID[figures];
            double[] pixels = new double[figures];
            int[] previous = new int[figures];
            for (int i = 0; i < figures; i++) {
                ids[i] = UUID.randomUUID();
                pixels[i] = 4 + random.nextDouble() * 200;
                previous[i] = -1;
            }
            // What each slot shows: the figure it was last drawn for.
            Map<Integer, UUID> shows = new HashMap<>();
            for (int frame = 0; frame < 600; frame++) {
                List<Integer> order = new ArrayList<>();
                for (int i = 0; i < figures; i++) {
                    if (random.nextInt(10) < 7) order.add(i);
                }
                Collections.shuffle(order, random);
                List<int[]> boards = new ArrayList<>();
                Map<Integer, UUID> claimedBy = new HashMap<>();
                for (int i : order) {
                    pixels[i] = Math.max(1, Math.min(300, pixels[i] * (0.8 + random.nextDouble() * 0.4)));
                    // A copy and its real mob handing over, or a picture state made again: its slot not known.
                    if (random.nextInt(20) == 0) previous[i] = -1;
                    int drawings = random.nextInt(30) == 0 ? 2 : 1;
                    for (int d = 0; d < drawings; d++) {
                        int slot = slots.claim(ids[i], previous[i], pixels[i]);
                        previous[i] = slot;
                        if (slot < 0) continue;
                        UUID other = claimedBy.put(slot, ids[i]);
                        assertTrue(other == null || other.equals(ids[i]), "two figures share slot " + slot + " in frame " + frame);
                        int from = slots.showing(slot);
                        if (from >= 0) {
                            assertEquals(ids[i], shows.get(from), "figure " + i + " drawn from another's tile, frame " + frame);
                        }
                        boards.add(new int[]{slot, i});
                    }
                }
                // The tiles claimed this frame never overlap, the empty pixel round each included.
                List<int[]> rects = new ArrayList<>();
                Set<Integer> seen = new HashSet<>();
                for (int[] board : boards) {
                    if (!seen.add(board[0]) || !slots.held(board[0])) continue;
                    int size = slots.tileSize(board[0]);
                    rects.add(new int[]{slots.x(board[0]) - LiveSlots.GUTTER, slots.y(board[0]) - LiveSlots.GUTTER, size});
                    assertTrue(slots.wanted(board[0]) + 2 * LiveSlots.GUTTER <= size);
                }
                for (int a = 0; a < rects.size(); a++) {
                    for (int b = a + 1; b < rects.size(); b++) {
                        int[] p = rects.get(a), q = rects.get(b);
                        assertTrue(p[0] + p[2] <= q[0] || q[0] + q[2] <= p[0] || p[1] + p[2] <= q[1] || q[1] + q[2] <= p[1],
                                "tiles overlap in frame " + frame);
                    }
                }
                // The GUI pass: the tiles laid out anew when some were left out, a round in four as before that.
                int[] went = round % 4 == 1 ? null : slots.settle();
                if (went != null) {
                    for (int[] board : boards) board[0] = went[board[0]];
                    shows.clear();
                }
                // Each tile drawn once, from the first of its figures.
                if (side != slots.side()) {
                    side = slots.side();
                    slots.redraw();
                    shows.clear();
                }
                for (int[] board : boards) {
                    if (board[0] >= 0 && slots.held(board[0]) && slots.drawn(board[0], 1f)) shows.put(board[0], ids[board[1]]);
                }
                slots.endFrame();
                if (random.nextInt(250) == 0) {
                    // A menu: every tile given back.
                    slots.clear();
                    shows.clear();
                }
            }
            for (int frame = 0; frame <= LiveSlots.KEEP; frame++) slots.endFrame();
            assertEquals(0, slots.used(), "round " + round + ": tiles left once nobody claims any");
        }
    }
}
