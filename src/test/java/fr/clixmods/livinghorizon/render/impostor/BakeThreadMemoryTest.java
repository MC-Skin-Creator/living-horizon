package fr.clixmods.livinghorizon.render.impostor;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The memory the pictures drawn with Vulkan are read back from: cached where the graphics card has some. */
class BakeThreadMemoryTest {
    /** Vulkan's bits. */
    private static final int LOCAL = 1, VISIBLE = 2, COHERENT = 4, CACHED = 8, HOST = VISIBLE | COHERENT;
    /** As NVIDIA's driver lists them: the slow one to read first. */
    private static final int[] NVIDIA = {0, LOCAL, HOST, HOST | CACHED, LOCAL | HOST};

    @Test
    void picturesAreReadBackFromCachedMemory() {
        assertEquals(3, BakeThread.memoryType(NVIDIA, ~0, HOST, CACHED));
    }

    @Test
    void withoutCachedMemoryTheFirstThatWillDo() {
        assertEquals(2, BakeThread.memoryType(NVIDIA, ~(1 << 3), HOST, CACHED));
        assertEquals(1, BakeThread.memoryType(new int[]{LOCAL, HOST}, ~0, HOST, CACHED));
        assertEquals(2, BakeThread.memoryType(NVIDIA, ~0, HOST, 0), "written only: as before");
    }

    @Test
    void noneThatWillDo() {
        assertEquals(-1, BakeThread.memoryType(NVIDIA, 1 << 1, HOST, CACHED));
    }
}
