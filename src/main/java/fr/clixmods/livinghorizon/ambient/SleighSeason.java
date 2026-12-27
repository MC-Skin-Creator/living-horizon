package fr.clixmods.livinghorizon.ambient;

import java.time.LocalDate;
import java.time.Month;

/**
 * When easter egg 32 comes: every night of the game, soon after dusk, from the 20th of December
 * to the 1st of January, both included, by the player's own calendar; every year. Asks the game
 * nothing.
 */
final class SleighSeason {
    /** The game's day, and when its night begins and gets too late to start, in ticks from dawn. */
    private static final long DAY = 24000, DUSK = 13000, LATE = 22000;
    /** No night: by day, or too close to dawn. */
    static final long NONE = Long.MIN_VALUE;

    private SleighSeason() {
    }

    /** Whether it comes on {@code date}. */
    static boolean on(LocalDate date) {
        return date.getMonth() == Month.DECEMBER && date.getDayOfMonth() >= 20
                || date.getMonth() == Month.JANUARY && date.getDayOfMonth() == 1;
    }

    /** The number of the night at {@code time}, ticks since the world's first dawn; {@link #NONE} when there is none. */
    static long night(long time) {
        long ticks = Math.floorMod(time, DAY);
        return ticks >= DUSK && ticks < LATE ? Math.floorDiv(time, DAY) : NONE;
    }
}
