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
        rows.looked(shown.get(0), 0, 64, 5);
        rows.looked(shown.get(1), 1.25, 64, 5);
        rows.looked(shown.get(2), 2, 63, 5);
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
