package fr.clixmods.livinghorizon.compat.terrain.depth;

import fr.clixmods.livinghorizon.FarConfig;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The part of the picture the far terrain's depth is worked on ({@link DepthRegion}). */
class DepthRegionTest {
    private static final Matrix4f VIEW = new Matrix4f().perspective((float) Math.toRadians(70), 16f / 9f, 0.05f, 4096f);

    /** One figure at this place from the camera, which looks along -z, then the region of its frame. */
    private static void frame(double x, double y, double z) {
        DepthRegion.beginFigures();
        DepthRegion.needed();
        DepthRegion.figure(x, y, z, 1);
        DepthRegion.figuresKnown();
        assertTrue(DepthRegion.startFrame(new FarConfig()), "the figure wants the depth");
        DepthRegion.region(VIEW, 1600, 900, 1600, 900);
    }

    @Test
    void aFigureOnScreenHasARegion() {
        frame(0, 0, -300);
        assertFalse(DepthRegion.empty());
        assertTrue(DepthRegion.partial());
    }

    /** The game refuses to scissor to 0 by 0: the far depth was turned off until a restart. */
    @Test
    void aFigureOffTheScreenLeavesAnEmptyRegion() {
        frame(2000, 0, -300);
        assertTrue(DepthRegion.empty());
        frame(0, 0, 300);
        assertTrue(DepthRegion.empty());
    }

    @Test
    void theWholePictureIsNotEmpty() {
        DepthRegion.beginFigures();
        DepthRegion.neededAnywhere();
        DepthRegion.figuresKnown();
        DepthRegion.startFrame(new FarConfig());
        DepthRegion.region(VIEW, 1600, 900, 1600, 900);
        assertFalse(DepthRegion.empty());
        assertFalse(DepthRegion.partial());
    }
}
