package fr.clixmods.livinghorizon.render.impostor;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Rows are handed out, given way and given back as the settings and the clock say, with no game running. */
class SheetAllocatorTest {
    /** A look of a kind, its sheet {@code tall} tile rows, stored in {@code layout}. */
    private record Key(String type, int look, int tall, int layout) {
        Key(String type, int look) {
            this(type, look, 1, 0);
        }

        Key(String type, int look, int tall) {
            this(type, look, tall, 0);
        }
    }

    private static final String COW = "minecraft:cow", PIG = "minecraft:pig";
    private static final int STRIDE = SheetAllocator.STRIDE, FIRST = SheetAllocator.FIRST_TILES;

    /** A page texture: its number, layout and height, and whether it was given back. */
    private static final class Page {
        final int number, layout, height;
        boolean released;

        Page(int number, int layout, int height) {
            this.number = number;
            this.layout = layout;
            this.height = height;
        }

        int tiles() {
            return height / ImpostorViews.TILE;
        }
    }

    private long now = 1_000_000L;
    /** Tile rows the mobs and the players may have: a tile row of layout 0 costs 1, of layout 1 costs 2. */
    private long mobTiles = 100_000, playerTiles = 100_000;
    private final List<Page> opened = new ArrayList<>();
    private final List<Key> dropped = new ArrayList<>();
    private final SheetAllocator<Key, Page> allocator = new SheetAllocator<>(() -> now, Key::type,
            players -> players ? playerTiles : mobTiles,
            new SheetAllocator.Textures<>() {
                @Override
                public Page open(int number, int layout, int width, int height) {
                    assertEquals(ImpostorViews.TILE * ImpostorViews.VIEWS, width);
                    Page page = new Page(number, layout, height);
                    opened.add(page);
                    return page;
                }

                @Override
                public void release(int number, Page texture) {
                    assertEquals(number, texture.number);
                    texture.released = true;
                }
            },
            dropped::add, Key::tall, Key::layout, layout -> layout + 1);

    /** Places a sheet for {@code key}: its index. */
    private int place(Key key) {
        int index = allocator.allocate(key);
        if (index >= 0) assertNotNull(allocator.put(key, index, 2.0, ImpostorAtlas.FEET));
        return index;
    }

    @Test
    void everyKindSharesThePagesRowAfterRow() {
        int cow = place(new Key(COW, 0));
        int pig = place(new Key(PIG, 0));
        int cow2 = place(new Key(COW, 1));
        assertEquals(0, cow);
        assertEquals(1, pig);
        assertEquals(2, cow2);
        assertEquals(1, opened.size());
        assertEquals(FIRST, opened.get(0).tiles());
    }

    @Test
    void aKindWithOneLookWastesNoPage() {
        // Seven kinds, one octahedral look each, eight rows tall: they fill most of what is opened.
        for (int kind = 0; kind < 7; kind++) assertTrue(place(new Key("kind" + kind, 0, 8)) >= 0);
        int tiles = opened.stream().mapToInt(Page::tiles).sum();
        assertEquals(56, allocator.filled(0) + allocator.filled(1) + allocator.filled(2));
        assertTrue(tiles <= 64, "opened " + tiles + " tile rows for 56");
    }

    @Test
    void pagesGrowTwoByTwoUpToTheLargest() {
        int sheets = 0;
        while (opened.size() < 7) {
            assertTrue(place(new Key(COW, sheets++)) >= 0);
        }
        List<Integer> tiles = opened.stream().map(Page::tiles).toList();
        assertEquals(List.of(FIRST, FIRST, 2 * FIRST, 2 * FIRST, SheetAllocator.LARGEST, SheetAllocator.LARGEST,
                SheetAllocator.LARGEST), tiles);
        assertEquals(4 * FIRST, SheetAllocator.LARGEST);
    }

