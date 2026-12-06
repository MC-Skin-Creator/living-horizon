package fr.clixmods.livinghorizon.compat;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Which far-terrain mod's depth is merged, and why none is, with fake adapters. */
class FarTerrainModsTest {
    /** A mod that merges or not, usable or not, with a reason to give or none. */
    private record Fake(String name, boolean merges, boolean usable, @Nullable String whyNot) implements FarTerrainMod {
        @Override
        public String status() {
            return usable ? "linked" : "not installed";
        }

        @Override
        public LodSource source() {
            throw new UnsupportedOperationException();
        }
    }

    private static final Fake VOXY = new Fake("Voxy", true, false, null);
    private static final Fake DH = new Fake("Distant Horizons", true, false, "Distant Horizons found, but too old");
    private static final Fake LODISTANCE = new Fake("Lodistance", true, false, null);
    private static final Fake FAR_VIEW = new Fake("Far View", false, false, null);

    @Test
    void firstUsableInOrder() {
        Fake voxy = new Fake("Voxy", true, true, null), dh = new Fake("Distant Horizons", true, true, null);
        assertSame(voxy, FarTerrainMods.first(new FarTerrainMod[]{voxy, dh}));
        assertSame(dh, FarTerrainMods.first(new FarTerrainMod[]{VOXY, dh}));
        assertNull(FarTerrainMods.first(new FarTerrainMod[]{VOXY, DH, LODISTANCE, FAR_VIEW}));
    }

    @Test
    void oneThatDoesNotMergeIsNeverChosen() {
        Fake drawsIntoTheGame = new Fake("Far View", false, true, null);
        assertNull(FarTerrainMods.first(new FarTerrainMod[]{drawsIntoTheGame}));
    }

    @Test
    void reasonOfTheFirstThatGivesOne() {
        Fake farView = new Fake("Far View", false, false, "Far View draws into the game's depth itself: nothing to merge");
        FarTerrainMod[] list = {VOXY, DH, LODISTANCE, farView};
        assertEquals("Distant Horizons found, but too old", FarTerrainMods.whyNone(list, "none"));
        assertEquals(farView.whyNot(), FarTerrainMods.whyNone(new FarTerrainMod[]{VOXY, LODISTANCE, farView}, "none"));
        assertEquals("none", FarTerrainMods.whyNone(new FarTerrainMod[]{VOXY, LODISTANCE}, "none"));
    }

    @Test
    void noneNamesTheModsThatMerge() {
        FarTerrainMod[] list = {VOXY, DH, LODISTANCE, FAR_VIEW};
        assertEquals("neither Voxy, Distant Horizons nor Lodistance is usable", FarTerrainMods.none(list));
        assertEquals("neither Voxy nor Lodistance is usable", FarTerrainMods.none(new FarTerrainMod[]{VOXY, LODISTANCE}));
        assertEquals("Voxy is not usable", FarTerrainMods.none(new FarTerrainMod[]{VOXY, FAR_VIEW}));
        assertEquals("no far terrain mod is usable", FarTerrainMods.none(new FarTerrainMod[]{FAR_VIEW}));
    }

    @Test
    void glSaveRoundTrips() {
        int needs = FarDepth.GlState.needs(3, FarDepth.GlState.COLOUR | FarDepth.GlState.READ_FRAMEBUFFER);
        assertEquals(3, needs >>> 8);
        assertEquals(FarDepth.GlState.COLOUR | FarDepth.GlState.READ_FRAMEBUFFER, needs & 0xff);
        assertEquals(FarDepth.GlState.needs(1, FarDepth.GlState.SCISSOR_BOX), VOXY.glSave(), "the default");
    }
}
