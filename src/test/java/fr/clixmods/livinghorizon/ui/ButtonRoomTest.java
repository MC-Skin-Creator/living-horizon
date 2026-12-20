package fr.clixmods.livinghorizon.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every label of the settings screens fits its button, in every language, without the game: a
 * translation too long for its button is found as soon as it is written, by the tests the CI runs.
 *
 * <p>The room each button leaves its label (its width, less the margin and the value shown after
 * the label, ": ON" or a number of blocks) is measured in the game by the {@code options} game
 * test, which writes it into {@code src/test/resources/button-room.json} on the active game
 * version. Run it again after a change to the screens' layout, and commit the file. Here every
 * label of the language files is measured with the game's font ({@link GameFont}) against that
 * room; the labels the game measured check that {@link GameFont} measures as it does.
 */
class ButtonRoomTest {
    private static final Path ROOMS = Path.of("..", "..", "src", "test", "resources", "button-room.json");
    private static final Path LANG = Path.of("..", "..", "src", "main", "resources", "assets", "livinghorizon", "lang");

    @Test
    void everyLabelFitsItsButtonInEveryLanguage() throws IOException {
        JsonObject rooms = JsonParser.parseString(Files.readString(ROOMS, StandardCharsets.UTF_8)).getAsJsonObject();
        String game = rooms.get("game").getAsString();
        // The font and the layout are those of one game version: the CI's run on it is enough. The
        // version is only told to the Fabric nodes' tests, whose game jar has the fonts.
        Assumptions.assumeTrue(game.equals(System.getProperty("livinghorizon.gameVersion")),
                "the rooms were measured on " + game);
        GameFont font = GameFont.load();
        JsonObject languages = rooms.getAsJsonObject("languages");
        List<String> problems = new ArrayList<>();

        TreeSet<String> files = new TreeSet<>();
        try (Stream<Path> list = Files.list(LANG)) {
            list.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json"))
                    .forEach(n -> files.add(n.substring(0, n.length() - ".json".length())));
        }
        TreeSet<String> measured = new TreeSet<>(languages.keySet());
        if (!files.equals(measured)) {
            problems.add("languages measured " + measured + ", language files " + files
                    + ": run the options game test again on " + game);
        }

        for (Map.Entry<String, com.google.gson.JsonElement> language : languages.entrySet()) {
            JsonObject labels = language.getValue().getAsJsonObject();
            Path file = LANG.resolve(language.getKey() + ".json");
            if (!Files.exists(file)) continue;
            JsonObject strings = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
            for (Map.Entry<String, com.google.gson.JsonElement> label : labels.entrySet()) {
                JsonObject room = label.getValue().getAsJsonObject();
                String measuredText = room.get("text").getAsString();
                // The font measures as the game did.
                int gameWidth = room.get("width").getAsInt();
                int ours = font.width(measuredText);
                if (ours != gameWidth) {
                    problems.add(language.getKey() + ": \"" + measuredText + "\" measured " + ours
                            + " px here, " + gameWidth + " px in the game: GameFont is wrong");
                }
                // The label as the language file has it now fits the room its button leaves it.
                if (!strings.has(label.getKey())) continue;
                String text = strings.get(label.getKey()).getAsString();
                // A label filled in at run time is only known as the game measured it.
                if (text.contains("%")) text = measuredText;
                int width = font.width(text);
                int fits = room.get("room").getAsInt();
                if (width > fits) {
                    problems.add(language.getKey() + ": " + label.getKey() + " \"" + text + "\" is " + width
                            + " px wide, its button leaves it " + fits + " px");
                }
            }
        }
        assertTrue(problems.isEmpty(), problems.size() + " problems:\n" + String.join("\n", problems));
    }
}
