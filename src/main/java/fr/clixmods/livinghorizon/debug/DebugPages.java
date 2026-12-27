package fr.clixmods.livinghorizon.debug;

import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.debug.DebugMarks.Mark;
import fr.clixmods.livinghorizon.debug.panel.Panel;
import fr.clixmods.livinghorizon.debug.panel.Panel.Block;
import fr.clixmods.livinghorizon.debug.panel.Panel.Row;
import fr.clixmods.livinghorizon.render.CardMemory;
import fr.clixmods.livinghorizon.render.FrameTarget;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.ui.VideoMemoryText;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What the debug panel and the F3 screen say of each {@link DebugTopic}, made from numbers read
 * beforehand ({@link Facts}) and a translation: nothing here asks the game, so that a test can build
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
                           boolean[] options, List<ProfileLines.Cost> costs, double allocatedKilobytes,
                           Pictures pictures, Target target) {
    }

    /**
     * Target FPS: what is asked, what was last judged, how far down (up when negative) the settings are and what they are now.
     *
     * @param wanted    0 when it is off
     * @param elsewhere the target is missed, and not because of the mod
     * @param cost      the milliseconds of each frame the mod takes, negative when not measured, of {@code frame}
     */
    public record Target(int wanted, int fps, int step, boolean elsewhere, int mobs, int distance, int birds,
                         double cost, double frame) {
        static final Target OFF = new Target(0, 0, 0, false, 0, 0, 0, -1, 0);
    }

    /**
     * What is drawn in place of the distant mobs, and what it takes: the last frame's polygons and
     * birds, the simplified images made and waiting, and their video memory.
     *
     * @param birds    whether the mod's birds are on
     * @param simplified whether anything may be drawn as a simplified image
     * @param failed   whether making them failed, for good
     * @param mobLimit what the settings allow the mobs' pages, in bytes; {@code playerLimit} the players'
     * @param liveSide the live texture's side in pixels, 0 without one ({@code LiveTiles})
     * @param liveUsed how many figures have a tile in it
     * @param card     the graphics card's own memory, as far as it says
     * @param forecast what the images take of it, and may take with these settings
     */
    public record Pictures(int polygons, int triangles, int models, int modelPolygons, int impostors,
                           boolean birds, int birdsDrawn, int birdModels, int birdPictures,
                           boolean simplified, boolean failed, int sheets, int waiting,
                           ImpostorAtlas.VideoMemory memory, long mobLimit, long playerLimit,
                           int liveSide, int liveUsed, CardMemory card, CardMemory.Forecast forecast) {
        /** Not read: no page shown needs it. */
        static final Pictures NONE = new Pictures(0, 0, 0, 0, 0, false, 0, 0, 0, false, false, 0, 0,
                new ImpostorAtlas.VideoMemory(0, 0, 0, 0), 0, 0, 0, 0, CardMemory.UNKNOWN, new CardMemory.Forecast(CardMemory.State.UNKNOWN, 0, CardMemory.UNKNOWN_BYTES, 0, 0, false));
    }

    /** All a {@link DebugTopic} may show: the readings, the frames' summary, the worst ones, and when their ages count from. */
    public record Facts(Readings readings, FrameHistory.Summary summary, List<FrameHistory.Spike> spikes, long now) {
    }

    private DebugPages() {
    }

    /** The colour of a cost: grey when fine, yellow when slow, red when very slow ({@link ProfileLines#severity}). */
    static int severityColor(int severity) {
        return severity == 2 ? OFF : severity == 1 ? SLOW : GREY;
    }

    /** What the mobs cost, and how many there are at each step. */
    static List<Row> mobs(Lang lang, Readings r) {
        List<Row> rows = new ArrayList<>();
        rows.add(Row.of(lang.get(KEY + "hud.cost", r.tickMillis(), r.extractMillis(), r.drawn(), r.skipped()), GREY));
        rows.add(Row.of(lang.get(KEY + "hud.mobs", r.remembered(), r.chosen(), r.built(), r.waiting(), r.sent()), GREY));
        Target target = r.target();
        if (target.wanted() > 0) {
            rows.add(Row.of(lang.get(KEY + "hud.targetFps", target.wanted(), target.fps(),
                    target.step() < 0 ? "+" + -target.step() : -target.step(), FrameTarget.STEPS,
                    target.mobs(), target.distance(), target.birds()),
                    target.elsewhere() ? OFF : target.step() > 0 ? SLOW : ON));
            if (target.cost() >= 0) {
                rows.add(Row.of(lang.get("livinghorizon.options.targetFps.cost", Profile.millis(target.cost() * 1e6),
                        Profile.millis(target.frame() * 1e6)), GREY));
            }
        }
        return rows;
    }

    /** What is drawn in the mobs' place: polygons, birds, simplified images, then the video memory. */
    static List<Block> pictures(Lang lang, Pictures p) {
        List<Row> rows = new ArrayList<>();
        rows.add(Row.of(lang.get(KEY + "f3.polygons", p.polygons(), p.triangles(), p.models(), p.modelPolygons(), p.impostors()), GREY));
        if (p.birds()) rows.add(Row.of(lang.get(KEY + "f3.birds", p.birdsDrawn(), p.birdModels(), p.birdPictures()), GREY));
        List<Block> blocks = new ArrayList<>();
        blocks.add(Block.flowing(null, rows));
        if (!p.simplified()) return blocks;
        rows.add(p.failed() ? Row.of(lang.get(KEY + "f3.impostorsFailed"), OFF)
                : Row.of(lang.get(KEY + "f3.impostors", p.sheets(), p.waiting()), GREY));
        ImpostorAtlas.VideoMemory memory = p.memory();
        rows.add(Row.of(lang.get(KEY + "f3.impostorMemory", VideoMemoryText.megabytes(memory.total()), VideoMemoryText.megabytes(memory.mobs()),
                VideoMemoryText.megabytes(p.mobLimit()), VideoMemoryText.megabytes(memory.players()), VideoMemoryText.megabytes(p.playerLimit()),
                VideoMemoryText.megabytes(memory.previews()), VideoMemoryText.megabytes(memory.baking())), GREY));
        rows.add(Row.of(live(lang, p.liveSide(), p.liveUsed()), GREY));
        CardMemory.Forecast forecast = p.forecast();
        int color = VideoMemoryText.colorOf(forecast.state());
        rows.add(Row.of(VideoMemoryText.card(lang, p.card()), color));
        String warning = VideoMemoryText.warning(lang, forecast);
        if (warning != null) rows.add(Row.of(warning, color));
        return blocks;
    }

    /**
     * The live texture the octahedral pictures are drawn from under a shader pack: its size, the video
     * memory it takes (four bytes a pixel) and how many figures have a tile in it.
     */
    public static String live(Lang lang, int side, int used) {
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
     * The panel, with the blocks of {@code shown} alone: the other pages are names, laid out only
     * when shown. Built once a tick.
     *
     * @param graph  the frames to draw, or null
     * @param keys   the names of the keys that turn the pages back and forth, freeze the panel and reset it
     * @param frozen whether the panel is frozen
     */
    public static Panel panel(Lang lang, Facts facts, FrameHistory.@Nullable Graph graph, String[] keys, boolean frozen,
                              DebugTopic shown) {
        FrameHistory.Summary summary = facts.summary();
        List<Row> header = List.of(new Row(new String[]{lang.get(KEY + "panel.fps", summary.fps()),
                lang.get(KEY + "panel.frame", Profile.millis(summary.averageNanos())),
                lang.get(KEY + "panel.slow", Profile.millis(summary.slowNanos())),
                lang.get(KEY + "panel.worst", FrameHistory.WORST_SECONDS, Profile.millis(summary.worstNanos()))},
                new int[]{summary.fps() >= 60 ? ON : summary.fps() >= 30 ? SLOW : OFF, WHITE, GREY, GREY}));
        return new Panel(lang.get(KEY + "hud.title") + " v" + facts.readings().version(), frozen ? lang.get(KEY + "panel.frozen") : null,
                header, graph, lang.get(KEY + "panel.hint", keys[0], keys[1], keys[2], keys[3]), DebugTopic.pages(lang, facts, shown));
    }

    static List<Block> costs(Lang lang, Readings r) {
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

    static List<Block> spikes(Lang lang, FrameHistory.Summary summary, List<FrameHistory.Spike> spikes, long now) {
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
