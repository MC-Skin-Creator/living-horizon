package fr.clixmods.livinghorizon.compat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The numbers read from other mods' settings and turned into depth planes, fog ramps and scales. */
class CompatNumbersTest {
    // --- Photon's render scale (CLAUDE.md: "Far terrain offset from the game's") ---------------

    @Test
    void photonsRenderScaleIsReadAsWritten() {
        assertEquals(0.5f, IrisLink.renderScale("0.5"));
        assertEquals(0.75f, IrisLink.renderScale("0.75"));
        assertEquals(1f, IrisLink.renderScale("1.0"));
        assertEquals(0.25f, IrisLink.renderScale("0.25"));
    }

    @Test
    void aRenderScaleOutOfRangeOrUnreadableIsNone() {
        assertEquals(1f, IrisLink.renderScale("0.1"));
        assertEquals(1f, IrisLink.renderScale("2.0"));
        assertEquals(1f, IrisLink.renderScale("0"));
        assertEquals(1f, IrisLink.renderScale("half"));
        assertEquals(1f, IrisLink.renderScale(""));
        assertEquals(1f, IrisLink.renderScale(null));
    }

    // --- Distant Horizons' clip planes ------------------------------------------------------------

    @Test
    void distantHorizonsNearPlaneIsHeldTo7AndAHalfBlocks() {
        assertArrayEquals(new float[]{7.5f, 4096f}, DhDepth.clipPlanes(40f, 4096f, false));
        assertArrayEquals(new float[]{2f, 4096f}, DhDepth.clipPlanes(2f, 4096f, false));
    }

    @Test
    void anOverriddenNearPlaneIsKept() {
        assertArrayEquals(new float[]{40f, 4096f}, DhDepth.clipPlanes(40f, 4096f, true));
    }

    @Test
    void planesThatMakeNoProjectionAreNone() {
        assertNull(DhDepth.clipPlanes(0f, 4096f, false), "no near plane yet");
        assertNull(DhDepth.clipPlanes(-1f, 4096f, true));
        assertNull(DhDepth.clipPlanes(7.5f, 7.5f, false), "far not past near");
        assertNull(DhDepth.clipPlanes(40f, 20f, true));
    }

    // --- Voxy's fog limit (CLAUDE.md: "Distant mobs paler than the far terrain") ------------------

    @Test
    void voxyFogStopsAtTheDiagonalOfAtLeast320Blocks() {
        float sqrt3 = (float) Math.sqrt(3);
        assertEquals(320f * sqrt3, FarFog.voxyLimit(128f, false), 1e-3f);
        assertEquals(512f * sqrt3, FarFog.voxyLimit(512f, false), 1e-3f);
    }

    @Test
    void olderVoxyFogStopsAtOneAndAHalfRenderDistances() {
        assertEquals(192f, FarFog.voxyLimit(128f, true));
        assertEquals(768f, FarFog.voxyLimit(512f, true));
    }

    @Test
    void voxyLimitNeverComesBeforeTheRenderDistance() {
        for (float view = 32f; view <= 1024f; view += 16f) {
            assertTrue(FarFog.voxyLimit(view, false) > view, "at " + view);
            assertTrue(FarFog.voxyLimit(view, true) > view, "early, at " + view);
        }
    }

    // --- Ecstatic's fog (CLAUDE.md: "Distant mobs sharp on its fogged hills") ---------------------

    @Test
    void ecstaticsFogStartsAtTheRenderDistance() {
        float[] ramp = EcstaticLink.fogRamp(192f, 1024.0, 1f);
        assertNotNull(ramp);
        assertEquals(192f, ramp[0]);
        // 45 % of its fog at the edge, with a falloff of 1: the full ramp runs past the edge.
        assertEquals(192f + (1024f - 192f) / 0.45f, ramp[1], 1e-2f);
        assertTrue(ramp[1] > 1024f);
    }

    @Test
    void ecstaticsFalloffScalesTheRamp() {
        float[] one = EcstaticLink.fogRamp(192f, 1024.0, 1f), half = EcstaticLink.fogRamp(192f, 1024.0, 0.5f);
        assertNotNull(one);
        assertNotNull(half);
        assertEquals((one[1] - 192f) / 2f, half[1] - 192f, 1e-2f);
    }

    @Test
    void noEcstaticFogWhenItDrawsNothingPastTheRenderDistance() {
        assertNull(EcstaticLink.fogRamp(192f, 192.0, 1f));
        assertNull(EcstaticLink.fogRamp(192f, 100.0, 1f));
    }
}
