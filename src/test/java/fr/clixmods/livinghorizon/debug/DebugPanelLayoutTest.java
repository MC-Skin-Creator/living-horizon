package fr.clixmods.livinghorizon.debug;

import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.debug.panel.Panel;
import fr.clixmods.livinghorizon.debug.panel.PanelCanvas;
import fr.clixmods.livinghorizon.debug.panel.PanelLayout;
import fr.clixmods.livinghorizon.ui.GameFont;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The debug panel fits the screen at every window size and GUI scale players use, in every
 * language, and nothing in it is lost: what does not fit on one screen goes on the next.
 * Checked with a font of fixed width everywhere, and with the game's own font where its jar is
 * on the test's class path, which also draws the panel into pictures in
 * {@code build/ui-preview/debug-panel/}: look at them after changing the panel.
 */
class DebugPanelLayoutTest {
    private static final int PAGES = DebugTopic.values().length, COSTS = DebugTopic.COSTS.ordinal();
    private static final Path PREVIEW = Path.of("..", "..", "build", "ui-preview", "debug-panel");

    /** Six pixels a character, as wide as the game's widest Latin letters. */
    private static final class FixedFont implements PanelCanvas {
        @Override
        public int lineHeight() {
            return 9;
        }

        @Override
        public int width(String text) {
            return text.codePointCount(0, text.length()) * 6;
        }

        @Override
        public void fill(int x, int y, int width, int height, int argb) {
        }

        @Override
        public void write(String text, int x, int y, int argb) {
        }
    }

    /** The game's font, measuring, and drawing into a picture when given one. */
    private static final class Picture implements PanelCanvas {
        private final GameFont font;
        private final BufferedImage image;
        private final int pixels;

        Picture(GameFont font, BufferedImage image, int pixels) {
            this.font = font;
            this.image = image;
            this.pixels = pixels;
        }

        @Override
        public int lineHeight() {
            return 9;
        }

        @Override
        public int width(String text) {
            return font.width(text);
        }

        @Override
        public void fill(int x, int y, int width, int height, int argb) {
            if (image == null) return;
            for (int py = y * pixels; py < (y + height) * pixels; py++) {
                for (int px = x * pixels; px < (x + width) * pixels; px++) GameFont.plot(image, px, py, argb);
            }
        }

        @Override
        public void write(String text, int x, int y, int argb) {
            if (image != null) font.draw(image, text, x, y, argb, pixels, true);
        }
    }

    /** Lays every part of every page out and checks it; the texts of all of them, and how many parts in all. */
    private static Set<String> check(PanelCanvas canvas, DebugPages.Lang lang, boolean frozen, int width, int height,
                                     String where, int[] partsInAll) {
        return check(canvas, lang, frozen, width, height, 0, where, partsInAll);
    }

    /** The same with {@code top} GUI pixels at the top of the screen taken by lines of the game's. */
    private static Set<String> check(PanelCanvas canvas, DebugPages.Lang lang, boolean frozen, int width, int height, int top,
                                     String where, int[] partsInAll) {
        Set<String> texts = new HashSet<>();
        for (int page = 0; page < PAGES; page++) {
            Panel panel = PanelFixtures.panel(lang, frozen, DebugTopic.values()[page]);
            int parts = PanelLayout.lay(canvas, panel, width, height, top, page, 0).parts();
            partsInAll[0] += parts;
            for (int part = 0; part < parts; part++) {
                PanelLayout.Laid laid = PanelLayout.lay(canvas, panel, width, height, top, page, part);
                assertEquals(page, laid.page());
                assertEquals(part, laid.part());
                String at = where + " page " + page + " part " + part;
                assertTrue(laid.right() <= width && laid.bottom() <= height,
                        at + ": the panel ends at " + laid.right() + "x" + laid.bottom());
                for (PanelLayout.Op op : laid.ops()) {
                    int right = op.fill() ? op.x() + op.width() : op.x() + canvas.width(op.words());
                    int bottom = op.fill() ? op.y() + op.height() : op.y() + canvas.lineHeight();
                    assertTrue(op.x() >= 0 && op.y() >= top && right <= width && bottom <= height,
                            at + ": " + (op.fill() ? "a fill" : "\"" + op.words() + "\"") + " at "
                                    + op.x() + "," + op.y() + " to " + right + "," + bottom + " leaves the screen");
                    if (!op.fill()) texts.add(op.words());
                }
            }
        }
        return texts;
    }

