package fr.clixmods.livinghorizon.track;

import fr.clixmods.livinghorizon.ServerConfig;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import org.jspecify.annotations.Nullable;

import java.util.AbstractCollection;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * The mobs a server remembers ({@link PositionPublisher}), in two orders kept together: the one
 * seen longest ago first, which goes first past the owner's {@link ServerConfig#maxSharedMobs}
 * and is the file's, and a grid of {@link #CELL}-block squares per dimension, so that the mobs
 * around a player are found among the squares near them, not among every mob remembered.
 *
 * <p>Each mob has a slot of its own, which both hold: a mob seen again in the same square (most
 * of them, every second) only changes its slot, and the grid is touched only when it changes
 * square. A square's slots are a list, a slot knowing its place in it, so that one leaves it at
 * once.
 *
 * <p>Each slot also keeps its mob's record as a message carries it, encoded the first time it
 * is sent and dropped once the mob changes: a mob far from everyone, the most of them, is
 * encoded once, whoever it is sent to, however often.
 *
 * <p>No type of the game's: tests need none. Used on the server's thread only.
 */
final class RememberedMobs {
    /** The side of a square of the grid, in blocks. */
    static final int CELL = 64;
    /**
     * How far a mob moves, in blocks, before its square counts as changed for the players sent
     * squares ({@link SquareSync}): a mob treading water or grazing is not sent again every second.
     */
    static final double STEP = 2;

    /** Counts the changes: a square's {@link Square#stamp} is the count of its last one. */
    private long clock;
    /**
     * The squares that changed, in the order they did, from the oldest change a player sent
     * squares may still not have been sent ({@link #forgetChanges}): so that each is sent what
     * changed without looking at every square in their reach.
     */
    private final ArrayList<Change> changes = new ArrayList<>();
    /** Changes before this one were forgotten. */
    private int firstChange;
    private long forgotten;

    /** A square that changed: its dimension, its {@link #key} and the stamp it was given. */
    record Change(String dimension, long key, long stamp) {
    }

    private final LinkedHashMap<UUID, Slot> order = new LinkedHashMap<>();
    /** By dimension, then by square ({@link #key}). */
    private final Map<String, Long2ObjectMap<Square>> grid = new HashMap<>();
    private final Collection<PositionsMessage.Mob> values = new AbstractCollection<>() {
        @Override
        public Iterator<PositionsMessage.Mob> iterator() {
            Iterator<Slot> slots = order.values().iterator();
            return new Iterator<>() {
                @Override
                public boolean hasNext() {
                    return slots.hasNext();
                }

                @Override
                public PositionsMessage.Mob next() {
                    return slots.next().mob;
                }
            };
        }

        @Override
        public int size() {
            return order.size();
        }
    };

    private static final class Slot {
        PositionsMessage.Mob mob;
        /** The mob as its square's stamp last counted it: what it changes from. */
        PositionsMessage.Mob stamped;
        Square square;
        /** Its place in {@link Square#slots}. */
        int index;
        /** Its record in a message ({@link PositionsMessage#ownRecord}), made the first time it is sent, dropped when it changes. */
        byte @Nullable [] record;

        byte[] record() {
            if (record == null) record = PositionsMessage.ownRecord(mob);
            return record;
        }

        Slot(PositionsMessage.Mob mob) {
            this.mob = mob;
            this.stamped = mob;
        }
    }

    private static final class Square {
        final String dimension;
        final int cx, cz;
        final ArrayList<Slot> slots = new ArrayList<>();
        /** The {@link #clock} of its last change: a mob in or out, or one that changed more than a step. */
        long stamp;

        Square(String dimension, int cx, int cz) {
            this.dimension = dimension;
            this.cx = cx;
            this.cz = cz;
        }

        boolean holds(PositionsMessage.Mob mob) {
            return cx == cell(mob.x()) && cz == cell(mob.z()) && dimension.equals(mob.dimension());
        }

        String dimension() {
            return dimension;
        }

        int cx() {
            return cx;
        }

