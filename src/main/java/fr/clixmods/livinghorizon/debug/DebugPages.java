package fr.clixmods.livinghorizon.debug;

import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.debug.DebugMarks.Mark;
import fr.clixmods.livinghorizon.debug.panel.Panel;
import fr.clixmods.livinghorizon.debug.panel.Panel.Block;
import fr.clixmods.livinghorizon.debug.panel.Panel.Row;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The debug panel's pages and the F3 screen's lines, made from numbers read beforehand
 * ({@link Readings}) and a translation: nothing here asks the game, so that a test can build
 * the panel from made-up numbers in every language and lay it out at every screen size.
 */
public final class DebugPages {
    static final int WHITE = 0xFFFFFFFF, GREY = 0xFFAAAAAA, SLOW = 0xFFFFFF55, ON = 0xFF55FF55, OFF = 0xFFFF5555;
    static final String KEY = "livinghorizon.debug.";
    /** The optimisations listed on their page, by the end of their key in {@code livinghorizon.debug.opt.}. */
    public static final String[] OPTIONS = {"view", "tiny", "depth", "lazy", "region", "parallel", "cache", "occluded",
            "queries", "fade", "shadows", "fog", "dhfog", "background", "animation", "freeze"};
    /** The spikes the panel lists at most. */
    public static final int SPIKES_SHOWN = 8;

    /** A translation: the game's {@code I18n.get} in game, the language files in a test. */
    @FunctionalInterface
    public interface Lang {
        String get(String key, Object... args);
    }

    /**
     * What the panel shows besides the frames, read from the game once.
     *
     * @param marks   how many mobs got each {@link Mark} last frame, by its ordinal
     * @param options whether each of {@link #OPTIONS} is on
     * @param liveSide the live texture's side in pixels, 0 without one ({@code LiveTiles})
     * @param liveUsed how many figures have a tile in it
     */
    public record Readings(String version, String tickMillis, String extractMillis, int drawn, int skipped,
                           int remembered, int chosen, int built, int waiting, int sent, int[] marks,
                           String depthState, boolean merged, int threads, int pending, int columns,
                           boolean occlusion, int hidden, String queries, String reach, int depthView,
                           boolean[] options, List<ProfileLines.Cost> costs, double allocatedKilobytes,
                           int liveSide, int liveUsed) {
    }

    private DebugPages() {
    }

    /** The colour of a cost: grey when fine, yellow when slow, red when very slow ({@link ProfileLines#severity}). */
    static int severityColor(int severity) {
        return severity == 2 ? OFF : severity == 1 ? SLOW : GREY;
    }

    /** The mod's entries in the F3 debug options, and the end of each id: {@code livinghorizon:living_horizon_<id>}. */
    public enum F3 {
        MOBS("mobs"), TERRAIN("terrain"), COSTS("costs");

        final String id;

        F3(String id) {
            this.id = id;
        }

        /** The key of its title in {@code lang/}. */
        String titleKey() {
            return "livinghorizon.debug.f3.title." + id;
        }
    }

    /** The pages, in order: the mobs on screen, the far terrain and the optimisations, the costs, the spikes. */
    public static final int MOBS = 0, TERRAIN = 1, COSTS = 2, SPIKES = 3, PAGES = 4;

    /** Whether a page shows what {@link Readings} holds of the mobs and the far terrain: it costs a loop over every copy. */
    public static boolean needsState(int page) {
        return page == MOBS || page == TERRAIN;
    }

    /** Whether a page shows the cost of each section. */
    public static boolean needsCosts(int page) {
        return page == COSTS;
    }

    /** The F3 entry of the mobs on screen: the cost, the mobs, what became of each, two to a line. */
    static List<Row> mobsRows(Lang lang, Readings r) {
        List<Row> rows = new ArrayList<>();
        rows.add(Row.of(lang.get(KEY + "hud.cost", r.tickMillis(), r.extractMillis(), r.drawn(), r.skipped()), GREY));
        rows.add(Row.of(lang.get(KEY + "hud.mobs", r.remembered(), r.chosen(), r.built(), r.waiting(), r.sent()), GREY));
        rows.add(Row.of(live(lang, r.liveSide(), r.liveUsed()), GREY));
        return rows;
    }

    /**
     * The live texture the octahedral pictures are drawn from under a shader pack: its size, the video
     * memory it takes (four bytes a pixel) and how many figures have a tile in it.
     */
    static String live(Lang lang, int side, int used) {
        return side == 0 ? lang.get("livinghorizon.impostors.live.none")
                : lang.get("livinghorizon.impostors.live", side, side, (long) side * side * 4 >> 20, used);
    }

