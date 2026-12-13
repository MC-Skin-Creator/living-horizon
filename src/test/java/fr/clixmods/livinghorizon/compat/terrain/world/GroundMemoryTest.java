package fr.clixmods.livinghorizon.compat.terrain.world;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The file of the chunks found with far terrain: read back as written, and another layout left out. */
class GroundMemoryTest {
    @Test
    void readsBackTheChunksItWrote() throws IOException {
        long[] chunks = {0L, (long) -5 << 32 | (12 & 0xFFFFFFFFL), (long) 30000 << 32 | (-29999 & 0xFFFFFFFFL)};
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        GroundMemory.write(out, chunks);
        Set<Long> read = new HashSet<>();
        GroundMemory.read(new ByteArrayInputStream(out.toByteArray()), read::add);
        assertEquals(Set.of(chunks[0], chunks[1], chunks[2]), read);
    }

    @Test
    void leavesAnotherLayoutOut() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (var gzip = new java.util.zip.GZIPOutputStream(out); var data = new java.io.DataOutputStream(gzip)) {
            data.writeInt(0x12345678);
            data.writeInt(1);
            data.writeInt(1);
            data.writeLong(42);
        }
        Set<Long> read = new HashSet<>();
        GroundMemory.read(new ByteArrayInputStream(out.toByteArray()), read::add);
        assertTrue(read.isEmpty());
    }
}
