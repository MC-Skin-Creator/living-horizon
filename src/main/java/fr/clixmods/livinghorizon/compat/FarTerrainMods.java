package fr.clixmods.livinghorizon.compat;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The far-terrain mods Living Horizon knows, in order: where several are installed, the first
 * {@link FarTerrainMod#usable() usable} one is merged, and its fog and world read. Supporting a
 * new one is an adapter class and a line in {@link All#LIST}.
 */
final class FarTerrainMods {
    private FarTerrainMods() {
    }

    /** Made on first use, on the client only: a dedicated server never loads an adapter. */
    private static final class All {
        static final FarTerrainMod[] LIST = {new VoxyTerrain(), new DhTerrain(), new LodistanceTerrain(),
                new FarViewTerrain(), new EcstaticTerrain()};
        static final String NONE = none(LIST);
    }

    /** Every adapter, in order. The array is shared: never written to. */
    static FarTerrainMod[] all() {
        return All.LIST;
    }

    /** The first usable adapter of the list, or null. */
    static @Nullable FarTerrainMod first() {
        return first(All.LIST);
    }

    /** Why none of the list is usable: the first that says why, or that none is. */
    static String whyNone() {
        return whyNone(All.LIST, All.NONE);
    }

    /** Whether one of the list fades its terrain over the game's picture this frame. */
    static boolean anyFades() {
        for (FarTerrainMod mod : All.LIST) {
            if (mod.fades()) return true;
        }
        return false;
    }

    /** Whether one of the list has worked with its depth this session. */
    static boolean anyStarted() {
        for (FarTerrainMod mod : All.LIST) {
            if (mod.started()) return true;
        }
        return false;
    }

    /** The reader of each adapter's world, in the list's order. */
    static LodSource[] sources() {
        LodSource[] sources = new LodSource[All.LIST.length];
        for (int i = 0; i < sources.length; i++) sources[i] = All.LIST[i].source();
        return sources;
    }

    /** Each adapter's line for {@code /livinghorizon lod}, in the list's order. */
    static List<Links.Report> reports() {
        List<Links.Report> reports = new ArrayList<>(All.LIST.length);
        for (FarTerrainMod mod : All.LIST) reports.add(new Links.Report(mod.name(), mod.status()));
        return reports;
    }

    // --- Without the game, for the tests -------------------------------------------------------

    static @Nullable FarTerrainMod first(FarTerrainMod[] mods) {
        for (FarTerrainMod mod : mods) {
            if (mod.merges() && mod.usable()) return mod;
        }
        return null;
    }

    static String whyNone(FarTerrainMod[] mods, String none) {
        for (FarTerrainMod mod : mods) {
            String why = mod.whyNot();
            if (why != null) return why;
        }
        return none;
    }

    /** "neither A, B nor C is usable", from the names of those of the list that merge. */
    static String none(FarTerrainMod[] mods) {
        List<String> names = new ArrayList<>();
        for (FarTerrainMod mod : mods) {
            if (mod.merges()) names.add(mod.name());
        }
        if (names.isEmpty()) return "no far terrain mod is usable";
        if (names.size() == 1) return names.get(0) + " is not usable";
        return "neither " + String.join(", ", names.subList(0, names.size() - 1)) + " nor "
                + names.get(names.size() - 1) + " is usable";
    }
}
