package fr.clixmods.livinghorizon.track;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A mob dropped at the edge of what the server sends is remembered; one dropped up close is not. */
class ReachTest {
    @Test
    void learnsTheFarthestSentPerKind() {
        Reach reach = new Reach();
        reach.seen("creature", 40);
        reach.seen("creature", 76);
        reach.seen("creature", 50);
        reach.seen("waterCreature", 60);
        assertEquals(76, reach.of("creature"));
        assertEquals(60, reach.of("waterCreature"));
        assertEquals(0, reach.of("monster"));
    }

    @Test
    void aMobDroppedFarIsRememberedOneDroppedCloseIsNot() {
        Reach reach = new Reach();
        reach.seen("creature", 80);
        assertTrue(reach.outOfRange("creature", 78));
        assertTrue(reach.outOfRange("creature", 40));
        assertFalse(reach.outOfRange("creature", 10), "killed or despawned next to the player");
    }

    @Test
    void aServerThatSendsMobsTo24BlocksKeepsThoseItDrops() {
        Reach reach = new Reach();
        reach.seen("creature", 24);
        assertTrue(reach.outOfRange("creature", 22));
        assertFalse(reach.outOfRange("creature", 5));
    }

    @Test
    void nothingIsForgottenForItsDistanceBeforeTheReachIsKnown() {
        Reach reach = new Reach();
        assertTrue(reach.outOfRange("creature", 1));
        assertEquals(0, reach.nearRange("creature"));
    }

    @Test
    void copiesAreForgottenWellInsideTheReachOnly() {
        Reach reach = new Reach();
        reach.seen("creature", 80);
        assertEquals(64, reach.nearRange("creature"));
    }
}
