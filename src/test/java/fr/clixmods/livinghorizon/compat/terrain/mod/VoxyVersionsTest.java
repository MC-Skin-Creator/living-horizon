package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.compat.InstalledMod;
import fr.clixmods.livinghorizon.compat.ModVersion;
import fr.clixmods.livinghorizon.compat.VersionTable;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Voxy of each generation, played by stand-ins with what that generation has: each is read its own way, and a
 * newer way never reaches an older version. {@link VoxyJarsTest} does the same with the real jars.
 */
class VoxyVersionsTest {
    private static final String CORE = VoxyLink.CORE, WORLD = "me.cortex.voxy.common.world.";
    private static final Object THE_GAMES = new Object();

    // --- Its classes, as each version has them -------------------------------------------------------

    public static class BiomeEntry {
        public final String biome = "minecraft:plains";
    }

    /** 0.1: nothing of the opacity. */
    public static class Mapper01 {
        public static boolean isAir(long id) {
            return id == 0;
        }

        public static int getBiomeId(long id) {
            return (int) (id >> 8);
        }

        public static int getBlockId(long id) {
            return (int) id & 0xFF;
        }

        public BiomeEntry[] getBiomeEntries() {
            return new BiomeEntry[]{new BiomeEntry()};
        }

        public Object getBlockStateFromBlockId(int id) {
            return null;
        }
    }

    public static class Mapper02 extends Mapper01 {
        public int getBlockStateOpacity(long id) {
            return id == 2 ? 15 : 0;
        }
    }

    public static class Section01 {
        long[] data = {1};
        int released;

        public int release() {
            return ++released;
        }
    }

    /** From 0.2.0: handed over, and not what the field holds, to tell the two apart. */
    public static class Section02 {
        long[] data = {-1};
        final long[] voxels = {1};

        public long[] _unsafeGetRawDataArray() {
            return voxels;
        }

        public int release() {
            return 0;
        }
    }

    public static class World01 {
        public Section01 acquireIfExists(int level, int x, int y, int z) {
            return x == 0 ? new Section01() : null;
        }

        public Mapper01 getMapper() {
            return new Mapper01();
        }
    }

    public static class World02 {
        boolean live = true;

        public Section02 acquireIfExists(int level, int x, int y, int z) {
            return level == 0 && x == 0 ? new Section02() : null;
        }

        public Mapper02 getMapper() {
            return new Mapper02();
        }

        public boolean isLive() {
            return live;
        }
    }

    public static class Core01 {
        final World01 world = new World01();

        public World01 getWorldEngine() {
            return world;
        }
    }

    public interface CoreHolder {
        Core01 getVoxelCore();
    }

    /** 0.2.0 to 0.2.2: no pipeline nor viewport, and the world in a field alone. */
    public static class Renderer020 {
        private final World02 worldIn = new World02();
    }

    public interface Holder020 {
        Renderer020 getVoxyRenderSystem();
    }

    public static class Viewport {
        public Matrix4f vanillaProjection = new Matrix4f().scale(2), modelView = new Matrix4f().scale(3), projection = new Matrix4f().scale(4);
        public int width = 640, height = 360;
    }

    public static class FullscreenBlit {
    }

    public static class GlTexture {
        public final int id;

        GlTexture(int id) {
            this.id = id;
        }
    }

    public static class DepthFramebuffer {
        final int id;

        DepthFramebuffer(int id) {
            this.id = id;
        }

        public GlTexture getDepthTex() {
            return id == 0 ? null : new GlTexture(id);
        }
    }

    public static class Pipeline024 {
        static int blitted;

        protected static void transformBlitDepth(FullscreenBlit blit, int texture, int target, Viewport viewport, Matrix4f transform) {
            blitted = blit == null ? -1 : texture * 100 + target;
        }
    }

    public static class Properties {
        public boolean isReverseZ() {
            return true;
        }

        public boolean isZero2One() {
            return true;
        }
    }

    public static class Pipeline0215 extends Pipeline024 {
        public final Properties properties = new Properties();

