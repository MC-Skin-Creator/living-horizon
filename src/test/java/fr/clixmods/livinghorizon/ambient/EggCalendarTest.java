package fr.clixmods.livinghorizon.ambient;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Each easter egg keeps its own days: one coming by chance holds no other back. */
class EggCalendarTest {
    @Test
    void oneComingHoldsNoOtherBack() {
        EggCalendar calendar = new EggCalendar();
        for (int day = 0; day < 10; day++) calendar.dawn();
        assertTrue(calendar.allows(1));
        assertTrue(calendar.allows(2));
        calendar.shown(1);
        assertFalse(calendar.allows(1), "back the same day");
        assertTrue(calendar.allows(2), "held back by another");
        calendar.shown(2);
        assertTrue(calendar.allows(6), "held back by others");
    }

    @Test
    void backTwoToFourDaysLater() {
        for (int run = 0; run < 50; run++) {
            EggCalendar calendar = new EggCalendar();
            for (int day = 0; day < 10; day++) calendar.dawn();
            calendar.shown(15);
            calendar.dawn();
            assertFalse(calendar.allows(15), "back the next day");
            for (int day = 0; day < 3; day++) calendar.dawn();
            assertTrue(calendar.allows(15), "not back four days later");
        }
    }

    @Test
    void notBeforeItsFirstDay() {
        EggCalendar calendar = new EggCalendar();
        assertFalse(calendar.allows(7));
        for (int day = 0; day < 8; day++) calendar.dawn();
        assertTrue(calendar.allows(7));
    }

    @Test
    void everyEasterEggHasItsFirstDay() {
        for (int number = 24; number <= 31; number++) {
            EggCalendar calendar = new EggCalendar();
            assertFalse(calendar.allows(number), "ee" + number + " on the first day");
            for (int day = 0; day < 10; day++) calendar.dawn();
            assertTrue(calendar.allows(number), "ee" + number + " never");
        }
    }
}
