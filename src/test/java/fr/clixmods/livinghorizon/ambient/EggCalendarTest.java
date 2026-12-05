package fr.clixmods.livinghorizon.ambient;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** When the easter eggs may come by chance, day after day, and what the calendar keeps on disk. */
class EggCalendarTest {
    @TempDir
    Path dir;

    private EggCalendar opened() {
        return opened("server");
    }

    private EggCalendar opened(String server) {
        EggCalendar calendar = new EggCalendar();
        calendar.open(dir.resolve(server + ".json"));
        return calendar;
    }

    private static void days(EggCalendar calendar, int n) {
        for (int i = 0; i < n; i++) calendar.dawn();
    }

    private JsonObject saved() throws IOException {
        return JsonParser.parseString(Files.readString(dir.resolve("server.json"))).getAsJsonObject();
    }

    @Test
    void noEasterEggBeforeItsFirstDay() {
        EggCalendar calendar = opened();
        // Easter egg 7 may come from the eighth day on.
        days(calendar, 7);
        assertFalse(calendar.allows(7));
        calendar.dawn();
        assertTrue(calendar.allows(7));
    }

    @Test
    void oneByChanceKeepsTheOthersAwayTwoToFourDays() {
        for (int trial = 0; trial < 200; trial++) {
            EggCalendar calendar = opened("trial" + trial);
            days(calendar, 10);
            assertTrue(calendar.allows(1));
            calendar.shown(1);
            assertFalse(calendar.allows(2), "the same day");
            calendar.dawn();
            assertFalse(calendar.allows(2), "the next day");
            int quiet = 1;
            while (!calendar.allows(2)) {
                calendar.dawn();
                quiet++;
            }
            assertTrue(quiet >= 2 && quiet <= 4, "quiet for " + quiet + " days");
        }
    }

    @Test
    void dailyOnesStartOnTheSecondOrThirdDay() {
        for (int trial = 0; trial < 100; trial++) {
            EggCalendar calendar = opened("trial" + trial);
            for (int number = 3; number <= 5; number++) assertFalse(calendar.dailyDue(number), "day 0");
            calendar.dawn();
            for (int number = 3; number <= 5; number++) assertFalse(calendar.dailyDue(number), "day 1");
            days(calendar, 2);
            for (int number = 3; number <= 5; number++) assertTrue(calendar.dailyDue(number), "day 3");
            calendar.close();
        }
    }

    @Test
    void aDailyOneComesOnceADayUntilSeen() {
        EggCalendar calendar = opened();
        days(calendar, 3);
        assertTrue(calendar.dailyDue(4));
        calendar.dailyCame(4);
        assertFalse(calendar.dailyDue(4), "came today, not seen");
        calendar.dawn();
        assertTrue(calendar.dailyDue(4), "not seen yesterday: back today");
    }

    @Test
    void aDailyOneSeenIsBackInOneToThreeDays() {
        for (int trial = 0; trial < 200; trial++) {
            EggCalendar calendar = opened("trial" + trial);
            days(calendar, 3);
            calendar.dailyCame(5);
            calendar.dailySeen(5);
            int away = 0;
            do {
                calendar.dawn();
                away++;
            } while (!calendar.dailyDue(5));
            assertTrue(away >= 1 && away <= 3, "back after " + away + " days");
            calendar.close();
        }
    }

    @Test
    void dailyOnesAreNotPacedByTheOthers() {
        EggCalendar calendar = opened();
        days(calendar, 4);
        calendar.shown(1);
        assertTrue(calendar.dailyDue(3));
    }

    @Test
    void theCalendarIsKeptAndReadBack() throws IOException {
        EggCalendar calendar = opened();
        days(calendar, 6);
        calendar.shown(2);
        calendar.dailyCame(3);
        calendar.dailySeen(3);
        calendar.close();

        JsonObject json = saved();
        assertEquals(6, json.get("days").getAsInt());
        assertEquals(6, json.get("last3").getAsInt());
        assertTrue(json.get("next").getAsInt() >= 8 && json.get("next").getAsInt() <= 10);
        assertTrue(json.get("next3").getAsInt() >= 7 && json.get("next3").getAsInt() <= 9);

        EggCalendar again = opened();
        assertEquals(6, again.days());
        assertFalse(again.allows(2), "still quiet after reopening");
        assertEquals(json.get("next3").getAsInt(), saved().get("next3").getAsInt(), "the daily days are not drawn again");
    }

    @Test
    void theFileSaysNothingOfWhatItCounts() throws IOException {
        EggCalendar calendar = opened();
        calendar.dawn();
        calendar.close();
        for (String key : saved().keySet())
            assertTrue(key.equals("days") || key.matches("next\\d?|last\\d"), "field " + key);
    }

    @Test
    void aBrokenFileStartsAFreshCalendar() throws IOException {
        Files.writeString(dir.resolve("server.json"), "{ not json");
        EggCalendar calendar = opened();
        assertEquals(0, calendar.days());
        days(calendar, 3);
        assertTrue(calendar.dailyDue(3));
    }

    @Test
    void dailyWaitsForADueDayThenRetries() {
        EggCalendar calendar = opened();
        Daily daily = new Daily(calendar, 3);
        for (int i = 0; i < 30_000; i++) assertFalse(daily.due(), "day 0 is none of its days");
        days(calendar, 3);
        int ticks = 1;
        while (!daily.due()) ticks++;
        assertTrue(ticks >= 600 && ticks <= 21_600, "came after " + ticks + " ticks");
        int again = 1;
        while (!daily.due()) again++;
        assertEquals(200, again, "tries again ten seconds later when it found nowhere");
        daily.came();
        for (int i = 0; i < 30_000; i++) assertFalse(daily.due(), "came today");
    }

    @Test
    void dailyDrawsANewMomentEachDay() {
        EggCalendar calendar = opened();
        days(calendar, 3);
        Daily daily = new Daily(calendar, 4);
        for (int i = 0; i < 500; i++) assertFalse(daily.due());
        // A new day before it came: a new wait, from at least 600 ticks.
        calendar.dawn();
        for (int i = 0; i < 599; i++) assertFalse(daily.due());
    }
}