        protected static void transformBlitDepth(FullscreenBlit blit, int texture, int target, Viewport viewport, Matrix4f transform) {
            Pipeline024.transformBlitDepth(blit, texture, target, viewport, transform);
        }
    }

    public static class Data024 {
    }

    public static class Data025 {
        public boolean renderToVanillaDepth, useViewportDims = true;
    }

    public static class Shaders024 extends Pipeline024 {
        private final Data024 data = new Data024();
    }

    public static class Shaders025 extends Pipeline0215 {
        private final Data025 data = new Data025();
        private final FullscreenBlit depthBlit = new FullscreenBlit();
        public final DepthFramebuffer fb = new DepthFramebuffer(7), fbTranslucent = new DepthFramebuffer(8);
    }

    public static class Renderer024 {
        final World02 world = new World02();
        private Pipeline024 pipeline = new Pipeline024();
        private Viewport viewport = new Viewport();

        public World02 getEngine() {
            return world;
        }

        public Viewport getViewport() {
            return viewport;
        }
    }

    public interface Holder024 {
        Renderer024 getVoxyRenderSystem();
    }

    /** From 0.2.7, renamed in 0.2.17. */
    public interface Holder027 {
        Renderer024 NOW = new Renderer024();

        static Renderer024 getNullable() {
            return NOW;
        }

        Renderer024 getVoxyRenderSystem();
    }

    /** 0.1.0 and 0.1.1. */
    public static class Config010 {
        public static Config010 CONFIG = new Config010();
        public boolean enabled = true;
    }

    /** 0.1.2 to 0.1.5: in chunks. */
    public static class Config012 {
        public static Config012 CONFIG = new Config012();
        public boolean enabled = true;
        public int renderDistance = 128;
    }

    public static class Config020 {
        public static Config020 CONFIG = new Config020();
        public boolean enabled = true, enableRendering = true, useEnvironmentalFog, renderVanillaFog;
        public int sectionRenderDistance = 16;
    }

    public static class Config024 {
        public static Config024 CONFIG = new Config024();
        public boolean on = true, enabled = true, enableRendering, useEnvironmentalFog = true, renderVanillaFog;
        public int sectionRenderDistance = 16;

        public boolean isRenderingEnabled() {
            return on;
        }
    }

    public static class Config027 {
        public static Config027 CONFIG = new Config027();
        public boolean on = true, enabled = true, enableRendering = true, useEnvironmentalFog = true;
        /** A fraction of a section from 0.2.11. */
        public float sectionRenderDistance = 1.5f;

        public boolean isRenderingEnabled() {
            return on;
        }
    }

    public enum FogMode {
        FOG(true, false), FADE(false, true), OFF(false, false);

        public final boolean hasFog, hasFade;

        FogMode(boolean hasFog, boolean hasFade) {
            this.hasFog = hasFog;
            this.hasFade = hasFade;
        }
    }

    public static class Config0219 {
        public static Config0219 CONFIG = new Config0219();
        public boolean enabled = true, enableRendering = true;
        public float sectionRenderDistance = 16;
        FogMode mode = FogMode.OFF;

        public boolean isRenderingEnabled() {
            return true;
        }

        public FogMode getFogMode() {
            return mode;
        }
    }

    // --- Its versions --------------------------------------------------------------------------------

