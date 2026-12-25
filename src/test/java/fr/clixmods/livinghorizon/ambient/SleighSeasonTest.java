package fr.clixmods.livinghorizon.ambient;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Easter egg 32 comes from the 20th of December to the 1st of January, every year, once each night. */
class SleighSeasonTest {
    @Test
    void onlyInItsSeasonEveryYear() {
        for (int year = 2026; year <= 2030; year++) {
            LocalDate first = LocalDate.of(year, 12, 20), last = LocalDate.of(year + 1, 1, 1);
            int days = 0;
            for (LocalDate date = LocalDate.of(year, 7, 1); date.isBefore(LocalDate.of(year + 1, 7, 1)); date = date.plusDays(1)) {
                assertEquals(!date.isBefore(first) && !date.isAfter(last), SleighSeason.on(date), date.toString());
                if (SleighSeason.on(date)) days++;
            }
            assertEquals(13, days);
        }
    }

    @Test
    void neverByDayNorRightBeforeDawn() {
        for (long time : new long[]{0, 6000, 12999, 22000, 23999, 24000, 30000}) {
            assertEquals(SleighSeason.NONE, SleighSeason.night(time), "at " + time);
        }
    }

    @Test
    void oneNumberPerNight() {
        long first = SleighSeason.night(13000);
        assertNotEquals(SleighSeason.NONE, first);
        assertEquals(first, SleighSeason.night(18000));
        assertEquals(first, SleighSeason.night(21999));
        assertTrue(SleighSeason.night(13000 + 24000) > first, "the next night is another");
    }
}
