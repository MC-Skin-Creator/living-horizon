package fr.clixmods.livinghorizon.render.impostor;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The impostor screen's camera picks the pictures the world does, and stands where each was taken from. */
class OrbitCameraTest {
    @Test
    void fromAPicturesOwnSideItIsThePictureShown() {
        for (int view = 0; view < ImpostorViews.VIEWS; view++) assertEquals(view, OrbitCamera.of(view, 0).view());
        for (int grid : new int[]{4, 6, 8, 12}) {
            for (int frame = 0; frame < ImpostorViews.frames(grid); frame++) {
                OrbitCamera.Pick pick = OrbitCamera.of(frame, grid).pick(grid);
                double[] shown = ImpostorViews.frameDirection(pick.nearest(), grid), own = ImpostorViews.frameDirection(frame, grid);
                double dot = shown[0] * own[0] + shown[1] * own[1] + shown[2] * own[2];
                assertTrue(dot > 0.9999, "grid " + grid + ": from frame " + frame + ", " + pick.nearest() + " is shown");
                // Blended with no other: the whole weight on frames of that very side.
                double same = 0;
                for (int i = 0; i < 3; i++) {
                    double[] d = ImpostorViews.frameDirection(pick.blended()[i], grid);
                    if (d[0] * own[0] + d[1] * own[1] + d[2] * own[2] > 0.9999) same += pick.weights()[i];
                }
                assertEquals(1, same, 1e-3, "grid " + grid + ", frame " + frame);
            }
        }
    }

    @Test
    void thePlaceOnTheGridIsBetweenTheFramesBlended() {
        OrbitCamera.Pick above = new OrbitCamera(0, 90).pick(7);
        assertEquals(3, above.column(), 1e-6);
        assertEquals(3, above.row(), 1e-6);
        for (int around = 0; around < 360; around += 7) {
            for (int up = 0; up <= 90; up += 9) {
                OrbitCamera.Pick pick = new OrbitCamera(around, up).pick(8);
                assertEquals(1, pick.weights()[0] + pick.weights()[1] + pick.weights()[2], 1e-9);
                assertTrue(pick.column() >= 0 && pick.column() <= 7 && pick.row() >= 0 && pick.row() <= 7);
            }
        }
    }

    @Test
    void aDragTurnsItAndStopsAboveAndAtTheHorizon() {
        OrbitCamera camera = new OrbitCamera(10, 20).dragged(30, 15);
        assertEquals(340, camera.around(), 1e-9);
        assertEquals(35, camera.above(), 1e-9);
        assertEquals(90, camera.dragged(0, 500).above());
        assertEquals(0, camera.dragged(0, -500).above());
    }
}
