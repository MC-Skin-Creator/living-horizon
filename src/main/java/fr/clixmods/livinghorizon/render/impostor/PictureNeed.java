package fr.clixmods.livinghorizon.render.impostor;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.render.CardMemory;

import java.util.EnumMap;
import java.util.Map;

/**
 * How much video memory the simplified images of the looks met so far would take with given
 * settings: what the settings screens show moving as a mode, the grid or the pictured postures
 * change, before anything is baked again. An estimate: how much an octahedral sheet keeps once
 * trimmed and which looks need their normal map apart are read from the sheets there are
 * ({@link Measured}). It asks the game nothing, so that the unit tests run it alone;
 * {@link ImpostorAtlas#met} looks through the sheets.
 */
public final class PictureNeed {
    /** What a figure is, as far as its pictures go: each kind has its mode, the first three share a budget. */
    public enum Kind {
        MOB, ENTITY, BIRD, PLAYER
    }

    /**
     * The looks of one kind met so far, each counted once however many pictures it has.
     *
     * @param all     every look
     * @param walking those of them whose walk was pictured
     * @param flying  those pictured from several heights, which classic pictures need a sheet each for
     */
    public record Looks(int all, int walking, int flying) {
        static final Looks NONE = new Looks(0, 0, 0);
    }

    /**
     * What the sheets of one budget say of how sheets turn out.
     *
     * @param trimmed the share of its rows an octahedral sheet keeps once its frames are trimmed
     * @param apart   the share of the octahedral rows with a normal map apart, for want of a palette
     * @param glowing the share of the rows whose page has a glow layer too
     */
    public record Measured(double trimmed, double apart, double glowing) {
        /** Before any octahedral sheet is there to be measured. */
        static final Measured USUAL = new Measured(0.5, 0, 0);
    }

    /**
     * All that is known of the figures met, and of what this game can do.
     *
     * @param shader   whether the mod's own shader draws the octahedral sheets
     * @param depth    whether normal maps can be made for that shader
     * @param packMaps whether a shader pack that reads normal maps is on
     * @param rowBytes bytes of a tile row of a page, its table included, and {@code pairBytes} with a normal map as large
     */
    public record Met(Map<Kind, Looks> looks, Measured mobs, Measured players, boolean shader, boolean depth, boolean packMaps,
                      long rowBytes, long pairBytes) {
        Looks of(Kind kind) {
            return looks.getOrDefault(kind, Looks.NONE);
        }

        boolean nothing() {
            return looks.values().stream().allMatch(l -> l.all == 0);
        }
    }

    /** The settings that weigh on the pictures' memory, to be changed one by one: for a value not kept yet. */
    public static final class Settings {
        private final Map<Kind, Simplification> modes = new EnumMap<>(Kind.class);
        private final CardMemory.Budget chosenByTheMod;
        /** The two sliders' numbers count only while {@code automatic} is off. */
        public int grid, mobMegabytes, playerMegabytes;
        public boolean automatic, normals, animation, postures, shading;

        /** {@code chosenByTheMod}: what the images may take with {@link FarConfig#impostorMemoryAuto} on. */
        public Settings(FarConfig config, CardMemory.Budget chosenByTheMod) {
            this.chosenByTheMod = chosenByTheMod;
            automatic = config.impostorMemoryAuto;
            modes.put(Kind.MOB, config.impostors);
            modes.put(Kind.ENTITY, config.impostorEntities);
            modes.put(Kind.BIRD, config.birdImpostors() ? config.impostorBirds : Simplification.OFF);
            modes.put(Kind.PLAYER, config.impostorPlayers);
            grid = config.impostorOctaGrid;
            mobMegabytes = config.impostorMobMemory;
            playerMegabytes = config.impostorPlayerMemory;
            normals = config.impostorOctaNormals;
            animation = config.impostorAnimation;
            postures = config.impostorPlayerPostures;
            shading = config.impostorShading;
        }

        public Settings mode(Kind kind, Simplification mode) {
            modes.put(kind, mode);
            return this;
        }

        public CardMemory.Budget budget() {
            return automatic ? chosenByTheMod : new CardMemory.Budget(mobMegabytes, playerMegabytes);
        }

        /** The most bytes the players' images, or the others', may take: none while their modes are all off. */
        public long limit(boolean players) {
            for (Kind kind : Kind.values()) {
                if ((kind == Kind.PLAYER) == players && modes.get(kind).on()) return (long) (players ? budget().players() : budget().mobs()) << 20;
            }
            return 0;
        }
    }

    private PictureNeed() {
    }

    /** Bytes the pages would take for the looks met, within what the settings allow; -1 with none met yet. */
    public static long bytes(Met met, Settings settings) {
        return met.nothing() ? -1 : bytes(met, settings, false) + bytes(met, settings, true);
    }

    private static long bytes(Met met, Settings settings, boolean players) {
        Measured measured = players ? met.players : met.mobs;
        // Rows of colours alone or packed, and rows with a normal map as large beside them.
        double single = 0, twice = 0;
        for (Kind kind : Kind.values()) {
            if ((kind == Kind.PLAYER) != players) continue;
            Simplification mode = settings.modes.get(kind);
            Looks looks = met.of(kind);
            if (!mode.on() || looks.all == 0) continue;
            double sheets = (double) looks.all * (players && settings.postures ? ImpostorKey.PLAYER_POSTURES.length : 1);
            if (settings.animation) sheets += (double) looks.walking * ImpostorWalk.FRAMES;
            boolean packMaps = met.packMaps && settings.shading;
            if (mode.octahedral()) {
                double rows = sheets * Math.max(1, ImpostorViews.tall(settings.grid) * measured.trimmed);
                double apart = !met.shader ? packMaps ? 1 : 0 : settings.normals && met.depth ? measured.apart : 0;
                twice += rows * apart;
                single += rows * (1 - apart);
            } else {
                // Seen from below and above as well, a flying figure has a sheet for each height.
                double rows = sheets + (double) looks.flying * (ImpostorViews.HEIGHTS.length - 1);
                if (packMaps) twice += rows;
                else single += rows;
            }
        }
        double bytes = pages(single) * (double) met.rowBytes + pages(twice) * (double) met.pairBytes
                + (single + twice) * measured.glowing * met.rowBytes;
        return Math.min(settings.limit(players), Math.round(bytes));
    }

    /** Tile rows of the pages opened to hold this many, as {@link SheetAllocator} opens them. */
    private static long pages(double rows) {
        long opened = 0;
        for (int count = 0; opened < rows; count++) opened += SheetAllocator.pageTiles(count);
        return opened;
    }
}
