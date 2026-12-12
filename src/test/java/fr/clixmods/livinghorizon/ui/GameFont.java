package fr.clixmods.livinghorizon.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * How wide the game's default font draws a text, worked out without the game: from the font's
 * definitions and pictures in the game's jar, as the game reads them. A bitmap glyph is as wide
 * as its last column holding a pixel, scaled to the font's height, plus one; a space as its
 * provider says. Unifont, which draws Chinese, Japanese and Korean, is not in the jar but
 * downloaded with the game's assets: its glyphs in those scripts all have the width its
 * definition sets for them ({@link #UNIFONT}), the only ones the mod's strings use.
 */
final class GameFont {
    /**
     * The ranges whose unifont glyphs have a set width, from the game's
     * {@code font/include/unifont.json}: first code point, last, and the glyph's first and last
     * column. Its advance is half its columns, plus one.
     */
    private static final int[][] UNIFONT = {
            {0x1100, 0x11FF, 0, 15}, // Hangul Jamo
            {0x3001, 0x30FF, 0, 15}, // CJK Symbols and Punctuation, Hiragana, Katakana
            {0x3130, 0x318F, 0, 15}, // Hangul Compatibility Jamo
            {0x3200, 0x9FFF, 0, 15}, // Enclosed CJK, CJK Compatibility, CJK Unified Ideographs and Extension A
            {0xA960, 0xA97F, 0, 15}, // Hangul Jamo Extended-A
            {0xAC00, 0xD7AF, 1, 15}, // Hangul Syllables
            {0xD7B0, 0xD7FF, 0, 15}, // Hangul Jamo Extended-B
            {0xF900, 0xFAFF, 0, 15}, // CJK Compatibility Ideographs
            {0xFF01, 0xFF5E, 0, 15}, // Fullwidth Forms
    };

    /** Each code point's advance, from the first provider that draws it, in the font's order. */
    private final Map<Integer, Integer> advances = new HashMap<>();

    private GameFont() {
    }

    /** The game's default font, the one its screens draw with. */
    static GameFont load() throws IOException {
        GameFont font = new GameFont();
        font.read("minecraft", "default");
        return font;
    }

    /** How many pixels wide the game draws {@code text}; throws on a character it cannot measure. */
    int width(String text) {
        int width = 0;
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            width += advance(codePoint);
            i += Character.charCount(codePoint);
        }
        return width;
    }

    private int advance(int codePoint) {
        Integer known = advances.get(codePoint);
        if (known != null) return known;
        for (int[] range : UNIFONT) {
            if (codePoint >= range[0] && codePoint <= range[1]) return (range[3] - range[2] + 1) / 2 + 1;
        }
        throw new IllegalArgumentException("no width known for U+" + Integer.toHexString(codePoint).toUpperCase()
                + " ('" + new String(Character.toChars(codePoint)) + "'): add its range to GameFont");
    }

    /** Reads one font definition, its references followed in place. */
    private void read(String namespace, String path) throws IOException {
        JsonObject definition = json("assets/" + namespace + "/font/" + path + ".json");
        for (JsonElement element : definition.getAsJsonArray("providers")) {
            JsonObject provider = element.getAsJsonObject();
            // The font of a screen is not the uniform one: what is kept for it alone is left out.
            if (provider.has("filter") && provider.getAsJsonObject("filter").has("uniform")
                    && provider.getAsJsonObject("filter").get("uniform").getAsBoolean()) {
                continue;
            }
            switch (provider.get("type").getAsString()) {
                case "reference" -> {
                    String[] id = id(provider.get("id").getAsString());
                    read(id[0], id[1]);
                }
                case "space" -> provider.getAsJsonObject("advances").entrySet().forEach(entry ->
                        advances.putIfAbsent(entry.getKey().codePointAt(0), (int) entry.getValue().getAsFloat()));
                case "bitmap" -> bitmap(provider);
                default -> {
                    // Unifont (unihex), downloaded with the assets: see UNIFONT.
                }
            }
        }
    }

    /** A grid of glyphs in one picture, as the game's bitmap provider reads it. */
    private void bitmap(JsonObject provider) throws IOException {
        String[] file = id(provider.get("file").getAsString());
        int height = provider.has("height") ? provider.get("height").getAsInt() : 8;
        BufferedImage image;
        try (InputStream in = open("assets/" + file[0] + "/textures/" + file[1])) {
            image = ImageIO.read(in);
        }
        var rows = provider.getAsJsonArray("chars");
        int[][] grid = new int[rows.size()][];
        for (int row = 0; row < grid.length; row++) grid[row] = rows.get(row).getAsString().codePoints().toArray();
        int cellWidth = image.getWidth() / grid[0].length;
        int cellHeight = image.getHeight() / grid.length;
        float scale = (float) height / cellHeight;
        for (int row = 0; row < grid.length; row++) {
            for (int column = 0; column < grid[row].length; column++) {
                int codePoint = grid[row][column];
                if (codePoint == 0) continue;
                int glyph = glyphWidth(image, cellWidth, cellHeight, column, row);
                advances.putIfAbsent(codePoint, (int) (0.5 + glyph * scale) + 1);
            }
        }
    }

    /** One past the last column of a cell holding a visible pixel; 0 for an empty one. */
    private static int glyphWidth(BufferedImage image, int cellWidth, int cellHeight, int column, int row) {
        for (int x = cellWidth - 1; x >= 0; x--) {
            for (int y = 0; y < cellHeight; y++) {
                if ((image.getRGB(column * cellWidth + x, row * cellHeight + y) >>> 24) != 0) return x + 1;
            }
        }
        return 0;
    }

    private static String[] id(String id) {
        int colon = id.indexOf(':');
        return colon < 0 ? new String[]{"minecraft", id} : new String[]{id.substring(0, colon), id.substring(colon + 1)};
    }

    private static JsonObject json(String resource) throws IOException {
        try (InputStreamReader reader = new InputStreamReader(open(resource), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static InputStream open(String resource) throws IOException {
        InputStream in = GameFont.class.getClassLoader().getResourceAsStream(resource);
        if (in == null) throw new IOException(resource + " is not on the test's class path: the game's jar is missing");
        return in;
    }
}
