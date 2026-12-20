package fr.clixmods.livinghorizon.track;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The rows the frame reads of the copies shown: kept with their copy as the list changes, never past what is known. */
class GlanceTest {
    private static List<MobMemory.Remembered> mobs(int count) {
        List<MobMemory.Remembered> mobs = new ArrayList<>();
        for (int i = 0; i < count; i++) mobs.add(new MobMemory.Remembered());
        return mobs;
    }

    @Test
    void nothingIsKnownBeforeItIsKept() {
        List<MobMemory.Remembered> shown = mobs(8);
        Glance rows = Glance.NONE.onto(shown);
        for (int row = 0; row < shown.size(); row++) assertFalse(rows.known(row, 0));
    }

    @Test
    void aRowIsKeptAWhileThenAskedAgain() {
        List<MobMemory.Remembered> shown = mobs(40);
        Glance rows = Glance.NONE.onto(shown);
        for (int row = 0; row < shown.size(); row++) rows.keep(row, 100, row, 64, -row, 0, 1, 0, -0.5, 1.5, 2, row % 2 == 0);
        for (int row = 0; row < shown.size(); row++) {
            assertTrue(rows.known(row, 100));
            assertTrue(rows.known(row, 119), "kept a second");
            assertFalse(rows.known(row, 136), "never two seconds");
            assertEquals(row, rows.x(row));
            assertEquals(-row, rows.z(row));
            assertEquals(1f, rows.middleY(row));
            assertEquals(-0.5f, rows.low(row));
            assertEquals(1.5f, rows.width(row));
            assertEquals(2f, rows.tall(row));
            assertEquals(row % 2 == 0, rows.creature(row));
        }
    }

    @Test
    void aCopyLookedAtIsReadAgain() {
        List<MobMemory.Remembered> shown = mobs(4);
        Glance rows = Glance.NONE.onto(shown);
        for (int row = 0; row < shown.size(); row++) rows.keep(row, 10, 0, 0, 0, 0, 0, 0, 0, 1, 1, true);
        rows.forget(shown.get(2));
        assertTrue(rows.known(1, 10));
        assertFalse(rows.known(2, 10));
        assertTrue(rows.known(3, 10));
        // One that is not shown, or was in another list: nothing happens.
        rows.forget(new MobMemory.Remembered());
        MobMemory.Remembered elsewhere = new MobMemory.Remembered();
        elsewhere.row = 1;
        rows.forget(elsewhere);
        assertTrue(rows.known(1, 10));
    }

    @Test
    void aCopyThatMovedIsReadAgainOneThatStoodIsNot() {
        List<MobMemory.Remembered> shown = mobs(3);
        Glance rows = Glance.NONE.onto(shown);
        for (int row = 0; row < shown.size(); row++) rows.keep(row, 10, row, 64, 5, 0, 0, 0, 0, 1, 1, true);
        rows.looked(shown.get(0), 0, 64, 5, 0);
        rows.looked(shown.get(1), 1.25, 64, 5, 0);
        rows.looked(shown.get(2), 2, 63, 5, 0);
        assertTrue(rows.known(0, 10), "stood still");
        assertFalse(rows.known(1, 10), "walked on");
        assertFalse(rows.known(2, 10), "stepped down");
    }

