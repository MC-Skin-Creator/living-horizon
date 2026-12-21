package fr.clixmods.livinghorizon.client;

/** Where a slider of whole numbers stands: its value from the knob's place and back, and its steps. */
final class SliderSteps {
    private SliderSteps() {
    }

    /** The knob's place, 0 at {@code min} to 1 at {@code max}. */
    static float fraction(int value, int min, int max) {
        if (max <= min) return 0;
        return (float) (clamp(value, min, max) - min) / (max - min);
    }

    /** The whole number at a place along the slider, the nearest one. */
    static int valueAt(float fraction, int min, int max) {
        float f = Math.max(0, Math.min(1, fraction));
        return clamp(Math.round(min + f * (max - min)), min, max);
    }

    /** One step along, as the arrow keys move it: ten with Shift, never past an end. */
    static int step(int value, int min, int max, boolean right, boolean shift) {
        int by = shift ? 10 : 1;
        return clamp(value + (right ? by : -by), min, max);
    }

    static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(value, max));
    }
}