    @Test
    void fitsEveryWindowAndGuiScaleWithNothingLost() throws IOException {
        DebugPages.Lang lang = PanelFixtures.lang("en_us");
        for (int[] window : PanelFixtures.WINDOWS) {
            for (int set : PanelFixtures.SCALES) {
                int scale = PanelFixtures.scale(window[0], window[1], set);
                int width = PanelFixtures.gui(window[0], scale), height = PanelFixtures.gui(window[1], scale);
                String where = window[0] + "x" + window[1] + " at GUI scale " + scale;
                Set<String> texts = check(new FixedFont(), lang, false, width, height, where, new int[1]);
                String joined = String.join("\n", texts);
                // Every section's cost, every spike and every optimisation is on one of the pages.
                for (Profile.Section section : Profile.Section.values()) {
                    String name = lang.get(section.langKey());
                    assertTrue(texts.stream().anyMatch(t -> t.equals(name) || t.endsWith("…") && name.startsWith(t.substring(0, t.length() - 1))),
                            where + ": " + name + " is on no page");
                }
                for (FrameHistory.Spike spike : PanelFixtures.spikes(0)) {
                    assertTrue(texts.contains(Profile.millis(spike.frameNanos())), where + ": a spike is missing");
                }
                assertTrue(joined.contains("mobs fogged like Voxy"), where + ": the optimisations are missing");
                assertTrue(joined.contains("■ copy"), where + ": the mobs are missing");
                assertTrue(joined.contains("118 FPS"), where + ": no frame rate");
            }
        }
    }

    @Test
    void startsUnderTheLinesKeptOnWithoutF3() throws IOException {
        DebugPages.Lang lang = PanelFixtures.lang("en_us");
        // Half the screen at most: DebugHud never leaves less.
        for (int top : new int[]{11, 60, 120}) {
            Set<String> texts = check(new FixedFont(), lang, false, 427, 240, top, "427x240 under " + top, new int[1]);
            for (Profile.Section section : Profile.Section.values()) {
                String name = lang.get(section.langKey());
                assertTrue(texts.stream().anyMatch(t -> t.equals(name) || t.endsWith("…") && name.startsWith(t.substring(0, t.length() - 1))),
                        name + " is lost under " + top);
            }
        }
    }

    @Test
    void onlyThePageShownIsBuilt() throws IOException {
        Panel panel = PanelFixtures.panel(PanelFixtures.lang("en_us"), false, DebugTopic.COSTS);
        assertEquals(PAGES, panel.pages().size());
        for (int page = 0; page < PAGES; page++) {
            assertEquals(page == COSTS, !panel.pages().get(page).blocks().isEmpty(), "page " + page);
        }
    }

    @Test
    void aSmallScreenSplitsPagesAndTheirPartsGoRound() throws IOException {
        DebugPages.Lang lang = PanelFixtures.lang("en_us");
        int[] small = new int[1], large = new int[1];
        check(new FixedFont(), lang, false, 427, 240, "427x240", small);
        check(new FixedFont(), lang, false, 1280, 720, "1280x720", large);
        assertEquals(PAGES, large[0], "at 1280x720 GUI pixels each page fits in one part");
        assertTrue(small[0] > large[0], small[0] + " parts");
        Panel costs = PanelFixtures.panel(lang, false, DebugTopic.COSTS);
        int parts = PanelLayout.lay(new FixedFont(), costs, 427, 240, 0, COSTS, 0).parts();
        assertTrue(parts > 1, "the costs take " + parts + " parts at 427x240");
        assertEquals(0, PanelLayout.lay(new FixedFont(), costs, 427, 240, 0, COSTS, parts).part());
        assertEquals(parts - 1, PanelLayout.lay(new FixedFont(), costs, 427, 240, 0, COSTS, -1).part());
    }

    @Test
    void theF3LinesLeaveTheModsNameToTheirTitle() throws IOException {
        for (String language : PanelFixtures.languages()) {
            DebugPages.Lang lang = PanelFixtures.lang(language);
            for (String key : new String[]{"polygons", "birds", "impostors", "impostorsFailed"}) {
                String line = lang.get("livinghorizon.debug.f3." + key);
                assertTrue(!line.contains("Living Horizon") && !line.contains("Living‐Horizon"), language + ": " + line);
            }
            for (DebugTopic title : DebugTopic.values()) {
                assertTrue(lang.get(title.titleKey()).startsWith("Living Horizon"), language + " " + title);
            }
        }
        // Two kinds of mob to a line: half as many lines as there are kinds.
        assertEquals((DebugMarks.Mark.values().length + 1) / 2,
                DebugPages.marks(PanelFixtures.lang("en_us"), PanelFixtures.readings()).size());
    }

    @Test
    void longTextWrapsAtASpaceInsteadOfLeavingTheScreen() {
        String words = "one two three four five six seven eight nine ten eleven twelve thirteen fourteen";
        Panel panel = new Panel("Title", null, List.of(), null, "keys",
                List.of(new Panel.Page("Page", List.of(Panel.Block.flowing(null, List.of(Panel.Row.of(words, 0xFFFFFFFF)))))));
        PanelLayout.Laid laid = PanelLayout.lay(new FixedFont(), panel, 200, 200, 0, 0, 0);
        StringBuilder all = new StringBuilder();
        int lines = 0;
        // Every text but the title line's.
        Set<String> title = Set.of("Title", "Page 1/1", "keys");
        for (PanelLayout.Op op : laid.ops()) {
            if (op.fill() || title.contains(op.words())) continue;
            all.append(op.words()).append(' ');
            lines++;
        }
        assertTrue(lines > 1, "wrapped into " + lines + " lines");
        assertEquals(words, all.toString().trim());
        for (PanelLayout.Op op : laid.ops()) {
            int right = op.fill() ? op.x() + op.width() : op.x() + new FixedFont().width(op.words());
            assertTrue(right <= 200, op.toString());
        }
    }

