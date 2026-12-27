package fr.clixmods.livinghorizon.compat.terrain;

import fr.clixmods.livinghorizon.compat.Links;
import fr.clixmods.livinghorizon.compat.terrain.depth.DepthMerge;
import fr.clixmods.livinghorizon.compat.terrain.depth.GpuDepth;
import fr.clixmods.livinghorizon.compat.terrain.mod.DistantHorizonsTerrain;
import fr.clixmods.livinghorizon.compat.terrain.mod.EcstaticTerrain;
import fr.clixmods.livinghorizon.compat.terrain.mod.FarViewTerrain;
import fr.clixmods.livinghorizon.compat.terrain.mod.FarfieldTerrain;
import fr.clixmods.livinghorizon.compat.terrain.mod.LodistanceTerrain;
import fr.clixmods.livinghorizon.compat.terrain.mod.VoxyTerrain;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorldSource;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The far-terrain mods Living Horizon knows, in order: where several are installed, the first
 * whose {@link DepthMerge} is usable is merged, and the first that answers gives its fog and
 * world. Supporting a new one is an adapter class and a line in {@link All#LIST}; what the rest of
 * the mod asks of the list goes through the methods here, which ask each capability.
 */
public final class FarTerrainMods {
    private FarTerrainMods() {
    }

    /** Made on first use, on the client only: a dedicated server never loads an adapter. */
    private static final class All {
        static final FarTerrainMod[] LIST = {new VoxyTerrain(), new DistantHorizonsTerrain(), new LodistanceTerrain(),
                new FarfieldTerrain(), new FarViewTerrain(), new EcstaticTerrain()};
        static final String NONE = none(LIST);
    }

    /** Every adapter, in order. The array is shared: never written to. */
    static FarTerrainMod[] all() {
        return All.LIST;
    }

    /** The first usable adapter of the list, or null. */
    public static @Nullable FarTerrainMod first() {
        return first(All.LIST);
    }

    /** Why none of the list is usable: the first that says why, or that none is. */
    public static String whyNone() {
        return whyNone(All.LIST, All.NONE);
    }

    /** Whether one of the list fades its terrain over the game's picture this frame. */
    public static boolean anyFades() {
        return fading(All.LIST) != null;
    }

    /** What the fade of this frame takes for sky ({@link FarTerrainFade#empty}). */
    public static float fadeEmpty() {
        FarTerrainFade fade = fading(All.LIST);
        return fade == null ? FarTerrainFade.gameSky() : fade.empty();
    }

    static @Nullable FarTerrainFade fading(FarTerrainMod[] mods) {
        for (FarTerrainMod mod : mods) {
            FarTerrainFade fade = mod.fade();
            if (fade != null && fade.active()) return fade;
        }
        return null;
    }

    /** A hook into a mod's renderer says a fade is about to run: each fade notes it. */
    public static void fadeHooked() {
        for (FarTerrainMod mod : All.LIST) {
            FarTerrainFade fade = mod.fade();
            if (fade != null) fade.hooked();
        }
    }

    /** Whether one of the list has worked with its depth this session. */
    public static boolean anyStarted() {
        for (FarTerrainMod mod : All.LIST) {
            DepthMerge depth = mod.depth();
            if (depth != null && depth.started()) return true;
        }
        return false;
    }

    /** The first depth of the list the game's own GPU device can read this frame, or null. */
    public static @Nullable GpuDepth gpuReady() {
        for (FarTerrainMod mod : All.LIST) {
            DepthMerge depth = mod.depth();
            GpuDepth gpu = depth == null ? null : depth.gpu();
            if (gpu != null && gpu.ready()) return gpu;
        }
        return null;
    }

    /** A hook into a mod's renderer says it is about to draw its terrain; {@code chosen} the merge of this frame. */
    public static void beforeTerrain(@Nullable FarTerrainMod chosen) {
        for (FarTerrainMod mod : All.LIST) {
            DepthMerge depth = mod.depth();
            if (depth != null) depth.beforeTerrain(mod == chosen);
        }
    }

    /** The game's depth texture was made again: each merge forgets what it noted of it. */
    public static void depthChanged() {
        for (FarTerrainMod mod : All.LIST) {
            DepthMerge depth = mod.depth();
            if (depth != null) depth.depthChanged();
        }
    }

    /** Compiles each merge's own programs, for the game tests. */
    public static void compile() {
        for (FarTerrainMod mod : All.LIST) {
            DepthMerge depth = mod.depth();
            if (depth != null) depth.compile();
        }
    }

    /**
     * The world readers of the mods installed, in the list's order, found once: no mod comes or goes
     * while the game runs, and asking the loader about each was a cost for every mob, every frame.
     */
    private static final class Installed {
        static final FarWorldSource[] SOURCES = installed(All.LIST);
    }

    /** The reader of each installed mod's world, in the list's order. The array is shared: never written to. */
    public static FarWorldSource[] sources() {
        return Installed.SOURCES;
    }

    /** Whether one of the list is installed, usable or not. */
    public static boolean anyInstalled() {
        return Installed.SOURCES.length > 0;
    }

    /** Each adapter's line for {@code /livinghorizon lod}, in the list's order. */
    public static List<Links.Report> reports() {
        List<Links.Report> reports = new ArrayList<>(All.LIST.length);
        for (FarTerrainMod mod : All.LIST) reports.add(new Links.Report(mod.name(), mod.status()));
        return reports;
    }

    // --- Without the game, for the tests -------------------------------------------------------

    public static @Nullable FarTerrainMod first(FarTerrainMod[] mods) {
        for (FarTerrainMod mod : mods) {
            DepthMerge depth = mod.depth();
            if (depth != null && depth.usable()) return mod;
        }
        return null;
    }

    static FarWorldSource[] installed(FarTerrainMod[] mods) {
        List<FarWorldSource> sources = new ArrayList<>();
        for (FarTerrainMod mod : mods) {
            FarWorldSource source = mod.source();
            if (source.loaded()) sources.add(source);
        }
        return sources.toArray(new FarWorldSource[0]);
    }

    public static String whyNone(FarTerrainMod[] mods, String none) {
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
            if (mod.depth() != null) names.add(mod.name());
        }
        if (names.isEmpty()) return "no far terrain mod is usable";
        if (names.size() == 1) return names.get(0) + " is not usable";
        return "neither " + String.join(", ", names.subList(0, names.size() - 1)) + " nor "
                + names.get(names.size() - 1) + " is usable";
    }
}
