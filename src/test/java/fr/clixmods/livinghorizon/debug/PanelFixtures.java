package fr.clixmods.livinghorizon.debug;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.debug.panel.Panel;
import fr.clixmods.livinghorizon.render.CardMemory;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * A debug panel as full as a busy game makes it, in any language, and the screens players
 * draw it on: the window sizes and GUI scales of the issue, turned into GUI pixels as the
 * game does.
 */
final class PanelFixtures {
    static final Path LANG = Path.of("..", "..", "src", "main", "resources", "assets", "livinghorizon", "lang");
    private static final long MS = 1_000_000L, SECOND = 1_000_000_000L;
    static final int[][] WINDOWS = {{1280, 720}, {1366, 768}, {1600, 900}, {1920, 1080}, {2560, 1440}, {854, 480}};
    /** 0 is "auto". */
    static final int[] SCALES = {1, 2, 3, 4, 0};

    private PanelFixtures() {
    }

    /** The GUI scale the game picks: as set, or for "auto" the largest the window takes, as {@code Window.calculateScale}. */
    static int scale(int width, int height, int set) {
        int scale = 1;
        while (scale != set && scale < width && scale < height && width / (scale + 1) >= 320 && height / (scale + 1) >= 240) {
            scale++;
        }
        return scale;
    }

    /** A window's size in GUI pixels, rounded up as the game rounds it. */
    static int gui(int pixels, int scale) {
        return (pixels + scale - 1) / scale;
    }

    static List<String> languages() throws IOException {
        List<String> out = new ArrayList<>();
        try (Stream<Path> files = Files.list(LANG)) {
            files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json")).sorted()
                    .forEach(n -> out.add(n.substring(0, n.length() - ".json".length())));
        }
        return out;
    }

    /** A language file, missing keys taken from English as the game takes them. */
    static DebugPages.Lang lang(String code) throws IOException {
        JsonObject english = read("en_us"), own = read(code);
        return (key, args) -> {
            String text = own.has(key) ? own.get(key).getAsString() : english.has(key) ? english.get(key).getAsString() : key;
            return args.length == 0 ? text : String.format(text, args);
        };
    }

    private static JsonObject read(String code) throws IOException {
        return JsonParser.parseString(Files.readString(LANG.resolve(code + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    /** Numbers as large as a busy game gives: every section seen, long states, thousands of mobs. */
    static DebugPages.Readings readings() {
        List<ProfileLines.Cost> costs = new ArrayList<>();
        long n = 0;
        for (Profile.Section section : Profile.Section.values()) {
            n++;
            long worst = n % 7 == 0 ? 12_340_000L : n % 5 == 0 ? 3_210_000L : 870_000L;
            boolean counted = section == Profile.Section.BAKE || section == Profile.Section.BAKE_READ_BACK
                    || section == Profile.Section.BAKE_STORE;
            costs.add(new ProfileLines.Cost(section, 456_000L, 389_120.5, worst, section.gpu(), 1_230_000L, 4_560_000L,
                    counted ? 12 : -1, n % 9 == 0 ? 37 : -1, section.id().startsWith("save") ? 123_456L : -1,
                    ProfileLines.severity(worst)));
        }
        int[] marks = new int[DebugMarks.Mark.values().length];
        for (int i = 0; i < marks.length; i++) marks[i] = 1234 * (i + 1);
        boolean[] options = new boolean[DebugPages.OPTIONS.length];
        for (int i = 0; i < options.length; i++) options[i] = i % 4 != 3;
        return new DebugPages.Readings("0.20.0", "1.23", "4.56", 12345, 6789, 26_000, 3000, 2950, 50, 412, marks,
                "on (Voxy, lazy, region of 14 figures, merged in 0.31 ms)", true, 4, 1234, 456_789, true, 321,
                "12345 asked, 234 hidden, 3 frames in flight, one query each (one draw failed: see the log)",
                "creature 128 m, monster 128 m, ambient 64 m, water_creature 80 m, misc 96 m", 2, options, costs, 123.4,
                pictures(), new DebugPages.Target(144, 97, 12, false, 1234, 1234, 40, 100, 2.34, 10.31));
    }

    /** Thousands of simplified images on a card they have filled: every line there is, the error too. */
    private static DebugPages.Pictures pictures() {
        ImpostorAtlas.VideoMemory memory = new ImpostorAtlas.VideoMemory(1000L << 20, 120L << 20, 64L << 20, 24L << 20);
        CardMemory card = CardMemory.of(12_288L << 20, 1234L << 20);
        long mobs = 4096L << 20, players = 1024L << 20;
        return new DebugPages.Pictures(1_234_567, 2_469_134, 1234, 456_789, 6789, true, 456, 123, 333, true, false, 2345, 678,
                memory, mobs, players, 4096, 12_345, card, card.forecast(memory, mobs, players, 0));
    }

    /** All a subject may show. */
    static DebugPages.Facts facts() {
        long now = 1000 * SECOND;
        return new DebugPages.Facts(readings(), new FrameHistory.Summary(118, 8_470_000L, 21_000_000L, 90_000_000L, 8_300_000L),
                spikes(now), now);
    }

    static List<FrameHistory.Spike> spikes(long now) {
        List<FrameHistory.Spike> spikes = new ArrayList<>();
        Profile.Section[] all = Profile.Section.values();
        for (int i = 0; i < 8; i++) {
            spikes.add(new FrameHistory.Spike(now - (i * 3 + 1) * SECOND, (90 - i * 7) * MS, 7 * MS,
                    i == 5 ? new int[0] : new int[]{i % all.length, (i + 9) % all.length, (i + 4) % all.length},
                    i == 5 ? new long[0] : new long[]{(40 - i * 4) * MS, 6 * MS, 1_200_000L}));
        }
        return spikes;
    }

    /** Frames at 120 FPS with a few slow ones and spikes. */
    static FrameHistory.Graph graph() {
        int count = FrameHistory.FRAMES;
        long[] frames = new long[count], top = new long[count];
        boolean[] spike = new boolean[count];
        for (int i = 0; i < count; i++) {
            frames[i] = 8_300_000L + (i * 7919L % 2_000_000L);
            top[i] = 900_000L + (i * 104729L % 600_000L);
            if (i % 97 == 40) {
                frames[i] = 45 * MS;
                top[i] = 30 * MS;
                spike[i] = true;
            }
            if (i % 61 == 7) frames[i] = 21 * MS;
        }
        return new FrameHistory.Graph(frames, top, spike);
    }

    /** The panel with the page of {@code topic} shown, the only one whose blocks are built. */
    static Panel panel(DebugPages.Lang lang, boolean frozen, DebugTopic topic) {
        return DebugPages.panel(lang, facts(), graph(), new String[]{"Page Up", "Page Down", "End", "Home"}, frozen, topic);
    }
}
