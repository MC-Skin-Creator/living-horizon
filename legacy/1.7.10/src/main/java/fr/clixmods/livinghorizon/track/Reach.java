package fr.clixmods.livinghorizon.track;

import java.util.HashMap;
import java.util.Map;

/**
 * How far the server sends each kind of mob, learnt from what it sends: the farthest one seen
 * so far, per kind ({@code "creature"}, {@code "waterCreature"}...). A mob that stops being sent
 * well inside that reach was killed, despawned or picked up, and is forgotten; one dropped near
 * its edge only went out of range, and is remembered. The same rules as the main tree's
 * {@code MobMemory.goneNear} and {@code nearRange}, with no class of the game.
 */
public final class Reach {
    /** Closer than this, in blocks across, a mob that stops being sent was killed, despawned or picked up. */
    static final double GONE_NEAR = 32;
    /** How far inside the reach a mob may still be when it is dropped: the player moved meanwhile. */
    static final double GONE_EDGE = 8;
    /** How far inside the reach a copy is forgotten when the real mob is not sent: one dropped at the edge is kept. */
    static final double NEAR_EDGE = 16;

    private final Map<String, Double> reach = new HashMap<String, Double>();

    /** A mob of this kind is sent this far across from the player. */
    public void seen(String kind, double across) {
        Double known = reach.get(kind);
        if (known == null || across > known) reach.put(kind, across);
    }

    /** How far this kind is sent, 0 when none was seen yet. */
    public double of(String kind) {
        Double known = reach.get(kind);
        return known == null ? 0 : known;
    }

    /**
     * Whether a mob of this kind that stopped being sent this far across went out of range
     * (remembered), rather than died or despawned (forgotten). Not known yet: remembered, and a
     * copy left of a mob that is not there is forgotten later, as the player comes near.
     */
    public boolean outOfRange(String kind, double across) {
        return across >= goneNear(of(kind));
    }

    /** Closer than this a copy of this kind is forgotten when the real one is not sent; 0 when not known. */
    public double nearRange(String kind) {
        return Math.max(0, of(kind) - NEAR_EDGE);
    }

    /** Closer than this, a mob of a kind sent this far was not dropped for being out of range. */
    static double goneNear(double sent) {
        return Math.min(GONE_NEAR, sent - GONE_EDGE);
    }

    public void clear() {
        reach.clear();
    }
}
