package fr.clixmods.livinghorizon.render;

import fr.clixmods.livinghorizon.render.CardMemory.State;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the settings are said to do to the graphics card's memory, on made-up cards. */
class CardMemoryTest {
    private static final long MB = 1L << 20;
    /** 100 MB of the mobs' images, 20 of the players', 30 of the rest. */
    private static final ImpostorAtlas.VideoMemory TAKEN = new ImpostorAtlas.VideoMemory(100 * MB, 20 * MB, 10 * MB, 20 * MB);

    private static CardMemory card(long total, long free) {
        return CardMemory.of(total * MB, free * MB);
    }

    @Test
    void saysNothingItWasNotTold() {
        assertEquals(CardMemory.UNKNOWN, CardMemory.of(0, -1));
        // Free memory of a card said to have none is no answer, not a full card.
        assertEquals(CardMemory.UNKNOWN, CardMemory.of(0, 0));
        assertFalse(CardMemory.of(0, 500 * MB).totalKnown());
        assertEquals(8 * MB, CardMemory.of(8 * MB, 20 * MB).free(), "more free than there is");
        CardMemory.Forecast forecast = CardMemory.of(8192 * MB, -1).forecast(TAKEN, 1000 * MB, 1000 * MB, 0);
        assertEquals(State.UNKNOWN, forecast.state());
        assertFalse(forecast.state().error());
        assertNull(CardMemory.UNKNOWN.bar(forecast, 310));
    }

    @Test
    void aProcessorDrawingHasNoMemoryToTell() {
        assertTrue(CardMemory.drawsOnProcessor("llvmpipe (LLVM 20.1.2, 256 bits)"));
        assertFalse(CardMemory.drawsOnProcessor("NVIDIA GeForce RTX 3050 Ti Laptop GPU/PCIe/SSE2"));
        assertFalse(CardMemory.drawsOnProcessor("AMD Radeon RX 6700 XT (radeonsi, navi22, LLVM 17.0.6, DRM 3.57)"));
        assertFalse(CardMemory.drawsOnProcessor(null));
    }

    @Test
    void countsWhatTheSettingsAllowOnTopOfWhatIsTaken() {
        CardMemory.Forecast forecast = card(8192, 6000).forecast(TAKEN, 612 * MB, 148 * MB, 0);
        assertEquals(State.ROOM, forecast.state());
        assertEquals(150 * MB, forecast.now());
        assertEquals(640 * MB, forecast.more());
        assertEquals(790 * MB, forecast.most());
        // Settings below what is taken already: nothing more, never less than nothing.
        assertEquals(0, card(8192, 6000).forecast(TAKEN, 64 * MB, 16 * MB, 0).more());
        // Under a shader pack the live texture grows beside the pages.
        assertEquals(252 * MB, card(8192, 6000).forecast(TAKEN, 64 * MB, 16 * MB, 252 * MB).more());
    }

    @Test
    void showsWhatIsExpectedInPlaceOfWhatIsTaken() {
        CardMemory card = card(1000, 500);
        CardMemory.Forecast forecast = card.forecast(TAKEN, 200 * MB, 50 * MB, 0);
        assertEquals(150 * MB, forecast.likely(), "nothing met yet: what is taken");
        // 350 MB of the others, 100 expected, and up to 280 in all, on a bar of a pixel per MB.
        assertArrayEquals(new int[]{350, 100, 180}, card.bar(forecast.expecting(100 * MB), 1000));
        assertArrayEquals(new int[]{350, 250, 30}, card.bar(forecast.expecting(250 * MB), 1000));
        assertEquals(280 * MB, forecast.expecting(900 * MB).expected(), "never past the most");
        assertFalse(forecast.expecting(CardMemory.UNKNOWN_BYTES).expectedKnown());
    }

    @Test
    void anErrorOnceTheCardHasNoRoomLeft() {
        CardMemory.Forecast over = card(2048, 500).forecast(TAKEN, 700 * MB, 20 * MB, 0);
        assertEquals(State.TOO_MUCH, over.state());
        assertEquals(100 * MB, over.missing());
        assertTrue(over.state().error());
        // Full whatever the settings say.
        State full = card(2048, 30).forecast(TAKEN, 0, 0, 0).state();
        assertEquals(State.FULL, full);
        assertTrue(full.error());
        // Most of what is left: a warning, no error.
        State tight = card(2048, 800).forecast(TAKEN, 750 * MB, 20 * MB, 0).state();
        assertEquals(State.TIGHT, tight);
        assertFalse(tight.error());
    }

    @Test
    void theBarNeverLeavesItsWidth() {
        for (long free : new long[]{0, 1, 30, 500, 2047, 2048}) {
            for (long limit : new long[]{0, 100, 4096}) {
                CardMemory card = card(2048, free);
                int[] parts = card.bar(card.forecast(TAKEN, limit * MB, limit * MB, 0), 310);
                assertNotNull(parts);
                int sum = 0;
                for (int part : parts) {
                    assertTrue(part >= 0);
                    sum += part;
                }
                assertTrue(sum <= 310, sum + " with " + free + " free and " + limit);
            }
        }
        // Half the card used by others, a quarter by the images' pages and as much to come.
        CardMemory card = card(1200, 450);
        assertEquals(310 / 2, card.bar(card.forecast(TAKEN, 0, 0, 0), 310)[0]);
        assertEquals(1, card(100_000, 50_000).bar(card(100_000, 50_000).forecast(new ImpostorAtlas.VideoMemory(MB, 0, 0, 0), 0, 0, 0), 310)[1],
                "what is not nothing shows");
    }
}