    /** What became of the mobs last frame, two kinds to a row: a label and its count, each in its colour. */
    static List<Row> marks(Lang lang, Readings r) {
        List<Row> rows = new ArrayList<>();
        Mark[] all = Mark.values();
        for (int i = 0; i < all.length; i += 2) {
            Mark a = all[i];
            if (i + 1 < all.length) {
                Mark b = all[i + 1];
                rows.add(new Row(new String[]{markLabel(lang, a), String.valueOf(r.marks()[a.ordinal()]),
                        markLabel(lang, b), String.valueOf(r.marks()[b.ordinal()])}, new int[]{a.color, a.color, b.color, b.color}));
            } else {
                rows.add(new Row(new String[]{markLabel(lang, a), String.valueOf(r.marks()[a.ordinal()])}, new int[]{a.color, a.color}));
            }
        }
        return rows;
    }

    /** The far terrain's depth and reads, the occlusion, how far the server sends mobs, the depth view. */
    static List<Row> terrain(Lang lang, Readings r) {
        List<Row> rows = new ArrayList<>();
        rows.add(Row.of(lang.get(KEY + "hud.depth", r.depthState(), lang.get(r.merged() ? KEY + "yes" : KEY + "no")), GREY));
        rows.add(Row.of(lang.get(KEY + "hud.reads", r.threads(), r.pending(), r.columns()), GREY));
        if (r.occlusion()) {
            rows.add(Row.of(lang.get(KEY + "hud.hidden", r.hidden()), GREY));
            rows.add(Row.of(lang.get(KEY + "hud.queries", r.queries()), GREY));
        }
        rows.add(Row.of(lang.get(KEY + "hud.reach", r.reach()), GREY));
        if (r.depthView() != 0) rows.add(Row.of(lang.get(KEY + "hud.view", lang.get(KEY + "depth." + r.depthView())), GREY));
        return rows;
    }

    /** The optimisations, on in green and off in red, two to a row. */
    static List<Row> options(Lang lang, Readings r) {
        List<Row> rows = new ArrayList<>();
        int half = (OPTIONS.length + 1) / 2;
        for (int i = 0; i < half; i++) {
            int j = i + half;
            rows.add(j < OPTIONS.length
                    ? new Row(new String[]{option(lang, r, i), option(lang, r, j)},
                    new int[]{r.options()[i] ? ON : OFF, r.options()[j] ? ON : OFF})
                    : Row.of(option(lang, r, i), r.options()[i] ? ON : OFF));
        }
        return rows;
    }

    private static String markLabel(Lang lang, Mark mark) {
        return "■ " + lang.get(KEY + "mark." + mark.name().toLowerCase(Locale.ROOT));
    }

    private static String option(Lang lang, Readings r, int i) {
        return (r.options()[i] ? "✔ " : "✘ ") + lang.get(KEY + "opt." + OPTIONS[i]);
    }

    /**
     * The panel, with the blocks of page {@code page} alone: the others are names, laid out only
     * when shown. Built every frame.
     *
     * @param graph  the frames to draw, or null
     * @param keys   the names of the keys that turn the pages back and forth, freeze the panel and reset it
     * @param now    when the spikes' ages are counted from: the moment it was frozen, if it is
     * @param frozen whether the panel is frozen
     */
    public static Panel panel(Lang lang, Readings r, FrameHistory.Summary summary, List<FrameHistory.Spike> spikes,
                              FrameHistory.@Nullable Graph graph, String[] keys, long now, boolean frozen, int page) {
        List<Row> header = List.of(new Row(new String[]{lang.get(KEY + "panel.fps", summary.fps()),
                lang.get(KEY + "panel.frame", Profile.millis(summary.averageNanos())),
                lang.get(KEY + "panel.slow", Profile.millis(summary.slowNanos())),
                lang.get(KEY + "panel.worst", FrameHistory.WORST_SECONDS, Profile.millis(summary.worstNanos()))},
                new int[]{summary.fps() >= 60 ? ON : summary.fps() >= 30 ? SLOW : OFF, WHITE, GREY, GREY}));
        int shown = Math.floorMod(page, PAGES);
        String[] names = {"mobs", "terrain", "costs", "spikes"};
        List<Panel.Page> pages = new ArrayList<>(PAGES);
        for (int i = 0; i < PAGES; i++) {
            List<Block> blocks = i != shown ? List.of() : switch (i) {
                case MOBS -> List.of(Block.flowing(null, mobsRows(lang, r)), Block.table(null, marks(lang, r), false, true, false, true));
                case TERRAIN -> List.of(Block.flowing(null, terrain(lang, r)),
                        Block.table(lang.get(KEY + "hud.opts"), options(lang, r), false, false));
                case COSTS -> costs(lang, r);
                default -> spikes(lang, summary, spikes, now);
            };
            pages.add(new Panel.Page(lang.get(KEY + "panel.page." + names[i]), blocks));
        }
        return new Panel(lang.get(KEY + "hud.title") + " v" + r.version(), frozen ? lang.get(KEY + "panel.frozen") : null,
                header, graph, lang.get(KEY + "panel.hint", keys[0], keys[1], keys[2], keys[3]), pages);
    }