    private static InstalledMod version(String number) {
        ModVersion version = ModVersion.parse(number);
        Map<String, Class<?>> classes = new HashMap<>();
        if (before(version, "0.2.0")) {
            classes.put(CORE + "IGetVoxelCore", CoreHolder.class);
            classes.put(WORLD + "WorldEngine", World01.class);
            classes.put(WORLD + "WorldSection", Section01.class);
            classes.put(WORLD + "other.Mapper", Mapper01.class);
        } else {
            classes.put(WORLD + "WorldEngine", World02.class);
            classes.put(WORLD + "WorldSection", Section02.class);
            classes.put(WORLD + "other.Mapper", Mapper02.class);
            classes.put(CORE + (before(version, "0.2.17") ? "IGetVoxyRenderSystem" : "IVoxyRenderSystemHolder"),
                    before(version, "0.2.4") ? Holder020.class : before(version, "0.2.7") ? Holder024.class : Holder027.class);
            classes.put(CORE + "VoxyRenderSystem", before(version, "0.2.4") ? Renderer020.class : Renderer024.class);
        }
        classes.put(WORLD + "other.Mapper$BiomeEntry", BiomeEntry.class);
        if (!before(version, "0.2.4")) {
            classes.put(CORE + "rendering.Viewport", Viewport.class);
            classes.put(CORE + "rendering.post.FullscreenBlit", FullscreenBlit.class);
            classes.put(CORE + "rendering.util.DepthFramebuffer", DepthFramebuffer.class);
            classes.put(CORE + "gl.GlTexture", GlTexture.class);
            classes.put(CORE + "AbstractRenderPipeline", before(version, "0.2.15") ? Pipeline024.class : Pipeline0215.class);
            classes.put(CORE + "IrisVoxyRenderPipeline", before(version, "0.2.5") ? Shaders024.class : Shaders025.class);
            classes.put("me.cortex.voxy.client.iris.IrisVoxyRenderPipelineData", before(version, "0.2.5") ? Data024.class : Data025.class);
        }
        if (!before(version, "0.2.15")) classes.put(CORE + "RenderProperties", Properties.class);
        classes.put("me.cortex.voxy.client.config.VoxyConfig", before(version, "0.1.2") ? Config010.class
                : before(version, "0.2.0") ? Config012.class : before(version, "0.2.4") ? Config020.class
                : before(version, "0.2.7") ? Config024.class : before(version, "0.2.19") ? Config027.class : Config0219.class);
        return of(number, classes);
    }

    private static InstalledMod of(String number, Map<String, Class<?>> classes) {
        return new InstalledMod("Voxy", ModVersion.parse(number), type -> {
            Class<?> found = classes.get(type);
            if (found == null) throw new ClassNotFoundException(type);
            return found;
        });
    }

    private static boolean before(ModVersion version, String other) {
        return version.compareTo(ModVersion.parse(other)) < 0;
    }

    private static <T> T read(VersionTable<T> table, String number, String versions) throws ReflectiveOperationException {
        VersionTable.Chosen<T> chosen = table.choose(version(number));
        assertEquals(versions, chosen.versions(), chosen.part() + " of " + number);
        assertNull(chosen.renamed(), number);
        return chosen.reading();
    }

    // --- Its renderer --------------------------------------------------------------------------------

    @Test
    void asksItsOwnMethodFrom027() throws Throwable {
        for (String[] of : new String[][]{{"0.2.21", "from 0.2.17"}, {"0.2.17", "from 0.2.17"},
                {"0.2.16", "from 0.2.7, before 0.2.17"}, {"0.2.7", "from 0.2.7, before 0.2.17"}}) {
            VoxyRenderer renderer = read(VoxyRenderer.VERSIONS, of[0], of[1]);
            assertSame(Holder027.NOW, renderer.renderer(THE_GAMES), "the level renderer is not asked");
            assertSame(Holder027.NOW.world, renderer.world(Holder027.NOW));
        }
    }

    @Test
    void asksTheLevelRendererBefore027() throws Throwable {
        Renderer024 now = new Renderer024();
        Holder024 level = () -> now;
        for (String number : new String[]{"0.2.6", "0.2.4"}) {
            VoxyRenderer renderer = read(VoxyRenderer.VERSIONS, number, "from 0.2.4, before 0.2.7");
            assertSame(now, renderer.renderer(level));
            assertSame(now.world, renderer.world(now));
            Holder024 idle = () -> null;
            assertNull(renderer.renderer(idle), "it draws nothing yet");
        }
    }

