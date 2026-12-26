package fr.clixmods.livinghorizon.render.impostor;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntToLongFunction;
import java.util.function.LongSupplier;

/**
 * Where the sheets go: the pages, the tile rows each sheet takes on them, and which sheet gives
 * way when the pages hold all the settings allow. It asks the game nothing: the clock, the budgets
 * and the page textures are handed in, so that the unit tests run it alone.
 *
 * <p>A page is a column of tile rows, {@link ImpostorViews#VIEWS} tiles across. A sheet takes a
 * run of rows on it, as many as it is tall ({@code tallOf}: one for a classic sheet, several for an
 * octahedral one), and is named by an index, {@code page * STRIDE + its first row}. Every kind of
 * figure shares the pages of its budget (the players' or the mobs') and of its layout
 * ({@code layoutOf}: how its texels are stored, which decides what textures a page has), and a new
 * sheet takes the first run free that is tall enough. The pages of a budget and layout grow two by
 * two: {@link #FIRST_TILES} tile rows, as many again, then twice as many, up to {@link #LARGEST}; the
 * last one opened is never far from full. A page per kind, opened whole for several sheets, left three
 * quarters of the memory unused: a kind with one look held a page of four sheets.
 *
 * <p>The mobs and the players each have a budget ({@link Budget}), in the units {@code tileCost}
 * gives a tile row of each layout (bytes, in the game): neither takes the other's room.
 *
 * @param <K> a figure's key
 * @param <T> a page's texture
 */
final class SheetAllocator<K, T> {
    /** Tile rows down the first page of a budget and layout, and down the largest (4096 pixels). */
    static final int FIRST_TILES = 16, LARGEST = 64;

    /**
     * What the page number is multiplied by in an index, the first row added: more rows than a
     * page ever has, and a power of two, so that the shaders read it with integers.
     */
    static final int STRIDE = 256;

    /**
     * Milliseconds a sheet is kept after it was last drawn or asked for, however full the
     * pages: longer than the second between two rounds of asking for every figure on hand.
     * Giving way sooner, a crowd larger than the pages would bake its sheets over and over,
     * each new one throwing out another still in use.
     */
    static final long IN_USE = 10_000L;
    /** Milliseconds a player's sheet is kept once nobody draws or asks for it. */
    static final long PLAYER_KEEP = 60_000L;
    /** Milliseconds between two looks for players' sheets to throw away. */
    static final long SWEEP_EVERY = 5_000L;

    /** The kind of the players' sheets (players, riders with what they ride). */
    static final String PLAYER = ImpostorKey.PLAYER;

    /** Makes and gives back the textures of the pages. */
    interface Textures<T> {
        /** A new, empty page texture of {@code layout}, filed under its number. */
        T open(int number, int layout, int width, int height);

        /** A page given back: its texture goes. */
        void release(int number, T texture);
    }

    /** What the pages of the players, or of the mobs, may take in all, in the units of {@code tileCost}. */
    interface Budget {
        long of(boolean players);
    }

    /** A page: whose budget, which layout, its rows, and which of them are taken. */
    private final class Page {
        final boolean players;
        final int layout, tiles;
        final T texture;
        final BitSet taken = new BitSet();
        /** The rows each sheet takes, by its first row; 0 elsewhere. */
        final int[] runs;

        Page(boolean players, int layout, int tiles, T texture) {
            this.players = players;
            this.layout = layout;
            this.tiles = tiles;
            this.texture = texture;
            this.runs = new int[tiles];
        }

        /** The first row of the first run of {@code tall} free rows in {@code taken}, or -1. */
        static int fit(BitSet taken, int tiles, int tall) {
            int start = taken.nextClearBit(0);
            while (start + tall <= tiles) {
                int next = taken.nextSetBit(start);
                if (next < 0 || next >= start + tall) return start;
                start = taken.nextClearBit(next);
            }
            return -1;
        }
    }