    private static List<Block> costs(Lang lang, Readings r) {
        List<Row> rows = new ArrayList<>();
        rows.add(Row.cells(WHITE, "", lang.get(KEY + "panel.col.last"), lang.get(KEY + "panel.col.average"),
                lang.get(KEY + "panel.col.worst"), lang.get(KEY + "panel.col.gpu"), lang.get(KEY + "panel.col.gpuWorst"), ""));
        for (ProfileLines.Cost cost : r.costs()) {
            int color = severityColor(cost.severity());
            List<String> notes = new ArrayList<>();
            if (cost.perFrame() >= 0) notes.add("×" + cost.perFrame());
            if (cost.idleSeconds() >= 0) notes.add(lang.get(KEY + "panel.idle", cost.idleSeconds()));
            if (cost.bytes() >= 0) notes.add(lang.get(KEY + "panel.kb", String.format(Locale.ROOT, "%.1f", cost.bytes() / 1024.0)));
            rows.add(Row.cells(color, lang.get(cost.section().langKey()), Profile.millis(cost.last()),
                    Profile.millis(cost.average()), Profile.millis(cost.worst()),
                    cost.gpuShown() ? Profile.millis(cost.gpuLast()) : "", cost.gpuShown() ? Profile.millis(cost.gpuWorst()) : "",
                    String.join(" ", notes)));
        }
        List<Block> blocks = new ArrayList<>();
        blocks.add(Block.table(null, rows, false, true, true, true, true, true, false));
        if (r.allocatedKilobytes() >= 0) {
            blocks.add(Block.flowing(null, List.of(Row.of(lang.get(KEY + "hud.alloc",
                    String.format(Locale.ROOT, "%.1f", r.allocatedKilobytes())), GREY))));
        }
        return blocks;
    }

    private static List<Block> spikes(Lang lang, FrameHistory.Summary summary, List<FrameHistory.Spike> spikes, long now) {
        List<Block> blocks = new ArrayList<>();
        blocks.add(Block.flowing(null, List.of(
                Row.of(lang.get(KEY + "panel.spikeRule", Profile.millis(summary.usualNanos())), GREY),
                Row.of(lang.get(KEY + "panel.legend"), GREY))));
        if (spikes.isEmpty()) {
            blocks.add(Block.flowing(null, List.of(Row.of(lang.get(KEY + "panel.noSpike", FrameHistory.SPIKE_KEEP_NANOS / 1_000_000_000L), ON))));
            return blocks;
        }
        List<Row> rows = new ArrayList<>();
        rows.add(Row.cells(WHITE, lang.get(KEY + "panel.col.ago"), lang.get(KEY + "panel.col.frame"),
                lang.get(KEY + "panel.col.section"), ""));
        Profile.Section[] sections = Profile.Section.values();
        for (FrameHistory.Spike spike : spikes.subList(0, Math.min(SPIKES_SHOWN, spikes.size()))) {
            String ago = String.format(Locale.ROOT, "%.1f s", Math.max(0, now - spike.at()) / 1e9);
            String frame = Profile.millis(spike.frameNanos());
            if (spike.sections().length == 0) {
                rows.add(new Row(new String[]{ago, frame, lang.get(KEY + "panel.notMod"), ""}, new int[]{GREY, OFF, GREY, GREY}));
                continue;
            }
            for (int i = 0; i < spike.sections().length; i++) {
                long nanos = spike.sectionNanos()[i];
                int color = severityColor(ProfileLines.severity(nanos));
                rows.add(new Row(new String[]{i == 0 ? ago : "", i == 0 ? frame : "",
                        lang.get(sections[spike.sections()[i]].langKey()), Profile.millis(nanos)},
                        new int[]{GREY, OFF, color, color}));
            }
        }
        blocks.add(Block.table(null, rows, true, true, false, true));
        return blocks;
    }
}
