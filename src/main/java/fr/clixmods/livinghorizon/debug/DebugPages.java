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
     */
    public record Readings(String version, String tickMillis, String extractMillis, int drawn, int skipped,
                           int remembered, int chosen, int built, int waiting, int sent, int[] marks,
                           String depthState, boolean merged, int threads, int pending, int columns,
                           boolean occlusion, int hidden, String queries, String reach, int depthView,
                           boolean[] options, List<ProfileLines.Cost> costs, double allocatedKilobytes) {
    }

    private DebugPages() {
    }

    /** The colour of a cost: grey when fine, yellow when slow, red when very slow ({@link ProfileLines#severity}). */
    static int severityColor(int severity) {
        return severity == 2 ? OFF : severity == 1 ? SLOW : GREY;
    }

    /** The F3 screen's lines, as the panel showed them before it had pages: the costs are added by the caller. */
    static List<Row> f3(Lang lang, Readings r) {
        List<Row> rows = new ArrayList<>();
        rows.add(Row.of(lang.get(KEY + "hud.title") + " v" + r.version(), WHITE));
        rows.addAll(state(lang, r, true));
        rows.add(Row.of(lang.get(KEY + "hud.opts"), GREY));
        for (int i = 0; i < OPTIONS.length; i++) {
            rows.add(Row.of("  " + option(lang, r, i), r.options()[i] ? ON : OFF));
        }
        if (r.depthView() != 0) rows.add(depthView(lang, r));
        return rows;
    }

    /** Cost and mobs, the marks (as lines when {@code marksAsLines}), far terrain and occlusion. */
    private static List<Row> state(Lang lang, Readings r, boolean marksAsLines) {
        List<Row> rows = new ArrayList<>();
        rows.add(Row.of(lang.get(KEY + "hud.cost", r.tickMillis(), r.extractMillis(), r.drawn(), r.skipped()), GREY));
        rows.add(Row.of(lang.get(KEY + "hud.mobs", r.remembered(), r.chosen(), r.built(), r.waiting(), r.sent()), GREY));
        if (marksAsLines) {
            for (Mark mark : Mark.values()) rows.add(Row.of(markLabel(lang, mark) + " : " + r.marks()[mark.ordinal()], mark.color));
        }
        rows.addAll(terrain(lang, r));
        return rows;
    }

    private static List<Row> terrain(Lang lang, Readings r) {
        List<Row> rows = new ArrayList<>();
        rows.add(Row.of(lang.get(KEY + "hud.depth", r.depthState(), lang.get(r.merged() ? KEY + "yes" : KEY + "no")), GREY));
        rows.add(Row.of(lang.get(KEY + "hud.reads", r.threads(), r.pending(), r.columns()), GREY));
        if (r.occlusion()) {
            rows.add(Row.of(lang.get(KEY + "hud.hidden", r.hidden()), GREY));
            rows.add(Row.of(lang.get(KEY + "hud.queries", r.queries()), GREY));
        }
        rows.add(Row.of(lang.get(KEY + "hud.reach", r.reach()), GREY));
        return rows;
    }

    private static Row depthView(Lang lang, Readings r) {
        return Row.of(lang.get(KEY + "hud.view", lang.get(KEY + "depth." + r.depthView())), GREY);
    }

    private static String markLabel(Lang lang, Mark mark) {
        return "■ " + lang.get(KEY + "mark." + mark.name().toLowerCase(Locale.ROOT));
    }

    private static String option(Lang lang, Readings r, int i) {
        return (r.options()[i] ? "✔ " : "✘ ") + lang.get(KEY + "opt." + OPTIONS[i]);
    }

    /**
     * The whole panel.
     *
     * @param graph  the frames to draw, or null
     * @param keys   the names of the keys that turn the pages back and forth and freeze the panel
     * @param now    when the spikes' ages are counted from: the moment it was frozen, if it is
     * @param frozen whether the panel is frozen
     */
    public static Panel panel(Lang lang, Readings r, FrameHistory.Summary summary, List<FrameHistory.Spike> spikes,
                              FrameHistory.@Nullable Graph graph, String[] keys, long now, boolean frozen) {
        List<Row> header = List.of(new Row(new String[]{lang.get(KEY + "panel.fps", summary.fps()),
                lang.get(KEY + "panel.frame", Profile.millis(summary.averageNanos())),
                lang.get(KEY + "panel.slow", Profile.millis(summary.slowNanos())),
                lang.get(KEY + "panel.worst", FrameHistory.WORST_SECONDS, Profile.millis(summary.worstNanos()))},
                new int[]{summary.fps() >= 60 ? ON : summary.fps() >= 30 ? SLOW : OFF, WHITE, GREY, GREY}));
        List<Panel.Page> pages = List.of(
                new Panel.Page(lang.get(KEY + "panel.page.overview"), overview(lang, r)),
                new Panel.Page(lang.get(KEY + "panel.page.costs"), costs(lang, r)),
                new Panel.Page(lang.get(KEY + "panel.page.spikes"), spikes(lang, summary, spikes, now)),
                new Panel.Page(lang.get(KEY + "panel.page.options"), options(lang, r)));
        return new Panel(lang.get(KEY + "hud.title") + " v" + r.version(), frozen ? lang.get(KEY + "panel.frozen") : null,
                header, graph, lang.get(KEY + "panel.hint", keys[0], keys[1], keys[2]), pages);
    }

    private static List<Block> overview(Lang lang, Readings r) {
        List<Block> blocks = new ArrayList<>();
        blocks.add(Block.flowing(null, state(lang, r, false)));
        List<Row> marks = new ArrayList<>();
        Mark[] all = Mark.values();
        for (int i = 0; i < all.length; i += 2) {
            Mark a = all[i];
            if (i + 1 < all.length) {
                Mark b = all[i + 1];
                marks.add(new Row(new String[]{markLabel(lang, a), String.valueOf(r.marks()[a.ordinal()]),
                        markLabel(lang, b), String.valueOf(r.marks()[b.ordinal()])}, new int[]{a.color, a.color, b.color, b.color}));
            } else {
                marks.add(new Row(new String[]{markLabel(lang, a), String.valueOf(r.marks()[a.ordinal()])}, new int[]{a.color, a.color}));
            }
        }
        blocks.add(Block.table(null, marks, false, true, false, true));
        if (r.depthView() != 0) blocks.add(Block.flowing(null, List.of(depthView(lang, r))));
        return blocks;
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

    private static List<Block> options(Lang lang, Readings r) {
        List<Row> rows = new ArrayList<>();
        int half = (OPTIONS.length + 1) / 2;
        for (int i = 0; i < half; i++) {
            int j = i + half;
            rows.add(j < OPTIONS.length
                    ? new Row(new String[]{option(lang, r, i), option(lang, r, j)},
                    new int[]{r.options()[i] ? ON : OFF, r.options()[j] ? ON : OFF})
                    : Row.of(option(lang, r, i), r.options()[i] ? ON : OFF));
        }
        return List.of(Block.table(null, rows, false, false));
    }
}