    private final LongSupplier clock;
    private final Function<K, String> kind;
    private final Budget budget;
    private final Textures<T> textures;
    private final Consumer<K> dropped;
    private final Function<K, Integer> tallOf;
    private final Function<K, Integer> layoutOf;
    private final IntToLongFunction tileCost;

    /** Least recently drawn or asked for first. */
    private final Map<K, ImpostorAtlas.Sheet> sheets = new LinkedHashMap<>(64, 0.75f, true);
    /** When each sheet was last drawn or asked for, in milliseconds: written over in place. */
    private final Map<K, long[]> used = new HashMap<>();
    /** The pages by number, null where a player page was given back. */
    private final List<@Nullable Page> pages = new ArrayList<>();
    private long lastSweep;

    /**
     * Sheets one tile tall, of one layout, each tile row counting one against the budget: the unit
     * tests' allocator.
     */
    SheetAllocator(LongSupplier clock, Function<K, String> kind, Budget budget, Textures<T> textures, Consumer<K> dropped) {
        this(clock, kind, budget, textures, dropped, key -> 1, key -> 0, layout -> 1);
    }

    /**
     * @param clock    milliseconds, for how long a sheet has gone unused
     * @param kind     the kind of figure a key names
     * @param budget   what the settings allow
     * @param textures makes and gives back the pages' textures
     * @param dropped  told of every sheet thrown away to make room, or unused
     * @param tallOf   the tile rows a key's sheet takes
     * @param layoutOf how a key's sheet stores its texels: sheets of one layout only share pages
     * @param tileCost what a tile row of a page of each layout counts against the budget
     */
    SheetAllocator(LongSupplier clock, Function<K, String> kind, Budget budget, Textures<T> textures, Consumer<K> dropped,
                   Function<K, Integer> tallOf, Function<K, Integer> layoutOf, IntToLongFunction tileCost) {
        this.clock = clock;
        this.kind = kind;
        this.budget = budget;
        this.textures = textures;
        this.dropped = dropped;
        this.tallOf = tallOf;
        this.layoutOf = layoutOf;
        this.tileCost = tileCost;
    }

    /** Whether a kind of figure is filed with the players'. */
    static boolean player(String type) {
        return PLAYER.equals(type);
    }

    /** The sheet of a figure, if placed, counted as a use. */
    ImpostorAtlas.@Nullable Sheet get(K key) {
        ImpostorAtlas.Sheet sheet = sheets.get(key);
        if (sheet != null) touch(key);
        return sheet;
    }

    boolean contains(K key) {
        return sheets.containsKey(key);
    }

    /** The sheet of {@code key} is drawn or asked for now: last to give way, as {@link #get} makes it. */
    void touch(K key) {
        sheets.get(key);
        long[] when = used.get(key);
        if (when == null) used.put(key, when = new long[1]);
        when[0] = clock.getAsLong();
    }

    int size() {
        return sheets.size();
    }

    /** Every sheet, without counting as a use. */
    void forEach(BiConsumer<K, ImpostorAtlas.Sheet> action) {
        sheets.forEach(action);
    }

    /**
     * Rows for the figure's sheet, as an index: the first run free on the pages of its budget and
     * layout, else on a new page (as tall as the budget still allows, if less).
     * When the budget is spent, the sheets unused for longest give way, of any kind of the budget, as
     * few as make a run free (or, on pages of another layout, empty pages enough to open one of this
     * layout), unless one of them is still in use ({@link #IN_USE}) or giving them all would not
     * make one: then -1, and the figure waits, drawn as a model. The kinds share the pages: a page of
     * a layout no longer asked for (Normal Map turned off, a shader pack turned on) holds several, and
     * a taller sheet (a larger grid) needs rows side by side that no kind holds alone.
     */
    int allocate(K key) {
        return allocate(key, tallOf.apply(key));
    }

