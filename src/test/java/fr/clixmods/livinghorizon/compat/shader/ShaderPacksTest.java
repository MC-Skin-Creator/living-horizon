package fr.clixmods.livinghorizon.compat.shader;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which pipeline and pack profile are in use, and what the rest of the mod is told, with fakes. */
class ShaderPacksTest {
    /** A pack's options: booleans and strings it declares. */
    private record Options(Map<String, Boolean> booleans, Map<String, String> strings) implements ShaderPackOptions {
        @Override
        public boolean hasBoolean(String name) {
            return booleans.containsKey(name);
        }

        @Override
        public boolean hasString(String name) {
            return strings.containsKey(name);
        }

        @Override
        public boolean bool(String name) {
            // Iris answers true for an option the pack does not declare.
            return booleans.getOrDefault(name, true);
        }

        @Override
        public String string(String name) {
            return strings.get(name);
        }
    }

    private static Options photon(boolean taau, String scale) {
        return new Options(Map.of("TAAU", taau, "SHADOWS", true), Map.of("TAAU_RENDER_SCALE", scale));
    }

    private static final Options OTHER = new Options(Map.of("SHADOWS", true), Map.of("SHADOW_QUALITY", "1.0"));

    /** A pipeline installed or not, with a pack on or not, whose options are read how often. */
    private static final class Fake implements ShaderPipeline {
        final boolean installed;
        boolean on, shadow;
        Object pack;
        ShaderPackOptions options;
        int optionsRead;

        Fake(boolean installed) {
            this.installed = installed;
        }

        Fake pack(ShaderPackOptions options) {
            on = true;
            pack = new Object();
            this.options = options;
            return this;
        }

        @Override
        public String name() {
            return "fake";
        }

        @Override
        public String status() {
            return "fake";
        }

        @Override
        public boolean installed() {
            return installed;
        }

        @Override
        public boolean packOn() {
            return on;
        }

        @Override
        public boolean shadowPass() {
            return shadow;
        }

        @Override
        public Object pack() {
            return pack;
        }

        @Override
        public ShaderPackOptions options(Object pack) {
            optionsRead++;
            return options;
        }
    }

    @Test
    void theFirstInstalledPipelineIsUsed() {
        Fake absent = new Fake(false), present = new Fake(true), later = new Fake(true);
        assertSame(present, ShaderPipelines.active(new ShaderPipeline[]{absent, present, later}));
        assertSame(ShaderPipelines.NONE, ShaderPipelines.active(new ShaderPipeline[]{absent}));
        assertSame(ShaderPipelines.NONE, ShaderPipelines.active(new ShaderPipeline[0]));
        assertFalse(ShaderPipelines.NONE.packOn(), "no shader mod, no pack");
    }

    @Test
    void photonIsKnownByItsTaauOptions() {
        assertSame(ShaderPackProfiles.PHOTON, ShaderPackProfiles.choose(photon(true, "0.5")));
        assertSame(ShaderPackProfiles.PHOTON, ShaderPackProfiles.choose(photon(false, "0.5")));
        assertSame(ShaderPackProfiles.DEFAULT, ShaderPackProfiles.choose(OTHER));
        // One of the two options alone is not Photon's.
        assertSame(ShaderPackProfiles.DEFAULT, ShaderPackProfiles.choose(new Options(Map.of("TAAU", true), Map.of())));
        assertSame(ShaderPackProfiles.DEFAULT, ShaderPackProfiles.choose(new Options(Map.of(), Map.of("TAAU_RENDER_SCALE", "0.5"))));
    }

    @Test
    void photonsRenderScaleOnlyWithTaauAndWithinBounds() {
        assertEquals(0.5f, ShaderPackProfiles.PHOTON.renderScale(photon(true, "0.5")));
        assertEquals(1f, ShaderPackProfiles.PHOTON.renderScale(photon(false, "0.5")), "TAAU off draws all of the screen");
        assertEquals(0.25f, ShaderPackProfiles.PHOTON.renderScale(photon(true, "0.25")));
        assertEquals(1f, ShaderPackProfiles.PHOTON.renderScale(photon(true, "0.1")), "below a quarter: not believed");
        assertEquals(1f, ShaderPackProfiles.PHOTON.renderScale(photon(true, "1.5")), "above all of it: not believed");
        assertEquals(1f, ShaderPackProfiles.DEFAULT.renderScale(OTHER));
    }

