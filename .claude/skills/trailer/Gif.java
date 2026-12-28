import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * {@code java Gif.java WIDTH HEIGHT DELAY MOST OUT < frames}: a GIF of the frames given one after the other, three
 * bytes a pixel, each shown DELAY hundredths of a second, in MOST bytes at most.
 *
 * <p>A GIF packs a row of pixels it has met before in one code, and any other colour ends the row. Here a colour near
 * enough goes on with it, and what hardly changed since the frame before is left as it is on the screen: the closer to
 * the pictures that the weight allows. It says how near that is, and ends with 3 when the farthest does not fit.
 */
public class Gif {
    private static final int CLEAR = 256, END = 257, NONE = 255;
    /** How far a colour may be from the one it stands for: twice the red squared, four times the green, three the blue. */
    private static final int[] LEVELS = {0, 60, 140, 260, 420, 640, 900};
    private static final int[] BAYER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};

    private static int wide, tall;
    private static final List<byte[]> FRAMES = new ArrayList<>();
    private static final int[] RED = new int[256], GREEN = new int[256], BLUE = new int[256];
    /** The nearest colour of the palette to each of 64 x 64 x 64. */
    private static final byte[] NEAREST = new byte[1 << 18];

    public static void main(String[] args) throws Exception {
        wide = Integer.parseInt(args[0]);
        tall = Integer.parseInt(args[1]);
        int delay = Integer.parseInt(args[2]);
        long most = Long.parseLong(args[3]);
        try (InputStream in = new BufferedInputStream(System.in, 1 << 20)) {
            for (byte[] frame; (frame = in.readNBytes(wide * tall * 3)).length == wide * tall * 3; ) FRAMES.add(frame);
        }
        palette();
        // The nearest first: half of the levels at a time, for the memory's sake.
        byte[] made = null;
        int level = 0;
        for (int from = 0; from < LEVELS.length && (made == null || made.length > most); from += 3) {
            int start = from;
            byte[][] tried = new byte[Math.min(3, LEVELS.length - from)][];
            java.util.stream.IntStream.range(0, tried.length).parallel().forEach(k -> tried[k] = encoded(LEVELS[start + k], delay));
            for (int k = 0; k < tried.length && (made == null || made.length > most); k++) {
                made = tried[k];
                level = LEVELS[start + k];
            }
        }
        Files.write(Path.of(args[4]), made);
        System.out.println(level + " " + made.length);
        System.exit(made.length > most ? 3 : 0);
    }

    private static int far(int r, int g, int b, int colour) {
        int dr = r - RED[colour], dg = g - GREEN[colour], db = b - BLUE[colour];
        return 2 * dr * dr + 4 * dg * dg + 3 * db * db;
    }

    /** The 255 colours the frames are best told with; the small ones, a mob's, count for more than their place. */
    private static void palette() {
        long[][] seen = new long[1 << 18][];
        for (byte[] frame : FRAMES) {
            for (int i = 0; i < frame.length; i += 3) {
                int r = frame[i] & 255, g = frame[i + 1] & 255, b = frame[i + 2] & 255, at = r >> 2 << 12 | g >> 2 << 6 | b >> 2;
                long[] one = seen[at];
                if (one == null) one = seen[at] = new long[4];
                one[0]++;
                one[1] += r;
                one[2] += g;
                one[3] += b;
            }
        }
        List<double[]> points = new ArrayList<>();
        for (long[] one : seen) if (one != null) points.add(new double[] {(double) one[1] / one[0], (double) one[2] / one[0], (double) one[3] / one[0], Math.pow(one[0], 0.55)});
        // Cut in two again and again, where the colours are the most apart, then each to the middle of those it stands for.
        List<List<double[]>> boxes = new ArrayList<>(List.of(points));
        while (boxes.size() < NONE) {
            List<double[]> widest = null;
            int along = 0;
            double worst = 0;
            for (List<double[]> box : boxes) {
                if (box.size() < 2) continue;
                for (int axis = 0; axis < 3; axis++) {
                    double sum = 0, mean = 0, square = 0;
                    for (double[] p : box) {
                        sum += p[3];
                        mean += p[3] * p[axis];
                        square += p[3] * p[axis] * p[axis];
                    }
                    double spread = (square - mean * mean / sum) * (axis == 0 ? 2 : axis == 1 ? 4 : 3);
                    if (spread > worst) {
                        worst = spread;
                        widest = box;
                        along = axis;
                    }
                }
            }
            if (widest == null) break;
            int axis = along;
            double sum = 0, mean = 0;
            for (double[] p : widest) {
                sum += p[3];
                mean += p[3] * p[axis];
            }
            double middle = mean / sum;
            List<double[]> low = new ArrayList<>(), high = new ArrayList<>();
            for (double[] p : widest) (p[axis] < middle ? low : high).add(p);
            if (low.isEmpty() || high.isEmpty()) break;
            boxes.remove(widest);
            boxes.add(low);
            boxes.add(high);
        }
        int count = boxes.size();
        for (int k = 0; k < count; k++) middle(k, boxes.get(k));
        for (int round = 0; round < 6; round++) {
            List<List<double[]>> near = new ArrayList<>();
            for (int k = 0; k < count; k++) near.add(new ArrayList<>());
            for (double[] p : points) near.get(nearest((int) Math.round(p[0]), (int) Math.round(p[1]), (int) Math.round(p[2]), count)).add(p);
            for (int k = 0; k < count; k++) if (!near.get(k).isEmpty()) middle(k, near.get(k));
        }
        java.util.stream.IntStream.range(0, 1 << 18).parallel().forEach(at ->
                NEAREST[at] = (byte) nearest((at >> 12) * 4 + 2, (at >> 6 & 63) * 4 + 2, (at & 63) * 4 + 2, count));
    }

    private static void middle(int k, List<double[]> of) {
        double sum = 0, r = 0, g = 0, b = 0;
        for (double[] p : of) {
            sum += p[3];
            r += p[3] * p[0];
            g += p[3] * p[1];
            b += p[3] * p[2];
        }
        RED[k] = (int) Math.round(r / sum);
        GREEN[k] = (int) Math.round(g / sum);
        BLUE[k] = (int) Math.round(b / sum);
    }

    private static int nearest(int r, int g, int b, int count) {
        int best = 0, least = Integer.MAX_VALUE;
        for (int k = 0; k < count; k++) {
            int away = far(r, g, b, k);
            if (away < least) {
                least = away;
                best = k;
            }
        }
        return best;
    }

    private static byte[] encoded(int level, int delay) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(6 << 20);
        out.writeBytes("GIF89a".getBytes(StandardCharsets.US_ASCII));
        two(out, wide);
        two(out, tall);
        out.write(0xF7);
        out.write(0);
        out.write(0);
        for (int k = 0; k < 256; k++) {
            out.write(RED[k]);
            out.write(GREEN[k]);
            out.write(BLUE[k]);
        }
        // Again and again, for ever.
        out.writeBytes(new byte[] {0x21, (byte) 0xFF, 11});
        out.writeBytes("NETSCAPE2.0".getBytes(StandardCharsets.US_ASCII));
        out.writeBytes(new byte[] {3, 1, 0, 0, 0});
        int[] shown = new int[wide * tall];
        Arrays.fill(shown, NONE);
        for (byte[] frame : FRAMES) picture(out, frame, shown, level, delay);
        out.write(0x3B);
        return out.toByteArray();
    }

    /** One frame, inside the rectangle that holds all that changed. */
    private static void picture(ByteArrayOutputStream out, byte[] frame, int[] shown, int level, int delay) {
        int x0 = wide, y0 = tall, x1 = 0, y1 = 0;
        int[] wanted = new int[wide * tall];
        for (int y = 0, at = 0; y < tall; y++) {
            for (int x = 0; x < wide; x++, at++) {
                // A few levels up or down, by its place: a sky has no steps, and nothing trembles.
                int less = BAYER[(y & 3) << 2 | x & 3] * 6 / 15 - 3;
                int r = clamp((frame[at * 3] & 255) + less), g = clamp((frame[at * 3 + 1] & 255) + less), b = clamp((frame[at * 3 + 2] & 255) + less);
                wanted[at] = r << 16 | g << 8 | b;
                if (shown[at] == NONE || far(r, g, b, shown[at]) > near(r, g, b) + level + 40) {
                    x0 = Math.min(x0, x);
                    y0 = Math.min(y0, y);
                    x1 = Math.max(x1, x + 1);
                    y1 = Math.max(y1, y + 1);
                }
            }
        }
        if (x1 <= x0) {
            x0 = y0 = 0;
            x1 = y1 = 1;
        }
        // Left as it is under what this one leaves out, which it says with a colour of its own.
        out.writeBytes(new byte[] {0x21, (byte) 0xF9, 4, 1 << 2 | 1});
        two(out, delay);
        out.write(NONE);
        out.write(0);
        out.write(0x2C);
        two(out, x0);
        two(out, y0);
        two(out, x1 - x0);
        two(out, y1 - y0);
        out.write(0);
        out.write(8);
        Codes codes = new Codes(out);
        int[] first = new int[4096], next = new int[4096];
        byte[] colour = new byte[4096];
        Arrays.fill(first, -1);
        codes.put(CLEAR);
        int free = 258, node = -1;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                int at = y * wide + x, want = wanted[at], r = want >> 16, g = want >> 8 & 255, b = want & 255, before = shown[at];
                int plain = NEAREST[r >> 2 << 12 | g >> 2 << 6 | b >> 2] & 255, bare = far(r, g, b, plain);
                int left = before == NONE ? Integer.MAX_VALUE : far(r, g, b, before), most = bare + level;
                // Alone, it is left out where it hardly changed.
                int alone = left <= most + 40 ? NONE : plain;
                if (node >= 0) {
                    int best = -1, least = Integer.MAX_VALUE;
                    for (int child = first[node]; child >= 0; child = next[child]) {
                        int c = colour[child] & 255, away = c == NONE ? left == Integer.MAX_VALUE ? left : Math.max(0, left - 40) : far(r, g, b, c);
                        if (away <= most && away < least) {
                            least = away;
                            best = child;
                        }
                    }
                    if (best >= 0) {
                        node = best;
                        int c = colour[best] & 255;
                        if (c != NONE) shown[at] = c;
                        continue;
                    }
                    codes.put(node);
                    if (free == 1 << codes.size && codes.size < 12) codes.size++;
                    if (free < 4096) {
                        colour[free] = (byte) alone;
                        next[free] = first[node];
                        first[node] = free;
                        first[free++] = -1;
                    } else {
                        codes.put(CLEAR);
                        codes.size = 9;
                        free = 258;
                        Arrays.fill(first, -1);
                    }
                }
                node = alone;
                if (alone != NONE) shown[at] = alone;
            }
        }
        codes.put(node);
        if (free == 1 << codes.size && codes.size < 12) codes.size++;
        codes.put(END);
        codes.close();
    }

    private static int near(int r, int g, int b) {
        return far(r, g, b, NEAREST[r >> 2 << 12 | g >> 2 << 6 | b >> 2] & 255);
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }

    private static void two(ByteArrayOutputStream out, int v) {
        out.write(v & 255);
        out.write(v >> 8);
    }

    /** The codes, each as long as the reader expects it, in blocks of 255 bytes. */
    private static final class Codes {
        private final ByteArrayOutputStream out;
        private final byte[] block = new byte[255];
        private int size = 9, held, bits, filled;

        private Codes(ByteArrayOutputStream out) {
            this.out = out;
        }

        private void put(int code) {
            held |= code << bits;
            bits += size;
            while (bits >= 8) {
                one(held & 255);
                held >>>= 8;
                bits -= 8;
            }
        }

        private void one(int value) {
            block[filled++] = (byte) value;
            if (filled == 255) flush();
        }

        private void flush() {
            if (filled > 0) {
                out.write(filled);
                out.write(block, 0, filled);
                filled = 0;
            }
        }

        private void close() {
            if (bits > 0) one(held & 255);
            flush();
            out.write(0);
        }
    }
}
