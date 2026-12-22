package fr.clixmods.livinghorizon.compat.terrain;

import fr.clixmods.livinghorizon.compat.gl.GlState;
import fr.clixmods.livinghorizon.compat.terrain.depth.DepthMerge;
import fr.clixmods.livinghorizon.compat.terrain.depth.MergeFrame;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorldSource;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Which far-terrain mod's depth is merged, and why none is, with fake adapters. */
class FarTerrainModsTest {
    /** A depth merge that is usable or not, and never merges anything. */
    private record FakeDepth(boolean usable) implements DepthMerge {
        @Override
        public boolean merge(MergeFrame frame, boolean late) {
            return false;
        }
    }

    /** A mod with a depth to merge or none, with a reason to give or none. */
    private record Fake(String name, DepthMerge depth, String whyNot) implements FarTerrainMod {
        @Override
        public String status() {
            return "fake";
        }

        @Override
        public FarWorldSource source() {
            throw new UnsupportedOperationException();
        }
    }

    private static Fake merging(String name, boolean usable, String whyNot) {
        return new Fake(name, new FakeDepth(usable), whyNot);
    }

    private static final Fake VOXY = merging("Voxy", false, null);
    private static final Fake DH = merging("Distant Horizons", false, "Distant Horizons found, but too old");
    private static final Fake LODISTANCE = merging("Lodistance", false, null);
    private static final Fake FAR_VIEW = new Fake("Far View", null, null);

    @Test
    void firstUsableInOrder() {
        Fake voxy = merging("Voxy", true, null), dh = merging("Distant Horizons", true, null);
        assertSame(voxy, FarTerrainMods.first(new FarTerrainMod[]{voxy, dh}));
        assertSame(dh, FarTerrainMods.first(new FarTerrainMod[]{VOXY, dh}));
        assertNull(FarTerrainMods.first(new FarTerrainMod[]{VOXY, DH, LODISTANCE, FAR_VIEW}));
    }

    @Test
    void onlyTheInstalledModsAreRead() {
        FarWorldSource voxy = source(false), dh = source(true), lodistance = source(true);
        assertArrayEquals(new FarWorldSource[]{dh, lodistance},
                FarTerrainMods.installed(new FarTerrainMod[]{reading(voxy), reading(dh), reading(lodistance)}));
        assertEquals(0, FarTerrainMods.installed(new FarTerrainMod[]{reading(voxy)}).length);
    }

    /** A world reader whose mod is installed or not; nothing else may be asked of it. */
    private static FarWorldSource source(boolean loaded) {
        return (FarWorldSource) Proxy.newProxyInstance(FarWorldSource.class.getClassLoader(), new Class<?>[]{FarWorldSource.class},
                (proxy, method, arguments) -> switch (method.getName()) {
                    case "loaded" -> loaded;
                    case "equals" -> proxy == arguments[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> "source";
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    private static FarTerrainMod reading(FarWorldSource source) {
        return new FarTerrainMod() {
            @Override
            public String name() {
                return "fake";
            }

            @Override
            public String status() {
                return "fake";
            }

            @Override
            public FarWorldSource source() {
                return source;
            }
        };
    }

    @Test
    void oneWithoutADepthIsNeverChosen() {
        assertNull(FarTerrainMods.first(new FarTerrainMod[]{FAR_VIEW}));
    }

    @Test
    void reasonOfTheFirstThatGivesOne() {
        Fake farView = new Fake("Far View", null, "Far View draws into the game's depth itself: nothing to merge");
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
    void capabilitiesAreAbsentByDefault() {
        assertNull(FAR_VIEW.depth());
        assertNull(FAR_VIEW.fade());
        assertNull(FAR_VIEW.fog());
        assertNull(VOXY.depth().figures());
        assertNull(VOXY.depth().gpu());
    }

    @Test
    void glSaveRoundTrips() {
        int needs = GlState.needs(3, GlState.COLOUR | GlState.READ_FRAMEBUFFER);
        assertEquals(3, needs >>> 8);
        assertEquals(GlState.COLOUR | GlState.READ_FRAMEBUFFER, needs & 0xff);
        assertEquals(GlState.needs(1, GlState.SCISSOR_BOX), VOXY.depth().glSave(), "the default");
    }
}