        int cz() {
            return cz;
        }

        ArrayList<Slot> slots() {
            return slots;
        }
    }

    int size() {
        return order.size();
    }

    PositionsMessage.Mob get(UUID id) {
        Slot slot = order.get(id);
        return slot != null ? slot.mob : null;
    }

    boolean containsKey(UUID id) {
        return order.containsKey(id);
    }

    /** The mobs, the one seen longest ago first; read only. */
    Collection<PositionsMessage.Mob> values() {
        return values;
    }

    /** Their ids; read only. */
    Set<UUID> keySet() {
        return Collections.unmodifiableSet(order.keySet());
    }

    /** Adds a mob, or moves one known: it keeps its place in the order (see {@link #putLast}). */
    void put(PositionsMessage.Mob mob) {
        Slot slot = order.get(mob.id());
        if (slot == null) {
            slot = new Slot(mob);
            order.put(mob.id(), slot);
            enter(slot);
        } else {
            move(slot, mob);
        }
    }

    /** Adds a mob, or moves one known, as the one seen last. */
    void putLast(PositionsMessage.Mob mob) {
        Slot slot = order.remove(mob.id());
        if (slot == null) {
            slot = new Slot(mob);
            enter(slot);
        } else {
            move(slot, mob);
        }
        order.put(mob.id(), slot);
    }

    /** The mob forgotten, or null. */
    PositionsMessage.Mob remove(UUID id) {
        Slot slot = order.remove(id);
        if (slot == null) return null;
        leave(slot);
        return slot.mob;
    }

    /** Forgets the mobs of {@code dimension} that {@code gone} says are gone, visiting that dimension's only. */
    void removeIf(String dimension, Predicate<PositionsMessage.Mob> gone) {
        Long2ObjectMap<Square> squares = grid.get(dimension);
        if (squares == null) return;
        for (Iterator<Square> i = squares.values().iterator(); i.hasNext(); ) {
            Square square = i.next();
            ArrayList<Slot> slots = square.slots();
            // From the end: the last slot, moved into the place of one that leaves, was looked at already.
            for (int s = slots.size() - 1; s >= 0; s--) {
                Slot slot = slots.get(s);
                if (!gone.test(slot.mob)) continue;
                order.remove(slot.mob.id());
                cut(slot);
                touch(square);
            }
            if (slots.isEmpty()) i.remove();
        }
        if (squares.isEmpty()) grid.remove(dimension);
    }

    /**
     * Forgets the mobs seen longest ago until {@code limit} are left, none for
     * {@link ServerConfig#UNLIMITED}; whether any went.
     */
    boolean trim(int limit) {
        if (limit == ServerConfig.UNLIMITED || order.size() <= limit) return false;
        Iterator<Slot> oldest = order.values().iterator();
        for (int extra = order.size() - Math.max(0, limit); extra > 0; extra--) {
            Slot slot = oldest.next();
            oldest.remove();
            leave(slot);
        }
        return true;
    }