    /** The same, for a sheet {@code tall} tile rows tall: one read back from disk, trimmed. */
    int allocate(K key, int tall) {
        String type = kind.apply(key);
        boolean players = player(type);
        int layout = layoutOf.apply(key);
        tall = Math.max(1, tall);
        int count = 0;
        for (int number = 0; number < pages.size(); number++) {
            Page page = pages.get(number);
            if (page == null || page.players != players || page.layout != layout) continue;
            count++;
            int start = Page.fit(page.taken, page.tiles, tall);
            if (start >= 0) return take(number, page, start, tall);
        }
        long cost = tileCost.applyAsLong(layout), left = budget.of(players) - taken(players);
        int tiles = Math.max(tall, pageTiles(count));
        // Pages left empty (another layout no longer asked for, or too short) give their room back first.
        if (tiles * cost > left && releaseEmpty(players)) left = budget.of(players) - taken(players);
        if (tiles * cost > left) tiles = (int) Math.min(tiles, left / Math.max(1, cost));
        if (tiles >= tall) {
            int number = open(players, layout, tiles);
            return take(number, pages.get(number), 0, tall);
        }
        return makeRoom(players, layout, tall, count);
    }

    /**
     * Throws out the fewest sheets of the budget unused for longest that free a run of {@code tall}
     * rows on one page of {@code layout}, or that empty pages of another layout enough to open one of
     * {@code layout} in their place, and takes it; -1 when none can, nothing thrown out then. Only the
     * sheets of the page that makes the room give way: a sheet tried on another page stays.
     */
    private int makeRoom(boolean players, int layout, int tall, int count) {
        Map<Integer, BitSet> freed = new HashMap<>();
        Map<Integer, List<Map.Entry<K, ImpostorAtlas.Sheet>>> given = new HashMap<>();
        List<Integer> emptied = new ArrayList<>();
        long cost = tileCost.applyAsLong(layout), left = budget.of(players) - taken(players);
        for (Map.Entry<K, ImpostorAtlas.Sheet> entry : sheets.entrySet()) {
            int number = entry.getValue().index() / STRIDE;
            Page page = page(number);
            if (page == null || page.players != players) continue;
            // Least recently used first: the ones after it are in use too.
            if (inUse(entry.getKey(), IN_USE)) return -1;
            given.computeIfAbsent(number, n -> new ArrayList<>()).add(entry);
            BitSet taken = freed.computeIfAbsent(number, n -> (BitSet) page.taken.clone());
            int start = entry.getValue().index() % STRIDE;
            taken.clear(start, start + page.runs[start]);
            if (page.layout == layout) {
                int fit = Page.fit(taken, page.tiles, tall);
                if (fit < 0) continue;
                giveWay(given.get(number));
                return take(number, page, fit, tall);
            }
            // A page of another layout gives room only once empty, given back whole.
            if (!taken.isEmpty()) continue;
            emptied.add(number);
            left += page.tiles * tileCost.applyAsLong(page.layout);
            if (left < tall * cost) continue;
            for (int out : emptied) {
                giveWay(given.get(out));
                textures.release(out, pages.get(out).texture);
                pages.set(out, null);
            }
            int tiles = (int) Math.max(tall, Math.min(pageTiles(count), left / Math.max(1, cost)));
            int opened = open(players, layout, tiles);
            return take(opened, pages.get(opened), 0, tall);
        }
        return -1;
    }

    /** Gives back the pages of a budget no sheet nor bake holds; whether there was any. */
    private boolean releaseEmpty(boolean players) {
        boolean any = false;
        for (int number = 0; number < pages.size(); number++) {
            Page page = pages.get(number);
            if (page == null || page.players != players || !page.taken.isEmpty()) continue;
            textures.release(number, page.texture);
            pages.set(number, null);
            any = true;
        }
        return any;
    }

    /** The sheets that give way for room: forgotten, their rows given back. */
    private void giveWay(List<Map.Entry<K, ImpostorAtlas.Sheet>> out) {
        for (Map.Entry<K, ImpostorAtlas.Sheet> entry : out) {
            sheets.remove(entry.getKey());
            drop(entry.getKey());
            free(entry.getValue().index());
        }
    }