    @Test
    void onlyThePageThatMakesRoomGivesWay() {
        mobTiles = 2 * FIRST;
        for (int look = 0; look < 2 * FIRST; look++) assertTrue(place(new Key(COW, look)) >= 0);
        assertEquals(2, opened.size());
        // Used last in turns, one on each page: the oldest are page 0's first row, page 1's, page 0's second.
        for (int row = 0; row < FIRST; row++) {
            now++;
            allocator.touch(new Key(COW, row));
            now++;
            allocator.touch(new Key(COW, FIRST + row));
        }
        now += SheetAllocator.IN_USE + 1;
        assertEquals(0, place(new Key(COW, 100, 2)));
        // Page 1's first row was tried, but page 0 made the room: it stays.
        assertEquals(List.of(new Key(COW, 0), new Key(COW, 1)), dropped);
    }

    @Test
    void aPageOfAnotherLayoutEmptiedGivesItsRoomBack() {
        // A row of layout 1 costs 2: its first page takes all the mobs have.
        mobTiles = 2 * FIRST;
        for (int look = 0; look < FIRST; look++) assertTrue(place(new Key(COW, look, 1, 1)) >= 0);
        now += SheetAllocator.IN_USE + 1;
        int index = place(new Key(COW, 100, 1, 0));
        assertTrue(index >= 0);
        assertTrue(opened.get(0).released);
        assertEquals(0, allocator.layout(index / STRIDE));
        assertEquals(FIRST, dropped.size());
    }

    @Test
    void aPageOfAnotherLayoutSharedByKindsGivesItsRoomBack() {
        // Normal Map turned off with the pages full: cows and pigs share the only page, of the old layout.
        mobTiles = 2 * FIRST;
        for (int look = 0; look < FIRST; look++) assertTrue(place(new Key(look % 2 == 0 ? COW : PIG, look, 1, 1)) >= 0);
        now += SheetAllocator.IN_USE + 1;
        int index = place(new Key(COW, 100, 1, 0));
        assertTrue(index >= 0);
        assertTrue(opened.get(0).released);
        assertEquals(0, allocator.layout(index / STRIDE));
        assertEquals(FIRST, dropped.size());
        assertTrue(dropped.stream().anyMatch(key -> key.type().equals(PIG)));
    }

    @Test
    void aTallerSheetTakesTheRowsOfUnusedKinds() {
        // The grid made larger with the pages full: the cows' rows alone are never side by side.
        mobTiles = FIRST;
        for (int look = 0; look < FIRST; look++) assertTrue(place(new Key(look % 2 == 0 ? COW : PIG, look)) >= 0);
        now += SheetAllocator.IN_USE + 1;
        assertEquals(0, place(new Key(COW, 100, 4)));
        assertEquals(List.of(new Key(COW, 0), new Key(PIG, 1), new Key(COW, 2), new Key(PIG, 3)), dropped);
    }

    @Test
    void anEmptyPageOfAnotherLayoutGivesItsRoomBack() {
        // Its sheets forgotten (Normal Map turned off, a shader pack turned on): no kind holds it any more.
        mobTiles = 2 * FIRST;
        for (int look = 0; look < FIRST; look++) assertTrue(place(new Key(COW, look, 1, 1)) >= 0);
        allocator.removeIf(key -> true);
        int pig = place(new Key(PIG, 0));
        assertTrue(pig >= 0);
        assertTrue(opened.get(0).released);
        assertEquals(0, allocator.layout(pig / STRIDE));
    }

    @Test
    void aPageOfAnotherLayoutStaysWhileASheetOnItIsInUse() {
        mobTiles = 2 * FIRST;
        for (int look = 0; look < FIRST; look++) assertTrue(place(new Key(COW, look, 1, 1)) >= 0);
        now += SheetAllocator.IN_USE + 1;
        allocator.touch(new Key(COW, FIRST - 1, 1, 1));
        assertEquals(-1, place(new Key(COW, 100, 1, 0)));
        assertFalse(opened.get(0).released);
        assertTrue(dropped.isEmpty());
    }