    @Test
    void readsTheWorldFieldOfTheFirst02() throws Throwable {
        Renderer020 now = new Renderer020();
        Holder020 level = () -> now;
        VoxyRenderer renderer = read(VoxyRenderer.VERSIONS, "0.2.2", "from 0.2.0, before 0.2.4");
        assertSame(now, renderer.renderer(level));
        assertSame(now.worldIn, renderer.world(now));
    }

    @Test
    void findsTheCoreOf01() throws Throwable {
        Core01 now = new Core01();
        CoreHolder level = () -> now;
        VoxyRenderer renderer = read(VoxyRenderer.VERSIONS, "0.1.5", "before 0.2.0");
        assertSame(now, renderer.renderer(level));
        assertSame(now.world, renderer.world(now));
    }

    // --- Its depth -----------------------------------------------------------------------------------

    @Test
    void hasNoPipelineBefore024() throws ReflectiveOperationException {
        for (String[] of : new String[][]{{"0.1.0", "before 0.2.0"}, {"0.2.2", "from 0.2.0, before 0.2.4"}}) {
            VoxyPipeline pipeline = read(VoxyPipeline.VERSIONS, of[0], of[1]);
            assertNull(pipeline.of(THE_GAMES));
            assertNull(pipeline.view(THE_GAMES));
            assertThrows(ReflectiveOperationException.class, () -> VoxyShaderPipeline.VERSIONS.choose(version(of[0])));
        }
    }

    @Test
    void readsThePipelineAndTheViewportFrom024() throws ReflectiveOperationException {
        for (String number : new String[]{"0.2.4", "0.2.21"}) {
            VoxyPipeline pipeline = read(VoxyPipeline.VERSIONS, number, "from 0.2.4");
            Renderer024 renderer = new Renderer024();
            assertSame(renderer.pipeline, pipeline.of(renderer));
            assertEquals(new VoxyPipeline.View(renderer.viewport, 640, 360, new Matrix4f().scale(2), new Matrix4f().scale(3),
                    new Matrix4f().scale(4)), pipeline.view(renderer));
            renderer.viewport = null;
            assertNull(pipeline.view(renderer));
        }
    }

    @Test
    void writesItsDepthWhateverThePackSaysIn024() throws ReflectiveOperationException {
        VoxyShaderPipeline shaders = read(VoxyShaderPipeline.VERSIONS, "0.2.4", "from 0.2.4, before 0.2.5");
        Shaders024 pipeline = new Shaders024();
        assertTrue(shaders.is(pipeline));
        assertFalse(shaders.is(new Pipeline024()), "no pack");
        assertFalse(shaders.keepsOwnDepth(pipeline));
        assertFalse(shaders.inACorner(pipeline));
    }

    @Test
    void asksThePackFrom025() throws ReflectiveOperationException {
        for (String number : new String[]{"0.2.5", "0.2.7", "0.2.21"}) {
            VoxyShaderPipeline shaders = read(VoxyShaderPipeline.VERSIONS, number, "from 0.2.5");
            Shaders025 pipeline = new Shaders025();
            assertTrue(shaders.is(pipeline));
            assertFalse(shaders.is(null));
            assertTrue(shaders.keepsOwnDepth(pipeline));
            assertTrue(shaders.inACorner(pipeline));
            pipeline.data.renderToVanillaDepth = true;
            pipeline.data.useViewportDims = false;
            assertFalse(shaders.keepsOwnDepth(pipeline));
            assertFalse(shaders.inACorner(pipeline));
            assertEquals(7, shaders.opaqueDepth(pipeline));
            assertEquals(8, shaders.translucentDepth(pipeline));
            shaders.blitDepth(pipeline, 8, 5, new Viewport(), new Matrix4f());
            assertEquals(805, Pipeline024.blitted);
        }
    }

    @Test
    void readsItsDepthLayoutFrom0215() throws ReflectiveOperationException {
        Shaders025 pipeline = new Shaders025();
        for (String number : new String[]{"0.2.4", "0.2.14"}) {
            assertEquals(new VoxyDepthLayout.Layout(false, false), read(VoxyDepthLayout.VERSIONS, number, "before 0.2.15").of(pipeline));
        }
        for (String number : new String[]{"0.2.15", "0.2.21"}) {
            assertEquals(new VoxyDepthLayout.Layout(true, true), read(VoxyDepthLayout.VERSIONS, number, "from 0.2.15").of(pipeline));
        }
    }

