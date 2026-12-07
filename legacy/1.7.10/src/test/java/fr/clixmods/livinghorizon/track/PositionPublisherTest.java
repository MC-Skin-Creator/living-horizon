package fr.clixmods.livinghorizon.track;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The players who logged off are kept in the world's file, and a file that does not read is set aside. */
class PositionPublisherTest {
    @Test
    void readsThePlayersWhoLoggedOff(@TempDir File world) throws Exception {
        PositionsMessage.Player alex = new PositionsMessage.Player("Alex", 100, 64, -20, 45f, Dimensions.id(0), false,
                false, null, null, null, 1234L, false);
        Files.write(new File(world, PositionPublisher.FILE).toPath(),
                PositionsMessage.saved(Arrays.asList(alex), Arrays.<PositionsMessage.Mob>asList()));
        PositionPublisher publisher = new PositionPublisher();
        publisher.start(world);
        assertEquals(Arrays.asList(alex), publisher.offline());
    }

    @Test
    void setsADamagedFileAside(@TempDir File world) throws Exception {
        Files.write(new File(world, PositionPublisher.FILE).toPath(), new byte[]{0, 0, 0, 9, 0, 0, 0, 9});
        PositionPublisher publisher = new PositionPublisher();
        publisher.start(world);
        assertTrue(publisher.offline().isEmpty());
        assertTrue(new File(world, PositionPublisher.FILE + ".bad").isFile());
    }

    @Test
    void namesTheGameDimensionsAsTheNewerVersionsDo() {
        assertEquals("minecraft:overworld", Dimensions.id(0));
        assertEquals("minecraft:the_nether", Dimensions.id(-1));
        assertEquals("minecraft:the_end", Dimensions.id(1));
        assertEquals("livinghorizon:dimension_7", Dimensions.id(7));
    }
}