    /**
     * The squares within {@code range} of a point, the nearest first, with the mobs in them that
     * are within range, and {@code extra} (the seed's) put in the square each stands in. Only the
     * squares near the point are looked at.
     */
    List<PositionsMessage.Cell> around(String dimension, double x, double z, double range,
            List<PositionsMessage.Mob> extra) {
        Long2ObjectMap<Square> squares = grid.get(dimension);
        Long2ObjectMap<List<PositionsMessage.Mob>> extras = null;
        for (PositionsMessage.Mob mob : extra) {
            if (extras == null) extras = new Long2ObjectOpenHashMap<>();
            extras.computeIfAbsent(key(cell(mob.x()), cell(mob.z())), k -> new ArrayList<>()).add(mob);
        }
        List<PositionsMessage.Cell> near = new ArrayList<>();
        if (squares == null && extras == null) return near;
        double reach = range * range;
        int minX = cell(x - range), maxX = cell(x + range), minZ = cell(z - range), maxZ = cell(z + range);
        long window = (long) (maxX - minX + 1) * (maxZ - minZ + 1);
        int held = (squares != null ? squares.size() : 0) + (extras != null ? extras.size() : 0);
        if (held < window) {
            // Fewer squares hold mobs than the window holds squares: those are looked at instead.
            if (squares != null) {
                for (Square square : squares.values()) {
                    int cx = square.cx(), cz = square.cz();
                    if (cx < minX || cx > maxX || cz < minZ || cz > maxZ) continue;
                    add(near, square, extras != null ? extras.remove(key(cx, cz)) : null, cx, cz, x, z, range, reach);
                }
            }
            if (extras != null) {
                for (Long2ObjectMap.Entry<List<PositionsMessage.Mob>> entry : extras.long2ObjectEntrySet()) {
                    int cx = (int) (entry.getLongKey() >> 32), cz = (int) entry.getLongKey();
                    add(near, null, entry.getValue(), cx, cz, x, z, range, reach);
                }
            }
        } else {
            for (int cx = minX; cx <= maxX; cx++) {
                for (int cz = minZ; cz <= maxZ; cz++) {
                    long key = key(cx, cz);
                    Square square = squares != null ? squares.get(key) : null;
                    List<PositionsMessage.Mob> added = extras != null ? extras.get(key) : null;
                    if (square != null || added != null) add(near, square, added, cx, cz, x, z, range, reach);
                }
            }
        }
        near.sort(Comparator.comparingDouble(PositionsMessage.Cell::nearest));
        return near;
    }

    /** The mobs of one square within range, the remembered and the added, as a cell of the message. */
    private static void add(List<PositionsMessage.Cell> near, Square held, List<PositionsMessage.Mob> added, int cx, int cz,
            double x, double z, double range, double reach) {
        double nearest = nearest(cx, x, cz, z);
        if (nearest > range) return;
        int room = (held != null ? held.slots().size() : 0) + (added != null ? added.size() : 0);
        List<PositionsMessage.Mob> in = new ArrayList<>(room);
        List<byte[]> records = new ArrayList<>(room);
        if (held != null) {
            for (Slot slot : held.slots()) {
                if (!within(slot.mob, x, z, reach)) continue;
                in.add(slot.mob);
                records.add(slot.record());
            }
        }
        if (added != null) {
            for (PositionsMessage.Mob mob : added) {
                if (!within(mob, x, z, reach)) continue;
                in.add(mob);
                // The seed's: encoded by the message.
                records.add(null);
            }
        }
        if (!in.isEmpty()) near.add(new PositionsMessage.Cell(nearest, in, records));
    }

    private static boolean within(PositionsMessage.Mob mob, double x, double z, double reach) {
        double dx = mob.x() - x, dz = mob.z() - z;
        return dx * dx + dz * dz <= reach;
    }

    /** How near to a point a square comes: 0 inside it. */
    static double nearest(int cx, double x, int cz, double z) {
        double dx = Math.max(0, Math.max(cx * (double) CELL - x, x - (cx + 1) * (double) CELL));
        double dz = Math.max(0, Math.max(cz * (double) CELL - z, z - (cz + 1) * (double) CELL));
        return Math.hypot(dx, dz);
    }

    /** A known mob seen again: into another square only when it left its own. */
    private void move(Slot slot, PositionsMessage.Mob mob) {
        // A mob standing still is seen again the same: it keeps its record.
        if (slot.mob.equals(mob)) return;
        slot.mob = mob;
        slot.record = null;
        if (slot.square.holds(mob)) {
            if (changed(slot.stamped, mob)) {
                slot.stamped = mob;
                touch(slot.square);
            }
            return;
        }
        leave(slot);
        enter(slot);
    }

    private void enter(Slot slot) {
        PositionsMessage.Mob mob = slot.mob;
        int cx = cell(mob.x()), cz = cell(mob.z());
        Square square = grid.computeIfAbsent(mob.dimension(), d -> new Long2ObjectOpenHashMap<>())
                .computeIfAbsent(key(cx, cz), k -> new Square(mob.dimension(), cx, cz));
        touch(square);
        slot.stamped = mob;
        slot.square = square;
        slot.index = square.slots().size();
        square.slots().add(slot);
    }