    @Test
    void whatHidACopyStaysWithItsRowTheGroundOnlyWhereItStood() {
        List<MobMemory.Remembered> shown = mobs(3);
        Glance rows = Glance.NONE.onto(shown);
        Object id = new Object(), sight = new Object();
        assertNull(rows.sight(1));
        rows.keep(1, 10, 4, 64, 4, 0, 1, 0, 0, 1, 2, true);
        rows.hid(1, id, sight);
        rows.ground(1, true);
        assertSame(sight, rows.sight(1));
        assertSame(id, rows.key(1));
        assertTrue(rows.grounded(1));
        assertFalse(rows.grounded(0));
        // Kept again where it stood: the ground under it is still known. Elsewhere: asked again.
        rows.keep(1, 30, 4, 64, 4, 0, 1, 0, 0, 1, 2, true);
        assertTrue(rows.grounded(1));
        rows.keep(1, 50, 9, 64, 4, 0, 1, 0, 0, 1, 2, true);
        assertFalse(rows.grounded(1));
        assertSame(sight, rows.sight(1), "the test's answers are its mob's, wherever it stands");
        // Into the next list with its copy.
        rows.ground(1, true);
        Glance after = rows.onto(List.of(shown.get(2), shown.get(1)));
        assertSame(sight, after.sight(1));
        assertSame(id, after.key(1));
        assertTrue(after.grounded(1));
        assertNull(after.sight(0));
    }

    @Test
    void aPictureIsDrawnAgainFromItsRowForAFewTicksOnly() {
        List<MobMemory.Remembered> shown = mobs(2);
        Glance rows = Glance.NONE.onto(shown);
        Object from = new Object();
        assertNull(rows.picture(0, 10));
        rows.keep(0, 10, 4, 64, 4, 0, 1, 0, 0, 1, 2, true);
        rows.pictured(0, 10, from, 90f);
        assertSame(from, rows.picture(0, 10));
        assertSame(from, rows.picture(0, 11));
        assertNull(rows.picture(0, 15), "the copy is read again within a few ticks");
        assertNull(rows.picture(1, 10));
        // Each row at a moment of its own: never a whole crowd read again in the same frame.
        List<MobMemory.Remembered> crowd = mobs(30);
        Glance many = Glance.NONE.onto(crowd);
        java.util.Set<Integer> last = new java.util.HashSet<>();
        for (int row = 0; row < crowd.size(); row++) {
            many.pictured(row, 10, from, 0f);
            int tick = 10;
            while (many.picture(row, tick + 1) != null) tick++;
            last.add(tick);
        }
        assertTrue(last.size() >= 3, "pictures kept until ticks " + last);
    }

    @Test
    void aCopyThatTurnedOrMovedIsNoLongerItsPicture() {
        List<MobMemory.Remembered> shown = mobs(4);
        Glance rows = Glance.NONE.onto(shown);
        for (int row = 0; row < shown.size(); row++) {
            rows.keep(row, 10, row, 64, 5, 0, 1, 0, 0, 1, 2, true);
            rows.pictured(row, 10, "picture " + row, 90f);
        }
        rows.looked(shown.get(0), 0, 64, 5, 90f);
        rows.looked(shown.get(1), 1, 64, 5, 135f);
        rows.looked(shown.get(2), 2.5, 64, 5, 90f);
        rows.forget(shown.get(3));
        assertEquals("picture 0", rows.picture(0, 11), "stood as it was");
        assertNull(rows.picture(1, 11), "turned on the spot");
        assertTrue(rows.known(1, 11), "and still where its row has it");
        assertNull(rows.picture(2, 11), "walked on");
        assertNull(rows.picture(3, 11), "built again");
        // Left out and kept again where it stood: still its picture. Elsewhere: no longer.
        rows.keep(0, 11, 0, 64, 5, 0, 1, 0, 0, 1, 2, true);
        assertEquals("picture 0", rows.picture(0, 11));
        rows.keep(0, 11, 0, 65, 5, 0, 1, 0, 0, 1, 2, true);
        assertNull(rows.picture(0, 11));
        // Into the next list with its copy.
        rows.pictured(0, 11, "again", 0f);
        Glance after = rows.onto(List.of(shown.get(3), shown.get(0)));
        assertEquals("again", after.picture(1, 12));
        assertNull(after.picture(0, 12));
    }

