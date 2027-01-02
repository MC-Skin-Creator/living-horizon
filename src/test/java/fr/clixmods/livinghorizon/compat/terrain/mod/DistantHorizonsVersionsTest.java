package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.compat.InstalledMod;
import fr.clixmods.livinghorizon.compat.ModVersion;
import fr.clixmods.livinghorizon.compat.VersionTable;
import fr.clixmods.livinghorizon.compat.terrain.FarTerrainFade;
import fr.clixmods.livinghorizon.render.DepthFar;
import it.unimi.dsi.fastutil.bytes.ByteArrayList;
import org.junit.jupiter.api.Test;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Distant Horizons of each generation, played by stand-ins with what that generation has: each is read its
 * own way, and a newer way never reaches an older version. {@link DistantHorizonsJarsTest} does the same
 * with the real jars.
 */
class DistantHorizonsVersionsTest {
    private static final String API = DistantHorizonsLink.API, CORE = DistantHorizonsLink.CORE;

    // --- Its classes, as each version has them -------------------------------------------------------

    public static final class Result {
        public final boolean success;
        public final Object payload;
        public final String message = "";

        Result(boolean success, Object payload) {
            this.success = success;
            this.payload = payload;
        }
    }

    public static final class Delayed {
    }

    public interface Proxy23 {
        default Result getDhDepthTextureId() {
            return new Result(true, 23);
        }

        default float getNearClipPlaneDistanceInBlocks(float partialTick) {
            return 1;
        }
    }

    public interface Unsafe {
        Object getWrappedMcObject();
    }

    public interface Proxy33 extends Proxy23 {
        default Result getDhDepthTextureGlId() {
            return new Result(false, null);
        }

        default Result getDhDepthTextureBlazeWrapper() {
            return new Result(true, (Unsafe) () -> new Object[]{"texture", "view", "sampler"});
        }
    }

    public enum Range {NEG_ONE_TO_POS_ONE, ZERO_TO_POS_ONE}

    public enum Direction {
        FORWARD(1), REVERSED(0);
        public final float farDepth;

        Direction(float farDepth) {
            this.farDepth = farDepth;
        }
    }

    public interface Proxy332 extends Proxy33 {
        default Range getDepthRange() {
            return Range.ZERO_TO_POS_ONE;
        }

        default Direction getDepthDirection() {
            return Direction.REVERSED;
        }
    }

    /** Its renderer's definition, from 3.1 to 3.3.1. */
    public abstract static class Definition {
        public abstract Direction getRenderDepth();
    }

    public static final class Reversed extends Definition {
        @Override
        public Direction getRenderDepth() {
            return Direction.REVERSED;
        }
    }

    public static final class Util30 {
        public static float getFarClipPlaneDistanceInBlocks() {
            return 4000;
        }
    }

    public static final class Util31 {
        private static Definition RENDER_API_DEF = null;

        public static float getFarClipPlaneDistanceInBlocks() {
            return 4000;
        }
    }

    public static final class Held {
        public final Object texture = "older texture";
    }

    public static final class Renderer30 {
        public static final Renderer30 INSTANCE = new Renderer30();
        public Held dhDepthTextureWrapper = new Held();
    }

    /** OpenGL's usual projection, near 1 and far 3, row by row. */
    public static final class Matrix {
        public float m22 = -2, m23 = -3, m32 = -1;

        public float[] getValuesAsArray() {
            return new float[]{1, 0, 0, 0, 0, 1, 0, 0, 0, 0, m22, m23, 0, 0, m32, 0};
        }
    }

    public static final class Param {
        public Matrix dhProjectionMatrix = new Matrix();
    }

    public static final class ClientApi30 {
    }

    public static final class ClientApi31 {
        private static Param RENDER_PARAMS = null;
    }

    public interface Block23 {
        default boolean isSolid() {
            return false;
        }

        default boolean isLiquid() {
            return true;
        }
    }

