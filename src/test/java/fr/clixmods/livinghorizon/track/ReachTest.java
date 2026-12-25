package fr.clixmods.livinghorizon.track;

import net.minecraft.world.entity.MobCategory;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * How far the server sends each kind of mob, as learnt from what it sends and stops sending:
 * the reach rises to the farthest mob sent, and comes down only when several stop being sent
 * well inside it (a LAN host lowering its Entity Distance).
 */
class ReachTest {
    private final Map<MobCategory, Double> reach = new EnumMap<>(MobCategory.class);
    private final Map<MobCategory, double[]> dropped = new EnumMap<>(MobCategory.class);

    private void tick(double farthestCreature) {
        Map<MobCategory, Double> now = new EnumMap<>(MobCategory.class);
        if (farthestCreature > 0) now.put(MobCategory.CREATURE, farthestCreature);
        MobMemory.learnReach(reach, dropped, now);
    }

    private void drop(double across) {
        MobMemory.unlearnReach(reach, dropped, MobCategory.CREATURE, across);
    }

    @Test
    void theReachRisesToTheFarthestMobSent() {
        tick(40);
        tick(120);
        tick(80);
        assertEquals(120, reach.get(MobCategory.CREATURE));
    }

    @Test
    void oneMobStoppingInsideTheReachMayHaveDespawned() {
        tick(150);
        drop(60);
        tick(0);
        assertEquals(150, reach.get(MobCategory.CREATURE));
    }

    @Test
    void severalStoppingWellInsideLowerItToTheNearestOfThem() {
        tick(150);
        drop(70);
        drop(64);
        tick(0);
        assertEquals(64, reach.get(MobCategory.CREATURE));
        assertTrue(dropped.isEmpty(), "each look starts again");
    }

    @Test
    void itComesDownNoNearerThanTheFarthestStillSent() {
        tick(150);
        drop(60);
        drop(62);
        tick(90);
        assertEquals(90, reach.get(MobCategory.CREATURE));
    }

    @Test
    void mobsDroppedNearTheEdgeOrCloseByDoNotLowerIt() {
        tick(150);
        // A few blocks inside the reach: its chunk was dropped before it was.
        drop(140);
        drop(130);
        // Within 32 blocks: killed or picked up.
        drop(20);
        drop(31);
        tick(0);
        assertEquals(150, reach.get(MobCategory.CREATURE));
    }

    @Test
    void dropsCountOnlyWithinOneLook() {
        tick(150);
        drop(60);
        tick(0);
        drop(61);
        tick(0);
        assertEquals(150, reach.get(MobCategory.CREATURE), "one each look, never two in the same");
    }

    @Test
    void nothingIsLoweredBeforeTheKindIsKnown() {
        drop(60);
        drop(61);
        tick(0);
        assertTrue(reach.isEmpty());
    }

    @Test
    void kindsAreLearntApart() {
        Map<MobCategory, Double> now = new EnumMap<>(MobCategory.class);
        now.put(MobCategory.CREATURE, 150.0);
        now.put(MobCategory.MONSTER, 70.0);
        MobMemory.learnReach(reach, dropped, now);
        MobMemory.unlearnReach(reach, dropped, MobCategory.CREATURE, 50);
        MobMemory.unlearnReach(reach, dropped, MobCategory.CREATURE, 55);
        MobMemory.learnReach(reach, dropped, new EnumMap<>(MobCategory.class));
        assertEquals(50, reach.get(MobCategory.CREATURE));
        assertEquals(70, reach.get(MobCategory.MONSTER));
    }

    @Test
    void nearRangeKeepsAMarginInsideWhatIsSent() {
        // Animals sent to 160 blocks, a 12-chunk render distance: within 176, less 16.
        assertEquals(144, MobMemory.nearRange(160, 192));
        // The render distance cuts it first.
        assertEquals(80, MobMemory.nearRange(160, 96));
    }

    @Test
    void nearRangeHasNoFixedFloor() {
        // mc.peacefulvanilla.club sends mobs to 24 blocks: a copy dropped there is out of range, not gone.
        assertEquals(18, MobMemory.nearRange(24, 192));
        assertEquals(12, MobMemory.nearRange(16, 192));
    }

    @Test
    void nearRangeIsNothingBeforeTheReachIsKnown() {
        assertEquals(0, MobMemory.nearRange(0, 192));
    }
}
