package fr.clixmods.livinghorizon.debug.panel;

import fr.clixmods.livinghorizon.debug.FrameHistory;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * What the debug panel shows, before it is laid out: a header that every page shares (the
 * frame rate, the frame-time graph) and pages of blocks. {@link PanelLayout} fits it on the
 * screen, in columns, and splits a page that does not fit into several screens.
 *
 * @param title  the panel's name and version, top left
 * @param status what follows the page's name in red (the panel frozen), or null
 * @param header rows under the title, on every page
 * @param graph  the frames drawn under the header, or null
 * @param hint   the keys, dim, at the end of the title line
 */
public record Panel(String title, @Nullable String status, List<Row> header, FrameHistory.@Nullable Graph graph,
                    String hint, List<Page> pages) {

    /** One page: its name in the header, and its blocks, laid out top to bottom then in columns. */
    public record Page(String name, List<Block> blocks) {
    }

    /**
     * Rows under an optional title. In a {@link Kind#TEXT} block the cells of a row follow each
     * other and wrap at a space; in a {@link Kind#TABLE} block they are columns, the numbers
     * aligned to the right ({@code right}, by column).
     */
    public record Block(@Nullable String title, Kind kind, List<Row> rows, boolean[] right) {
        public static Block flowing(@Nullable String title, List<Row> rows) {
            return new Block(title, Kind.TEXT, rows, new boolean[0]);
        }

        public static Block table(@Nullable String title, List<Row> rows, boolean... right) {
            return new Block(title, Kind.TABLE, rows, right);
        }

        boolean rightAligned(int column) {
            return column < right.length && right[column];
        }
    }

    public enum Kind {
        TEXT, TABLE
    }

    /** Cells, each in its own colour. */
    public record Row(String[] cells, int[] colors) {
        public static Row of(String text, int color) {
            return new Row(new String[]{text}, new int[]{color});
        }

        /** Several cells in one colour. */
        public static Row cells(int color, String... cells) {
            int[] colors = new int[cells.length];
            java.util.Arrays.fill(colors, color);
            return new Row(cells, colors);
        }
    }
}