    @Test
    void aTrimmedSheetMovesToTheFirstGapItFits() {
        // Two sheets set aside untrimmed, the first trimmed to three rows in the gap a pig left.
        assertEquals(0, place(new Key(PIG, 0, 2)));
        Key cow = new Key(COW, 0, 8);
        int index = allocator.allocate(cow);
        assertEquals(2, index);
        allocator.removeIf(key -> key.type().equals(PIG));
        allocator.free(index);
        assertEquals(0, allocator.allocate(cow, 2));
        assertEquals(2, allocator.run(0));
        assertEquals(0, allocator.run(index));
    }

    @Test
    void aSheetReadBackTrimmedTakesTheRowsItWasSavedWith() {
        int index = allocator.allocate(new Key(COW, 0, 8), 3);
        assertNotNull(allocator.put(new Key(COW, 0, 8), index, 2.0, ImpostorAtlas.FEET));
        assertEquals(3, place(new Key(PIG, 0, 1)));
    }

    @Test
    void aSheetTakesARunOfRowsAndASmallerOneFillsAGap() {
        int first = place(new Key(COW, 0, 8));
        int second = place(new Key(PIG, 0, 8));
        assertEquals(0, first);
        assertEquals(8, second);
        allocator.removeIf(key -> key.look() == 0 && key.type().equals(COW));
        // Eight one-row sheets go into the eight rows the cow gave back, before any new page.
        for (int look = 1; look <= 8; look++) assertTrue(place(new Key(COW, look)) < 8);
        assertEquals(1, opened.size());
        // The ninth finds no row left: a new page.
        assertEquals(STRIDE, place(new Key(COW, 9)));
    }

    @Test
    void aSheetThatFitsNowhereOpensAPageTallEnough() {
        assertEquals(0, place(new Key(COW, 0, 40)));
        assertEquals(40, opened.get(0).tiles());
    }

    @Test
    void layoutsNeverShareAPage() {
        int plain = place(new Key(COW, 0, 1, 0));
        int packed = place(new Key(COW, 1, 1, 1));
        assertEquals(0, plain / STRIDE);
        assertEquals(1, packed / STRIDE);
        assertEquals(List.of(0, 1), opened.stream().map(page -> page.layout).toList());
        // A tile row of layout 1 counts twice.
        assertEquals(FIRST + 2 * FIRST, allocator.taken(false));
    }

    @Test
    void theOldestSheetGivesWayOnlyOnceUnused() {
        mobTiles = FIRST;
        Key first = new Key(COW, 0);
        for (int look = 0; look < FIRST; look++) place(new Key(COW, look));
        // Full, and every sheet was used just now: the next one waits.
        assertEquals(-1, allocator.allocate(new Key(COW, 99)));
        assertTrue(dropped.isEmpty());

        now += SheetAllocator.IN_USE + 1;
        // The others drawn again: the first one is the oldest, and unused.
        for (int look = 1; look < FIRST; look++) assertNotNull(allocator.get(new Key(COW, look)));
        int index = allocator.allocate(new Key(COW, 99));
        assertEquals(0, index);
        assertEquals(List.of(first), dropped);
        assertFalse(allocator.contains(first));
        assertEquals(FIRST - 1, allocator.size());
    }

    @Test
    void asFewSheetsAsMakeARunGiveWay() {
        mobTiles = FIRST;
        // One-row cows, then an eight-row cow wants room: the eight oldest that are next to each
        // other give way, no more.
        for (int look = 0; look < FIRST; look++) place(new Key(COW, look));
        now += SheetAllocator.IN_USE + 1;
        int index = allocator.allocate(new Key(COW, 99, 8));
        assertEquals(0, index);
        assertEquals(8, dropped.size());
        assertEquals(FIRST - 8, allocator.size());
    }

