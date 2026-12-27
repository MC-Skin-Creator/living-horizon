package fr.clixmods.livinghorizon.compat.terrain.world;

/**
 * A chunk packed in a {@code long}, as {@link DrawnGround} and {@link GroundMemory} keep them,
 * and the same number scrambled to be a key of a hash map.
 *
 * <p>Packed as {@code cx << 32 | cz}, a boxed {@code Long} hashes to {@code cx ^ cz}: every
 * chunk on one diagonal has the same hash, a square of 64 by 64 chunks only 64 hashes. The maps'
 * bins then turn into trees, and a {@code ConcurrentHashMap} looks up a tree by asking each key
 * for its class's interfaces by reflection, for every chunk asked about: with Distant Horizons
 * that was a twentieth of the time spent preparing the distant mobs. The scrambled number is the
 * packed one times an odd constant, which spreads the bits and can be undone.
 */
final class ChunkKey {
    /** The 64-bit golden ratio, odd: multiplying by it is undone by multiplying by {@link #INVERSE}. */
    private static final long GOLDEN = 0x9E3779B97F4A7C15L;
    static final long INVERSE = inverse(GOLDEN);

    private ChunkKey() {
    }

    /** The chunk {@code (cx, cz)} packed: the number saved in {@link GroundMemory}'s files. */
    static long pack(int cx, int cz) {
        return (long) cx << 32 | (cz & 0xFFFFFFFFL);
    }

    static int x(long packed) {
        return (int) (packed >> 32);
    }

    static int z(long packed) {
        return (int) packed;
    }

    /** The packed chunk as a key of a hash map: one chunk, one key, and keys that hash apart. */
    static long hashed(long packed) {
        return packed * GOLDEN;
    }

    /** The packed chunk back from {@link #hashed}. */
    static long packed(long hashed) {
        return hashed * INVERSE;
    }

    /** The inverse of an odd number modulo 2^64, by Newton's iteration: each step doubles the bits right. */
    private static long inverse(long odd) {
        long x = odd;
        for (int i = 0; i < 5; i++) x *= 2 - odd * x;
        return x;
    }
}
