package fr.clixmods.livinghorizon.compat.terrain.mod;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Voxy's settings and sections, as each of its versions keeps them. */
class VoxyWorldTest {
    /** 0.1: chunks, no fog, one switch. */
    public static class Config01 {
        public boolean enabled = true;
        public int renderDistance = 128;
    }

    /** 0.2.0 to 0.2.2: sections of 512 blocks, two switches and nothing that sums them up. */
    public static class Config020 {
        public boolean enabled = true, enableRendering = true, useEnvironmentalFog;
        public int sectionRenderDistance = 16;
    }

    /** From 0.2.4, and a fraction of a section from 0.2.11. */
    public static class Config0211 {
        public boolean on = true, useEnvironmentalFog = true;
        public float sectionRenderDistance = 1.5f;

        public boolean isRenderingEnabled() {
            return on;
        }
    }

    public enum FogMode {
        FOG(true, false), FADE(false, true), OFF(false, false);

        public final boolean hasFog, hasFade;

        FogMode(boolean hasFog, boolean hasFade) {
            this.hasFog = hasFog;
            this.hasFade = hasFade;
        }
    }

    /** From 0.2.19. */
    public static class Config0219 {
        public float sectionRenderDistance = 16;
        FogMode mode = FogMode.OFF;

        public boolean isRenderingEnabled() {
            return true;
        }

        public FogMode getFogMode() {
            return mode;
        }
    }

    @Test
    void readsTheDistanceOf01InChunks() throws ReflectiveOperationException {
        Config01 config = new Config01();
        assertEquals(2048, VoxyWorld.distance(config, false));
        assertEquals(2048 * 0.9, VoxyWorld.distance(config, true), 1e-6);
        config.renderDistance = -1;
        assertEquals(65536, VoxyWorld.distance(config, false), "no limit");
        config.enabled = false;
        assertEquals(0, VoxyWorld.distance(config, false));
    }

    @Test
    void readsTheSwitchesOfTheFirst02() throws ReflectiveOperationException {
        Config020 config = new Config020();
        assertEquals(8192, VoxyWorld.distance(config, false));
        config.enableRendering = false;
        assertEquals(0, VoxyWorld.distance(config, false));
    }

    @Test
    void readsAFractionOfASectionAndItsFog() throws ReflectiveOperationException {
        Config0211 config = new Config0211();
        assertEquals(768, VoxyWorld.distance(config, false));
        assertEquals(384, VoxyWorld.distance(config, true));
        config.on = false;
        assertEquals(0, VoxyWorld.distance(config, false));
    }

    @Test
    void readsTheFogModeFrom0219() throws ReflectiveOperationException {
        Config0219 config = new Config0219();
        assertEquals(8192 * 0.9, VoxyWorld.distance(config, true), 1e-6);
        config.mode = FogMode.FADE;
        assertEquals(4096, VoxyWorld.distance(config, true));
        config.mode = FogMode.FOG;
        assertEquals(4096, VoxyWorld.distance(config, true));
    }

    public static class Section02 {
        final long[] voxels = {1};

        public long[] _unsafeGetRawDataArray() {
            return voxels;
        }
    }

    public static class Section01 {
        long[] data = {1};
    }

    @Test
    void readsTheVoxelsWhereEachVersionKeepsThem() throws Throwable {
        Section02 section = new Section02();
        assertSame(section.voxels, (long[]) VoxyWorld.voxels(Section02.class).invoke(section));
        Section01 old = new Section01();
        assertSame(old.data, (long[]) VoxyWorld.voxels(Section01.class).invoke(old));
    }
}