    /** Issue #467: without Iris its shader pipeline's data class does not load. */
    @Test
    void linksWithoutIrisWhenTheShaderPipelineCannotLoad() throws ReflectiveOperationException {
        InstalledMod whole = version("0.2.21");
        VoxyLink.link(new InstalledMod("Voxy", whole.version(), type -> {
            if (type.contains("Iris")) throw new NoClassDefFoundError("net/irisshaders/iris/gl/image/ImageHolder");
            return whole.find(type);
        }));
        assertDoesNotThrow(() -> VoxyDepth.link(false));
        assertNull(VoxyDepth.shaded(new Renderer024()), "without Iris Voxy never draws through a pack");
        assertThrows(ReflectiveOperationException.class, () -> VoxyDepth.link(true));
    }

    // --- Its world -----------------------------------------------------------------------------------

    @Test
    void readsItsSectionsWhereEachVersionKeepsThem() throws Throwable {
        VoxySections now = read(VoxySections.VERSIONS, "0.2.21", "from 0.2.0");
        World02 world = new World02();
        assertTrue(now.live(world));
        world.live = false;
        assertFalse(now.live(world));
        Section02 section = (Section02) now.acquire(world, 0, 1, 2);
        assertSame(section.voxels, now.voxels(section), "handed over, not its field");
        assertNull(now.acquire(world, 1, 1, 2));
        assertTrue(now.opaque(now.types(world), 2));
        assertFalse(now.opaque(now.types(world), 1));

        VoxySections old = read(VoxySections.VERSIONS, "0.1.5", "before 0.2.0");
        World01 first = new World01();
        assertTrue(old.live(first));
        Section01 held = (Section01) old.acquire(first, 0, 1, 2);
        assertSame(held.data, old.voxels(held));
        old.release(held);
        assertEquals(1, held.released);
        assertTrue(old.air(0));
        assertEquals("minecraft:plains", old.biome(old.types(first), 1));
        assertEquals("", old.biome(old.types(first), 5 << 8), "a biome its world does not list");
        read(VoxySections.VERSIONS, "0.2.0", "from 0.2.0");
    }

    // --- Its settings --------------------------------------------------------------------------------

    @Test
    void readsTheDistanceOf01() throws ReflectiveOperationException {
        assertEquals(65536, read(VoxySettings.VERSIONS, "0.1.1", "before 0.1.2").drawn(), "no setting, no limit");
        VoxySettings settings = read(VoxySettings.VERSIONS, "0.1.5", "from 0.1.2, before 0.2.0");
        Config012 config = Config012.CONFIG = new Config012();
        assertEquals(2048, settings.drawn());
        assertEquals(2048 * 0.9, settings.clear(), 1e-6);
        assertTrue(Float.isNaN(settings.fogLimit(192)), "no fog of its own");
        config.renderDistance = -1;
        assertEquals(65536, settings.drawn(), "no limit");
        config.enabled = false;
        assertEquals(0, settings.drawn());
        assertEquals(0, settings.clear());
    }

    @Test
    void readsBothSwitchesOfTheFirst02() throws ReflectiveOperationException {
        VoxySettings settings = read(VoxySettings.VERSIONS, "0.2.2", "from 0.2.0, before 0.2.4");
        Config020 config = Config020.CONFIG = new Config020();
        assertEquals(8192, settings.drawn());
        assertTrue(Float.isNaN(settings.fogLimit(192)));
        config.useEnvironmentalFog = true;
        assertEquals(288, settings.fogLimit(192));
        config.enableRendering = false;
        assertEquals(0, settings.drawn());
    }

