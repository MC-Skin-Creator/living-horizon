package fr.clixmods.livinghorizon.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The large pictures of the impostor screen, zoomed round the pointer and never out of their box. */
class PanZoomTest {
    private static PanZoom fitted() {
        PanZoom pan = new PanZoom();
        assertTrue(pan.fit(10, 20, 200, 100, 512, 512, false, 0));
        return pan;
    }

    @Test
    void startsWholeInTheMiddle() {
        PanZoom pan = fitted();
        assertEquals(100 / 512.0, pan.scale(), 1e-9);
        assertEquals(60, pan.screenX(0));
        assertEquals(160, pan.screenX(512));
        assertEquals(20, pan.screenY(0));
        assertEquals(120, pan.screenY(512));
        assertFalse(pan.over(30, 50), "beside the picture");
        assertTrue(pan.over(100, 50));
    }

    @Test
    void theWheelKeepsWhatIsUnderThePointer() {
        PanZoom pan = fitted();
        // Large enough to fill the box first: a smaller one is centred again.
        pan.zoom(8, 110, 70);
        double x = pan.contentX(90), y = pan.contentY(60);
        pan.zoom(3, 90, 60);
        assertEquals(x, pan.contentX(90), 1e-6);
        assertEquals(y, pan.contentY(60), 1e-6);
    }

    @Test
    void neverLeavesTheBoxNorShrinksBelowIt() {
        PanZoom pan = fitted();
        pan.zoom(-50, 100, 50);
        assertEquals(100 / 512.0, pan.scale(), 1e-9);
        pan.zoom(500, 100, 50);
        assertEquals(16, pan.scale(), 1e-9);
        pan.pan(1e6, 1e6);
        assertEquals(10, pan.screenX(0));
        assertEquals(20, pan.screenY(0));
        pan.pan(-1e6, -1e6);
        assertEquals(210, pan.screenX(512));
        assertEquals(120, pan.screenY(512));
    }

    @Test
    void theSamePictureKeepsItsPlaceAndAnotherStartsOver() {
        PanZoom pan = fitted();
        pan.zoom(5, 100, 50);
        double scale = pan.scale();
        assertFalse(pan.fit(10, 20, 200, 100, 512, 512, false, 0));
        assertEquals(scale, pan.scale());
        // A tall page opens across its whole width, at the row asked for.
        assertTrue(pan.fit(10, 20, 200, 100, 512, 4096, true, 1024));
        assertEquals(200 / 512.0, pan.scale(), 1e-9);
        assertEquals(1024, pan.contentY(20), 1e-6);
        pan.forget();
        assertTrue(pan.fit(10, 20, 200, 100, 512, 4096, false, 0));
    }

    @Test
    void enlargedItShowsItsTopLeftCorner() {
        PanZoom pan = fitted();
        double scale = pan.scale();
        pan.enlarge(4);
        assertEquals(4 * scale, pan.scale(), 1e-9);
        assertEquals(0, pan.contentX(10), 1e-6);
        assertEquals(0, pan.contentY(20), 1e-6);
    }
}