    @Test
    void nothingGivesWayWhenNoRunCanBeMade() {
        mobTiles = FIRST;
        // Rows taken in turn by the cow and the pig, the pigs still drawn: freeing every cow leaves no
        // two rows together.
        for (int look = 0; look < FIRST / 2; look++) {
            place(new Key(COW, look));
            place(new Key(PIG, look));
        }
        now += SheetAllocator.IN_USE + 1;
        for (int look = 0; look < FIRST / 2; look++) allocator.touch(new Key(PIG, look));
        assertEquals(-1, allocator.allocate(new Key(COW, 99, 2)));
        assertTrue(dropped.isEmpty());
        assertEquals(FIRST, allocator.size());
    }

    @Test
    void removedSheetsGiveTheirRowsBack() {
        int kept = place(new Key(COW, 0));
        int removed = place(new Key(COW, 1));
        allocator.removeIf(key -> key.equals(new Key(COW, 1)));
        assertNull(allocator.get(new Key(COW, 1)));
        assertNotNull(allocator.get(new Key(COW, 0)));
        assertEquals(List.of(new Key(COW, 1)), dropped);
        // Its row is the next one handed out; the page stays.
        assertEquals(removed, allocator.allocate(new Key(COW, 2)));
        assertEquals(1, opened.size());
        assertTrue(kept != removed);
    }

    @Test
    void anUnusedKindGivesWayToAnother() {
        mobTiles = FIRST;
        for (int look = 0; look < FIRST; look++) place(new Key(COW, look));
        now += SheetAllocator.IN_USE + 1;
        // No room: the cow unused for longest gives its row to the pig.
        assertEquals(0, place(new Key(PIG, 0)));
        assertEquals(List.of(new Key(COW, 0)), dropped);
    }

    @Test
    void anotherKindInUseIsNeverThrownOutForRoom() {
        mobTiles = FIRST;
        for (int look = 0; look < FIRST; look++) place(new Key(COW, look));
        // The cows were just drawn: the pig waits.
        assertEquals(-1, allocator.allocate(new Key(PIG, 0)));
        assertTrue(dropped.isEmpty());
    }

    @Test
    void aNewKindTakesTheRowsLeftOnAPage() {
        mobTiles = FIRST;
        place(new Key(COW, 0));
        // The budget allows no second page, but the first has rows left for the pig.
        assertEquals(1, place(new Key(PIG, 0)));
    }

    @Test
    void playersAndMobsNeverTakeEachOthersRoom() {
        mobTiles = FIRST;
        playerTiles = FIRST;
        for (int look = 0; look < FIRST; look++) place(new Key(COW, look));
        assertEquals(FIRST, allocator.taken(false));
        assertEquals(0, allocator.taken(true));
        // The mobs are full; the players still have all of theirs, on pages of their own.
        int player = place(new Key(SheetAllocator.PLAYER, 0));
        assertEquals(1, player / STRIDE);
        assertTrue(allocator.players(1));
        assertFalse(allocator.players(0));
        assertFalse(allocator.players(2));
        assertEquals(FIRST, allocator.taken(true));
        assertEquals(-1, allocator.allocate(new Key(PIG, 0)));
    }

    @Test
    void unusedPlayersAreThrownAwayAndTheirEmptyPagesGivenBack() {
        Key player = new Key(SheetAllocator.PLAYER, 0), cow = new Key(COW, 0);
        place(player);
        place(cow);
        Page playerPage = opened.get(0);

        now += SheetAllocator.PLAYER_KEEP + SheetAllocator.SWEEP_EVERY;
        allocator.sweep();
        assertEquals(List.of(player), dropped);
        assertNull(allocator.get(player));
        assertTrue(playerPage.released);
        // The mobs keep theirs, however long unused.
        assertNotNull(allocator.get(cow));
        assertFalse(opened.get(1).released);
        assertEquals(0, allocator.pageWidth(0));
        assertEquals(0, allocator.taken(true));

        // The page number given back is taken again first.
        assertEquals(0, place(new Key(SheetAllocator.PLAYER, 1)) / STRIDE);
    }