    public interface Block302 extends Block23 {
        default int getOpacity() {
            return 0;
        }
    }

    public interface Cache {
    }

    public interface Repo23 {
    }

    public interface Repo24 {
        default Cache createSoftCache() {
            return new Cache() {
            };
        }
    }

    /** Its database: a 64-block section with its first column alone, under a coarser one that is whole. */
    public static final class Database {
        public Long getTimestampForPos(long section) {
            return section >> 48 <= 7 ? 1L : null;
        }

        public void getColumnGenerationStepForPos(long section, ByteArrayList steps) {
            long detail = section >> 48;
            for (int i = 0; detail <= 7 && i < 64 * 64; i++) steps.add((byte) (detail == 7 || i == 0 ? 1 : 0));
        }
    }

    public static final class Section {
        public static long encode(byte detail, int x, int z) {
            return (long) detail << 48 | (x & 0xFFFFFFL) << 24 | z & 0xFFFFFFL;
        }
    }

    public interface Wrapper {
    }

    /** Its provider of data, whose sections go up to a detail of 15 before 3.3, of 14 before 3.5.0. */
    public static final class Provider24 {
        public static final byte ROOT_SECTION_DETAIL_LEVEL = 15;
        public final Database repo = new Database();
    }

    public static final class Provider33 {
        public static final byte ROOT_SECTION_DETAIL_LEVEL = 14;
        public final Database repo = new Database();
    }

    public static final class Provider350 {
        public static final byte ROOT_SECTION_DETAIL_LEVEL = 26;
        public final Database repo = new Database();
    }

    public interface Level {
        Wrapper getLevelWrapper();
    }

    public record Level24(Wrapper getLevelWrapper, Provider24 getFullDataProvider) implements Level {
    }

    public record Level33(Wrapper getLevelWrapper, Provider33 getFullDataProvider) implements Level {
    }

    public record Level350(Wrapper getLevelWrapper, Provider350 getFullDataProvider) implements Level {
    }

    public interface World {
        Iterable<?> getAllLoadedLevels();
    }

    public static final class SharedApi {
        static World world;

        public static World getAbstractDhWorld() {
            return world;
        }
    }

    // --- The generations ----------------------------------------------------------------------------

