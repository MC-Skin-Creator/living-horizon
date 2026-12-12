package fr.clixmods.livinghorizon.debug.panel;

import fr.clixmods.livinghorizon.debug.FrameHistory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Fits a {@link Panel} on the screen, top left: the header, then each page's blocks top to
 * bottom and in columns as tall as the screen leaves them. A page whose columns are wider
 * than the screen goes on as many screens as it needs, so that nothing is ever cut off at
 * any window size or GUI scale. Long text wraps at a space; a table too wide for the screen
 * shortens its first column, then leaves out its last ones.
 *
 * <p>The result is a list of drawing operations, in screen coordinates: {@link Laid#paint}
 * draws them, and a test reads them to check that each one is inside the screen.
 */
public final class PanelLayout {
    /** Between the screen's edge and the backdrop, and between the backdrop and the text. */
    public static final int MARGIN = 2, PAD = 3;
    static final int COLUMN_GAP = 10, BLOCK_GAP = 4, CELL_GAP = 6, INDENT = 8, GRAPH_HEIGHT = 28, GRAPH_WIDTH = 240;
    /** Text wraps at this width at most, so that a long line does not take a whole column on a wide screen. */
    static final int WRAP = 320;
    static final int BACKDROP = 0xB0000000, RULE = 0x40FFFFFF, TITLE = 0xFFFFFFFF, PAGE = 0xFFFFFF55,
            STATUS = 0xFFFF5555, DIM = 0xFF909090, GRAPH_BACK = 0x30FFFFFF, GRAPH_LINE = 0x50FFFFFF;
    /** The graph's bars: a usual frame, a slow one (under 30 FPS), a spike, and the mod's costliest section in it. */
    public static final int BAR = 0xFF3FAF3F, BAR_SLOW = 0xFFE0B030, BAR_SPIKE = 0xFFFF4040, BAR_MOD = 0xFF40E0FF;
    private static final long MS = 1_000_000L;
    private static final long SIXTY = 16_666_667L, THIRTY = 33_333_333L;
    private static final long[] SCALES = {SIXTY, THIRTY, 50 * MS, 100 * MS, 250 * MS, 1000 * MS, 5000 * MS};

    private PanelLayout() {
    }

    /** One thing to draw: a rectangle ({@code words} null) or a line of text. */
    public record Op(int x, int y, int width, int height, int argb, String words) {
        public boolean fill() {
            return words == null;
        }
    }

    /**
     * A panel laid out: what to draw, how many screens its pages take, which one this is, the
     * name of its page, and the box it takes on screen.
     */
    public record Laid(List<Op> ops, int screens, int screen, String page, int left, int top, int right, int bottom) {
        public void paint(PanelCanvas canvas) {
            for (Op op : ops) {
                if (op.fill()) canvas.fill(op.x, op.y, op.width, op.height, op.argb);
                else canvas.write(op.words, op.x, op.y, op.argb);
            }
        }
    }

    private record Piece(int x, String words, int argb) {
    }

    /** A line of pieces; one with no pieces is the gap between two blocks. */
    private record Line(List<Piece> pieces, int width, int height) {
    }

    private record Part(String name, List<List<Line>> columns, int[] widths) {
    }

    /** Lays the panel out for a screen of {@code width} by {@code height} GUI pixels; {@code screen} wraps round. */
    public static Laid lay(PanelCanvas canvas, Panel panel, int width, int height, int screen) {
        int rowHeight = canvas.lineHeight() + 1;
        int maxWidth = Math.max(40, width - 2 * (MARGIN + PAD));
        int maxHeight = Math.max(rowHeight, height - 2 * (MARGIN + PAD));
        int wrap = Math.min(maxWidth, Math.max(WRAP, maxWidth / 2 - COLUMN_GAP));

        List<Line> header = flow(canvas, panel.header(), maxWidth, rowHeight);
        boolean hint = true;
        int titleLines = titleLines(canvas, panel, true, maxWidth, rowHeight);
        boolean graph = panel.graph() != null && panel.graph().frames().length > 0;
        int headerHeight = headerHeight(titleLines, header, graph, rowHeight);
        // A screen too small for the body keeps the numbers, and leaves the graph out, then the keys.
        if (graph && maxHeight - headerHeight < rowHeight * 4) {
            graph = false;
            headerHeight = headerHeight(titleLines, header, false, rowHeight);
        }
        if (maxHeight - headerHeight < rowHeight * 4) {
            hint = false;
            titleLines = titleLines(canvas, panel, false, maxWidth, rowHeight);
            headerHeight = headerHeight(titleLines, header, false, rowHeight);
        }
        int bodyHeight = Math.max(rowHeight, maxHeight - headerHeight);

        List<Part> parts = new ArrayList<>();
        for (Panel.Page page : panel.pages()) {
            List<List<Line>> columns = pack(canvas, page.blocks(), maxWidth, wrap, bodyHeight, rowHeight);
            split(page.name(), columns, maxWidth, parts);
        }
        if (parts.isEmpty()) parts.add(new Part("", List.of(), new int[0]));
        int screens = parts.size();
        int shown = Math.floorMod(screen, screens);
        Part part = parts.get(shown);

        List<Op> ops = new ArrayList<>();
        int x = MARGIN + PAD, y = MARGIN + PAD, used = 0;
        for (Line line : flow(canvas, List.of(titleRow(panel, part.name(), shown + 1, screens, hint)), maxWidth, rowHeight)) {
            used = Math.max(used, draw(ops, line, x, y));
            y += line.height();
        }
        for (Line line : header) {
            used = Math.max(used, draw(ops, line, x, y));
            y += line.height();
        }
        if (graph) {
            used = Math.max(used, graph(ops, canvas, panel.graph(), x, y + 1, maxWidth));
            y += GRAPH_HEIGHT + 2;
        }
        int rule = y + 1;
        y += BLOCK_GAP;
        int bodyTop = y, columnX = x, bottom = y;
        for (int c = 0; c < part.columns().size(); c++) {
            int columnY = bodyTop;
            for (Line line : part.columns().get(c)) {
                draw(ops, line, columnX, columnY);
                columnY += line.height();
            }
            bottom = Math.max(bottom, columnY);
            columnX += part.widths()[c] + COLUMN_GAP;
        }
        if (!part.columns().isEmpty()) used = Math.max(used, columnX - COLUMN_GAP - x);
        int right = x + used + PAD, bottomEdge = bottom + PAD;
        ops.add(0, new Op(MARGIN, MARGIN, right - MARGIN, bottomEdge - MARGIN, BACKDROP, null));
        ops.add(1, new Op(x, rule, used, 1, RULE, null));
        return new Laid(ops, screens, shown, part.name(), MARGIN, MARGIN, right, bottomEdge);
    }

    private static int headerHeight(int titleLines, List<Line> header, boolean graph, int rowHeight) {
        return titleLines * rowHeight + height(header) + (graph ? GRAPH_HEIGHT + 2 : 0) + BLOCK_GAP;
    }

    /** The most lines the title takes on any page. */
    private static int titleLines(PanelCanvas canvas, Panel panel, boolean hint, int width, int rowHeight) {
        int lines = 1;
        for (Panel.Page page : panel.pages()) {
            lines = Math.max(lines, flow(canvas, List.of(titleRow(panel, page.name(), 99, 99, hint)), width, rowHeight).size());
        }
        return lines;
    }

    /** The panel's name, the page's and where it is among the screens, the status, then the keys, dim. */
    private static Panel.Row titleRow(Panel panel, String page, int screen, int screens, boolean hint) {
        String where = page.isEmpty() ? screen + "/" + screens : page + " " + screen + "/" + screens;
        List<String> cells = new ArrayList<>(List.of(panel.title(), where));
        List<Integer> colors = new ArrayList<>(List.of(TITLE, PAGE));
        if (panel.status() != null) {
            cells.add(panel.status());
            colors.add(STATUS);
        }
        if (hint) {
            cells.add(panel.hint());
            colors.add(DIM);
        }
        return new Panel.Row(cells.toArray(new String[0]), colors.stream().mapToInt(Integer::intValue).toArray());
    }

    private static int height(List<Line> lines) {
        int sum = 0;
        for (Line line : lines) sum += line.height();
        return sum;
    }

    /** Draws a line at {@code x, y}; its width. */
    private static int draw(List<Op> ops, Line line, int x, int y) {
        for (Piece piece : line.pieces()) ops.add(new Op(x + piece.x(), y, 0, 0, piece.argb(), piece.words()));
        return line.width();
    }

    // --- Text --------------------------------------------------------------------------------

    /** Rows whose cells follow each other, wrapped at a space to {@code width}; a wrapped line is indented. */
    private static List<Line> flow(PanelCanvas canvas, List<Panel.Row> rows, int width, int rowHeight) {
        List<Line> lines = new ArrayList<>();
        int space = canvas.width(" ");
        for (Panel.Row row : rows) {
            List<Piece> pieces = new ArrayList<>();
            int cursor = 0, lineWidth = 0;
            for (int c = 0; c < row.cells().length; c++) {
                String cell = row.cells()[c];
                if (cell == null) continue;
                int color = row.colors()[Math.min(c, row.colors().length - 1)];
                for (String word : cell.split(" ")) {
                    if (word.isEmpty()) continue;
                    int wordWidth = canvas.width(word);
                    int at = pieces.isEmpty() ? cursor : cursor + space;
                    if (!pieces.isEmpty() && at + wordWidth > width) {
                        lines.add(new Line(merge(canvas, pieces, space), lineWidth, rowHeight));
                        pieces = new ArrayList<>();
                        lineWidth = 0;
                        at = INDENT;
                    }
                    if (at + wordWidth > width) {
                        word = trim(canvas, word, width - at);
                        wordWidth = canvas.width(word);
                    }
                    pieces.add(new Piece(at, word, color));
                    cursor = at + wordWidth;
                    lineWidth = Math.max(lineWidth, cursor);
                }
            }
            lines.add(new Line(merge(canvas, pieces, space), lineWidth, rowHeight));
        }
        return lines;
    }

    /** Words next to each other in one colour, drawn as one text: fewer calls, the same pixels. */
    private static List<Piece> merge(PanelCanvas canvas, List<Piece> words, int space) {
        List<Piece> out = new ArrayList<>();
        for (Piece word : words) {
            if (!out.isEmpty()) {
                Piece last = out.get(out.size() - 1);
                if (last.argb() == word.argb() && last.x() + canvas.width(last.words()) + space == word.x()) {
                    out.set(out.size() - 1, new Piece(last.x(), last.words() + " " + word.words(), last.argb()));
                    continue;
                }
            }
            out.add(word);
        }
        return out;
    }

    /** As much of {@code text} as fits in {@code width}, an ellipsis at its end when cut. */
    static String trim(PanelCanvas canvas, String text, int width) {
        if (canvas.width(text) <= width) return text;
        int end = text.length();
        while (end > 0 && canvas.width(text.substring(0, end) + "…") > width) end--;
        return end == 0 ? "" : text.substring(0, end) + "…";
    }

    /** A table's rows, its columns as wide as their widest cell, made to fit {@code width}. */
    private static List<Line> table(PanelCanvas canvas, Panel.Block block, int width, int rowHeight) {
        int columns = 0;
        for (Panel.Row row : block.rows()) columns = Math.max(columns, row.cells().length);
        int[] widths = new int[columns];
        for (Panel.Row row : block.rows()) {
            for (int c = 0; c < row.cells().length; c++) {
                if (row.cells()[c] != null) widths[c] = Math.max(widths[c], canvas.width(row.cells()[c]));
            }
        }
        // Too wide: the first column (the names) gives way first, down to a quarter of the room,
        // then the last columns are left out.
        int total = total(widths, columns);
        if (total > width && columns > 0) widths[0] = Math.max(Math.min(widths[0], width / 4), widths[0] - (total - width));
        while (columns > 1 && total(widths, columns) > width) columns--;
        if (total(widths, columns) > width) widths[0] = width;

        List<Line> lines = new ArrayList<>();
        for (Panel.Row row : block.rows()) {
            List<Piece> pieces = new ArrayList<>();
            int x = 0;
            for (int c = 0; c < Math.min(columns, row.cells().length); c++) {
                String cell = row.cells()[c];
                if (cell != null && !cell.isEmpty()) {
                    String text = trim(canvas, cell, widths[c]);
                    int cellWidth = canvas.width(text);
                    int at = block.rightAligned(c) ? x + widths[c] - cellWidth : x;
                    pieces.add(new Piece(at, text, row.colors()[Math.min(c, row.colors().length - 1)]));
                }
                x += widths[c] + CELL_GAP;
            }
            lines.add(new Line(pieces, total(widths, Math.min(columns, Math.max(1, row.cells().length))), rowHeight));
        }
        return lines;
    }

    private static int total(int[] widths, int columns) {
        int sum = 0;
        for (int c = 0; c < columns; c++) sum += widths[c];
        return sum + CELL_GAP * Math.max(0, columns - 1);
    }

    // --- Columns and screens -----------------------------------------------------------------

    /** The blocks of a page in columns no taller than {@code height}; a block taller than a column goes on in the next. */
    private static List<List<Line>> pack(PanelCanvas canvas, List<Panel.Block> blocks, int width, int wrap, int height,
                                         int rowHeight) {
        List<List<Line>> columns = new ArrayList<>();
        List<Line> column = new ArrayList<>();
        int used = 0;
        for (Panel.Block block : blocks) {
            List<Line> lines = new ArrayList<>();
            if (block.title() != null) lines.addAll(flow(canvas, List.of(Panel.Row.of(block.title(), TITLE)), wrap, rowHeight));
            lines.addAll(block.kind() == Panel.Kind.TABLE ? table(canvas, block, width, rowHeight)
                    : flow(canvas, block.rows(), wrap, rowHeight));
            if (lines.isEmpty()) continue;
            int blockHeight = height(lines);
            if (!column.isEmpty()) {
                if (used + BLOCK_GAP + blockHeight > height && blockHeight <= height) {
                    columns.add(column);
                    column = new ArrayList<>();
                    used = 0;
                } else {
                    column.add(new Line(List.of(), 0, BLOCK_GAP));
                    used += BLOCK_GAP;
                }
            }
            for (Line line : lines) {
                if (!column.isEmpty() && used + line.height() > height) {
                    columns.add(column);
                    column = new ArrayList<>();
                    used = 0;
                }
                column.add(line);
                used += line.height();
            }
        }
        if (!column.isEmpty()) columns.add(column);
        // A gap left at the bottom of a column is not drawn.
        for (List<Line> c : columns) {
            while (!c.isEmpty() && c.get(c.size() - 1).pieces().isEmpty()) c.remove(c.size() - 1);
        }
        return columns;
    }

    /** Groups a page's columns into screens no wider than {@code width}. */
    private static void split(String name, List<List<Line>> columns, int width, List<Part> parts) {
        if (columns.isEmpty()) {
            parts.add(new Part(name, List.of(), new int[0]));
            return;
        }
        List<List<Line>> current = new ArrayList<>();
        List<Integer> widths = new ArrayList<>();
        int used = 0;
        for (List<Line> column : columns) {
            int columnWidth = 0;
            for (Line line : column) columnWidth = Math.max(columnWidth, line.width());
            int needed = current.isEmpty() ? columnWidth : used + COLUMN_GAP + columnWidth;
            if (!current.isEmpty() && needed > width) {
                parts.add(new Part(name, current, widths.stream().mapToInt(Integer::intValue).toArray()));
                current = new ArrayList<>();
                widths = new ArrayList<>();
                needed = columnWidth;
            }
            current.add(column);
            widths.add(columnWidth);
            used = needed;
        }
        parts.add(new Part(name, current, widths.stream().mapToInt(Integer::intValue).toArray()));
    }

    // --- Graph -------------------------------------------------------------------------------

    /** The frame-time graph at {@code x, y}, newest frame on the right; its width with its labels. */
    private static int graph(List<Op> ops, PanelCanvas canvas, FrameHistory.Graph graph, int x, int y, int maxWidth) {
        int labelWidth = canvas.width(label(SCALES[SCALES.length - 1]));
        int graphWidth = Math.max(20, Math.min(GRAPH_WIDTH, maxWidth - labelWidth - 4));
        long[] frames = graph.frames();
        int count = Math.min(frames.length, graphWidth), first = frames.length - count;
        // Scaled to the usual frames: a spike of a second would flatten the rest; it reaches the top, in red.
        long highest = 0;
        for (int i = first; i < frames.length; i++) {
            if (!graph.spikes()[i]) highest = Math.max(highest, frames[i]);
        }
        long scale = SCALES[SCALES.length - 1];
        for (long candidate : SCALES) {
            if (candidate >= highest) {
                scale = candidate;
                break;
            }
        }
        ops.add(new Op(x, y, graphWidth, GRAPH_HEIGHT, GRAPH_BACK, null));
        // Bars next to each other of one height and colour are one rectangle: steady frames cost a fill, not hundreds.
        int runStart = 0, runBar = -1, runColor = 0, runMod = -1;
        for (int i = 0; i <= count; i++) {
            int bar = 0, color = 0, mod = 0;
            if (i < count) {
                long frame = frames[first + i];
                bar = bar(frame, scale);
                color = graph.spikes()[first + i] ? BAR_SPIKE : frame > THIRTY ? BAR_SLOW : BAR;
                mod = Math.min(bar, bar(graph.top()[first + i], scale));
                if (i > 0 && bar == runBar && color == runColor && mod == runMod) continue;
            }
            if (i > 0) {
                int runX = x + graphWidth - count + runStart, runWidth = i - runStart;
                ops.add(new Op(runX, y + GRAPH_HEIGHT - runBar, runWidth, runBar, runColor, null));
                if (runMod > 0) ops.add(new Op(runX, y + GRAPH_HEIGHT - runMod, runWidth, runMod, BAR_MOD, null));
            }
            runStart = i;
            runBar = bar;
            runColor = color;
            runMod = mod;
        }
        int labelX = x + graphWidth + 4;
        ops.add(new Op(labelX, y, 0, 0, DIM, label(scale)));
        int lastLabel = y;
        for (long line : new long[]{THIRTY, SIXTY}) {
            int height = bar(line, scale);
            if (line >= scale || height < 3) continue;
            int lineY = y + GRAPH_HEIGHT - height;
            ops.add(new Op(x, lineY, graphWidth, 1, GRAPH_LINE, null));
            // Its label, where it does not run into the one above.
            int labelY = Math.min(lineY - canvas.lineHeight() / 2, y + GRAPH_HEIGHT - canvas.lineHeight() + 1);
            if (labelY >= lastLabel + canvas.lineHeight()) {
                ops.add(new Op(labelX, labelY, 0, 0, DIM, label(line)));
                lastLabel = labelY;
            }
        }
        return graphWidth + 4 + labelWidth;
    }

    private static int bar(long nanos, long scale) {
        if (nanos <= 0) return 0;
        return (int) Math.max(1, Math.min(GRAPH_HEIGHT, Math.round((double) nanos / scale * GRAPH_HEIGHT)));
    }

    /** A graph's scale, as the game's frame-time chart writes it. */
    static String label(long nanos) {
        double ms = nanos / 1e6;
        return Math.abs(ms - Math.round(ms)) < 0.05 ? Math.round(ms) + " ms" : String.format(Locale.ROOT, "%.1f ms", ms);
    }
}
