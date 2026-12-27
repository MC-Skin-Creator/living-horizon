package fr.clixmods.livinghorizon.render;

import fr.clixmods.livinghorizon.render.CardMemory.Budget;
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
    void leftToTheModTheImagesFollowWhatIsFree() {
        assertEquals(new Budget(1472, 736), card(12_288, 9000).automatic(0));
        assertEquals(new Budget(640, 320), card(4096, 2000).automatic(0));
        // As far as the sliders go on the largest card; enough for the looks around on a full one.
        assertEquals(new Budget(4096, 2048), card(100_000, 90_000).automatic(0));
        assertEquals(new Budget(256, 128), card(4096, 0).automatic(0));
        // What they take is no longer free: it changes nothing.
        assertEquals(card(8192, 6000).automatic(0), card(8192, 5000).automatic(1000 * MB));
        // A card that does not say what is free: from its size, between a little and the sliders' start.
        assertEquals(new Budget(256, 128), CardMemory.UNKNOWN.automatic(0));
        assertEquals(Budget.USUAL, CardMemory.of(24_576 * MB, -1).automatic(0));
        assertEquals(new Budget(320, 160), CardMemory.of(4096 * MB, -1).automatic(0));
        assertEquals(new Budget(256, 128), CardMemory.of(128 * MB, -1).automatic(0));
    }

    /** A player's card: 591 MB free of 3962, 129 MB of images already. They were allowed 96, in red. */
    @Test
    void aCardWithLittleFreeStillHoldsTheImagesItHas() {
        CardMemory card = card(3962, 591);
        assertEquals(new Budget(256, 128), card.automatic(129 * MB));
        ImpostorAtlas.VideoMemory taken = new ImpostorAtlas.VideoMemory(129 * MB, 0, 0, 4 * MB);
        assertEquals(State.ROOM, card.forecast(taken, 256 * MB, 128 * MB, 60 * MB).chosenByTheMod(true).state());
    }

    /** Whatever the card has left, short of a full one, the mod's own choice is never the player's problem. */
    @Test
    void theModsChoiceIsAnErrorOnAFullCardOnly() {
        for (long free = 0; free < 24_000; free += 32) {
            for (long own : new long[]{0, 100, 1000}) {
                Budget budget = card(24_576, free).automatic(own * MB);
                assertTrue(budget.mobs() >= 256 && budget.players() >= 128, budget + " with " + free + " free");
                ImpostorAtlas.VideoMemory taken = new ImpostorAtlas.VideoMemory(own * MB, 0, 0, 0);
                CardMemory.Forecast forecast = card(24_576, free).forecast(taken, budget.mobs() * MB, budget.players() * MB, 64 * MB)
                        .chosenByTheMod(true);
                assertEquals(free < 64, forecast.state().error(), free + " free, " + own + " taken");
            }
        }
        // The player's own numbers are still theirs to lower.
        assertEquals(State.TOO_MUCH, card(4096, 500).forecast(TAKEN, 1024 * MB, 512 * MB, 0).chosenByTheMod(false).state());
    }

    /** Images all in use: more room while the card has some, whatever was allowed. */
    @Test
    void theModAllowsMoreWhileTheCardHasRoom() {
        Budget now = new Budget(256, 128);
        assertEquals(new Budget(320, 128), card(3962, 591).grown(now, false, 250 * MB));
        assertEquals(new Budget(256, 192), card(3962, 591).grown(now, true, 128 * MB));
        assertEquals(new Budget(964, 128), card(3962, 591).grown(now, false, 900 * MB), "more in use than is allowed now");
        assertNull(card(3962, 150).grown(now, false, 250 * MB), "nothing left to give");
        assertNull(card(24_576, 9000).grown(new Budget(4096, 128), false, 4096 * MB), "as far as the slider goes");
        assertEquals(new Budget(320, 128), CardMemory.UNKNOWN.grown(now, false, 250 * MB));
        assertNull(CardMemory.UNKNOWN.grown(Budget.USUAL, false, 1024 * MB), "a card that says nothing");
    }

    /** A crowd of new looks on a small card, the game taking memory meanwhile: each finds room until the card is nearly full. */
    @Test
    void aGrowingCrowdIsGivenRoomUntilTheCardIsNearlyFull() {
        long held = 0, others = 3371;
        Budget budget = null;
        for (int look = 0; look < 2000; look++) {
            if (look % 100 == 0) budget = card(3962, 3962 - others - held / MB).automatic(held).settled(budget);
            long next = held + MB * 3 / 4;
            if (next > budget.mobs() * MB) {
                CardMemory card = card(3962, 3962 - others - held / MB);
                Budget more = card.grown(budget, false, held);
                if (more == null) {
                    assertTrue(card.free() < 192 * MB, look + " looks, " + card.free() / MB + " MB free");
                    return;
                }
                budget = more;
            }
            held = next;
        }
        throw new AssertionError("The card never filled");
    }

    @Test
    void theModsChoiceStaysWhileLittleChanges() {
        Budget before = new Budget(1024, 512);
        assertEquals(before, new Budget(1120, 480).settled(before));
        assertEquals(new Budget(1280, 512), new Budget(1280, 512).settled(before));
        assertEquals(new Budget(800, 400), new Budget(800, 400).settled(before));
        assertEquals(before, before.settled(null));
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