    /** Out of its square, the square dropped once empty. */
    private void leave(Slot slot) {
        Square square = slot.square;
        cut(slot);
        touch(square);
        if (!square.slots().isEmpty()) return;
        Long2ObjectMap<Square> squares = grid.get(square.dimension());
        squares.remove(key(square.cx(), square.cz()));
        if (squares.isEmpty()) grid.remove(square.dimension());
    }

    /** Out of its square's list, the last slot put in its place. */
    private static void cut(Slot slot) {
        ArrayList<Slot> slots = slot.square.slots();
        Slot last = slots.remove(slots.size() - 1);
        if (last != slot) {
            slots.set(slot.index, last);
            last.index = slot.index;
        }
        slot.square = null;
    }

    /** A change in a square: a new stamp, written down. */
    private void touch(Square square) {
        square.stamp = ++clock;
        changes.add(new Change(square.dimension, key(square.cx, square.cz), square.stamp));
    }

    /** The count of the changes so far: a player sent everything up to now is sent what changed after it next. */
    long clock() {
        return clock;
    }

    /**
     * The squares of {@code dimension} that changed after {@code since}, once or more each; null
     * when changes that far back were forgotten.
     */
    @Nullable List<Change> changedSince(String dimension, long since) {
        if (since < forgotten) return null;
        List<Change> found = new ArrayList<>();
        // From the newest back to the first one after {@code since}.
        for (int i = changes.size() - 1; i >= firstChange; i--) {
            Change change = changes.get(i);
            if (change.stamp() <= since) break;
            if (change.dimension().equals(dimension)) found.add(change);
        }
        return found;
    }

    /** Forgets the changes up to {@code stamp}, which every player has been sent. */
    void forgetChanges(long stamp) {
        while (firstChange < changes.size() && changes.get(firstChange).stamp() <= stamp) firstChange++;
        forgotten = Math.max(forgotten, Math.min(stamp, clock));
        // Moved down once half of it is forgotten, rather than at every change.
        if (firstChange > 1024 && firstChange * 2 > changes.size()) {
            changes.subList(0, firstChange).clear();
            firstChange = 0;
        }
    }

    /** Whether a mob changed enough since {@code before} for its square to be sent again: anything but a short step. */
    private static boolean changed(PositionsMessage.Mob before, PositionsMessage.Mob now) {
        double dx = now.x() - before.x(), dy = now.y() - before.y(), dz = now.z() - before.z();
        if (dx * dx + dy * dy + dz * dz > STEP * STEP) return true;
        return now.kind() != before.kind() || now.baby() != before.baby() || now.variant() != before.variant()
                || !java.util.Objects.equals(now.extra(), before.extra());
    }

    /**
     * The stamp of a square ({@link Square#stamp}): it changes whenever what it holds does, by
     * more than a step; 0 for a square holding no mob.
     */
    long stamp(String dimension, int cx, int cz) {
        Square square = square(dimension, cx, cz);
        return square != null ? square.stamp : 0;
    }

    /** What a square holds, every mob of it, with their records as a message carries them; nothing for an empty one. */
    void fill(String dimension, int cx, int cz, List<PositionsMessage.Mob> mobs, List<byte[]> records) {
        Square square = square(dimension, cx, cz);
        if (square == null) return;
        for (Slot slot : square.slots()) {
            mobs.add(slot.mob);
            records.add(slot.record());
        }
    }

    private @Nullable Square square(String dimension, int cx, int cz) {
        Long2ObjectMap<Square> squares = grid.get(dimension);
        return squares != null ? squares.get(key(cx, cz)) : null;
    }

    static int cell(double coordinate) {
        return (int) Math.floor(coordinate / CELL);
    }

    static long key(int cx, int cz) {
        return (long) cx << 32 | (cz & 0xFFFFFFFFL);
    }
}
