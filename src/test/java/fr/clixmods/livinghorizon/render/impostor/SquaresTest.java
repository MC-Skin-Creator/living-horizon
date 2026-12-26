package fr.clixmods.livinghorizon.render.impostor;

import fr.clixmods.livinghorizon.render.Dissolve;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which squares of a picture are drawn as its mob comes in and goes out under a shader pack. */
class SquaresTest {
    private static int drawn(int part) {
        int drawn = 0;
        for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) if (Squares.drawn(part, x, y)) drawn++;
        return drawn;
    }

    @Test
    void asManySquaresAsThereIsOfTheMob() {
        assertEquals(0, drawn(0));
        assertEquals(32, drawn(127));
        assertEquals(64, drawn(Dissolve.WHOLE - 1));
        for (int part = 1; part < Dissolve.WHOLE; part++) assertTrue(drawn(part) >= drawn(part - 1));
    }

    @Test
    void neverUnderTwoPixelsNorTooMany() {
        assertEquals(1, Squares.along(0.4));
        assertEquals(10, Squares.along(20));
        assertEquals(32, Squares.along(5000));
    }
}