    /** What a version has: each generation that changed something adds to or replaces the one before. */
    private static InstalledMod version(String version) throws ReflectiveOperationException {
        ModVersion number = ModVersion.parse(version);
        Map<String, Class<?>> classes = new HashMap<>();
        classes.put(API + "DhApi$Delayed", Delayed.class);
        classes.put(API + "objects.DhApiResult", Result.class);
        classes.put(API + "objects.math.DhApiMat4f", Matrix.class);
        classes.put(API + "methods.events.sharedParameterObjects.DhApiRenderParam", Param.class);
        classes.put(API + "interfaces.IDhApiUnsafeWrapper", Unsafe.class);
        classes.put(API + "interfaces.data.IDhApiTerrainDataCache", Cache.class);
        put(classes, number, "0", API + "interfaces.render.IDhApiRenderProxy", Proxy23.class);
        put(classes, number, "0", CORE + "util.RenderUtil", Util30.class);
        put(classes, number, "0", CORE + "api.internal.ClientApi", ClientApi30.class);
        put(classes, number, "0", API + "interfaces.block.IDhApiBlockStateWrapper", Block23.class);
        put(classes, number, "0", API + "interfaces.data.IDhApiTerrainDataRepo", Repo23.class);
        put(classes, number, "2.4", API + "interfaces.data.IDhApiTerrainDataRepo", Repo24.class);
        // Its build for 26.1: those for the older games have no such class before 3.3.
        put(classes, number, "3.0", "com.seibel.distanthorizons.common.render.blaze.BlazeDhMetaRenderer", Renderer30.class);
        put(classes, number, "3.0.2", API + "interfaces.block.IDhApiBlockStateWrapper", Block302.class);
        put(classes, number, "3.1", CORE + "util.RenderUtil", Util31.class);
        put(classes, number, "3.1", CORE + "api.internal.ClientApi", ClientApi31.class);
        put(classes, number, "3.1", CORE + "wrapperInterfaces.render.AbstractDhRenderApiDefinition", Definition.class);
        put(classes, number, "3.3", API + "interfaces.render.IDhApiRenderProxy", Proxy33.class);
        put(classes, number, "3.3.2", API + "interfaces.render.IDhApiRenderProxy", Proxy332.class);
        put(classes, number, "3.3.2", API + "enums.config.EDhApiDepthDirection", Direction.class);
        classes.put(CORE + "api.internal.SharedApi", SharedApi.class);
        classes.put(CORE + "world.IDhWorld", World.class);
        classes.put(CORE + "world.AbstractDhWorld", World.class);
        classes.put(CORE + "wrapperInterfaces.world.ILevelWrapper", Wrapper.class);
        classes.put(CORE + "pos.DhSectionPos", Section.class);
        classes.put(CORE + "sql.repo.FullDataSourceV2Repo", Database.class);
        put(classes, number, "2.4", CORE + "level.IDhLevel", Level24.class);
        put(classes, number, "2.4", CORE + "file.fullDatafile.V2.FullDataSourceProviderV2", Provider24.class);
        put(classes, number, "3.3", CORE + "level.IDhLevel", Level33.class);
        put(classes, number, "3.3", CORE + "file.fullDatafile.V2.FullDataSourceProviderV2", Provider33.class);
        put(classes, number, "3.5", CORE + "level.IDhLevel", Level350.class);
        put(classes, number, "3.5", CORE + "file.fullDatafile.V2.FullDataSourceProviderV2", Provider350.class);
        InstalledMod mod = new InstalledMod("Distant Horizons", number, name -> {
            Class<?> type = classes.get(name);
            if (type == null) throw new ClassNotFoundException(name);
            return type;
        });
        DistantHorizonsLink.link(mod);
        return mod;
    }

    private static void put(Map<String, Class<?>> classes, ModVersion version, String from, String name, Class<?> type) {
        if (version.compareTo(ModVersion.parse(from)) >= 0) classes.put(name, type);
    }

    private static final Proxy23 OLD = new Proxy23() {
    };
    private static final Proxy33 NEW = new Proxy33() {
    };
    private static final Proxy332 NEWEST = new Proxy332() {
    };

    private static <T> void readAs(VersionTable<T> table, String versions, String... each) throws ReflectiveOperationException {
        for (String version : each) {
            VersionTable.Chosen<T> chosen = table.choose(version(version));
            assertEquals(versions, chosen.versions(), chosen.part() + " of " + version);
            assertNull(chosen.renamed(), version);
        }
    }

    @Test
    void readsEachPartAsItsVersionHasIt() throws ReflectiveOperationException {
        readAs(DistantHorizonsTexture.VERSIONS, "before 3.0", "2.3.6", "2.4.5");
        readAs(DistantHorizonsTexture.VERSIONS, "from 3.0, before 3.3", "3.0.0", "3.1.2", "3.2.0");
        readAs(DistantHorizonsTexture.VERSIONS, "from 3.3", "3.3.0", "3.4.1", "3.5.0");
        readAs(DistantHorizonsLayout.VERSIONS, "before 3.1", "2.3.6", "3.0.3");
        readAs(DistantHorizonsLayout.VERSIONS, "from 3.1, before 3.3.2", "3.1.0", "3.2.0", "3.3.1");
        readAs(DistantHorizonsLayout.VERSIONS, "from 3.3.2", "3.3.2", "3.5.0");
        readAs(DistantHorizonsProjection.VERSIONS, "before 3.1", "2.3.6", "3.0.3");
        readAs(DistantHorizonsProjection.VERSIONS, "from 3.1", "3.1.0", "3.5.0");
        readAs(DistantHorizonsWorld.Opacity.VERSIONS, "before 3.0.2", "2.3.6", "3.0.1");
        readAs(DistantHorizonsWorld.Opacity.VERSIONS, "from 3.0.2", "3.0.2", "3.5.0");
        readAs(DistantHorizonsWorld.Caches.VERSIONS, "before 2.4", "2.3.6");
        readAs(DistantHorizonsWorld.Caches.VERSIONS, "from 2.4", "2.4.0", "3.5.0");
        readAs(DistantHorizonsSections.VERSIONS, "from 2.4, before 3.5.0", "2.4.0", "3.2.0", "3.3.0", "3.4.1");
        readAs(DistantHorizonsSections.VERSIONS, "from 3.5.0", "3.5.0", "3.6.1");
        assertThrows(ReflectiveOperationException.class, () -> DistantHorizonsSections.VERSIONS.choose(version("2.3.6")));
    }

