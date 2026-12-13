package fr.clixmods.livinghorizon.compat.terrain;

import fr.clixmods.livinghorizon.compat.terrain.mod.DhFog;
import fr.clixmods.livinghorizon.compat.terrain.world.LodSource;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Whose fog the entities get when several far-terrain mods are asked ({@link FarFog#ask}), with fake fogs. */
class TerrainFogChoiceTest {
    /** A fog that replaces the game's or caps it, and answers {@code answer} (PASS: not its own to say). */
    private record FakeFog(boolean replaces, DhFog.Ramps answer, DhFog.Smooth smoothAnswer, List<String> asked, String name)
            implements TerrainFog {
        @Override
        public DhFog.Ramps ramps(float es, float ee, float rs, float re, Note note) {
            asked.add(name);
            if (answer != PASS) note.source(name);
            return answer;
        }

        @Override
        public DhFog.Smooth smooth(float start, Note note) {
            asked.add(name);
            return smoothAnswer;
        }
    }

    private record Mod(String name, TerrainFog fog) implements FarTerrainMod {
        @Override
        public String status() {
            return "fake";
        }

        @Override
        public LodSource source() {
            throw new UnsupportedOperationException();
        }
    }

    /** Notes whose fog it was. */
    private static final class Notes implements TerrainFog.Note {
        String source = "";

        @Override
        public void source(String whose) {
            source = whose;
        }

        @Override
        public <T> T game(String why) {
            source = "game: " + why;
            return null;
        }
    }

    private static final DhFog.Ramps RAMPS = new DhFog.Ramps(1, 2, 3, 4, 1);
    private static final DhFog.Smooth SMOOTH = new DhFog.Smooth(1, 2, true, 1);

    @Test
    void theModsThatReplaceTheGameFogAreAskedFirst() {
        List<String> asked = new ArrayList<>();
        Mod caps = new Mod("caps", new FakeFog(false, RAMPS, SMOOTH, asked, "caps"));
        Mod replaces = new Mod("replaces", new FakeFog(true, RAMPS, SMOOTH, asked, "replaces"));
        Notes notes = new Notes();
        assertSame(RAMPS, FarFog.ask(new FarTerrainMod[]{caps, replaces}, 0, 0, 0, 0, notes));
        assertEquals(List.of("replaces"), asked);
        assertEquals("replaces", notes.source);
    }

    @Test
    void aPassGoesToTheNextInTheListOrder() {
        List<String> asked = new ArrayList<>();
        Mod first = new Mod("first", new FakeFog(true, TerrainFog.PASS, TerrainFog.PASS_SMOOTH, asked, "first"));
        Mod second = new Mod("second", new FakeFog(true, RAMPS, SMOOTH, asked, "second"));
        Mod capping = new Mod("capping", new FakeFog(false, RAMPS, SMOOTH, asked, "capping"));
        assertSame(RAMPS, FarFog.ask(new FarTerrainMod[]{first, capping, second}, 0, 0, 0, 0, new Notes()));
        assertEquals(List.of("first", "second"), asked);
        asked.clear();
        assertSame(SMOOTH, FarFog.askSmooth(new FarTerrainMod[]{first, capping, second}, 0, new Notes()));
        assertEquals(List.of("first", "second"), asked);
    }

    @Test
    void theGameFogWhenAModSaysSo() {
        List<String> asked = new ArrayList<>();
        Mod off = new Mod("off", new FakeFog(true, null, null, asked, "off"));
        Mod later = new Mod("later", new FakeFog(true, RAMPS, SMOOTH, asked, "later"));
        assertNull(FarFog.ask(new FarTerrainMod[]{off, later}, 0, 0, 0, 0, new Notes()));
        assertEquals(List.of("off"), asked);
    }

    @Test
    void passWhenNoneAnswers() {
        Mod none = new Mod("none", null);
        List<String> asked = new ArrayList<>();
        Mod passing = new Mod("passing", new FakeFog(false, TerrainFog.PASS, TerrainFog.PASS_SMOOTH, asked, "passing"));
        assertSame(TerrainFog.PASS, FarFog.ask(new FarTerrainMod[]{none, passing}, 0, 0, 0, 0, new Notes()));
        assertSame(TerrainFog.PASS_SMOOTH, FarFog.askSmooth(new FarTerrainMod[]{none, passing}, 0, new Notes()));
    }
}
