package fr.clixmods.livinghorizon.track;

import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * What one player with a client of version 7 or later has been sent of the server's grid of
 * remembered mobs ({@link RememberedMobs}), so that they are sent only what changed: a square
 * whose stamp moved since, a square that came within their reach (empty too: a mob they
 * remember there that is gone dies), and the word that a square left it. Each square goes
 * whole and replaces what they had of it ({@link PositionsMessage#SQUARES}).
 *
 * <p>The mobs foreseen from the seed come with the squares they stand in, from the list
 * {@link #seeds} was last handed: a square whose share of it changed is sent again too.
 *
 * <p>A square that did not fit in a message keeps what the player had, and goes in the next.
 * No type of the game's: tests need none. Used on the server's thread only.
 */
final class SquareSync {
    /** The stamp the player was sent of each square they hold, by {@link RememberedMobs#key}: 0 for an empty one. */
    private final Long2LongMap sent = new Long2LongOpenHashMap();
    /** The hash of the seed's mobs they were sent in each square, 0 for none. */
    private final Long2IntMap sentSeeds = new Long2IntOpenHashMap();
    /** The seed's mobs round them now, by square, the dimension they are in, and the hash of each square's. */
    private Long2ObjectMap<List<PositionsMessage.Mob>> seeds = new Long2ObjectOpenHashMap<>();
    private Long2IntMap seedHashes = new Long2IntOpenHashMap();
    private @Nullable String seedsDimension;
    private @Nullable String dimension;
    /** Whether the next message must make them forget everything first. */
    private boolean full = true;
    /** Whether they were last told that no mob is shared here, which needs saying once only. */
    private boolean silent;
    /** The {@link RememberedMobs#clock} they were last sent up to, and the square they stood in then. */
    private long upTo;
    private int lastX = Integer.MIN_VALUE, lastZ = Integer.MIN_VALUE;
    /** Whether the last message was cut: what it left out is found by looking at every square again. */
    private boolean pending = true;
    /** The squares whose share of the seed's mobs may have changed since the last message. */
    private final LongOpenHashSet seedsTouched = new LongOpenHashSet();

    /** Everything again, from nothing: they just joined, or the owner's settings changed. */
    void reset() {
        sent.clear();
        sentSeeds.clear();
        full = true;
        silent = false;
        pending = true;
    }

    /**
     * The {@link RememberedMobs#clock} they were sent up to: the changes before it are not needed
     * for them any more. None are while no mob is shared where they are.
     */
    long upTo() {
        return silent ? Long.MAX_VALUE : upTo;
    }

    /** The seed's mobs round them now, in {@code dimension}: sent with the squares they stand in. */
    void seeds(String dimension, List<PositionsMessage.Mob> mobs) {
        Long2ObjectMap<List<PositionsMessage.Mob>> bySquare = new Long2ObjectOpenHashMap<>();
        for (PositionsMessage.Mob mob : mobs) {
            bySquare.computeIfAbsent(RememberedMobs.key(RememberedMobs.cell(mob.x()), RememberedMobs.cell(mob.z())),
                    k -> new ArrayList<>()).add(mob);
        }
        Long2IntMap hashes = new Long2IntOpenHashMap();
        // Never 0, which is a square with none.
        for (Long2ObjectMap.Entry<List<PositionsMessage.Mob>> entry : bySquare.long2ObjectEntrySet()) {
            hashes.put(entry.getLongKey(), entry.getValue().hashCode() | 1);
        }
        // Those that had some or have some now are looked at again; the others did not change.
        seedsTouched.addAll(seedHashes.keySet());
        seedsTouched.addAll(hashes.keySet());
        if (!dimension.equals(seedsDimension)) pending = true;
        seeds = bySquare;
        seedHashes = hashes;
        seedsDimension = dimension;
    }

    /**
     * The message for them, or null when nothing changed: the squares within {@code range} of
     * where they stand in {@code dimension}.
     */
    byte @Nullable [] next(RememberedMobs mobs, String dimension, double x, double z, double range) {
        return next(mobs, dimension, x, z, range, PositionsMessage.MAX_BYTES);
    }

    byte @Nullable [] next(RememberedMobs mobs, String dimension, double x, double z, double range, int limit) {
        if (!dimension.equals(this.dimension)) {
            this.dimension = dimension;
            reset();
        }
        silent = false;
        // Those of another dimension, until they are worked out here: none.
        boolean seeded = dimension.equals(seedsDimension);
        int size = RememberedMobs.CELL;
        long now = mobs.clock();
        int atX = RememberedMobs.cell(x), atZ = RememberedMobs.cell(z);
        // Standing in the same square as last time, everything sent: only the squares that changed since.
        List<RememberedMobs.Change> logged = full || pending || atX != lastX || atZ != lastZ ? null
                : mobs.changedSince(dimension, upTo);
        List<Change> changes = new ArrayList<>();
        if (logged == null) {
            scan(changes, mobs, dimension, x, z, range, seeded);
        } else {
            LongOpenHashSet looked = new LongOpenHashSet();
            for (RememberedMobs.Change change : logged) look(changes, looked, change.key(), mobs, dimension, x, z, range, seeded);
            for (LongIterator keys = seedsTouched.iterator(); keys.hasNext(); ) {
                look(changes, looked, keys.nextLong(), mobs, dimension, x, z, range, seeded);
            }
        }
        seedsTouched.clear();
        lastX = atX;
        lastZ = atZ;
        upTo = now;
        if (changes.isEmpty() && !full) {
            pending = false;
            return null;
        }
        changes.sort(Comparator.comparingDouble(Change::nearest));
        List<PositionsMessage.SquareOut> out = new ArrayList<>(changes.size());
        for (Change change : changes) {
            if (change.dropped()) {
                out.add(PositionsMessage.SquareOut.drop(change.cx(), change.cz()));
                continue;
            }
            List<PositionsMessage.Mob> held = new ArrayList<>();
            List<byte[]> records = new ArrayList<>();
            mobs.fill(dimension, change.cx(), change.cz(), held, records);
            List<PositionsMessage.Mob> foreseen = seeded ? seeds.get(change.key()) : null;
            if (foreseen != null) {
                for (PositionsMessage.Mob mob : foreseen) {
                    held.add(mob);
                    records.add(null);
                }
            }
            out.add(new PositionsMessage.SquareOut(change.cx(), change.cz(), false, held, records));
        }
        PositionsMessage.SquaresWritten written = PositionsMessage.squares(dimension, size, full, out, limit);
        for (int i = 0; i < written.sent(); i++) {
            Change change = changes.get(i);
            if (change.dropped()) {
                sent.remove(change.key());
                sentSeeds.remove(change.key());
            } else {
                sent.put(change.key(), change.stamp());
                sentSeeds.put(change.key(), change.seedHash());
            }
        }
        full = false;
        pending = written.sent() < changes.size();
        return written.data();
    }

    /** Every square in their reach, and those they hold that left it. */
    private void scan(List<Change> changes, RememberedMobs mobs, String dimension, double x, double z, double range,
            boolean seeded) {
        for (LongIterator keys = sent.keySet().iterator(); keys.hasNext(); ) {
            long key = keys.nextLong();
            int cx = (int) (key >> 32), cz = (int) key;
            if (RememberedMobs.nearest(cx, x, cz, z) > range) changes.add(new Change(key, cx, cz, -1, 0, 0, true));
        }
        int minX = RememberedMobs.cell(x - range), maxX = RememberedMobs.cell(x + range);
        int minZ = RememberedMobs.cell(z - range), maxZ = RememberedMobs.cell(z + range);
        for (int cx = minX; cx <= maxX; cx++) {
            for (int cz = minZ; cz <= maxZ; cz++) look(changes, null, RememberedMobs.key(cx, cz), mobs, dimension, x, z, range, seeded);
        }
    }

    /** One square: to send when in their reach and not as they hold it. */
    private void look(List<Change> changes, @Nullable LongOpenHashSet looked, long key, RememberedMobs mobs,
            String dimension, double x, double z, double range, boolean seeded) {
        if (looked != null && !looked.add(key)) return;
        int cx = (int) (key >> 32), cz = (int) key;
        double nearest = RememberedMobs.nearest(cx, x, cz, z);
        if (nearest > range) return;
        long stamp = mobs.stamp(dimension, cx, cz);
        int seedHash = seeded ? seedHashes.get(key) : 0;
        if (sent.containsKey(key) && sent.get(key) == stamp && sentSeeds.get(key) == seedHash) return;
        // Never sent and empty: said once, as empty, so that what they remember there is checked.
        changes.add(new Change(key, cx, cz, nearest, stamp, seedHash, false));
    }

    /**
     * The message that tells them no mob is shared where they are (a dimension the owner hides,
     * or mobs not shared): they forget what they had, and keep what they remember. Null once said.
     */
    byte @Nullable [] none(String dimension) {
        if (silent && dimension.equals(this.dimension)) return null;
        this.dimension = dimension;
        reset();
        silent = true;
        full = true;
        return PositionsMessage.squares(dimension, RememberedMobs.CELL, true, List.of()).data();
    }

    /** How many squares they hold. */
    int held() {
        return sent.size();
    }

    /** A square to send; dropped ones come first ({@code nearest} -1). */
    private record Change(long key, int cx, int cz, double nearest, long stamp, int seedHash, boolean dropped) {
    }
}
