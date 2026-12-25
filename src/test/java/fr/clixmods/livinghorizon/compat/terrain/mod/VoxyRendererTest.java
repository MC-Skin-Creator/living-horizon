package fr.clixmods.livinghorizon.compat.terrain.mod;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Voxy's renderer and world, as each of its versions hands them over. A Voxy whose renderer is not found has
 * no world to read, and every distant mob was hidden there with Only Over Terrain (0.1 to 0.2.6).
 */
class VoxyRendererTest {
    public static final class World {
    }

    /** From 0.2.4: the world has a getter, and there is a viewport to ask for. */
    public static class Renderer {
        final World world = new World();

        public World getEngine() {
            return world;
        }

        public Object getViewport() {
            return null;
        }
    }

    /** From 0.2.7 (renamed in 0.2.17, the same method). */
    public interface Holder {
        Renderer NOW = new Renderer();

        static Renderer getNullable() {
            return NOW;
        }
    }

    /** 0.2.4 to 0.2.6: only the level renderer gives it. */
    public interface EarlyHolder {
        Renderer getVoxyRenderSystem();
    }

    /** 0.2.0 to 0.2.2: no viewport, and the world in a field alone. */
    public static class FirstRenderer {
        private final World worldIn = new World();
    }

    public interface FirstHolder {
        FirstRenderer getVoxyRenderSystem();
    }

    /** 0.1. */
    public static class Core {
        final World world = new World();

        public World getWorldEngine() {
            return world;
        }
    }

    public interface CoreHolder {
        Core getVoxelCore();
    }

    public interface Unknown {
        Renderer somethingElse();
    }

    @Test
    void asksItsStaticMethodFrom027() throws Throwable {
        VoxyRenderer found = VoxyRenderer.of(Holder.class, () -> {
            throw new AssertionError("the level renderer is not asked");
        });
        assertSame(Holder.NOW, found.renderer());
        assertSame(Holder.NOW.world, found.world(found.renderer()));
        assertSame(World.class, found.worldType);
        assertFalse(VoxyLink.drawsWithoutPipeline(found));
    }

    @Test
    void asksTheLevelRendererBefore027() throws Throwable {
        Renderer renderer = new Renderer();
        EarlyHolder level = () -> renderer;
        VoxyRenderer found = VoxyRenderer.of(EarlyHolder.class, () -> level);
        assertSame(renderer, found.renderer());
        assertSame(renderer.world, found.world(renderer));
        assertFalse(VoxyLink.drawsWithoutPipeline(found), "0.2.4 has its pipelines");
    }

    @Test
    void readsTheWorldFieldOfTheFirst02() throws Throwable {
        FirstRenderer renderer = new FirstRenderer();
        FirstHolder level = () -> renderer;
        VoxyRenderer found = VoxyRenderer.of(FirstHolder.class, () -> level);
        assertSame(renderer.worldIn, found.world(found.renderer()));
        assertTrue(VoxyLink.drawsWithoutPipeline(found));
    }

    @Test
    void findsTheCoreOf01() throws Throwable {
        Core core = new Core();
        CoreHolder level = () -> core;
        VoxyRenderer found = VoxyRenderer.of(CoreHolder.class, () -> level);
        assertSame(core.world, found.world(found.renderer()));
        assertTrue(VoxyLink.drawsWithoutPipeline(found));
    }

    @Test
    void hasNoRendererWhileVoxyDrawsNothing() throws Throwable {
        EarlyHolder level = () -> null;
        assertNull(VoxyRenderer.of(EarlyHolder.class, () -> level).renderer());
    }

    @Test
    void saysAnUnknownHolderIsUnknown() {
        assertThrows(NoSuchMethodException.class, () -> VoxyRenderer.of(Unknown.class, () -> null));
    }

    /** A newer Voxy that renames its viewport is one the mod does not know, never an old one that needs nothing. */
    public static class RenamedRenderer {
        public World getEngine() {
            return null;
        }
    }

    public interface RenamedHolder {
        static RenamedRenderer getNullable() {
            return null;
        }
    }

    @Test
    void neverTakesANewerVoxyForAnOldOne() throws Throwable {
        assertFalse(VoxyLink.drawsWithoutPipeline(VoxyRenderer.of(RenamedHolder.class, () -> null)));
    }
}
