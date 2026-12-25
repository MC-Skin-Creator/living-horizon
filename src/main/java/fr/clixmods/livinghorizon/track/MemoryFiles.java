package fr.clixmods.livinghorizon.track;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Where this client keeps what it remembers of each server, under the folder of the mod's
 * settings: one file or folder per server and kind, named after the server ({@link RestingPlayers#safe}).
 * Asks the game nothing.
 */
final class MemoryFiles {
    private static final Logger LOGGER = LoggerFactory.getLogger("Living Horizon");
    /** The files kept per server: who rests where, the mobs, the easter eggs' calendar. */
    private static final List<String> FILES = List.of("resting", "mobs", "calendar");
    /** The folders kept per server: the guessed mobs, the chunks known to hold far terrain. */
    private static final List<String> FOLDERS = List.of("foreseen", "ground");

    private MemoryFiles() {
    }

    /**
     * Hands what was kept under {@code from} over to {@code to}, wherever {@code to} has none of
     * its own yet. Before the servers named their worlds, a client kept everything a proxy's
     * servers showed it under the proxy's address; the first world named there takes it, the
     * others start afresh. Moved, never copied, so that it is taken once.
     */
    static void adopt(Path root, String from, String to) {
        String source = RestingPlayers.safe(from), target = RestingPlayers.safe(to);
        if (source.equals(target)) return;
        for (String kind : FILES) move(root.resolve(kind), source + ".json", target + ".json");
        for (String kind : FOLDERS) move(root.resolve(kind), source, target);
    }

    private static void move(Path folder, String source, String target) {
        Path from = folder.resolve(source), to = folder.resolve(target);
        if (!Files.exists(from) || Files.exists(to)) return;
        try {
            Files.move(from, to);
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not keep {} for {}", from, to.getFileName(), e);
        }
    }
}
