package fr.clixmods.livinghorizon.render.impostor;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Where each octahedral figure drawn under a shader pack has its tile in the live texture
 * ({@link LiveTiles}), and whether that tile was drawn: asks the game nothing, for
 * {@code LiveSlotsTest}.
 *
 * <p>The texture is cut into cells of {@link #CELL} pixels, each holding tiles of one size only:
 * one of 256 pixels, four of 128, sixteen of 64, sixty-four of 32 or two hundred and fifty-six of 16. A figure keeps its tile from one
 * frame to the next, since a tile is drawn after the world (in the GUI pass) and read by the next
 * frame's: it is its owner's as long as the owner claims it, and changes size only once the figure
 * outgrows it or shrinks well below the size under it. An owner is the figure's own id, not the entity
 * drawing it, so that a copy and its real mob, or a puppet made again, find the same tile. What is
 * drawn in a tile leaves an empty pixel round it ({@link #GUTTER}), so that no filter reads the next
 * figure.
 *
 * <p>The texture starts small and grows when it is out of room ({@link #side}), its side doubled up to
 * the largest allowed: a crowd past it was drawn as models. A cell never moves as it does ({@link #column}),
 * so a tile is where it was, and only what was drawn is lost with the texture ({@link #redraw}). Few cells
 * taken for {@link #SHRINK_AFTER} frames, the figures left in the outer ones are moved in, and it shrinks back.
 *
 * <p>A figure that stays a picture is never left without one ({@link #showing}): what a tile was drawn
 * with stays there until it is drawn again, however many frames its figure was not pictured; and a
 * figure given a tile of another size is shown from its old one until the new one is drawn. Out of
 * room at its largest, a figure that has a tile keeps it, and the tiles nobody claimed for longest give way to a
 * newcomer, as few as make room ({@link #IDLE}), never those claimed in the last frame: a figure
 * hidden behind a hill for a moment finds its own when it shows again.
 */
final class LiveSlots {
    /** Pixels along a side of a cell. */
    static final int CELL = 256;
    /** Pixels along a side of each size of tile: past the largest, a figure's tile is drawn larger on screen. */
    static final int[] SIZES = {16, 32, 64, 128, 256};
    /** Pixels left empty round what a tile shows, on each side. */
    static final int GUTTER = 1;
    /** Pixels a tile shows at least. */
    static final int SMALLEST = 4;
    /** Tiles a cell holds at most: of the smallest size. */
    static final int PER_CELL = (CELL / SIZES[0]) * (CELL / SIZES[0]);
    /** Frames a tile nobody claims is kept for its owner, which may come back into view. */
    static final int KEEP = 120;
    /** Frames few cells must be taken for before the texture shrinks: a crowd just out of view comes back. */
    static final int SHRINK_AFTER = 300;
    /**
     * Frames unclaimed after which tiles give way to a newcomer when there is no room, the longest
     * first and the next only while there is still none: never 0, a tile claimed in the last frame.
     */
    static final int[] IDLE = {KEEP / 2, 16, 4, 1};

    /** The owner of a tile its figure gave up for one of another size: shown until that one is drawn. */
    private static final Object HANDED_OVER = new Object();

    /** Pixels along a side of the texture: as it starts, at most, and now. */
    private final int smallest, largest;
    private int side;
    /** Cells of the texture now. */
    private int cells;
    /** Frames in a row the texture was {@link #sparse}. */
    private int roomy;
    /** The size of each cell's tiles, by index in {@link #SIZES}; -1 for a cell with none. */
    private int[] cellSize;
    /** Tiles taken in each cell. */
    private int[] cellUsed;
    /** By slot ({@code cell * PER_CELL + index}): its owner, null for a free one. */
    private Object[] owner;
    /** The frame each slot was last claimed in, and last drawn in (-1 for never, since its owner took it). */
    private long[] claimed, drawn;
    /** Pixels along a side of what each slot shows: wanted this frame, and as last drawn. */
    private int[] wanted, shown;
    /** Blocks along a side of the figure's sheet each slot was last drawn from: its quad is drawn that large. */
    private float[] drawnFor;
    /** For a slot taking over from one of another size: that one, shown until this one is drawn; -1 for none. */
    private int[] standIn;
    /** The slot of each owner. */
    private final Map<Object, Integer> slots = new HashMap<>();
    private long frame;
    /** The last frame tiles nobody claimed were given back to make room, and how many of {@link #IDLE} then. */
    private long swept = -1;
    private int sweptTiers;

    /** How the last claim went, for {@link LiveTrace}: its slot kept, a first one, another size, gone while away, none free, no room for another size. */
    static final int KEPT = 0, FIRST = 1, RESIZED = 2, TAKEN = 3, FULL = 4, CROWDED = 5;
    int lastClaim;
    /**
     * Slots given back so far, for {@link LiveTrace}: to make room, those nobody claimed in the last
     * frame; and those nobody claimed for {@link #KEEP} frames.
     */
    long freedIdle, freedUnclaimed;

    /** A texture {@code smallest} pixels along a side, growing up to {@code largest}: {@link #CELL} times powers of two. */
    LiveSlots(int smallest, int largest) {
        this.smallest = smallest;
        this.largest = largest;
        cellSize = new int[0];
        cellUsed = new int[0];
        owner = new Object[0];
        claimed = new long[0];
        drawn = new long[0];
        wanted = new int[0];
        shown = new int[0];
        drawnFor = new float[0];
        standIn = new int[0];
        resize(smallest);
    }

    /**
     * The slot of {@code who}'s tile this frame, showing {@code pixels} along a side: its slot of the
     * frame before ({@code previous}, or the one its id holds) while it still fits, another otherwise;
     * -1 when the texture has no room for a figure without a tile.
     */
    int claim(Object who, int previous, double pixels) {
        int need = (int) Math.min(Math.max(Math.ceil(pixels), SMALLEST), SIZES[SIZES.length - 1] - 2 * GUTTER);
        lastClaim = FIRST;
        if (previous < 0 || previous >= owner.length || !who.equals(owner[previous])) {
            // Another figure of the same owner (a copy and its mob, a puppet made again) finds its tile.
            Integer held = slots.get(who);
            if (previous >= 0 && held == null) lastClaim = TAKEN;
            previous = held == null ? -1 : held;
        }
        if (previous >= 0) {
            int size = cellSize[previous / PER_CELL];
            claimed[previous] = frame;
            boolean keeps = keeps(size, need);
            // The texture about to shrink: out of the cells it loses, for a tile as large in those it keeps.
            int slot = keeps && shrinking() && previous / PER_CELL >= cellsOf(side / 2) ? allocate(size, cellsOf(side / 2)) : -1;
            if (keeps && slot < 0) {
                wanted[previous] = need;
                lastClaim = KEPT;
                return previous;
            }
            if (slot < 0) slot = room(sizeFor(need));
            if (slot < 0) {
                // No room for another size: it keeps its own, drawn as large as it holds.
                wanted[previous] = Math.min(need, SIZES[size] - 2 * GUTTER);
                lastClaim = CROWDED;
                return previous;
            }
            handOver(previous, slot);
            take(slot, who, need);
            lastClaim = RESIZED;
            return slot;
        }
        int slot = room(sizeFor(need));
        if (slot < 0) {
            lastClaim = FULL;
            return -1;
        }
        take(slot, who, need);
        return slot;
    }

    /** Whether a tile of size {@code size} ({@link #SIZES}' index) still suits {@code need} pixels: it fits, and the size under it would not. */
    static boolean keeps(int size, int need) {
        if (need > SIZES[size] - 2 * GUTTER) return false;
        // Shrinks only well under the smaller size's room: a figure on the edge does not go to and fro.
        return size == 0 || need * 4 > (SIZES[size - 1] - 2 * GUTTER) * 3;
    }

    /** The smallest size ({@link #SIZES}' index) that shows {@code need} pixels. */
    static int sizeFor(int need) {
        for (int size = 0; size < SIZES.length; size++) {
            if (need <= SIZES[size] - 2 * GUTTER) return size;
        }
        return SIZES.length - 1;
    }

    /**
     * The slot whose tile shows the figure claiming {@code slot} this frame: that one once drawn, the
     * one it took over from until then; -1 for none, a figure new to its tiles.
     */
    int showing(int slot) {
        if (slot < 0 || slot >= owner.length || owner[slot] == null) return -1;
        if (drawn[slot] >= 0) return slot;
        int stand = standIn[slot];
        return stand >= 0 && drawn[stand] >= 0 ? stand : -1;
    }

    /**
     * The slot's tile is drawn this frame, {@link #wanted} pixels along a side, from a sheet
     * {@code world} blocks across; false when it already was, by another figure of the same owner.
     */
    boolean drawn(int slot, float world) {
        if (drawn[slot] == frame) return false;
        drawn[slot] = frame;
        shown[slot] = wanted[slot];
        drawnFor[slot] = world;
        // The tile it took over from is shown no more: the next frame reads this one.
        if (standIn[slot] >= 0) {
            vacate(standIn[slot]);
            standIn[slot] = -1;
        }
        return true;
    }

    /** The tiles are drawn: the frame after claims anew, and the tiles nobody claimed for long are given back. */
    void endFrame() {
        freedUnclaimed += freeBefore(frame - KEEP);
        frame++;
        roomy = sparse() ? roomy + 1 : 0;
        while (shrinking() && fitsHalf()) resize(side / 2);
    }

    /** Pixels along a side of the texture the slots need now: the one drawn into must be made that large. */
    int side() {
        return side;
    }

    /**
     * The texture was made again: nothing is drawn in it yet. Called before this frame's tiles are drawn,
     * so that every figure claiming one is drawn again at once, and no model shows; one out of view is
     * its model for a frame when it comes back.
     */
    void redraw() {
        Arrays.fill(drawn, -1);
    }

    private static int cellsOf(int side) {
        return (side / CELL) * (side / CELL);
    }

    /** Whether the texture is to shrink: few cells taken for long enough. */
    private boolean shrinking() {
        return roomy > SHRINK_AFTER && sparse();
    }

    /** Whether the cells taken would fill no more than half a texture of half the side. */
    private boolean sparse() {
        if (side == smallest) return false;
        int taken = 0;
        for (int count : cellUsed) {
            if (count > 0) taken++;
        }
        return taken <= (cellsOf(side / 2) + 1) / 2;
    }

    /** Whether every tile taken is in the cells a texture of half the side has. */
    private boolean fitsHalf() {
        for (int cell = cellsOf(side / 2); cell < cells; cell++) {
            if (cellUsed[cell] > 0) return false;
        }
        return true;
    }

    /** The texture's side set to {@code to}: the cells of both sizes, with their tiles, stay as they are. */
    private void resize(int to) {
        int cellsBefore = cells, slotsBefore = cells * PER_CELL;
        side = to;
        cells = cellsOf(to);
        int slotCount = cells * PER_CELL;
        cellSize = Arrays.copyOf(cellSize, cells);
        cellUsed = Arrays.copyOf(cellUsed, cells);
        owner = Arrays.copyOf(owner, slotCount);
        claimed = Arrays.copyOf(claimed, slotCount);
        drawn = Arrays.copyOf(drawn, slotCount);
        wanted = Arrays.copyOf(wanted, slotCount);
        shown = Arrays.copyOf(shown, slotCount);
        drawnFor = Arrays.copyOf(drawnFor, slotCount);
        standIn = Arrays.copyOf(standIn, slotCount);
        if (cells > cellsBefore) {
            Arrays.fill(cellSize, cellsBefore, cells, -1);
            Arrays.fill(drawn, slotsBefore, slotCount, -1);
            Arrays.fill(standIn, slotsBefore, slotCount, -1);
        }
    }

    /**
     * The column and row of a cell, the same whatever the texture's side: the smallest texture's cells row
     * by row, then, for each side doubled, those to the right of the texture before, and those under both.
     */
    private int column(int cell) {
        int along = ring(cell), beyond = cell - along * along;
        if (cell < cellsOf(smallest)) return cell % along;
        return beyond < along * along ? along + beyond % along : (beyond - along * along) % (2 * along);
    }

    private int row(int cell) {
        int along = ring(cell), beyond = cell - along * along;
        if (cell < cellsOf(smallest)) return cell / along;
        return beyond < along * along ? beyond / along : along + (beyond - along * along) / (2 * along);
    }

    /** Cells along a side of the largest texture that lacks the cell; of the smallest, for one of its own. */
    private int ring(int cell) {
        int along = smallest / CELL;
        while (cell >= 4 * along * along) along *= 2;
        return along;
    }

    /** Whether the slot is taken: what is drawn there and read from it is someone's. */
    boolean held(int slot) {
        return slot >= 0 && slot < owner.length && owner[slot] != null && cellSize[slot / PER_CELL] >= 0;
    }

    /** The frame the slot was last drawn in, -1 for never: for {@link LiveTrace}. */
    long drawnIn(int slot) {
        return slot >= 0 && slot < drawn.length ? drawn[slot] : -1;
    }

    /** Where what the slot shows starts, in pixels from the texture's left and top. */
    int x(int slot) {
        int cell = slot / PER_CELL, index = slot % PER_CELL, size = SIZES[cellSize[cell]];
        return column(cell) * CELL + index % (CELL / size) * size + GUTTER;
    }

    int y(int slot) {
        int cell = slot / PER_CELL, index = slot % PER_CELL, size = SIZES[cellSize[cell]];
        return row(cell) * CELL + index / (CELL / size) * size + GUTTER;
    }

    /** Pixels along a side of the slot's tile, the empty pixels round it included. */
    int tileSize(int slot) {
        return SIZES[cellSize[slot / PER_CELL]];
    }

    /** Pixels along a side of what the slot is to show this frame. */
    int wanted(int slot) {
        return wanted[slot];
    }

    /** Pixels along a side of what the slot showed when last drawn. */
    int shown(int slot) {
        return shown[slot];
    }

    /** Blocks along a side of the sheet the slot was last drawn from. */
    float drawnFor(int slot) {
        return drawnFor[slot];
    }

    /** Slots taken now. */
    int used() {
        int used = 0;
        for (int count : cellUsed) used += count;
        return used;
    }

    /** Every slot given back, and the room taken for a crowd: no pack, a new world. */
    void clear() {
        if (side > smallest) resize(smallest);
        Arrays.fill(owner, null);
        Arrays.fill(drawn, -1);
        Arrays.fill(standIn, -1);
        Arrays.fill(cellSize, -1);
        Arrays.fill(cellUsed, 0);
        slots.clear();
        swept = -1;
        roomy = 0;
    }

    /**
     * A free slot of size {@code size}; full, the tiles nobody claimed for longest give way ({@link #IDLE}),
     * those claimed in the last frame never: a figure may claim its tile again later in this frame. Still
     * full, the texture grows; -1 once it is at its largest.
     */
    private int room(int size) {
        int slot = allocate(size);
        if (slot >= 0) return slot;
        if (swept != frame) {
            swept = frame;
            sweptTiers = 0;
        }
        // Each tier swept once a frame at most: four passes over the slots, however many newcomers.
        while (sweptTiers < IDLE.length) {
            int freed = freeBefore(frame - IDLE[sweptTiers++]);
            freedIdle += freed;
            if (freed > 0 && (slot = allocate(size)) >= 0) return slot;
        }
        if (side == largest) return -1;
        resize(side * 2);
        return allocate(size);
    }

    /**
     * {@code old}, outgrown or shrunk under, gives way to a tile of another size: kept to be shown until
     * that one is drawn, if it was drawn itself, or handing on the one it stood for.
     */
    private void handOver(int old, int heir) {
        int stand;
        if (drawn[old] >= 0) {
            if (standIn[old] >= 0) vacate(standIn[old]);
            standIn[old] = -1;
            slots.remove(owner[old]);
            owner[old] = HANDED_OVER;
            stand = old;
        } else {
            stand = standIn[old];
            standIn[old] = -1;
            slots.remove(owner[old]);
            vacate(old);
        }
        standIn[heir] = stand;
    }

    private void take(int slot, Object who, int need) {
        owner[slot] = who;
        slots.put(who, slot);
        claimed[slot] = frame;
        drawn[slot] = -1;
        wanted[slot] = need;
    }

    private int allocate(int size) {
        return allocate(size, cells);
    }

    /** A free slot of size {@code size} in the first {@code within} cells; -1 for none. */
    private int allocate(int size, int within) {
        int perCell = (CELL / SIZES[size]) * (CELL / SIZES[size]);
        int empty = -1;
        for (int cell = 0; cell < within; cell++) {
            if (cellSize[cell] == size && cellUsed[cell] < perCell) return reserve(cell, perCell);
            if (empty < 0 && cellSize[cell] < 0) empty = cell;
        }
        if (empty < 0) return -1;
        cellSize[empty] = size;
        return reserve(empty, perCell);
    }

    private int reserve(int cell, int perCell) {
        for (int index = 0; index < perCell; index++) {
            int slot = cell * PER_CELL + index;
            if (owner[slot] != null) continue;
            cellUsed[cell]++;
            // Taken at once: no other claim of this frame gets it before its owner is set.
            owner[slot] = HANDED_OVER;
            standIn[slot] = -1;
            return slot;
        }
        throw new IllegalStateException("cell " + cell + " counted " + cellUsed[cell] + " tiles of " + perCell + " but has none free");
    }

    /** An owner's slot given back, with the one it was shown from meanwhile. */
    private void free(int slot) {
        slots.remove(owner[slot], slot);
        if (standIn[slot] >= 0) vacate(standIn[slot]);
        vacate(slot);
    }

    private void vacate(int slot) {
        owner[slot] = null;
        drawn[slot] = -1;
        standIn[slot] = -1;
        int cell = slot / PER_CELL;
        if (--cellUsed[cell] == 0) cellSize[cell] = -1;
    }

    /** Gives back every owner's slot last claimed before {@code before}; how many. The tiles handed over go with their heirs. */
    private int freeBefore(long before) {
        int freed = 0;
        for (int slot = 0; slot < owner.length; slot++) {
            Object who = owner[slot];
            if (who != null && who != HANDED_OVER && claimed[slot] < before) {
                free(slot);
                freed++;
            }
        }
        return freed;
    }
}