    @Test
    void aRestingCopyIsPassedOverUntilItsNextLookAndOwedEveryTickOfIt() {
        List<MobMemory.Remembered> shown = mobs(2);
        Glance rows = Glance.NONE.onto(shown);
        assertFalse(rows.resting(0, 100));
        // Found resting at tick 100, which is counted then; looked at again at tick 109.
        rows.rest(0, 100, 109);
        for (int tick = 101; tick < 109; tick++) assertTrue(rows.resting(0, tick));
        assertFalse(rows.resting(0, 109));
        assertFalse(rows.resting(1, 105));
        // Read again at its tick: the eight ticks in between are owed, once.
        assertEquals(8, rows.woken(0, 109));
        assertEquals(0, rows.woken(0, 109));
        assertFalse(rows.resting(0, 105));
    }

    @Test
    void aRestCutShortOwesTheTicksPassedOverSoFar() {
        List<MobMemory.Remembered> shown = mobs(3);
        Glance rows = Glance.NONE.onto(shown);
        rows.rest(0, 100, 116);
        rows.rest(1, 100, 116);
        rows.rest(2, 100, 116);
        // Drawn as a model after tick 104: four ticks made up, and it rests on.
        assertEquals(4, rows.owed(shown.get(0), 104));
        assertEquals(0, rows.owed(shown.get(0), 104));
        assertTrue(rows.resting(0, 105));
        assertEquals(2, rows.owed(shown.get(0), 106));
        // Its look comes: only what was not made up yet.
        assertEquals(9, rows.woken(0, 116));
        // Its real mob is back after tick 107: seven ticks owed, and the tick reads it from then on.
        assertEquals(7, rows.woken(shown.get(1), 107));
        assertFalse(rows.resting(1, 108));
        assertEquals(0, rows.woken(1, 108));
        // Its copy built again: nothing is owed to the new one.
        rows.forget(shown.get(2));
        assertFalse(rows.resting(2, 105));
        assertEquals(0, rows.woken(2, 105));
        // One that is not in the list rests nowhere.
        assertEquals(0, rows.owed(new MobMemory.Remembered(), 104));
        assertEquals(0, rows.woken(new MobMemory.Remembered(), 104));
    }

    @Test
    void aRestGoesOnIntoTheNextList() {
        List<MobMemory.Remembered> shown = mobs(3);
        Glance rows = Glance.NONE.onto(shown);
        rows.rest(1, 100, 110);
        // Never kept by a frame (out of every list's view): its rest is carried all the same.
        Glance after = rows.onto(List.of(shown.get(1), shown.get(2)));
        assertTrue(after.resting(0, 105));
        assertFalse(after.resting(1, 105));
        assertEquals(9, after.woken(0, 110));
    }

    @Test
    void rowsFollowTheirCopiesIntoTheNextList() {
        List<MobMemory.Remembered> shown = mobs(6);
        Glance rows = Glance.NONE.onto(shown);
        for (int row = 0; row < shown.size(); row++) rows.keep(row, 10, row * 10, 0, 0, 0, 0, 0, 0, 1, 1, true);
        rows.forget(shown.get(4));
        // The next choice: some gone, the others in another order, new ones among them.
        MobMemory.Remembered met = new MobMemory.Remembered();
        List<MobMemory.Remembered> next = List.of(shown.get(5), met, shown.get(0), shown.get(4), shown.get(2));
        Glance after = rows.onto(next);
        assertTrue(after.known(0, 10));
        assertEquals(50, after.x(0));
        assertFalse(after.known(1, 10), "never shown before");
        assertTrue(after.known(2, 10));
        assertEquals(0, after.x(2));
        assertFalse(after.known(3, 10), "forgotten before the choice");
        assertTrue(after.known(4, 10));
        assertEquals(20, after.x(4));
        // One left out of a choice and back in the next: its old row is another copy's by then.
        Glance back = after.onto(List.of(shown.get(1), shown.get(5)));
        assertFalse(back.known(0, 10));
        assertTrue(back.known(1, 10));
        assertEquals(50, back.x(1));
    }
}
