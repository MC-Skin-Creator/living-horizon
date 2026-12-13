package fr.clixmods.livinghorizon.render.impostor;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.lwjgl.system.MemoryUtil;

import java.nio.FloatBuffer;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The second half of the views the picture thread draws of a figure with glowing parts: its glow layer. */
class BakeThreadGlowTest {
    private static final int COLUMNS = 8, RENDER = 64;

    /** Where view {@code view} is drawn, as the backends place it. */
    private static Matrix4f cell(int view) {
        return new Matrix4f().translation(view % COLUMNS * RENDER, view / COLUMNS * RENDER, 0f);
    }

    @Test
    void onlyEyesAndEmissiveTexturesGlow() {
        assertTrue(BakeThread.Adapter.EYES.glows());
        assertTrue(BakeThread.Adapter.EMISSIVE.glows());
        for (BakeThread.Adapter other : List.of(BakeThread.Adapter.SOLID, BakeThread.Adapter.TRANSLUCENT,
                BakeThread.Adapter.GLOW, BakeThread.Adapter.SKIPPED)) {
            assertFalse(other.glows(), other.name());
        }
    }

    @Test
    void theGlowViewsTakeTheCellsAfterTheOthers() {
        // 25 views of a 5x5 grid do not fill their last row: the glow layer's go on in it.
        for (int views : new int[]{8, 25, 64}) {
            Matrix4f[] moves = new Matrix4f[views];
            for (int view = 0; view < views; view++) moves[view] = cell(view);
            Matrix4f[] both = BakeThread.withGlow(moves, COLUMNS, RENDER);
            assertEquals(2 * views, both.length);
            for (int view = 0; view < both.length; view++) {
                assertEquals(cell(view).transformPosition(new Vector3f()), both[view].transformPosition(new Vector3f()), "view " + view);
            }
        }
    }

    @Test
    void whatDoesNotGlowIsBlackInTheGlowViews() {
        assertEquals(1f, red(BakeThread.Adapter.SOLID, 0));
        assertEquals(0f, red(BakeThread.Adapter.SOLID, 1));
        assertEquals(1f, red(BakeThread.Adapter.EYES, 0));
        assertEquals(1f, red(BakeThread.Adapter.EYES, 1));
    }

    /** How red a white quad's first vertex is in the figure's only view (0) or in its glow layer (1). */
    private static float red(BakeThread.Adapter adapter, int view) {
        BakeReplay.Mesh mesh = new BakeReplay.Mesh(null);
        for (int i = 0; i < 4; i++) mesh.next();
        BakeThread.Job job = new BakeThread.Job(List.of(), List.of(), new Matrix4f[]{new Matrix4f(), new Matrix4f()}, 1, RENDER, RENDER, RENDER,
                COLUMNS, false, new Vector3f(), new Vector3f(), null);
        FloatBuffer data = BakeThread.vertices(new BakeThread.Piece(mesh, 1L, adapter), job);
        try {
            int first = view * 6 * BakeThread.FLOATS;
            assertEquals(1f, data.get(first + 8), "its alpha stays, to hide what is behind it");
            return data.get(first + 5);
        } finally {
            MemoryUtil.memFree(data);
        }
    }
}
