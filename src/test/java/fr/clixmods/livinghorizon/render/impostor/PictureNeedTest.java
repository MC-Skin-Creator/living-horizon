package fr.clixmods.livinghorizon.render.impostor;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.GameBoot;
import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.render.CardMemory.Budget;
import fr.clixmods.livinghorizon.render.impostor.PictureNeed.Kind;
import fr.clixmods.livinghorizon.render.impostor.PictureNeed.Looks;
import fr.clixmods.livinghorizon.render.impostor.PictureNeed.Measured;
import fr.clixmods.livinghorizon.render.impostor.PictureNeed.Met;
import fr.clixmods.livinghorizon.render.impostor.PictureNeed.Settings;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the settings are expected to make the simplified images take, for a made-up crowd. */
class PictureNeedTest {
    private static final long MB = 1L << 20, ROW = 172 << 10;
    private static final Met CROWD = met(true, false);

    private static final Budget PLENTY = new Budget(3008, 1504);

    @BeforeAll
    static void boot() {
        GameBoot.start();
    }

    private static Met met(boolean shader, boolean packMaps) {
        return new Met(Map.of(Kind.MOB, new Looks(200, 80, 10), Kind.ENTITY, new Looks(20, 0, 0), Kind.PLAYER, new Looks(30, 0, 0)),
                new Measured(0.5, 0.25, 0.1), new Measured(0.6, 0, 0), shader, true, packMaps, ROW, 2 * ROW);
    }

    private static long bytes(Met met, Consumer<Settings> change) {
        Settings settings = new Settings(new FarConfig(), PLENTY);
        settings.automatic = false;
        settings.mobMegabytes = settings.playerMegabytes = 4096;
        change.accept(settings);
        return PictureNeed.bytes(met, settings);
    }

    @Test
    void everySettingThatWeighsMovesIt() {
        long usual = bytes(CROWD, s -> {});
        assertTrue(bytes(CROWD, s -> s.grid = 16) > 3 * usual, "a grid twice as fine takes about four times as much");
        assertTrue(bytes(CROWD, s -> s.grid = 4) < usual / 2);
        assertTrue(bytes(CROWD, s -> s.animation = false) < usual);
        assertTrue(bytes(CROWD, s -> s.postures = false) < usual);
        assertTrue(bytes(CROWD, s -> s.normals = false) < usual);
        assertTrue(bytes(CROWD, s -> s.mode(Kind.ENTITY, Simplification.OFF)) < usual);
        assertTrue(bytes(CROWD, s -> s.mode(Kind.MOB, Simplification.CLASSIC)) < bytes(CROWD, s -> s.mode(Kind.MOB, Simplification.OCTAHEDRAL)));
        assertEquals(0, bytes(CROWD, s -> {
            for (Kind kind : Kind.values()) s.mode(kind, Simplification.OFF);
        }));
    }

    @Test
    void shaderLightingWeighsUnderAPackThatReadsNormalMapsOnly() {
        Consumer<Settings> classic = s -> s.mode(Kind.MOB, Simplification.CLASSIC), flat = classic.andThen(s -> s.shading = false);
        assertEquals(bytes(CROWD, classic), bytes(CROWD, flat));
        assertTrue(bytes(met(true, true), classic) > bytes(met(true, true), flat));
    }

    @Test
    void neverPastWhatTheMemorySettingsAllow() {
        assertEquals((64 + 32) * MB, bytes(CROWD, s -> {
            s.mobMegabytes = 64;
            s.playerMegabytes = 32;
            s.grid = 16;
        }));
        Settings none = new Settings(new FarConfig(), PLENTY).mode(Kind.PLAYER, Simplification.OFF);
        assertEquals(0, none.limit(true));
        assertEquals(PLENTY.mobs() * MB, none.limit(false), "left to the mod");
        none.automatic = false;
        assertEquals(1024 * MB, none.limit(false), "the player's own number");
    }

    @Test
    void countsWholePagesAsTheyAreOpened() {
        Met one = new Met(Map.of(Kind.MOB, new Looks(1, 0, 0)), Measured.USUAL, Measured.USUAL, true, true, false, ROW, 2 * ROW);
        assertEquals(SheetAllocator.FIRST_TILES * ROW, bytes(one, s -> {}));
    }

    @Test
    void saysNothingBeforeAnyLookIsMet() {
        assertEquals(-1, bytes(new Met(Map.of(), Measured.USUAL, Measured.USUAL, true, true, false, ROW, 2 * ROW), s -> {}));
    }

    /** A look counts once, whichever of its pictures are there. */
    @Test
    void findsTheFigureAnyPictureIsOf() {
        ImpostorKey cow = new ImpostorKey("minecraft:cow", 12345);
        ImpostorKey step = ImpostorKey.octahedral(ImpostorKey.frame(cow, 1), 8, true, true);
        assertEquals(new ImpostorKey.Figure(cow, true, false), ImpostorKey.figure(step));
        assertEquals(new ImpostorKey.Figure(cow, false, true), ImpostorKey.figure(ImpostorKey.seenFrom(cow, 2)));
        ImpostorKey player = new ImpostorKey(ImpostorKey.PLAYER, 7);
        assertEquals(player, ImpostorKey.figure(ImpostorKey.octahedral(ImpostorKey.inPosture(player, ImpostorKey.LYING), 8, true, true)).key());
        ImpostorKey.forgetAll();
    }
}