    @Test
    void aBudgetThatComesDownTakesBackThePagesUnusedForLongest() {
        // Three pages of the mobs: the first and the last no longer used, the second one still, by one sheet.
        for (int look = 0; look < 3 * FIRST; look++) place(new Key(COW, look));
        assertEquals(3, opened.size());
        long before = allocator.taken(false);
        now += SheetAllocator.IN_USE + SheetAllocator.SWEEP_EVERY;
        allocator.touch(new Key(COW, FIRST));
        allocator.sweep();
        assertEquals(before, allocator.taken(false), "within the budget, nothing goes");

        mobTiles = before - 1;
        now += SheetAllocator.SWEEP_EVERY;
        allocator.sweep();
        assertTrue(opened.get(0).released, "the page unused for longest");
        assertFalse(opened.get(2).released, "no more than it takes");
        assertEquals(FIRST, dropped.size());

        mobTiles = 1;
        now += SheetAllocator.SWEEP_EVERY - 1;
        allocator.touch(new Key(COW, FIRST));
        now += 1;
        allocator.sweep();
        assertTrue(opened.get(2).released);
        assertFalse(opened.get(1).released, "one of its sheets is in use");
        assertNotNull(allocator.get(new Key(COW, FIRST + 1)));
    }

    @Test
    void rowsBeingBakedKeepTheirPage() {
        place(new Key(COW, 0));
        int baking = allocator.allocate(new Key(COW, 1));
        mobTiles = 1;
        now += SheetAllocator.IN_USE + SheetAllocator.SWEEP_EVERY;
        allocator.sweep();
        assertFalse(opened.get(0).released);
        allocator.free(baking);
        now += SheetAllocator.SWEEP_EVERY;
        allocator.sweep();
        assertTrue(opened.get(0).released);
    }

    @Test
    void aPlayerSeenLatelyIsKept() {
        Key player = new Key(SheetAllocator.PLAYER, 0);
        place(player);
        now += SheetAllocator.PLAYER_KEEP - 1;
        allocator.sweep();
        assertNotNull(allocator.get(player));
        assertFalse(opened.get(0).released);
    }

    @Test
    void aRowGivenBackIsHandedOutAgain() {
        int index = allocator.allocate(new Key(COW, 0, 8));
        allocator.free(index);
        assertEquals(index, allocator.allocate(new Key(COW, 1, 8)));
    }

    @Test
    void aSheetKnowsItsRowsAndItsPage() {
        place(new Key(COW, 0, 3));
        Key pig = new Key(PIG, 0, 8);
        ImpostorAtlas.Sheet sheet = allocator.put(pig, allocator.allocate(pig), 2.0, ImpostorAtlas.FEET, 8, null, true);
        assertNotNull(sheet);
        assertEquals(3, sheet.row());
        assertEquals(8, sheet.tall());
        assertEquals(FIRST, sheet.tiles());
        assertEquals(3f / FIRST, sheet.v(), 1e-6);
        // The last frame of a grid-8 sheet ends on the sheet's last row.
        assertEquals((3 + 8) / (float) FIRST, sheet.frameV(63) + sheet.frameVSpan(), 1e-6);
    }

    @Test
    void clearingGivesEveryPageBack() {
        place(new Key(COW, 0));
        place(new Key(SheetAllocator.PLAYER, 0));
        allocator.clear();
        assertTrue(opened.stream().allMatch(page -> page.released));
        assertEquals(0, allocator.pages());
        assertEquals(0, allocator.size());
    }

    @Test
    void pagesStayWithinWhatEveryCardTakes() {
        for (int grid : new int[]{4, 8, 16}) {
            int tall = ImpostorViews.tall(grid);
            for (int look = 0; look < 200; look++) assertTrue(place(new Key("grid" + grid, look, tall)) >= 0);
        }
        for (Page page : opened) {
            assertTrue(page.tiles() <= SheetAllocator.LARGEST, page.tiles() + " tile rows");
            assertTrue(page.height <= 16384);
        }
    }
}
