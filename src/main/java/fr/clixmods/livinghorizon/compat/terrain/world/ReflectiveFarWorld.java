package fr.clixmods.livinghorizon.compat.terrain.world;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A {@link FarWorldSource} that reaches its mod by reflection: what each of them did on its own.
 *
 * <ul>
 * <li>Its mod's classes are looked up once ({@link #link}), the first time it is asked for.</li>
 * <li>A lookup that throws, or says no, means a version this mod does not know: said once in the log
 * and in {@code /livinghorizon lod}, and the source is off for the session. The mobs over its terrain
 * are then drawn without asking about their ground ({@link #unreadable}), never all hidden.</li>
 * <li>A read that throws pauses it ({@link #fail}): a world closing or opening as the player joins, or
 * a level change, fails one read, and a source off for good would leave the mobs without ground until
 * the game restarted.</li>
 * </ul>
 */
public abstract class ReflectiveFarWorld implements FarWorldSource {
    private static final Logger LOGGER = LoggerFactory.getLogger("Living Horizon");
    private static final long PAUSE_NANOS = 20_000_000_000L;
    private static final byte UNLINKED = 0, WORKING = 1, OFF = 2;

    private final String mod;
    private volatile byte state = UNLINKED;
    /** After a failed read, nothing is read until then. */
    private volatile long pausedUntil;
    private volatile boolean paused;
    private volatile @Nullable String failure;

    /** @param mod its mod's name, as players know it */
    protected ReflectiveFarWorld(String mod) {
        this.mod = mod;
    }

    /**
     * Looks up what it reaches in its mod, installed. Called once. Throws for a version this mod does
     * not know; false when its link class said so in the log already.
     */
    protected abstract boolean link() throws Throwable;

    @Override
    public final String name() {
        return mod;
    }

    @Override
    public final @Nullable String failure() {
        return failure;
    }

    /** Linked and on, paused or not: false until it was first asked for. */
    protected final boolean working() {
        return state == WORKING;
    }

    @Override
    public final boolean available() {
        byte now = state;
        if (now == UNLINKED) now = linkOnce();
        if (now != WORKING) return false;
        if (!paused) return true;
        if (System.nanoTime() - pausedUntil < 0) return false;
        paused = false;
        return true;
    }

    /** Off for the session with its mod drawing: never while only paused, nor before it was first asked for. */
    @Override
    public final boolean unreadable() {
        return state == OFF && loaded();
    }

    @Override
    public void fail(Throwable error) {
        pausedUntil = System.nanoTime() + PAUSE_NANOS;
        paused = true;
        failure = mod + " did not answer as expected: " + error;
        LOGGER.warn("Reading {}'s world paused for 20 seconds: it did not answer as expected", mod, error);
    }

    /** For a source whose failed read means that every other would fail: off for the session. */
    protected final void off(Throwable error) {
        if (state == OFF) return;
        state = OFF;
        failure = mod + " did not answer as expected: " + error;
        LOGGER.warn("Reading {}'s world turned off: it did not answer as expected", mod, error);
    }

    private synchronized byte linkOnce() {
        if (state != UNLINKED) return state;
        if (!loaded()) return state = OFF;
        String unknown = mod + " found, but not the version this mod knows";
        try {
            if (link()) return state = WORKING;
            failure = unknown;
        } catch (Throwable error) {
            failure = unknown + ": " + error;
            LOGGER.warn("{}: its world cannot be read", unknown, error);
        }
        return state = OFF;
    }
}