    @Test
    void withoutAPackNothingIsTheShaderPacks() {
        Fake none = new Fake(true);
        assertFalse(ShaderPacks.packOn(none));
        assertFalse(ShaderPacks.drawsFarTerrain(none));
        assertFalse(ShaderPacks.fogsEntities(none));
        assertFalse(ShaderPacks.packPrograms(none));
        assertEquals(1f, ShaderPacks.renderScale(none));
        assertEquals("none", ShaderPacks.profileReport(none));
        assertEquals(0, none.optionsRead, "no pack, no options read");
        assertFalse(ShaderPacks.drawsFarTerrain(ShaderPipelines.NONE));
        assertEquals(1f, ShaderPacks.renderScale(ShaderPipelines.NONE));
    }

    @Test
    void underAPackItsProfileAnswers() {
        Fake photon = new Fake(true).pack(photon(true, "0.5"));
        assertTrue(ShaderPacks.drawsFarTerrain(photon));
        assertTrue(ShaderPacks.fogsEntities(photon));
        assertTrue(ShaderPacks.packPrograms(photon));
        assertTrue(ShaderPacks.shadowsFromFarDepth(photon));
        assertEquals(0.5f, ShaderPacks.renderScale(photon));
        assertSame(ShaderPackProfiles.PHOTON, ShaderPacks.profile(photon));
        assertEquals("Photon, render scale 0.5", ShaderPacks.profileReport(photon));

        Fake other = new Fake(true).pack(OTHER);
        assertTrue(ShaderPacks.drawsFarTerrain(other));
        assertEquals(1f, ShaderPacks.renderScale(other));
        assertEquals("default", ShaderPacks.profileReport(other));
    }

    @Test
    void aPackIsReadOnceUntilItChanges() {
        Fake fake = new Fake(true).pack(photon(true, "0.5"));
        for (int i = 0; i < 10; i++) assertEquals(0.5f, ShaderPacks.renderScale(fake));
        assertEquals(1, fake.optionsRead, "read once per pack, not every frame");
        // Iris builds a new pack when an option changes.
        fake.pack(photon(true, "0.75"));
        assertEquals(0.75f, ShaderPacks.renderScale(fake));
        assertEquals(2, fake.optionsRead);
        fake.pack(photon(false, "0.75"));
        assertEquals(1f, ShaderPacks.renderScale(fake));
    }

    @Test
    void optionsThatCannotBeReadAreTheDefaultsAtFullScale() {
        Fake unread = new Fake(true).pack(null);
        assertSame(ShaderPackProfiles.DEFAULT, ShaderPacks.profile(unread));
        assertEquals(1f, ShaderPacks.renderScale(unread));
        assertTrue(ShaderPacks.drawsFarTerrain(unread), "a pack is on all the same");

        Fake broken = new Fake(true).pack(photon(true, "half"));
        assertEquals(1f, ShaderPacks.renderScale(broken), "a scale that does not read is the whole screen");
        assertSame(ShaderPackProfiles.PHOTON, ShaderPacks.profile(broken));

        Fake noPack = new Fake(true);
        noPack.on = true;
        assertEquals(1f, ShaderPacks.renderScale(noPack), "a pack on whose object is not known yet");
        assertSame(ShaderPackProfiles.DEFAULT, ShaderPacks.profile(noPack));
    }

    @Test
    void theShadowPassIsThePipelines() {
        Fake fake = new Fake(true).pack(OTHER);
        assertFalse(ShaderPacks.shadowPass(fake));
        fake.shadow = true;
        assertTrue(ShaderPacks.shadowPass(fake));
    }
}
