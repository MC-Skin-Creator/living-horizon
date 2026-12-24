package fr.clixmods.livinghorizon.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SliderStepsTest {
    @Test
    void theKnobAndTheValueAgree() {
        for (int value = 64; value <= 4096; value += 37) {
            assertEquals(value, SliderSteps.valueAt(SliderSteps.fraction(value, 64, 4096), 64, 4096));
        }
        assertEquals(0f, SliderSteps.fraction(10, 64, 4096));
        assertEquals(1f, SliderSteps.fraction(9000, 64, 4096));
        assertEquals(4096, SliderSteps.valueAt(1.5f, 64, 4096));
        assertEquals(64, SliderSteps.valueAt(-1f, 64, 4096));
    }

    @Test
    void arrowsMoveOneStepTenWithShift() {
        assertEquals(41, SliderSteps.step(40, 0, 512, true, false));
        assertEquals(30, SliderSteps.step(40, 0, 512, false, true));
        assertEquals(0, SliderSteps.step(5, 0, 512, false, true));
        assertEquals(512, SliderSteps.step(510, 0, 512, true, true));
    }
}