    @Test
    void findsItsDepthTexture() throws Throwable {
        DistantHorizonsTexture gl = DistantHorizonsTexture.VERSIONS.choose(version("2.4.5")).reading();
        assertEquals(23, gl.openGl(OLD));
        assertNull(gl.blaze(OLD));
        assertFalse(gl.givesViews());

        DistantHorizonsTexture fields = DistantHorizonsTexture.VERSIONS.choose(version("3.1.0")).reading();
        assertEquals(23, fields.openGl(OLD));
        assertEquals("older texture", fields.blaze(OLD));
        assertNull(fields.view(OLD));

        DistantHorizonsTexture api = DistantHorizonsTexture.VERSIONS.choose(version("3.5.0")).reading();
        assertEquals(0, api.openGl(NEWEST), "it draws through Blaze3D");
        assertEquals("texture", api.blaze(NEWEST));
        assertEquals("view", api.view(NEWEST));
        assertTrue(api.givesViews());
    }

    @Test
    void knowsWhichEndOfItsDepthIsFar() throws Throwable {
        DistantHorizonsLayout usual = DistantHorizonsLayout.VERSIONS.choose(version("3.0.3")).reading();
        assertEquals(1f, usual.nothing(OLD));
        assertEquals(!DepthFar.REVERSED, usual.signed(OLD));

        DistantHorizonsLayout definition = DistantHorizonsLayout.VERSIONS.choose(version("3.2.0")).reading();
        Util31.RENDER_API_DEF = null;
        assertEquals(1f, definition.nothing(NEW), "not drawing yet");
        Util31.RENDER_API_DEF = new Reversed();
        assertEquals(0f, definition.nothing(NEW));
        assertEquals(!DepthFar.REVERSED, definition.signed(NEW), "the range is the game's: nothing says it");

        DistantHorizonsLayout api = DistantHorizonsLayout.VERSIONS.choose(version("3.5.0")).reading();
        assertEquals(0f, api.nothing(NEWEST));
        assertFalse(api.signed(NEWEST));
    }

    /** What its fade leaves alone, the figures being given it: 3.3.0 and 3.3.1 read the game's depth as their own, reversed. */
    @Test
    void knowsWhatItsFadeTakesForSky() throws Throwable {
        float game = DepthFar.REVERSED ? 0 : 1;
        Util31.RENDER_API_DEF = new Reversed();
        assertEquals(1f, DistantHorizonsLayout.VERSIONS.choose(version("3.0.3")).reading().sky(OLD));
        float misread = DistantHorizonsLayout.VERSIONS.choose(version("3.3.1")).reading().sky(NEW);
        assertEquals(0f, misread);
        assertEquals(!DepthFar.REVERSED, FarTerrainFade.misreads(misread));
        assertFalse(FarTerrainFade.misreads(game));
        assertEquals(game, DistantHorizonsLayout.VERSIONS.choose(version("3.3.2")).reading().sky(NEWEST), "it asks the game's layout");
        assertEquals(game, DistantHorizonsLayout.VERSIONS.choose(version("3.5.0")).reading().sky(NEWEST));
    }

