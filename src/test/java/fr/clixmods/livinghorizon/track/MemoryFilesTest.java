package fr.clixmods.livinghorizon.track;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MemoryFilesTest {
    @TempDir
    Path root;

    /** What a proxy's address kept goes to the first world named there, once; the next one starts afresh. */
    @Test
    void theFirstWorldNamedTakesWhatItsAddressKept() throws IOException {
        Files.createDirectories(root.resolve("mobs"));
        Files.createDirectories(root.resolve("foreseen").resolve("play.example.net"));
        Files.writeString(root.resolve("mobs").resolve("play.example.net.json"), "cows");
        Files.writeString(root.resolve("foreseen").resolve("play.example.net").resolve("0.bin"), "guessed");

        MemoryFiles.adopt(root, "play.example.net", "play.example.net~lobby");

        assertEquals("cows", Files.readString(root.resolve("mobs").resolve("play.example.net_lobby.json")));
        assertEquals("guessed", Files.readString(root.resolve("foreseen").resolve("play.example.net_lobby").resolve("0.bin")));
        assertFalse(Files.exists(root.resolve("mobs").resolve("play.example.net.json")));

        MemoryFiles.adopt(root, "play.example.net", "play.example.net~survival");
        assertFalse(Files.exists(root.resolve("mobs").resolve("play.example.net_survival.json")));
    }

    /** A world that has its own memory already keeps it. */
    @Test
    void aWorldKeepsItsOwnMemory() throws IOException {
        Files.createDirectories(root.resolve("resting"));
        Files.writeString(root.resolve("resting").resolve("host.json"), "old");
        Files.writeString(root.resolve("resting").resolve("host_a.json"), "own");

        MemoryFiles.adopt(root, "host", "host~a");

        assertEquals("own", Files.readString(root.resolve("resting").resolve("host_a.json")));
        assertTrue(Files.exists(root.resolve("resting").resolve("host.json")));
    }
}