    private int take(int number, Page page, int start, int tall) {
        page.taken.set(start, start + tall);
        page.runs[start] = tall;
        return number * STRIDE + start;
    }

    /** Tile rows of the page opened after {@code count} others of its budget and layout. */
    static int pageTiles(int count) {
        return Math.min(LARGEST, FIRST_TILES << Math.min(count / 2, 2));
    }

    /** Tile rows of the run at {@code index}, 0 for none. */
    int run(int index) {
        Page page = page(index / STRIDE);
        return page == null ? 0 : page.runs[index % STRIDE];
    }

    /** A run back to its page, its sheet not placed, thrown away or shared with another. */
    void free(int index) {
        Page page = page(index / STRIDE);
        if (page == null) return;
        int start = index % STRIDE;
        page.taken.clear(start, start + page.runs[start]);
        page.runs[start] = 0;
    }

    /** The sheet of a figure, written into its rows: null when its page was given back meanwhile. */
    ImpostorAtlas.@Nullable Sheet put(K key, int index, double worldSize, float feet) {
        return put(key, index, worldSize, feet, 0, null, false);
    }

    /**
     * The same, for an octahedral sheet of {@code grid} frames a side, where its frames went once
     * trimmed and whether it was baked for the octahedral shader, or a classic one (0, null, false).
     */
    ImpostorAtlas.@Nullable Sheet put(K key, int index, double worldSize, float feet, int grid, int @Nullable [] rects,
                                      boolean forShader) {
        Page page = page(index / STRIDE);
        if (page == null) return null;
        ImpostorAtlas.Sheet sheet = new ImpostorAtlas.Sheet(index, page.tiles, worldSize, feet, grid,
                Math.max(1, page.runs[index % STRIDE]), page.layout, rects, forShader);
        // Baked again into rows of its own: the rows it had are given back.
        ImpostorAtlas.Sheet old = sheets.put(key, sheet);
        if (old != null && old.index() != index) free(old.index());
        touch(key);
        if (LiveTrace.on) LiveTrace.rowsWritten(sheet);
        return sheet;
    }

    /** The texture of the page an index is on, null when it was given back. */
    @Nullable T texture(int index) {
        Page page = page(index / STRIDE);
        return page == null ? null : page.texture;
    }

    /** Page numbers in use run below this. */
    int pages() {
        return pages.size();
    }

    /** Pixels across a page, 0 for a number not in use. */
    int pageWidth(int number) {
        Page page = page(number);
        return page == null ? 0 : ImpostorViews.TILE * ImpostorViews.VIEWS;
    }

    /** Pixels down a page, 0 for a number not in use. */
    int pageHeight(int number) {
        Page page = page(number);
        return page == null ? 0 : page.tiles * ImpostorViews.TILE;
    }

    /** Whether a page holds the players' sheets rather than the mobs'; false for a number not in use. */
    boolean players(int number) {
        Page page = page(number);
        return page != null && page.players;
    }

    /** The layout of a page, -1 for a number not in use. */
    int layout(int number) {
        Page page = page(number);
        return page == null ? -1 : page.layout;
    }

    /** Tile rows of a page that sheets take, 0 for a number not in use. */
    int filled(int number) {
        Page page = page(number);
        return page == null ? 0 : page.taken.cardinality();
    }

    /** What the pages of the players, or of the mobs, count against their budget. */
    long taken(boolean players) {
        long taken = 0;
        for (Page page : pages) {
            if (page != null && page.players == players) taken += page.tiles * tileCost.applyAsLong(page.layout);
        }
        return taken;
    }

