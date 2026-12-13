package fr.clixmods.livinghorizon.render.impostor;

import java.util.Arrays;

/**
 * Where each octahedral figure drawn under a shader pack has its tile in the live texture
 * ({@link LiveTiles}), and whether that tile was drawn: asks the game nothing, for
 * {@code LiveSlotsTest}.
 *
 * <p>The texture is cut into cells of {@link #CELL} pixels, each holding tiles of one size only:
 * one of 256 pixels, four of 128, sixteen of 64, sixty-four of 32 or two hundred and fifty-six of 16. A figure keeps its tile from one
 * frame to the next, since a tile is drawn after the world (in the GUI pass) and read by the next
 * frame's: it is its owner's as long as the owner claims it, and changes size only once the figure
 * outgrows it or shrinks well below the size under it. What is drawn in a tile leaves an empty pixel
 * round it ({@link #GUTTER}), so that no filter reads the next figure.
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

    private final int columns, cells;
    /** The size of each cell's tiles, by index in {@link #SIZES}; -1 for a cell with none. */
    private final int[] cellSize;
    /** Tiles taken in each cell. */
    private final int[] cellUsed;
    /** By slot ({@code cell * PER_CELL + index}): its owner, null for a free one. */
    private final Object[] owner;
    /** The frame each slot was last claimed in, and last drawn in (-1 for never). */
    private final long[] claimed, drawn;
    /** Pixels along a side of what each slot shows: wanted this frame, and as last drawn. */
    private final int[] wanted, shown;
    private long frame;

    /** How the last claim went, for {@link LiveTrace}: its slot kept, a first one, another size, taken by another, none free. */
    static final int KEPT = 0, FIRST = 1, RESIZED = 2, TAKEN = 3, FULL = 4;
    int lastClaim;
    /**
     * Slots given back so far, for {@link LiveTrace}: to make room, those claimed in the last frame
     * (still drawn) and older ones; and those nobody claimed for {@link #KEEP} frames.
     */
    long freedInUse, freedIdle, freedUnclaimed;

    LiveSlots(int width, int height) {
        columns = width / CELL;
        cells = columns * (height / CELL);
        cellSize = new int[cells];
        Arrays.fill(cellSize, -1);
        cellUsed = new int[cells];
        int slots = cells * PER_CELL;
        owner = new Object[slots];
        claimed = new long[slots];
        drawn = new long[slots];
        Arrays.fill(drawn, -1);
        wanted = new int[slots];
        shown = new int[slots];
    }

    /** The frame tiles are claimed in now: one more each time the tiles are drawn ({@link #endFrame}). */
    long frame() {
        return frame;
    }

    /**
     * The slot of {@code who}'s tile this frame, showing {@code pixels} along a side: its slot of the
     * frame before ({@code previous}) while it still fits, another otherwise; -1 when the texture is full.
     */
    int claim(Object who, int previous, double pixels) {
        int need = (int) Math.min(Math.max(Math.ceil(pixels), SMALLEST), SIZES[SIZES.length - 1] - 2 * GUTTER);
        lastClaim = previous >= 0 ? TAKEN : FIRST;
        if (previous >= 0 && previous < owner.length && owner[previous] == who) {
            int size = cellSize[previous / PER_CELL];
            if (keeps(size, need)) {
                claimed[previous] = frame;
                wanted[previous] = need;
                lastClaim = KEPT;
                return previous;
            }
            free(previous);
            lastClaim = RESIZED;
        }
        int size = sizeFor(need);
        int slot = allocate(size);
        // Full: the tiles nobody claimed last frame give way, then those not claimed yet this one.
        if (slot < 0) {
            int freed = freeBefore(frame - 1);
            freedIdle += freed;
            if (freed > 0) slot = allocate(size);
        }
        if (slot < 0) {
            int freed = freeBefore(frame);
            freedInUse += freed;
            if (freed > 0) slot = allocate(size);
        }
        if (slot < 0) {
            lastClaim = FULL;
            return -1;
        }
        owner[slot] = who;
        claimed[slot] = frame;
        drawn[slot] = -1;
        wanted[slot] = need;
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

    /** Whether the slot's tile was drawn in the last frame, its owner's then as now: what it shows can be drawn. */
    boolean ready(int slot) {
        return slot >= 0 && drawn[slot] >= 0 && drawn[slot] == frame - 1;
    }

    /** The slot's tile is drawn this frame, {@link #wanted} pixels along a side. */
    void drawn(int slot) {
        drawn[slot] = frame;
        shown[slot] = wanted[slot];
    }

    /** The tiles are drawn: the frame after claims anew, and the tiles nobody claimed for long are given back. */
    void endFrame() {
        freedUnclaimed += freeBefore(frame - KEEP);
        frame++;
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
        return cell % columns * CELL + index % (CELL / size) * size + GUTTER;
    }

    int y(int slot) {
        int cell = slot / PER_CELL, index = slot % PER_CELL, size = SIZES[cellSize[cell]];
        return cell / columns * CELL + index / (CELL / size) * size + GUTTER;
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

    /** Slots taken now. */
    int used() {
        int used = 0;
        for (int count : cellUsed) used += count;
        return used;
    }

    /** Every slot given back: a new texture, a new world. */
    void clear() {
        Arrays.fill(owner, null);
        Arrays.fill(drawn, -1);
        Arrays.fill(cellSize, -1);
        Arrays.fill(cellUsed, 0);
    }

    private int allocate(int size) {
        int perCell = (CELL / SIZES[size]) * (CELL / SIZES[size]);
        int empty = -1;
        for (int cell = 0; cell < cells; cell++) {
            if (cellSize[cell] == size && cellUsed[cell] < perCell) return take(cell, perCell);
            if (empty < 0 && cellSize[cell] < 0) empty = cell;
        }
        if (empty < 0) return -1;
        cellSize[empty] = size;
        return take(empty, perCell);
    }

    private int take(int cell, int perCell) {
        for (int index = 0; index < perCell; index++) {
            int slot = cell * PER_CELL + index;
            if (owner[slot] != null) continue;
            cellUsed[cell]++;
            return slot;
        }
        throw new IllegalStateException("cell " + cell + " counted " + cellUsed[cell] + " tiles of " + perCell + " but has none free");
    }

    private void free(int slot) {
        owner[slot] = null;
        drawn[slot] = -1;
        int cell = slot / PER_CELL;
        if (--cellUsed[cell] == 0) cellSize[cell] = -1;
    }

    /** Gives back every slot last claimed before {@code before}; how many. */
    private int freeBefore(long before) {
        int freed = 0;
        for (int slot = 0; slot < owner.length; slot++) {
            if (owner[slot] != null && claimed[slot] < before) {
                free(slot);
                freed++;
            }
        }
        return freed;
    }
}
