package fr.clixmods.livinghorizon.render.impostor;

// GPU buffers of the game's device, from 1.21.5; before, the views are read back into the CPU's memory.
//? if >=1.21.5 {
import com.mojang.blaze3d.buffers.GpuBuffer;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * The read-back buffers a backend made and the game has not closed yet, for the video memory they
 * take ({@link BakeBackend#memory}). Each is noted as it is made and left out once closed, however
 * many times: a batch abandoned is closed twice, and one may be left open after an error. On the
 * render thread, where the buffers are made, closed and counted.
 */
final class LiveBuffers {
    private final Set<GpuBuffer> buffers = Collections.newSetFromMap(new IdentityHashMap<>());

    /** {@code buffer}, noted; those closed meanwhile dropped, or they would pile up while nothing counts them. */
    <B extends GpuBuffer> B add(B buffer) {
        buffers.removeIf(GpuBuffer::isClosed);
        buffers.add(buffer);
        return buffer;
    }

    /** Bytes the buffers not closed yet take. */
    long bytes() {
        buffers.removeIf(GpuBuffer::isClosed);
        long bytes = 0;
        for (GpuBuffer buffer : buffers) bytes += buffer.size();
        return bytes;
    }
}
//?}