    /**
     * Every {@link #SWEEP_EVERY}, throws away the players' sheets unused for {@link #PLAYER_KEEP},
     * and gives back the players' pages left empty: they come and go, and wear other skins. Then
     * whatever is past the budgets, which may have come down.
     */
    void sweep() {
        long now = clock.getAsLong();
        if (now - lastSweep < SWEEP_EVERY) return;
        lastSweep = now;
        Iterator<Map.Entry<K, ImpostorAtlas.Sheet>> all = sheets.entrySet().iterator();
        while (all.hasNext()) {
            Map.Entry<K, ImpostorAtlas.Sheet> entry = all.next();
            if (!player(kind.apply(entry.getKey())) || inUse(entry.getKey(), PLAYER_KEEP)) continue;
            all.remove();
            drop(entry.getKey());
            free(entry.getValue().index());
        }
        for (int number = 0; number < pages.size(); number++) {
            Page page = pages.get(number);
            if (page == null || !page.players || !page.taken.isEmpty()) continue;
            textures.release(number, page.texture);
            pages.set(number, null);
        }
        shrink(false);
        shrink(true);
    }

    /**
     * Gives back pages while a budget holds more than it may now (the graphics card running out, a
     * slider lowered): empty ones first, then those whose sheets went unused for longest. A page with a
     * sheet still in use ({@link #IN_USE}) or being baked stays.
     */
    private void shrink(boolean players) {
        long over = taken(players) - budget.of(players);
        if (over <= 0) return;
        if (releaseEmpty(players)) over = taken(players) - budget.of(players);
        Map<Integer, List<Map.Entry<K, ImpostorAtlas.Sheet>>> unused = new HashMap<>();
        Map<Integer, Integer> rows = new HashMap<>();
        List<Integer> going = new ArrayList<>();
        for (Map.Entry<K, ImpostorAtlas.Sheet> entry : sheets.entrySet()) {
            if (over <= 0) break;
            int number = entry.getValue().index() / STRIDE;
            Page page = page(number);
            if (page == null || page.players != players) continue;
            // Least recently used first: the ones after it are in use too.
            if (inUse(entry.getKey(), IN_USE)) break;
            unused.computeIfAbsent(number, n -> new ArrayList<>()).add(entry);
            if (rows.merge(number, page.runs[entry.getValue().index() % STRIDE], Integer::sum) < page.taken.cardinality()) continue;
            going.add(number);
            over -= page.tiles * tileCost.applyAsLong(page.layout);
        }
        for (int number : going) giveWay(unused.get(number));
        if (!going.isEmpty()) releaseEmpty(players);
    }

    /** Forgets the sheets {@code test} picks, their rows given back; their pages stay. */
    void removeIf(java.util.function.Predicate<K> test) {
        Iterator<Map.Entry<K, ImpostorAtlas.Sheet>> all = sheets.entrySet().iterator();
        while (all.hasNext()) {
            Map.Entry<K, ImpostorAtlas.Sheet> entry = all.next();
            if (!test.test(entry.getKey())) continue;
            all.remove();
            drop(entry.getKey());
            free(entry.getValue().index());
        }
    }

    /** Gives every page back and forgets every sheet. */
    void clear() {
        if (LiveTrace.on) LiveTrace.rowsCleared();
        for (int number = 0; number < pages.size(); number++) {
            Page page = pages.get(number);
            if (page != null) textures.release(number, page.texture);
        }
        pages.clear();
        sheets.clear();
        used.clear();
    }

    private @Nullable Page page(int number) {
        return number >= 0 && number < pages.size() ? pages.get(number) : null;
    }

    private boolean inUse(K key, long within) {
        long[] when = used.get(key);
        return when != null && clock.getAsLong() - when[0] < within;
    }

    private void drop(K key) {
        used.remove(key);
        dropped.accept(key);
    }

    /** A new page, in the first number given back or after the last. */
    private int open(boolean players, int layout, int tiles) {
        int number = pages.indexOf(null);
        if (number < 0) {
            number = pages.size();
            pages.add(null);
        }
        int tile = ImpostorViews.TILE;
        pages.set(number, new Page(players, layout, tiles, textures.open(number, layout, tile * ImpostorViews.VIEWS, tiles * tile)));
        return number;
    }
}
