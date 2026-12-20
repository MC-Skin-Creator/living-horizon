package fr.clixmods.livinghorizon.ui;

import java.util.ArrayList;
import java.util.List;

/**
 * The changelog's Markdown, as the screen shows it: a title or a bullet per line, and the
 * {@code **bold**} and {@code *italic*} inside it. It asks the game nothing.
 */
public final class ChangelogText {
    /**
     * What a line is, by the number of {@code #} before it: a version, a part (server, client),
     * a kind, or a bullet; a paragraph right under a version is its summary.
     */
    public enum Kind { VERSION, SUMMARY, PART, KIND, BULLET }

    /** The pull requests a bullet ends with, "(#512, #514)": links for the web, noise in the game. */
    private static final java.util.regex.Pattern REFS = java.util.regex.Pattern.compile("\\s*\\(#\\d+(?:, #\\d+)*\\)$");

    public record Line(Kind kind, String content) {}

    /** A run of text with one look. */
    public record Span(String content, boolean bold, boolean italic) {}

    private ChangelogText() {}

    /**
     * The changelog files to try for a game language, in order: the language itself
     * ({@code pt_br}, {@code zh_tw}), then its first part ({@code de} for {@code de_de},
     * {@code fr} for {@code fr_ca}), then English. The files are named in
     * {@code changelog/languages.json}.
     */
    public static List<String> names(String language) {
        List<String> names = new ArrayList<>();
        String code = language.toLowerCase(java.util.Locale.ROOT).replace('-', '_');
        if (!code.isEmpty()) names.add(code);
        int cut = code.indexOf('_');
        if (cut > 0) names.add(code.substring(0, cut));
        if (!names.contains("en")) names.add("en");
        return names;
    }

    /** The lines of a changelog file, its own title, blank lines and pull request numbers left out. */
    public static List<Line> parse(String markdown) {
        List<Line> lines = new ArrayList<>();
        for (String raw : markdown.split("\\R")) {
            String line = raw.strip();
            Kind last = lines.isEmpty() ? null : lines.get(lines.size() - 1).kind();
            if (line.startsWith("#### ")) lines.add(new Line(Kind.KIND, line.substring(5).strip()));
            else if (line.startsWith("### ")) lines.add(new Line(Kind.PART, line.substring(4).strip()));
            else if (line.startsWith("## ")) lines.add(new Line(Kind.VERSION, line.substring(3).strip()));
            else if (line.startsWith("- ")) lines.add(new Line(Kind.BULLET, line.substring(2).strip()));
            else if (line.isEmpty() || line.startsWith("# ")) continue;
            else if (last == Kind.BULLET || last == Kind.SUMMARY) {
                // A bullet or a summary carried onto the next line.
                Line previous = lines.remove(lines.size() - 1);
                lines.add(new Line(previous.kind(), previous.content() + " " + line));
            } else if (last == Kind.VERSION) {
                lines.add(new Line(Kind.SUMMARY, line));
            }
        }
        lines.replaceAll(l -> l.kind() == Kind.BULLET ? new Line(Kind.BULLET, REFS.matcher(l.content()).replaceAll("")) : l);
        return lines;
    }

    /** Splits a line at its {@code **} and {@code *} marks; backticks are dropped. */
    public static List<Span> spans(String text) {
        List<Span> spans = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean bold = false, italic = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '`') continue;
            if (c == '*') {
                flush(spans, current, bold, italic);
                if (i + 1 < text.length() && text.charAt(i + 1) == '*') {
                    bold = !bold;
                    i++;
                } else {
                    italic = !italic;
                }
                continue;
            }
            current.append(c);
        }
        flush(spans, current, bold, italic);
        return spans;
    }

    private static void flush(List<Span> spans, StringBuilder current, boolean bold, boolean italic) {
        if (current.isEmpty()) return;
        spans.add(new Span(current.toString(), bold, italic));
        current.setLength(0);
    }
}
