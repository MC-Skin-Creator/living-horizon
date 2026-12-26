package fr.clixmods.livinghorizon.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.clixmods.livinghorizon.debug.DebugPages;
import fr.clixmods.livinghorizon.render.CardMemory;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The video memory in words, in every language, and the room the settings screen has for them. */
class VideoMemoryTextTest {
    private static final Path LANG = Path.of("..", "..", "src", "main", "resources", "assets", "livinghorizon", "lang");
    private static final long MB = 1L << 20;
    /** The panel above the settings, whose text has two lines. */
    private static final int ROOM = VideoMemoryPanel.ROOM;
    private static final ImpostorAtlas.VideoMemory NONE = new ImpostorAtlas.VideoMemory(0, 0, 0, 0);

    private static DebugPages.Lang lang(Path file) throws IOException {
        JsonObject strings = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        return (key, args) -> String.format(strings.get(key).getAsString(), args);
    }

    private static List<Path> languages() throws IOException {
        try (Stream<Path> files = Files.list(LANG)) {
            return files.sorted().toList();
        }
    }

    @Test
    void saysAsMuchAsTheCardDoes() throws IOException {
        DebugPages.Lang english = lang(LANG.resolve("en_us.json"));
        assertEquals("Graphics card: 512 MB free of 8192 MB", VideoMemoryText.card(english, CardMemory.of(8192 * MB, 512 * MB)));
        assertEquals("Graphics card: 512 MB free", VideoMemoryText.card(english, CardMemory.of(0, 512 * MB)));
        assertEquals("Graphics card: 8192 MB, free part unknown", VideoMemoryText.card(english, CardMemory.of(8192 * MB, -1)));
        assertEquals("Graphics card: video memory unknown", VideoMemoryText.card(english, CardMemory.UNKNOWN));
        assertNull(VideoMemoryText.warning(english, CardMemory.UNKNOWN.forecast(NONE, 4096 * MB, 0, 0)));
        String missing = VideoMemoryText.warning(english, CardMemory.of(8192 * MB, 512 * MB).forecast(NONE, 1024 * MB, 0, 0));
        assertTrue(missing != null && missing.contains("512 MB missing"), missing);
        // Left to the mod, there is no slider to lower.
        String automatic = VideoMemoryText.warning(english, CardMemory.of(8192 * MB, 0).forecast(NONE, 0, 0, 0).chosenByTheMod(true));
        assertTrue(automatic != null && automatic.contains("Close other programs"), automatic);
    }

    @Test
    void fitsItsRowInEveryLanguage() throws IOException {
        GameFont font;
        try {
            font = GameFont.load();
        } catch (IOException missing) {
            Assumptions.abort("the game's jar is not on this node's test class path");
            return;
        }
        CardMemory full = CardMemory.of(24_576 * MB, 0), over = CardMemory.of(24_576 * MB, 1000 * MB), tight = CardMemory.of(24_576 * MB, 10_000 * MB);
        for (Path file : languages()) {
            DebugPages.Lang lang = lang(file);
            String name = file.getFileName().toString();
            assertTrue(font.width(VideoMemoryText.card(lang, tight)) <= ROOM, name + ": " + VideoMemoryText.card(lang, tight));
            for (CardMemory.Forecast forecast : new CardMemory.Forecast[]{full.forecast(NONE, 8192 * MB, 1024 * MB, 0),
                    full.forecast(NONE, 0, 0, 0).chosenByTheMod(true), over.forecast(NONE, 8192 * MB, 1024 * MB, 0),
                    tight.forecast(NONE, 8192 * MB, 1024 * MB, 0)}) {
                String warning = VideoMemoryText.warning(lang, forecast);
                // A line broken at a space leaves some of its room unused.
                assertTrue(font.width(warning) <= 2 * ROOM - 40, name + ": " + font.width(warning) + " for " + warning);
            }
            CardMemory.Forecast taken = over.forecast(new ImpostorAtlas.VideoMemory(2000 * MB, 0, 0, 0), 4096 * MB, 2048 * MB, 0);
            for (CardMemory.Forecast forecast : new CardMemory.Forecast[]{taken, taken.expecting(3000 * MB)}) {
                String usage = VideoMemoryText.usage(lang, forecast);
                assertTrue(font.width(usage) <= 2 * ROOM - 40, name + ": " + font.width(usage) + " for " + usage);
            }
        }
    }
}
