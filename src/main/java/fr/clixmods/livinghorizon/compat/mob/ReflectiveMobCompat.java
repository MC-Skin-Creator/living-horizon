package fr.clixmods.livinghorizon.compat.mob;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * An adapter that reaches its mod by reflection, so that this mod loads without it: what every
 * creature adapter did on its own.
 *
 * <ul>
 * <li>Its mod's classes and members are looked up once ({@link #link}), the first time they are
 * needed, from any thread.</li>
 * <li>A lookup that throws means a version this mod does not know: said once in the log
 * ("<i>mod</i> found, but not the version this mod knows", and what is lost), and the adapter is
 * off. One that returns false means nothing to do in this version (an older one drawn otherwise),
 * said nowhere.</li>
 * <li>A call into the mod that throws later turns it off the same way ({@link #fail}).</li>
 * <li>It covers the class its {@code link} names ({@link #cover}), all entities when it names none,
 * and none while it is off.</li>
 * </ul>
 */
public abstract class ReflectiveMobCompat implements MobCompat {
    private static final Logger LOGGER = LoggerFactory.getLogger("Living Horizon");
    private static final byte UNLINKED = 0, WORKING = 1, OFF = 2;

    private final String mod;
    private final String lost;
    private volatile byte state = UNLINKED;
    private volatile @Nullable Class<?> covered;
    private volatile boolean warned;

    /**
     * @param mod  its mod's name, as players know it
     * @param lost what is lost without it, for the log ("its dragons are pictured from the side
     *             only"); empty when nothing needs saying
     */
    protected ReflectiveMobCompat(String mod, String lost) {
        this.mod = mod;
        this.lost = lost;
    }

    /**
     * Looks up what it reaches in its mod. Called once. Throws for a version this mod does not know;
     * false when this version needs nothing, said nowhere.
     */
    protected abstract boolean link() throws ReflectiveOperationException;

    /** From {@link #link}: the hooks that take an entity apply to this class and its subclasses only. */
    protected final void cover(Class<?> type) {
        covered = type;
    }

    @Override
    public boolean covers(Class<?> type) {
        if (!ready()) return false;
        Class<?> base = covered;
        return base == null || base.isAssignableFrom(type);
    }

    /** Linked and on: looks its mod up the first time. For the hooks that take no entity. */
    protected final boolean ready() {
        byte now = state;
        return now == WORKING || now == UNLINKED && linkOnce();
    }

    /**
     * Still on. For the hooks that take an entity, asked only for classes it covers, which it was
     * linked to work out.
     */
    protected final boolean working() {
        return state == WORKING;
    }

    /** A call into its mod failed: off from now on, said once. */
    protected final void fail(Throwable error) {
        state = OFF;
        warn(error);
    }

    /** Says once in the log that this is not the version of its mod this mod knows. */
    protected final void warn(@Nullable Throwable error) {
        if (warned) return;
        warned = true;
        String message = mod + " found, but not the version this mod knows" + (lost.isEmpty() ? "" : ": " + lost);
        if (error == null) LOGGER.warn(message);
        else LOGGER.warn(message, error);
    }

    private synchronized boolean linkOnce() {
        if (state != UNLINKED) return state == WORKING;
        boolean linked;
        try {
            linked = link();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            warn(error);
            linked = false;
        }
        state = linked ? WORKING : OFF;
        return linked;
    }
}
