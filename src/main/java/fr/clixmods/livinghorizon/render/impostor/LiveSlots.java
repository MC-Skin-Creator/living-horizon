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
 * <p>A figure that stays a picture is never left without one ({@link #showing}): what a tile was drawn
 * with stays there until it is drawn again, however many frames its figure was not pictured; and a
 * figure given a tile of another size is shown from its old one until the new one is drawn. Out of
 * room, a figure that has a tile keeps it, and the tiles nobody claimed for longest give way to a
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
    /**
     * Frames unclaimed after which tiles give way to a newcomer when there is no room, the longest
     * first and the next only while there is still none: never 0, a tile claimed in the last frame.
     */
    static final int[] IDLE = {KEEP / 2, 16, 4, 1};

    /** The owner of a tile its figure gave up for one of another size: shown until that one is drawn. */
    private static final Object HANDED_OVER = new Object();

    private final int columns, cells;
    /** The size of each cell's tiles, by index in {@link #SIZES}; -1 for a cell with none. */
    private final int[] cellSize;
    /** Tiles taken in each cell. */
    private final int[] cellUsed;
    /** By slot ({@code cell * PER_CELL + index}): its owner, null for a free one. */
    private final Object[] owner;
    /** The frame each slot was last claimed in, and last drawn in (-1 for never, since its owner took it). */
    private final long[] claimed, drawn;
    /** Pixels along a side of what each slot shows: wanted this frame, and as last drawn. */
    private final int[] wanted, shown;
    /** Blocks along a side of the figure's sheet each slot was last drawn from: its quad is drawn that large. */
    private final float[] drawnFor;
    /** For a slot taking over from one of another size: that one, shown until this one is drawn; -1 for none. */
    private final int[] standIn;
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
        drawnFor = new float[slots];
        standIn = new int[slots];
        Arrays.fill(standIn, -1);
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
            if (keeps(size, need)) {
                wanted[previous] = need;
                lastClaim = KEPT;
                return previous;
            }
            int slot = room(sizeFor(need));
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

    /** Every slot given back: a new texture, a new world. */
    void clear() {
        Arrays.fill(owner, null);
        Arrays.fill(drawn, -1);
        Arrays.fill(standIn, -1);
        Arrays.fill(cellSize, -1);
        Arrays.fill(cellUsed, 0);
        slots.clear();
        swept = -1;
    }

    /**
     * A free slot of size {@code size}; full, the tiles nobody claimed for longest give way ({@link #IDLE}),
     * those claimed in the last frame never: a figure may claim its tile again later in this frame.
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
        return -1;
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
        int perCell = (CELL / SIZES[size]) * (CELL / SIZES[size]);
        int empty = -1;
        for (int cell = 0; cell < cells; cell++) {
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