    @Test
    void readsTheProjectionOfItsLastRender() throws Throwable {
        DistantHorizonsProjection last = DistantHorizonsProjection.VERSIONS.choose(version("3.1.0")).reading();
        ClientApi31.RENDER_PARAMS = null;
        assertNull(last.read(NEW, false, true));
        assertEquals("Distant Horizons has not drawn yet", last.notYet());
        ClientApi31.RENDER_PARAMS = new Param();
        DistantHorizonsProjection.Terms terms = last.read(NEW, false, true);
        assertNotNull(terms);
        assertEquals(-2, terms.a());
        assertEquals(-3, terms.b());
        assertNotNull(terms.inverse());
        // The same projection again: from what was kept, never the same object.
        assertEquals(terms.inverse(), last.read(NEW, false, true).inverse());
        assertFalse(terms.inverse() == last.read(NEW, false, true).inverse());
    }

    @Test
    void knowsWhatStopsTheEye() throws Throwable {
        Block302 glass = new Block302() {
        };
        assertTrue(DistantHorizonsWorld.Opacity.VERSIONS.choose(version("3.0.1")).reading().stops(glass), "a liquid, and no opacity yet");
        assertFalse(DistantHorizonsWorld.Opacity.VERSIONS.choose(version("3.0.2")).reading().stops(glass), "seen through");
    }

    @Test
    void makesACacheWhereThereIsOne() throws Throwable {
        Repo24 repo = new Repo24() {
        };
        assertNull(DistantHorizonsWorld.Caches.VERSIONS.choose(version("2.3.6")).reading().make(repo));
        assertNotNull(DistantHorizonsWorld.Caches.VERSIONS.choose(version("2.4.0")).reading().make(repo));
    }

    /** Whether a chunk in the hole of a section, under a coarser one, holds terrain: only where that version draws it there. */
    private static boolean fillsHoles(String version, Object level, Wrapper wrapper) throws Throwable {
        SharedApi.world = () -> List.of(level);
        DistantHorizonsSections sections = DistantHorizonsSections.VERSIONS.choose(version(version)).reading();
        MethodHandle same = MethodHandles.identity(Object.class);
        DistantHorizonsSections.Kept kept = new DistantHorizonsSections.Kept();
        assertEquals(true, sections.holds(kept, wrapper, same, 0, 0), "the chunk it generated, in " + version);
        return Boolean.TRUE.equals(sections.holds(kept, wrapper, same, 2, 3));
    }

    @Test
    void fillsTheHolesOnlyWhereThatVersionDrawsThem() throws Throwable {
        Wrapper wrapper = new Wrapper() {
        };
        assertFalse(fillsHoles("2.4.5", new Level24(wrapper, new Provider24()), wrapper));
        assertFalse(fillsHoles("3.2.0", new Level24(wrapper, new Provider24()), wrapper));
        assertFalse(fillsHoles("3.4.1", new Level33(wrapper, new Provider33()), wrapper));
        assertTrue(fillsHoles("3.5.0", new Level350(wrapper, new Provider350()), wrapper));
    }

    @Test
    void saysANewVersionThatChangedAgain() throws ReflectiveOperationException {
        // A 3.6 that would keep its sections as 3.4.1 did: read so, and said.
        InstalledMod older = version("3.4.1");
        InstalledMod changed = new InstalledMod("Distant Horizons", ModVersion.parse("3.6.0"), older.classes());
        VersionTable.Chosen<DistantHorizonsSections> chosen = DistantHorizonsSections.VERSIONS.choose(changed);
        assertEquals("from 2.4, before 3.5.0", chosen.versions());
        assertNotNull(chosen.renamed());
    }
}
