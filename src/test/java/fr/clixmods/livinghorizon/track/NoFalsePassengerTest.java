package fr.clixmods.livinghorizon.track;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * No entity of the mod's says it rides when it does not: nothing overrides, or hooks, whether an
 * entity is a passenger or what it rides. A figure drawn seated rides nothing the game knows of,
 * and the game and other mods walk a passenger's vehicles ({@code getRootVehicle}): told it rode
 * with no vehicle, Hybrid Aquatic crashed on a null one. Its render state carries the pose, and
 * Entity Model Features is told apart ({@code EmfMathMixin}). Commented branches of other game
 * versions are read too.
 */
class NoFalsePassengerTest {
    private static final Path SOURCES = Path.of("..", "..", "src", "main", "java");
    /** An override of one of the methods that say what an entity rides. */
    private static final Pattern OVERRIDE =
            Pattern.compile("\\b(?:boolean|Entity)\\s+(isPassenger|getVehicle|getRootVehicle)\\s*\\(\\s*\\)\\s*\\{");
    /** A mixin's handler on one of them. */
    private static final Pattern HOOK =
            Pattern.compile("method\\s*=\\s*\\{?\\s*\"(isPassenger|getVehicle|getRootVehicle)(?:\\(\\))?");

    @Test
    void noEntitySaysItRidesWhatItDoesNot() throws IOException {
        List<String> found = new ArrayList<>();
        List<Path> files;
        try (Stream<Path> walk = Files.walk(SOURCES)) {
            files = walk.filter(p -> p.toString().endsWith(".java")).toList();
        }
        assertTrue(files.size() > 50, "sources not found in " + SOURCES.toAbsolutePath());
        for (Path file : files) {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            for (Pattern pattern : List.of(OVERRIDE, HOOK)) {
                Matcher m = pattern.matcher(text);
                while (m.find()) found.add(file.getFileName() + ": " + m.group(1));
            }
        }
        assertTrue(found.isEmpty(), "what an entity rides overridden or hooked: " + found);
    }
}
