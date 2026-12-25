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
    static final int CELL = 128;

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
        }
    }

    private record Square(String dimension, int cx, int cz, ArrayList<Slot> slots) {
        boolean holds(PositionsMessage.Mob mob) {
            return cx == cell(mob.x()) && cz == cell(mob.z()) && dimension.equals(mob.dimension());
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
            ArrayList<Slot> slots = i.next().slots();
            // From the end: the last slot, moved into the place of one that leaves, was looked at already.
            for (int s = slots.size() - 1; s >= 0; s--) {
                Slot slot = slots.get(s);
                if (!gone.test(slot.mob)) continue;
                order.remove(slot.mob.id());
                cut(slot);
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
    private static double nearest(int cx, double x, int cz, double z) {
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
        if (slot.square.holds(mob)) return;
        leave(slot);
        enter(slot);
    }

    private void enter(Slot slot) {
        PositionsMessage.Mob mob = slot.mob;
        int cx = cell(mob.x()), cz = cell(mob.z());
        Square square = grid.computeIfAbsent(mob.dimension(), d -> new Long2ObjectOpenHashMap<>())
                .computeIfAbsent(key(cx, cz), k -> new Square(mob.dimension(), cx, cz, new ArrayList<>()));
        slot.square = square;
        slot.index = square.slots().size();
        square.slots().add(slot);
    }

    /** Out of its square, the square dropped once empty. */
    private void leave(Slot slot) {
        Square square = slot.square;
        cut(slot);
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

    static int cell(double coordinate) {
        return (int) Math.floor(coordinate / CELL);
    }

    private static long key(int cx, int cz) {
        return (long) cx << 32 | (cz & 0xFFFFFFFFL);
    }
}