    @Test
    void theGraphIsScaledToTheUsualFramesAndItsLabelsNeverOverlap() {
        long[] frames = new long[300], top = new long[300];
        boolean[] spikes = new boolean[300];
        java.util.Arrays.fill(frames, 20_000_000L);
        frames[150] = 1_500_000_000L;
        spikes[150] = true;
        Panel panel = new Panel("Title", null, List.of(), new FrameHistory.Graph(frames, top, spikes), "keys",
                List.of(new Panel.Page("Page", List.of())));
        PanelLayout.Laid laid = PanelLayout.lay(new FixedFont(), panel, 640, 360, 0, 0, 0);
        List<PanelLayout.Op> labels = laid.ops().stream().filter(op -> !op.fill() && op.words().endsWith(" ms")).toList();
        // 20 ms frames on a scale of 33.3 ms, the spike clipped at the top rather than flattening them.
        assertEquals("33.3 ms", labels.get(0).words());
        for (int i = 1; i < labels.size(); i++) {
            assertTrue(labels.get(i).y() - labels.get(i - 1).y() >= 9, "labels " + labels + " overlap");
        }
        // Steady frames are one rectangle on each side of the spike, not a fill a frame.
        long bars = laid.ops().stream().filter(op -> op.fill() && op.height() > 1 && op.width() < 240
                && (op.argb() == PanelLayout.BAR || op.argb() == PanelLayout.BAR_SPIKE)).count();
        assertEquals(3, bars);
    }

    @Test
    void fitsInEveryLanguageWithTheGamesFontAndDrawsPreviews() throws IOException {
        GameFont font;
        try {
            font = GameFont.load();
        } catch (IOException missing) {
            Assumptions.abort("the game's jar is not on this node's test class path");
            return;
        }
        for (String language : PanelFixtures.languages()) {
            DebugPages.Lang lang = PanelFixtures.lang(language);
            for (boolean frozen : new boolean[]{false, true}) {
                for (int[] window : PanelFixtures.WINDOWS) {
                    for (int set : PanelFixtures.SCALES) {
                        int scale = PanelFixtures.scale(window[0], window[1], set);
                        check(new Picture(font, null, scale), lang, frozen, PanelFixtures.gui(window[0], scale),
                                PanelFixtures.gui(window[1], scale), language + " " + window[0] + "x" + window[1] + " at GUI scale " + scale,
                                new int[1]);
                    }
                }
            }
        }
        previews(font);
    }

    /** Every screen of the panel at the issue's sizes and scales, in English, and the widest languages at the smallest. */
    private static void previews(GameFont font) throws IOException {
        Files.createDirectories(PREVIEW);
        List<String[]> runs = new ArrayList<>();
        for (int[] window : new int[][]{{1280, 720}, {1920, 1080}, {2560, 1440}}) {
            for (int set : new int[]{1, 2, 3, 0}) runs.add(new String[]{"en_us", window[0] + "", window[1] + "", set + ""});
        }
        for (String language : new String[]{"de_de", "ru_ru", "fr_fr", "ja_jp"}) runs.add(new String[]{language, "1280", "720", "0"});
        for (String[] run : runs) {
            int windowWidth = Integer.parseInt(run[1]), windowHeight = Integer.parseInt(run[2]), set = Integer.parseInt(run[3]);
            int scale = PanelFixtures.scale(windowWidth, windowHeight, set);
            int shot = 0;
            for (int page = 0; page < PAGES; page++) {
                Panel panel = PanelFixtures.panel(PanelFixtures.lang(run[0]), false, DebugTopic.values()[page]);
                int parts = PanelLayout.lay(new Picture(font, null, scale), panel, PanelFixtures.gui(windowWidth, scale),
                        PanelFixtures.gui(windowHeight, scale), 0, page, 0).parts();
                for (int part = 0; part < parts; part++) {
                    String name = String.format(Locale.ROOT, "%s-%sx%s-gui%s-%d.png", run[0], run[1], run[2],
                            set == 0 ? "auto" : String.valueOf(set), ++shot);
                    preview(font, panel, windowWidth, windowHeight, scale, page, part, PREVIEW.resolve(name));
                }
            }
        }
    }

    /** One part of one page, drawn over a sky and a plain as it is seen in the game. */
    private static void preview(GameFont font, Panel panel, int windowWidth, int windowHeight, int scale, int page, int part,
                                Path to) throws IOException {
        BufferedImage image = new BufferedImage(windowWidth, windowHeight, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < windowHeight; y++) {
            int rgb = y < windowHeight / 2 ? 0x7FA8E8 + ((y * 40 / windowHeight) << 8) : 0x4F7A33;
            for (int x = 0; x < windowWidth; x++) image.setRGB(x, y, rgb);
        }
        Picture canvas = new Picture(font, image, scale);
        PanelLayout.lay(canvas, panel, PanelFixtures.gui(windowWidth, scale), PanelFixtures.gui(windowHeight, scale), 0, page, part)
                .paint(canvas);
        ImageIO.write(image, "png", to.toFile());
    }
}
