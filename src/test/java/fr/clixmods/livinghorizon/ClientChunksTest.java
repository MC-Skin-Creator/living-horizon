package fr.clixmods.livinghorizon;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * No level is asked whether it has a chunk: the client's says yes to every one, and a chunk it does
 * not hold then reads as air. Its chunk source knows ({@code level.getChunkSource().hasChunk}).
 */
class ClientChunksTest {
    private static final Path SOURCES = Path.of("..", "..", "src", "main", "java");
    /** {@code level.hasChunk(}, {@code current.hasChunkAt(}...: on anything but a chunk source. */
    private static final Pattern CALL = Pattern.compile("(\\w+(?:\\(\\))?)\\s*\\.\\s*(hasChunk(?:At|sAt)?)\\s*\\(");

    @Test
    void chunksAreAskedOfTheirSource() throws IOException {
        List<Path> files;
        try (Stream<Path> walk = Files.walk(SOURCES)) {
            files = walk.filter(p -> p.toString().endsWith(".java")).toList();
        }
        assertTrue(files.size() > 50, "sources not found in " + SOURCES.toAbsolutePath());
        List<String> found = new ArrayList<>();
        for (Path file : files) {
            Matcher m = CALL.matcher(Files.readString(file));
            while (m.find()) {
                boolean source = m.group(1).equals("getChunkSource()") || m.group(1).equals("source");
                if (!source || !m.group(2).equals("hasChunk")) found.add(file.getFileName() + ": " + m.group());
            }
        }
        assertTrue(found.isEmpty(), "Ask the chunk source instead: " + found);
    }
}