    @Test
    void stopsItsFogElsewhereFrom027() throws ReflectiveOperationException {
        Config024.CONFIG = new Config024();
        for (String number : new String[]{"0.2.4", "0.2.6"}) {
            assertEquals(288, read(VoxySettings.VERSIONS, number, "from 0.2.4, before 0.2.7").fogLimit(192), number);
        }
        Config027.CONFIG = new Config027();
        for (String number : new String[]{"0.2.7", "0.2.18"}) {
            VoxySettings settings = read(VoxySettings.VERSIONS, number, "from 0.2.7, before 0.2.19");
            assertEquals(320 * Math.sqrt(3), settings.fogLimit(192), 1e-3);
            assertEquals(512 * Math.sqrt(3), settings.fogLimit(512), 1e-3);
        }
    }

    @Test
    void readsAFractionOfASectionAndItsFog() throws ReflectiveOperationException {
        VoxySettings settings = read(VoxySettings.VERSIONS, "0.2.11", "from 0.2.7, before 0.2.19");
        Config027 config = Config027.CONFIG = new Config027();
        assertEquals(768, settings.drawn());
        assertEquals(384, settings.clear());
        config.on = false;
        assertEquals(0, settings.drawn());
        assertTrue(Float.isNaN(settings.fogLimit(192)));
        Config027.CONFIG = null;
        assertEquals(0, settings.drawn(), "not loaded yet");
        assertTrue(Float.isNaN(settings.fogLimit(192)));
    }

    @Test
    void readsTheFogModeFrom0219() throws ReflectiveOperationException {
        VoxySettings settings = read(VoxySettings.VERSIONS, "0.2.21", "from 0.2.19");
        Config0219 config = Config0219.CONFIG = new Config0219();
        assertEquals(8192 * 0.9, settings.clear(), 1e-6);
        config.mode = FogMode.FADE;
        assertEquals(4096, settings.clear());
        assertTrue(Float.isNaN(settings.fogLimit(192)), "a fade is no fog");
        config.mode = FogMode.FOG;
        assertEquals(4096, settings.clear());
        assertEquals(320 * Math.sqrt(3), settings.fogLimit(192), 1e-3);
    }

    // --- A version not known -------------------------------------------------------------------------

    /** A newer Voxy without what the newest line reads is said, or not read at all: never taken for one of the first. */
    @Test
    void neverTakesANewerVoxyForAnOldOne() throws ReflectiveOperationException {
        InstalledMod known = version("0.2.21");
        String[] renamed = {CORE + "VoxyRenderSystem", CORE + "IrisVoxyRenderPipeline", WORLD + "WorldSection", CORE + "IVoxyRenderSystemHolder"};
        VersionTable<?>[] tables = {VoxyPipeline.VERSIONS, VoxyShaderPipeline.VERSIONS, VoxySections.VERSIONS, VoxyRenderer.VERSIONS};
        for (int i = 0; i < tables.length; i++) {
            String gone = renamed[i];
            VersionTable<?> table = tables[i];
            assertThrows(ReflectiveOperationException.class, () -> table.choose(new InstalledMod("Voxy", ModVersion.parse("0.3.0"), type -> {
                if (type.equals(gone)) throw new ClassNotFoundException(type);
                return known.find(type);
            })), gone);
        }
        // Its sections' field is still there, as in 0.1: that alone does not make it one.
        assertThrows(ReflectiveOperationException.class, () -> VoxySections.VERSIONS.choose(new InstalledMod("Voxy", ModVersion.parse("0.3.0"),
                type -> switch (type) {
                    case WORLD + "WorldSection" -> Section01.class;
                    case WORLD + "WorldEngine" -> World01.class;
                    case WORLD + "other.Mapper" -> Mapper01.class;
                    default -> known.find(type);
                })));
        VersionTable.Chosen<VoxyDepthLayout> layout = VoxyDepthLayout.VERSIONS.choose(new InstalledMod("Voxy", ModVersion.parse("0.3.0"), type -> {
            if (type.equals(CORE + "RenderProperties")) throw new ClassNotFoundException(type);
            return known.find(type);
        }));
        assertNotNull(layout.renamed(), "read as OpenGL's usual one, and said");
    }
}
